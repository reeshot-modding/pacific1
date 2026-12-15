"""v0.10 modular mechs: one combined model ("custom_mech") holding every part variant on a shared skeleton.

Slots: head, torso, arms, legs. The four preset mechs are cut into their slots by bone ancestry, and six original
new parts are added (two heads, two arm sets, two leg sets). Bones of a variant are renamed "<bone>__<slot>_<variant>";
the game hides every variant that isn't fitted. Joints differ between variants, so parts are joined at runtime through
socket bones that the game offsets per combination (numbers written to MechPartsData.java):

    root ── lift ── hips ── torso ─┬─ left_socket ── left_shoulder__arms_X ...
     │                             ├─ right_socket ── right_shoulder__arms_X ...
     │                             └─ neck_socket ── head ── head__head_X ...
     └─ left_leg__legs_X / right_leg__legs_X ...

Torso variants are shifted so every hip pivot sits at STD_HIP, heads so every neck pivot sits at STD_NECK. lift raises
the body by (legs' hip height - STD_HIP) so it stands on the chosen legs.
"""
import copy, json, math
import numpy as np
from gen_core import ASSETS
from gen_real import Sculpt, build_real
import gen_mech_real as G
from gen_mech_real import (Frame, SPECS, bevel, cyl, piston, joint, vent, thruster, lamp, sculpt_head, sculpt_left_arm,
                           sculpt_left_leg, sculpt_hips, sculpt_torso, visor_band, shade_mech, damage_overlays, _hex)

STD_HIP, STD_NECK = 36.0, 58.0
SKELETON = ["root", "lift", "hips", "torso", "left_socket", "right_socket", "neck_socket", "head", "back_socket"]
PRESETS = ["bastion_warden", "ironroot_goliath", "skylance", "emberclad"]
SLOT_ORDER = ["head", "torso", "arms", "legs"]
NEW_PARTS = {"head": ["sentinel", "hunter", "oracle", "warlord"], "torso": ["citadel", "vector"],
             "arms": ["vanguard", "breaker", "lancer", "gunner"], "legs": ["strider", "bulwark", "sabre", "colossus"]}
# v0.12: back modules, a fifth slot on its own socket behind the torso's backpack (index 0 = none)
BACKS = ["none", "thrusters", "missile_rack", "radar", "aegis", "reactor"]

# ---------------------------------------------------------------------------------------------- new part frames
def spec_from(base, **kw):
    d = dict(SPECS[base]); d.update(kw); return d

NEW_SPECS = {
    "sentinel": spec_from("bastion_warden", head=(9, 9, 9)),
    "hunter": spec_from("bastion_warden", head=(7, 7, 11)),
    "vanguard": spec_from("emberclad", shoulder=(16, 58), pauldron=(13, 10, 18), upper_arm=(8, 8, 12), forearm=(12, 12, 14), hand=(9, 9, 7), pod=(7, 5, 9)),
    "breaker": spec_from("ironroot_goliath", shoulder=(17, 58), pauldron=(12, 10, 16), upper_arm=(9, 9, 13), forearm=(13, 13, 15), hand=(10, 10, 8), pod=(7, 5, 10)),
    "strider": spec_from("skylance", thigh=(7, 8, 15), shin=(6, 7, 17), foot=(8, 14, 4, 5), leg_x=6),
    "bulwark": spec_from("ironroot_goliath", thigh=(13, 13, 13), shin=(13, 15, 12), foot=(17, 22, 6, 2), leg_x=10),
    "oracle": spec_from("bastion_warden", head=(9, 8, 9)),
    "warlord": spec_from("bastion_warden", head=(10, 8, 10)),
    "citadel": spec_from("ironroot_goliath", chest=(30, 20, 18), waist=(20, 12, 8), pelvis=(20, 12, 8), core_size=(11, 9), pack_d=5,
                         shoulder=(17, 58)),
    "vector": spec_from("skylance", chest=(22, 13, 13), waist=(10, 7, 7), pelvis=(14, 9, 6), core_size=(6, 9), pack_d=4,
                        shoulder=(12, 58)),
    "lancer": spec_from("bastion_warden", shoulder=(14, 59), pauldron=(11, 9, 15), upper_arm=(7, 7, 12), forearm=(11, 11, 14), hand=(8, 8, 6)),
    "gunner": spec_from("emberclad", shoulder=(16, 58), pauldron=(12, 10, 16), upper_arm=(8, 8, 12), forearm=(11, 12, 14), hand=(8, 8, 6), pod=(8, 6, 10)),
    "sabre": spec_from("skylance", thigh=(7, 8, 16), shin=(7, 8, 18), foot=(9, 13, 4, 4), leg_x=6),
    "colossus": spec_from("ironroot_goliath", thigh=(12, 13, 14), shin=(12, 14, 13), foot=(18, 21, 6, 3), leg_x=10),
}
NEW_PALS = {
    "sentinel": {"paint": "#5d6b78", "paint2": "#46525e", "accent": "#f2c230", "glow": "#ff6a4a"},
    "hunter": {"paint": "#2f3b52", "paint2": "#243046", "accent": "#e04a4a", "glow": "#7affff"},
    "vanguard": {"paint": "#8c939a", "paint2": "#6f767d", "accent": "#3d7bd9", "glow": "#7ad0ff"},
    "breaker": {"paint": "#d9a521", "paint2": "#b0851a", "accent": "#2a2a2a", "glow": "#ffb347"},
    "strider": {"paint": "#3c3f44", "paint2": "#2d3035", "accent": "#3ad18c", "glow": "#5dff9a"},
    "bulwark": {"paint": "#6e7563", "paint2": "#575d4e", "accent": "#c9541f", "glow": "#ff9a3c"},
    "oracle": {"paint": "#d8dde2", "paint2": "#aab2ba", "accent": "#2e6fd1", "glow": "#7ad0ff"},
    "warlord": {"paint": "#4a3f3a", "paint2": "#352d29", "accent": "#c9a227", "glow": "#ff4a3a"},
    "citadel": {"paint": "#7a8288", "paint2": "#5c6369", "accent": "#d9a521", "glow": "#ffcf4a"},
    "vector": {"paint": "#e8e9eb", "paint2": "#b9bcc1", "accent": "#e2342a", "glow": "#6af0ff"},
    "lancer": {"paint": "#355a8c", "paint2": "#2a4870", "accent": "#e9e9e9", "glow": "#7ad0ff"},
    "gunner": {"paint": "#5f6b3e", "paint2": "#4b5531", "accent": "#d9a521", "glow": "#ffb347"},
    "sabre": {"paint": "#8b1e2a", "paint2": "#6b1720", "accent": "#e9e9e9", "glow": "#ff6a5a"},
    "colossus": {"paint": "#8a7a62", "paint2": "#6d604d", "accent": "#2a2a2a", "glow": "#ffb347"},
}
BACK_PAL = {"paint": "#8a929a", "paint2": "#6c747c", "accent": "#d9a521", "glow": "#6af0ff"}
BASE_PAL = {"dark": "#33373d", "metal": "#9aa0a6", "glow2": "#ffb347", "rubber": "#222428", "moss": "#5b7d3a"}


def stub(s, F):
    s.bone("root", None, [0, 0, 0]); s.bone("hips", "root", [0, F.hip, 0]); s.bone("torso", "hips", [0, F.yw, 0])


# ---- heads
def sentinel():
    F = Frame(NEW_SPECS["sentinel"]); s = Sculpt(); stub(s, F)
    def visor(s, F):                                   # a single round sensor eye in a recessed socket
        c = [0, F.yh + F.hh * 0.55, -F.hd / 2 - 0.3]
        cyl(s, "head", [c[0], c[1], c[2] + 0.6], [c[0], c[1], c[2] - 0.6], 2.0, "dark")
        cyl(s, "head", [c[0], c[1], c[2] - 0.5], [c[0], c[1], c[2] - 0.9], 1.4, "glass")
        cyl(s, "head", [c[0], c[1], c[2] - 0.85], [c[0], c[1], c[2] - 1.0], 0.6, "glow")
    def extra(s, F, top):
        bevel(s, "head", [0, top + 0.8, 0.5], [F.hw * 0.86, 1.8, F.hd * 0.8], "paint2", b=0.6)       # dome cap
        bevel(s, "head", [0, top + 1.9, 1], [F.hw * 0.5, 1.0, F.hd * 0.5], "paint", b=0.3)
        for k, (h, x) in enumerate(((6, 2.8), (4.2, 3.6), (2.8, 4.3))):                            # antenna array
            cyl(s, "head", [x, top, 2.5 - k], [x, top + h, 2.8 - k], 0.22, "metal")
            lamp(s, "head", [x, top + h + 0.2, 2.8 - k], 0.4, "lamp2")
        for sx in (-1, 1):
            vent(s, "head", [sx * (F.hw / 2 + 0.05), F.yh + F.hh * 0.4, 0.5], 3, 2.5, face="east" if sx < 0 else "west", depth=0.3)
            bevel(s, "head", [sx * (F.hw / 2 + 0.4), F.yh + F.hh * 0.62, -1], [0.8, 3.4, 5], "accent", b=0.2)
    sculpt_head(s, F, dict(visor=visor, head_extra=extra))
    return s, F


def hunter():
    F = Frame(NEW_SPECS["hunter"]); s = Sculpt(); stub(s, F)
    def visor(s, F):                                   # two narrow angled slits
        for sx in (-1, 1):
            s.box("head", [sx * F.hw * 0.2, F.yh + F.hh * 0.6, -F.hd / 2 - 0.9], [F.hw * 0.32, 0.55, 0.4], "glass",
                  rot=[6, 0, -sx * 14], pivot=[sx * F.hw * 0.2, F.yh + F.hh * 0.6, -F.hd / 2 - 0.9])
    def extra(s, F, top):
        bevel(s, "head", [0, F.yh + F.hh * 0.25, -F.hd / 2 - 0.8], [F.hw * 0.7, F.hh * 0.35, 2.2], "paint2", rot=[-18, 0, 0], b=0.3)  # jaw guard
        for sx in (-1, 1):
            bevel(s, "head", [sx * (F.hw / 2 + 0.3), F.yh + F.hh * 0.45, -1.5], [0.9, F.hh * 0.6, F.hd * 0.7], "paint", rot=[0, sx * 8, 0], b=0.2)
        for k in range(3):                                                                          # back sensor spines
            z = 1.5 + k * 1.6
            s.box("head", [0, top + 0.4 - k * 0.5, z + 1.5], [0.7, 0.7, 3.5 - k * 0.6], "accent", rot=[-28 + k * 6, 0, 0],
                  pivot=[0, top - k * 0.5, z])
        lamp(s, "head", [0, top + 0.3, -F.hd / 2 + 1], 0.5, "lamp2")
    sculpt_head(s, F, dict(visor=visor, head_extra=extra))
    return s, F


# ---- arms
def vanguard():
    F = Frame(NEW_SPECS["vanguard"]); s = Sculpt(); stub(s, F)
    def fextra(s, F):                                  # a heavy hexagonal guard shield on the outer forearm
        cx, cy = F.ax + F.faw / 2 + 1.3, F.ey - F.fal * 0.45
        for k, (sz, mat) in enumerate(((1.0, "paint"), (0.8, "paint2"), (0.55, "accent"))):
            for ang in (0, 60, 120):
                bevel(s, "left_forearm", [cx + k * 0.45, cy, -1], [1.0, F.fal * 0.95 * sz, F.fad * 1.25 * sz * 0.58], mat,
                      rot=[ang, 0, 0], pivot=[cx + k * 0.45, cy, -1], b=0.2)
        s.box("left_forearm", [cx + 1.6, cy, -1], [0.4, F.fal * 0.5, 0.6], "lamp")
        for y in (cy - 4, cy + 4):
            cyl(s, "left_forearm", [F.ax + F.faw * 0.35, y, -1], [cx, y, -1], 0.5, "metal")
    def pextra(s, F):
        bevel(s, "left_pauldron_plate", [F.sx + F.pauw * 0.4, F.py1 + 0.8, 0], [F.pauw * 0.5, 1.4, F.paud * 0.9], "accent", rot=[0, 0, -14], b=0.3)
    names = sculpt_left_arm(s, F, dict(forearm_extra=fextra, pauldron_extra=pextra))
    s.mirror(names)
    return s, F


def breaker():
    F = Frame(NEW_SPECS["breaker"]); s = Sculpt(); stub(s, F)
    def pextra(s, F):
        for k in range(3):
            s.box("left_pauldron_plate", [F.sx + 2 + k * 2.5, F.py1 + 0.4, -F.paud * 0.3], [1.2, 0.5, F.paud * 0.5], "hazard")
    names = sculpt_left_arm(s, F, dict(pauldron_extra=pextra))
    # swap the hand for a three-pronged hydraulic claw: two prongs on finger1 / finger2, an opposing one on the thumb
    for n in ["left_hand", "left_thumb"] + [f"left_finger{i}" for i in range(4)] + [f"left_finger{i}_tip" for i in range(4)]:
        s.by_name[n]["cubes"] = []
    ax, wy = F.ax, F.wy
    cyl(s, "left_hand", [ax, wy + 0.5, 0], [ax, wy - 3.5, 0], 3.2, "dark")                          # rotary wrist hub
    bevel(s, "left_hand", [ax, wy - 2, 0], [F.hdw * 0.95, 3.2, F.hdd * 0.6], "paint", b=0.4)
    s.box("left_hand", [ax, wy - 2, -F.hdd * 0.31], [F.hdw * 0.6, 0.6, 0.3], "hazard")
    piston(s, "left_hand", [ax - 2, wy - 0.5, F.hdd * 0.25], [ax - 2, wy - 4, F.hdd * 0.25], 0.45)
    for i, xoff in ((1, -2.2), (2, 2.2)):
        b0, b1 = s.by_name[f"left_finger{i}"], s.by_name[f"left_finger{i}_tip"]
        px, py, pz = b0["pivot"]
        b0["pivot"] = [ax + xoff, wy - 3.5, -0.5]
        b1["pivot"] = [ax + xoff, wy - 8.5, -1.2]
        bx, by, bz = b0["pivot"]
        bevel(s, f"left_finger{i}", [bx, by - 2.5, bz - 0.4], [2.2, 5.5, 2.6], "paint2", rot=[-8, 0, 0], b=0.3)
        joint(s, f"left_finger{i}_tip", b1["pivot"], 1.0, "x", 2.4, "metal")
        s.box(f"left_finger{i}_tip", [bx, by - 7.6, bz - 0.6], [1.6, 4.8, 2.0], "dark", rot=[-16, 0, 0], pivot=b1["pivot"])
        s.box(f"left_finger{i}_tip", [bx, by - 9.8, bz - 1.8], [1.0, 2.2, 1.4], "metal", rot=[-34, 0, 0], pivot=b1["pivot"])
    t = s.by_name["left_thumb"]; t["pivot"] = [ax, wy - 3.5, 1.8]
    bevel(s, "left_thumb", [ax, wy - 6.5, 2.6], [2.6, 5.5, 2.2], "paint2", rot=[12, 0, 0], b=0.3)
    s.box("left_thumb", [ax, wy - 9.5, 3.4], [1.4, 2.4, 1.4], "metal", rot=[30, 0, 0], pivot=[ax, wy - 8.4, 3.0])
    s.mirror(names)
    return s, F


# ---- legs
def strider():
    F = Frame(NEW_SPECS["strider"]); s = Sculpt(); stub(s, F)
    names = sculpt_left_leg(s, F, {})
    for n in ("left_shin", "left_shin_plate", "left_foot"):
        s.by_name[n]["cubes"] = []
    lx, knee, fh = F.lx, F.knee, F.fh
    hock = [lx, fh + 7, 4.5]                                      # digitigrade: shin sweeps back to a raised heel
    s.seg("left_shin", [lx, knee, 0], hock, 2.6, "paint", bands=4, flat=0.85)
    bevel(s, "left_shin_plate", [lx, knee - 4, -1.8], [F.sw * 0.9, 7, 1.4], "paint2", rot=[-24, 0, 0], b=0.3)
    s.box("left_shin_plate", [lx, knee - 2, -2.6], [F.sw * 0.5, 0.5, 0.4], "accent", rot=[-24, 0, 0], pivot=[lx, knee - 4, -1.8])
    joint(s, "left_shin", [lx, knee, 0], 2.2, "x", F.sw + 0.6, "dark")
    piston(s, "left_shin", [lx, knee - 1, 2.5], [lx, fh + 8, 5.5], 0.5)
    joint(s, "left_shin", hock, 1.7, "x", F.sw, "metal")
    s.seg("left_foot", hock, [lx, 1.6, -2], 1.7, "dark", bands=4)                          # metatarsal
    bevel(s, "left_foot", [lx, 5, 1.6], [F.sw * 0.8, 6, 1.2], "paint2", rot=[-48, 0, 0], b=0.2)
    for dx in (-2.4, 0, 2.4):                                                              # three long forward toes
        s.seg("left_foot", [lx + dx * 0.4, 1.6, -2], [lx + dx, 0.8, -8], 0.9, "paint", bands=4, flat=0.7)
        s.box("left_foot", [lx + dx, 0.6, -8.8], [1.1, 1.2, 1.8], "metal", rot=[18, 0, 0])
    s.seg("left_foot", [lx, 1.6, -1], [lx, 0.7, 4], 0.7, "dark", bands=4)                 # rear spur
    s.box("left_foot", [lx, 0.4, -2.5], [4.5, 0.8, 9], "rubber")
    s.mirror(names)
    return s, F


def bulwark():
    F = Frame(NEW_SPECS["bulwark"]); s = Sculpt(); stub(s, F)
    def shin_extra(s, F):
        bevel(s, "left_shin", [F.lx, F.fh + F.sl * 0.6, -F.sd / 2 - 0.8], [F.sw * 0.9, F.sl * 0.7, 1.6], "accent", rot=[-6, 0, 0], b=0.4)
        s.box("left_shin", [F.lx, F.fh + F.sl * 0.3, -F.sd / 2 - 1.7], [F.sw * 0.6, 0.6, 0.4], "hazard")
    names = sculpt_left_leg(s, F, dict(shin_extra=shin_extra))
    lx = F.lx                                                     # tracked feet: a crawler track along each foot
    for sx in (-1, 1):
        x = lx + sx * (F.fw / 2 + 0.6)
        s.box("left_foot", [x, 2.6, 0], [1.6, 4.4, F.fd + 3], "rubber")
        for z in np.linspace(-F.fd / 2, F.fd / 2, 5):
            cyl(s, "left_foot", [x - 0.9, 2.6, z], [x + 0.9, 2.6, z], 1.6, "dark")
        bevel(s, "left_foot", [x, 5.4, 0], [2.0, 1.2, F.fd + 1], "paint2", b=0.2)
    s.mirror(names)
    return s, F


# ---- v0.12 heads
def oracle():
    """Smooth sensor dome with a three-lens turret ring and swept sensor fins."""
    F = Frame(NEW_SPECS["oracle"]); s = Sculpt(); stub(s, F)
    def visor(s, F):
        cy = F.yh + F.hh * 0.5
        bevel(s, "head", [0, cy, -F.hd / 2 - 0.4], [F.hw * 0.95, F.hh * 0.42, 1.2], "dark", b=0.3)        # turret ring band
        for k, (x, y, r) in enumerate(((0, cy + 0.6, 1.3), (-2.6, cy - 0.7, 0.9), (2.6, cy - 0.7, 0.9))):
            cyl(s, "head", [x, y, -F.hd / 2 - 0.6], [x, y, -F.hd / 2 - 1.4], r + 0.35, "metal")
            cyl(s, "head", [x, y, -F.hd / 2 - 1.3], [x, y, -F.hd / 2 - 1.6], r, "glass")
            cyl(s, "head", [x, y, -F.hd / 2 - 1.55], [x, y, -F.hd / 2 - 1.7], r * 0.45, "glow")
    def extra(s, F, top):
        for k, (w, h) in enumerate(((0.92, 1.4), (0.74, 1.2), (0.5, 1.0))):                            # stepped dome
            bevel(s, "head", [0, top + 0.5 + k * 1.1, 0.4], [F.hw * w, h, F.hd * w], "paint" if k % 2 == 0 else "paint2", b=0.45)
        s.box("head", [0, top + 3.7, 0.4], [1.6, 0.5, 1.6], "accent")
        lamp(s, "head", [0, top + 4.1, 0.4], 0.5, "lamp2")
        for sx in (-1, 1):                                                                              # swept fins
            s.box("head", [sx * (F.hw / 2 + 0.9), F.yh + F.hh * 0.7, 1.5], [0.5, 2.4, 6], "paint2", rot=[-20, 0, sx * 12],
                  pivot=[sx * (F.hw / 2 + 0.6), F.yh + F.hh * 0.6, -0.5])
            s.box("head", [sx * (F.hw / 2 + 1.0), F.yh + F.hh * 0.95, 2.8], [0.55, 0.5, 3.6], "accent", rot=[-20, 0, sx * 12],
                  pivot=[sx * (F.hw / 2 + 0.6), F.yh + F.hh * 0.6, -0.5])
    sculpt_head(s, F, dict(visor=visor, head_extra=extra))
    return s, F


def warlord():
    """Heavy angular command helm: a T-shaped visor slot, cheek guards and two forward-swept blade horns."""
    F = Frame(NEW_SPECS["warlord"]); s = Sculpt(); stub(s, F)
    def visor(s, F):
        z = -F.hd / 2 - 0.95
        s.box("head", [0, F.yh + F.hh * 0.62, z], [F.hw * 0.7, 0.7, 0.4], "glass")
        s.box("head", [0, F.yh + F.hh * 0.42, z], [0.7, F.hh * 0.38, 0.4], "glass")
        s.box("head", [0, F.yh + F.hh * 0.62, z - 0.25], [F.hw * 0.3, 0.3, 0.2], "glow")
    def extra(s, F, top):
        bevel(s, "head", [0, top + 0.6, -0.3], [F.hw * 1.02, 1.6, F.hd * 0.95], "paint2", rot=[-6, 0, 0], b=0.4)   # brow ridge
        bevel(s, "head", [0, top + 1.6, 0.6], [F.hw * 0.4, 1.4, F.hd * 0.7], "paint", b=0.3)
        for sx in (-1, 1):
            bevel(s, "head", [sx * (F.hw / 2 + 0.5), F.yh + F.hh * 0.32, -1.2], [1.4, F.hh * 0.62, F.hd * 0.62], "paint2",
                  rot=[-8, sx * 10, 0], b=0.25)                                                                  # cheek guards
            base = [sx * (F.hw / 2 - 0.5), top + 0.4, -0.5]                                                      # blade horns
            s.seg("head", base, [sx * (F.hw / 2 + 2.5), top + 4.5, -4.5], 0.8, "accent", bands=4, flat=0.5)
            s.seg("head", [sx * (F.hw / 2 + 2.5), top + 4.5, -4.5], [sx * (F.hw / 2 + 3.4), top + 6.2, -7.5], 0.45, "metal", bands=3, flat=0.5)
        lamp(s, "head", [0, top + 2.4, 0.8], 0.5, "lamp")
    sculpt_head(s, F, dict(visor=visor, head_extra=extra))
    return s, F


# ---- v0.12 torsos
def core_ring(s, c, F):          # Citadel: round reactor with a glowing ring and a cross brace
    cyl(s, "torso", [c[0], c[1], c[2] + 0.5], [c[0], c[1], c[2] - 0.2], F.crw * 0.5, "dark")
    cyl(s, "torso", [c[0], c[1], c[2] - 0.1], [c[0], c[1], c[2] - 0.4], F.crw * 0.42, "glow")
    cyl(s, "torso", [c[0], c[1], c[2] - 0.3], [c[0], c[1], c[2] - 0.6], F.crw * 0.28, "dark")
    s.box("torso", [c[0], c[1], c[2] - 0.7], [F.crw * 0.95, 0.8, 0.5], "metal")
    s.box("torso", [c[0], c[1], c[2] - 0.7], [0.8, F.crh * 0.95, 0.5], "metal")


def core_chevron(s, c, F):       # Vector: stacked glowing chevrons
    for k in range(3):
        y = c[1] + 2.4 - k * 2.4
        for sx in (-1, 1):
            s.box("torso", [c[0] + sx * 1.3, y, c[2]], [2.8, 0.8, 0.6], "glow", rot=[0, 0, sx * 30])


def citadel():
    """Super-heavy fortress chest: layered breastplate slabs, a flared armour collar and twin searchlights."""
    F = Frame(NEW_SPECS["citadel"]); s = Sculpt()
    def tex(s, F):
        cw, cd, ch, yc0 = F.cw, F.cd, F.ch, F.yc0
        for k in range(3):                                                    # layered breastplate slabs
            y = yc0 + ch * (0.86 - k * 0.07)
            bevel(s, "torso", [0, y, -cd * 0.44 - 0.4 - k * 0.15], [cw * (0.78 - k * 0.12), 1.6, 1.4], "paint2" if k % 2 else "paint", b=0.3)
        bevel(s, "torso", [0, F.yc1 + 0.4, 0.6], [cw * 0.82, 2.4, cd * 0.7], "paint", rot=[-10, 0, 0], b=0.5)   # armour collar
        for sx in (-1, 1):
            bevel(s, "torso", [sx * cw * 0.36, F.yc1 + 1.6, -1], [4.5, 3.2, cd * 0.55], "paint2", rot=[-10, 0, sx * 14], b=0.4)
            c = [sx * cw * 0.32, yc0 + ch * 0.34, -cd * 0.5 - 0.8]                                          # searchlights
            cyl(s, "torso", [c[0], c[1], c[2] + 1.2], [c[0], c[1], c[2] - 0.4], 1.6, "dark")
            cyl(s, "torso", [c[0], c[1], c[2] - 0.3], [c[0], c[1], c[2] - 0.6], 1.15, "lamp2")
            s.box("torso", [sx * (cw / 2 + 1.0), yc0 + ch * 0.5, 0], [1.6, ch * 0.7, cd * 0.62], "paint", rot=[0, 0, -sx * 4])
            for j in range(3):
                s.box("torso", [sx * (cw / 2 + 1.9), yc0 + ch * (0.3 + j * 0.18), -cd * 0.2], [0.4, 0.6, cd * 0.4], "hazard")
    st = dict(core=core_ring, torso_extra=tex)
    sculpt_hips(s, F, st)
    sculpt_torso(s, F, st)
    return s, F


def vector():
    """Light interceptor chest: a narrow armoured keel, swept shoulder vanes and a slim spine of vents."""
    F = Frame(NEW_SPECS["vector"]); s = Sculpt()
    def tex(s, F):
        cw, cd, ch, yc0 = F.cw, F.cd, F.ch, F.yc0
        bevel(s, "torso", [0, yc0 + ch * 0.55, -cd * 0.46 - 0.6], [3.2, ch * 0.9, 1.8], "paint", rot=[-6, 0, 0], b=0.4)   # keel
        s.box("torso", [0, yc0 + ch * 0.9, -cd * 0.5 - 1.2], [1.6, 0.6, 0.5], "accent")
        for sx in (-1, 1):
            s.box("torso", [sx * (cw * 0.42), F.yc1 + 1.8, 1.5], [1.0, 1.0, 9], "paint2", rot=[24, 0, sx * -16],
                  pivot=[sx * cw * 0.4, F.yc1, 0])                                                                       # shoulder vanes
            s.box("torso", [sx * (cw * 0.42), F.yc1 + 2.3, 4.5], [0.6, 0.6, 3], "accent", rot=[24, 0, sx * -16],
                  pivot=[sx * cw * 0.4, F.yc1, 0])
            for j in range(4):
                s.box("torso", [sx * 1.6, yc0 + 2 + j * 2.6, cd * 0.45 + 0.3], [1.4, 1.6, 0.6], "vent")
    st = dict(core=core_chevron, torso_extra=tex)
    sculpt_hips(s, F, st)
    sculpt_torso(s, F, st)
    return s, F


# ---- v0.12 arms
def lancer():
    """Pile-driver arms: a hydraulic spike runs along the underside of the forearm and fires past the fist."""
    F = Frame(NEW_SPECS["lancer"]); s = Sculpt(); stub(s, F)
    def fextra(s, F):
        z = F.fad / 2 + 1.6
        top, bot = F.ey - 1, F.wy - 6
        bevel(s, "left_forearm", [F.ax, (top + F.wy) / 2, z - 0.6], [F.faw * 0.55, top - F.wy, 2.6], "paint2", b=0.3)   # sleeve
        cyl(s, "left_forearm", [F.ax, top, z], [F.ax, bot, z], 1.25, "dark")
        cyl(s, "left_forearm", [F.ax, bot, z], [F.ax, bot - 2.6, z], 0.9, "metal")
        s.seg("left_forearm", [F.ax, bot - 2.6, z], [F.ax, bot - 6.0, z], 0.8, "metal", bands=4, flat=1.0)
        s.box("left_forearm", [F.ax, bot - 6.4, z], [0.6, 1.2, 0.6], "blade")
        for y in (top - 2, (top + bot) / 2, bot + 2):
            cyl(s, "left_forearm", [F.ax - 1.6, y, z], [F.ax + 1.6, y, z], 1.5, "accent")
        piston(s, "left_forearm", [F.ax + F.faw * 0.3, top, z - 1.2], [F.ax + F.faw * 0.3, F.wy + 1, z - 1.2], 0.45)
    def pextra(s, F):
        for k in range(2):
            s.box("left_pauldron_plate", [F.sx + 1 + k * 3, F.py1 + 0.5, 0], [0.8, 0.8, F.paud * 0.7], "accent")
    names = sculpt_left_arm(s, F, dict(forearm_extra=fextra, pauldron_extra=pextra))
    s.mirror(names)
    return s, F


def gunner():
    """Rotary-cannon arms: a six-barrel cannon slung under each forearm, fed from an ammo drum on the upper arm."""
    F = Frame(NEW_SPECS["gunner"]); s = Sculpt(); stub(s, F)
    def fextra(s, F):
        x, z = F.ax - F.faw * 0.15, -F.fad / 2 - 2.2
        y0, y1 = F.ey - 2, F.wy - 3
        bevel(s, "left_forearm", [x, F.ey - 3.5, z + 0.8], [4.5, 5, 4.2], "paint2", b=0.4)                       # breech
        for k in range(6):
            a = k / 6 * 2 * math.pi
            px, pz = x + math.cos(a) * 1.1, z + math.sin(a) * 1.1
            cyl(s, "left_forearm", [px, y0, pz], [px, y1, pz], 0.42, "dark")
        for y in (y0 - 3, y1 + 2):
            cyl(s, "left_forearm", [x, y, z], [x, y - 0.8, z], 1.9, "metal")
        cyl(s, "left_forearm", [x, y1, z], [x, y1 - 0.4, z], 1.7, "metal")
        s.box("left_forearm", [x, y1 - 0.2, z], [0.5, 0.3, 0.5], "lamp2")
    def aextra(s, F):
        c = [F.ax + F.aw * 0.55 + 1.6, F.sy - 3 - F.al * 0.45, 1.0]
        cyl(s, "left_arm_plate", [c[0] - 1.6, c[1], c[2]], [c[0] + 1.6, c[1], c[2]], 3.0, "paint2")               # ammo drum
        cyl(s, "left_arm_plate", [c[0] + 1.6, c[1], c[2]], [c[0] + 1.9, c[1], c[2]], 2.2, "accent")
        for k in range(4):
            s.box("left_arm_plate", [c[0] - 1.0, c[1] - 3.4 - k * 1.2, c[2] - 1.2 - k * 0.4], [1.2, 0.8, 1.0], "metal")   # feed belt
    def fx(s, F):
        fextra(s, F); aextra(s, F)
    names = sculpt_left_arm(s, F, dict(forearm_extra=fx))
    s.mirror(names)
    return s, F


# ---- v0.12 legs
def sabre():
    """Duelist legs: slim plated legs with blade fins on the knees and ankle thrusters."""
    F = Frame(NEW_SPECS["sabre"]); s = Sculpt(); stub(s, F)
    def shin_extra(s, F):
        lx, knee = F.lx, F.knee
        s.box("left_shin_plate", [lx, knee + 1.5, -F.sd / 2 - 1.8], [0.6, 6, 2.2], "accent", rot=[30, 0, 0],
              pivot=[lx, knee - 1, -F.sd / 2 - 0.6])                                                            # knee blade
        s.box("left_shin_plate", [lx, knee + 4.2, -F.sd / 2 - 3.3], [0.4, 2.5, 1.2], "metal", rot=[42, 0, 0],
              pivot=[lx, knee - 1, -F.sd / 2 - 0.6])
        for sx in (-1, 1):
            thruster(s, "left_shin", [lx + sx * (F.sw / 2 + 0.6), F.fh + 4, 1.0], [sx * 0.5, -0.8, 0.4], 0.8, 1.8)
            bevel(s, "left_shin", [lx + sx * (F.sw / 2 + 0.3), F.fh + F.sl * 0.55, 0], [0.8, F.sl * 0.5, F.sd * 0.6], "paint2",
                  rot=[0, 0, sx * 4], b=0.2)
    names = sculpt_left_leg(s, F, dict(shin_extra=shin_extra))
    s.mirror(names)
    return s, F


def colossus():
    """Pillar legs: massive knee shields, twin shock dampers on the shins and wide four-toed feet."""
    F = Frame(NEW_SPECS["colossus"]); s = Sculpt(); stub(s, F)
    def shin_extra(s, F):
        lx = F.lx
        bevel(s, "left_shin_plate", [lx, F.knee + 0.5, -F.sd / 2 - 1.6], [F.sw + 2.2, 7, 2.6], "paint2", rot=[10, 0, 0], b=0.6)
        s.box("left_shin_plate", [lx, F.knee + 2.2, -F.sd / 2 - 3.0], [F.sw * 0.7, 0.6, 0.4], "hazard", rot=[10, 0, 0],
              pivot=[lx, F.knee + 0.5, -F.sd / 2 - 1.6])
        for sx in (-1, 1):
            piston(s, "left_shin", [lx + sx * (F.sw / 2 + 0.8), F.knee - 1, 0.5], [lx + sx * (F.sw / 2 + 0.8), F.fh + 1, 0.5], 0.8)
    names = sculpt_left_leg(s, F, dict(shin_extra=shin_extra))
    lx = F.lx                                                    # a fourth toe and an outrigger for a wider stance
    bevel(s, "left_foot", [lx + F.fw / 2 + 1.2, 1.4, -F.fd / 2 + 1], [3.0, 2.4, 6.5], "paint", rot=[0, 18, 0], b=0.4)
    s.box("left_foot", [lx + F.fw / 2 + 2.0, 0.8, -F.fd / 2 - 2.0], [2.0, 1.0, 1.4], "metal", rot=[10, 18, 0])
    s.mirror(names)
    return s, F


# ---- v0.12 back modules: built around the origin = centre of the backpack's rear face (+z is backwards)
def back_module(var):
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    b = s.bone("back_mod", "root", [0, 0, 0])
    if var == "thrusters":
        bevel(s, b, [0, 0, 1.6], [12, 12, 3.2], "paint2", b=0.6)
        for sx in (-1, 1):
            bevel(s, b, [sx * 4, 1, 4.6], [4.6, 10, 4.6], "paint", b=0.6)
            thruster(s, b, [sx * 4, -4.5, 4.8], [0, -1, 0.25], 2.0, 4.0)
            s.box(b, [sx * 8.2, 3, 3], [5, 0.8, 7], "paint2", rot=[0, 0, -sx * 20], pivot=[sx * 5.5, 3, 3])          # stabiliser wings
            s.box(b, [sx * 10.2, 2.3, 4.5], [1.6, 0.5, 4], "accent", rot=[0, 0, -sx * 20], pivot=[sx * 5.5, 3, 3])
            vent(s, b, [sx * 4, 3, 6.95], 3, 4, face="south", depth=0.3)
        lamp(s, b, [0, 5.5, 3.4], 0.6, "lamp2")
    elif var == "missile_rack":
        bevel(s, b, [0, -1, 1.2], [10, 10, 2.4], "dark", b=0.4)
        for sx in (-1, 1):
            c = [sx * 6.5, 6.5, 3.2]
            cyl(s, b, [sx * 3, 1, 2], [c[0], c[1] - 3, c[2]], 0.9, "metal")                                       # pylons
            bevel(s, b, c, [7, 6, 9], "paint2", rot=[-20, 0, 0], b=0.5)
            for i in range(3):
                for j in range(2):
                    x, y = c[0] - 2.2 + i * 2.2, c[1] - 1.4 + j * 2.8
                    cyl(s, b, [x, y, c[2] - 4.4], [x, y, c[2] - 3.6], 0.8, "dark")
                    lamp(s, b, [x, y + 0.5, c[2] - 4.6], 0.35, "lamp2")
            s.box(b, [c[0], c[1] + 3.2, c[2]], [6, 0.4, 8], "hazard", rot=[-20, 0, 0], pivot=c)
    elif var == "radar":
        bevel(s, b, [0, 0, 1.6], [8, 10, 3.2], "paint2", b=0.5)
        cyl(s, b, [0, 4, 3], [0, 16, 3.5], 0.7, "metal")                                                          # mast
        for y in (7, 10, 13):
            s.box(b, [0, y, 3.3], [3.2, 0.3, 0.3], "metal")
        d = s.bone("radar_dish", b, [0, 16.5, 3.5])
        cyl(s, d, [0, 16.5, 3.5], [0, 17.5, 3.5], 1.0, "dark")
        bevel(s, d, [0, 18.5, 3.5], [10, 3.4, 1.0], "paint", rot=[-12, 0, 0], b=0.3)
        s.box(d, [0, 18.5, 2.6], [8.5, 2.4, 0.4], "dark", rot=[-12, 0, 0], pivot=[0, 18.5, 3.5])
        lamp(s, d, [0, 18.7, 1.8], 0.5, "lamp")
        for sx in (-1, 1):
            cyl(s, b, [sx * 3, 3, 3.2], [sx * 4, 9, 3.6], 0.3, "pipe")
            lamp(s, b, [sx * 4, 9.3, 3.6], 0.4, "lamp2")
    elif var == "aegis":
        bevel(s, b, [0, 0, 1.2], [6, 6, 2.4], "dark", b=0.4)
        cyl(s, b, [0, 0, 2.2], [0, 0, 3.4], 1.6, "metal")
        for k, (w, h, mat) in enumerate(((18, 24, "paint"), (15, 20, "paint2"), (8, 12, "accent"))):           # tower shield
            for ang in (0, 60, 120):
                bevel(s, b, [0, -1, 4.0 + k * 0.4], [w * 0.58, h, 1.0], mat, rot=[0, 0, ang], pivot=[0, -1, 4.0 + k * 0.4], b=0.25)
        s.box(b, [0, -1, 5.3], [0.8, 14, 0.4], "glow")
        for sx in (-1, 1):
            s.box(b, [sx * 4.5, 6, 4.4], [2.5, 0.6, 0.5], "hazard")
    elif var == "reactor":
        bevel(s, b, [0, -1, 1.4], [12, 9, 2.8], "paint2", b=0.5)
        for sx in (-1, 1):
            c = [sx * 3.6, 0, 4.4]
            cyl(s, b, [c[0], -6, c[2]], [c[0], 7, c[2]], 2.4, "dark")                                             # coolant tanks
            for y in (-4, -1, 2, 5):
                cyl(s, b, [c[0], y, c[2]], [c[0], y + 0.8, c[2]], 2.7, "metal")
            for y in (-2.5, 0.5, 3.5):
                cyl(s, b, [c[0], y, c[2]], [c[0], y + 1.2, c[2]], 2.5, "glow")
            cyl(s, b, [c[0], 7, c[2]], [c[0], 8.2, c[2]], 1.4, "paint")
            lamp(s, b, [c[0], 8.6, c[2]], 0.5, "lamp2")
        cyl(s, b, [-3.6, 8, 4.4], [3.6, 8, 4.4], 0.45, "pipe")
        s.box(b, [0, -5.5, 3.2], [7, 0.6, 0.5], "hazard")
    return s


NEW_BUILDERS = {"sentinel": sentinel, "hunter": hunter, "vanguard": vanguard, "breaker": breaker, "strider": strider, "bulwark": bulwark,
                "oracle": oracle, "warlord": warlord, "citadel": citadel, "vector": vector, "lancer": lancer, "gunner": gunner,
                "sabre": sabre, "colossus": colossus}


# ---------------------------------------------------------------------------------------------- assembly
def slot_of(sc, name):
    while name is not None:
        if name == "head": return "head"
        if name in ("left_shoulder", "right_shoulder"): return "arms"
        if name in ("left_leg", "right_leg"): return "legs"
        name = sc.by_name[name]["parent"]
    return "torso"


def shift_cube(c, dy):
    c = copy.deepcopy(c)
    c["origin"][1] += dy
    if "pivot" in c: c["pivot"][1] += dy
    if "axis" in c:
        a, b = c["axis"]; c["axis"] = ([a[0], a[1] + dy, a[2]], [b[0], b[1] + dy, b[2]])
    if "ell" in c:
        cc, rr, ro = c["ell"]; c["ell"] = ([cc[0], cc[1] + dy, cc[2]], rr, ro)
    return c


def add_variant(out, sc, slot, var, dy, pal_index, cube_pal, sockets):
    """Copy one slot of a sculpt into the combined sculpt as variant bones."""
    tag = f"__{slot}_{var}"
    holders = {}
    def holder(skel):                       # static cube holder under a skeleton bone, one per variant
        if skel not in holders:
            holders[skel] = out.bone(skel + tag, skel, out.by_name[skel]["pivot"])
        return holders[skel]
    for b in sc.bones:
        if slot_of(sc, b["name"]) != slot or b["name"] in ("root",) and slot != "torso":
            continue
        name, parent = b["name"], b["parent"]
        if name in SKELETON:                 # hips / torso / head geometry goes into a holder under the skeleton bone
            nb = holder(name)
        else:
            if parent in SKELETON:
                if slot == "arms": p = "left_socket" if name.startswith("left") else "right_socket"
                elif slot == "legs": p = "root"
                else: p = holder(parent)
            else:
                p = parent + tag
            piv = [b["pivot"][0], b["pivot"][1] + dy, b["pivot"][2]]
            nb = out.bone(name + tag, p, piv)
        for c in b["cubes"]:
            out.by_name[nb]["cubes"].append(shift_cube(c, dy))
            cube_pal[id(out.by_name[nb]["cubes"][-1])] = pal_index


def build_custom():
    out = Sculpt()
    out.bone("root", None, [0, 0, 0]); out.bone("lift", "root", [0, 0, 0]); out.bone("hips", "lift", [0, STD_HIP, 0])
    out.bone("torso", "hips", [0, STD_HIP + 1, 0])
    out.bone("left_socket", "torso", [0, 0, 0]); out.bone("right_socket", "torso", [0, 0, 0]); out.bone("neck_socket", "torso", [0, 0, 0])
    out.bone("head", "neck_socket", [0, STD_NECK, -1])
    out.bone("back_socket", "torso", [0, 0, 0])
    pals, cube_pal, table = [], {}, {s: [] for s in SLOT_ORDER}
    for name in PRESETS:
        sc, pal = G.ALL[name]()
        if name == "emberclad": pal["vent_glow"] = True
        F = Frame(SPECS[name])
        pals.append(pal); pi = len(pals) - 1
        for slot in SLOT_ORDER:
            dy = STD_HIP - F.hip if slot == "torso" else STD_NECK - F.yh if slot == "head" else 0.0
            add_variant(out, sc, slot, name, dy, pi, cube_pal, None)
            table[slot].append(socket_row(slot, name, F, dy))
    for slot, vars_ in NEW_PARTS.items():
        for var in vars_:
            sc, F = NEW_BUILDERS[var]()
            pal = dict(BASE_PAL, **NEW_PALS[var]); pals.append(pal); pi = len(pals) - 1
            dy = STD_NECK - F.yh if slot == "head" else STD_HIP - F.hip if slot == "torso" else 0.0
            add_variant(out, sc, slot, var, dy, pi, cube_pal, None)
            table[slot].append(socket_row(slot, var, F, dy))
    # back modules: one variant bone each under back_socket
    pals.append(dict(BASE_PAL, **BACK_PAL)); bpi = len(pals) - 1
    for var in BACKS[1:]:
        sc = back_module(var)
        for b in sc.bones:
            if b["name"] == "root": continue
            parent = "back_socket" if b["parent"] == "root" else b["parent"] + f"__back_{var}"
            nb = out.bone(b["name"] + f"__back_{var}", parent, b["pivot"])
            for c in b["cubes"]:
                out.by_name[nb]["cubes"].append(copy.deepcopy(c))
                cube_pal[id(out.by_name[nb]["cubes"][-1])] = bpi
    cubes = [c for b in out.bones for c in b["cubes"]]
    cube_pi = np.array([cube_pal.get(id(c), 0) for c in cubes])

    def shader(mat, P, N, U, V, FW, FH, CI, pal, ao):
        col = np.zeros((len(P), 3), np.float32); glow = np.zeros(len(P), bool)
        pis = cube_pi[CI]
        for pi in np.unique(pis):
            m = pis == pi
            c, g = shade_mech(mat, P[m], N[m], U[m], V[m], FW[m], FH[m], CI[m], pals[pi], ao[m])
            col[m] = c; glow[m] = g
        return col, glow

    def overlays(mat, P, N, ao, col, gl, pal, CI=None):
        """Damage stages 1-3, then three paint masks (primary, secondary, accent): the shading of every painted texel
        relative to its part's paint colour, so the game can repaint it in any colour with the same wear and grime."""
        outs = damage_overlays(mat, P, N, ao, col, gl, pal)
        n = len(P)
        for key in ("paint", "paint2", "accent"):
            m = np.zeros((n, 4), np.float32)
            if mat == key:
                base = np.array([_hex(pals[pi].get(key, "#808080")) for pi in cube_pi[CI]], np.float32)
                lum = lambda c: c[:, 0] * 0.3 + c[:, 1] * 0.59 + c[:, 2] * 0.11
                shade = lum(np.asarray(col, np.float32)) / np.maximum(lum(base), 1)
                g = np.clip(shade / 1.25, 0, 1) * 255
                m[:, 0] = m[:, 1] = m[:, 2] = g
                m[:, 3] = 255
            outs.append(m)
        return outs
    overlays.wants_ci = True

    bones = build_real("custom_mech", out, pals[0], shader=shader, max_texels=16_000_000, max_w=4096, min_density=3.4,
                       overlays=overlays)
    import os
    for i, key in ((4, "paint1"), (5, "paint2"), (6, "paint3")):
        os.replace(f"{ASSETS}/textures/entity/custom_mech_damage{i}.png", f"{ASSETS}/textures/entity/custom_mech_{key}.png")
    # walk-on collision for the custom mech: the Bastion shapes are a fair stand-in for any combination
    json.dump(json.load(open(f"{ASSETS}/collision/bastion_warden.json")), open(f"{ASSETS}/collision/custom_mech.json", "w"))
    return bones, table


def socket_row(slot, var, F, dy):
    if slot == "torso":
        py = F.yc0 + F.ch / 2 + 0.5
        pz = F.cd * 0.41 + F.pack_d / 2
        return dict(var=var, sx=F.sx, sy=F.sy + dy, neck=F.yh + dy, hip=F.hip, backY=py + dy, backZ=pz + F.pack_d / 2)
    if slot == "head": return dict(var=var, cockpitY=F.yh + dy + 0.55 * F.hh, cockpitZ=-F.hd * 0.25)
    if slot == "arms": return dict(var=var, sx=F.sx, sy=F.sy, armX=F.sx + 2, podX=F.sx + 2, podY=F.sy - 4 + F.pauh + 6, podZ=0.0,
                                   reach=round(F.al + F.fal + F.hdh + 12, 1))
    return dict(var=var, hip=F.hip, footX=F.lx)


def custom_anims(bones):
    """Mech animations for the combined model: every animated non-skeleton bone gets one channel per variant."""
    from gen_anims import mech_anims
    names = {b["name"] for b in bones}
    orig = {n.split("__")[0] for n in names}
    mech_anims("custom_mech", orig | set(SKELETON))
    path = f"{ASSETS}/animations/entity/custom_mech.animation.json"
    an = json.load(open(path))
    variants = {}
    for n in names:
        if "__" in n: variants.setdefault(n.split("__")[0], []).append(n)
    for a in an["animations"].values():
        nb = {}
        for b, ch in a.get("bones", {}).items():
            if b in SKELETON:
                nb[b] = ch
            for v in variants.get(b, []):
                if b in SKELETON: continue
                nb[v] = ch
        a["bones"] = nb
    json.dump(an, open(path, "w"), separators=(",", ":"))


def write_java(table):
    """MechPartsData.java: names and socket numbers for the game."""
    def arr(key, slot):
        return "{" + ", ".join(f"{float(r[key]):.2f}" for r in table[slot]) + "}"
    names = lambda slot: "{" + ", ".join(f'"{r["var"]}"' for r in table[slot]) + "}"
    src = f"""package com.ironcolossi.entity;

/** Generated by tools/gen_mech_parts.py: part variants and their socket positions (model pixels). Do not edit. */
public final class MechPartsData {{
    public static final double STD_HIP = {STD_HIP}, STD_NECK = {STD_NECK};
    public static final String[] HEADS = {names("head")};
    public static final String[] TORSOS = {names("torso")};
    public static final String[] ARMS = {names("arms")};
    public static final String[] LEGS = {names("legs")};
    public static final double[] HEAD_COCKPIT_Y = {arr("cockpitY", "head")}, HEAD_COCKPIT_Z = {arr("cockpitZ", "head")};
    public static final double[] TORSO_SX = {arr("sx", "torso")}, TORSO_SY = {arr("sy", "torso")}, TORSO_NECK = {arr("neck", "torso")},
            TORSO_BACK_Y = {arr("backY", "torso")}, TORSO_BACK_Z = {arr("backZ", "torso")};
    public static final String[] BACKS = {{{", ".join('"' + b + '"' for b in BACKS)}}};
    public static final double[] ARMS_SX = {arr("sx", "arms")}, ARMS_SY = {arr("sy", "arms")}, ARMS_ARMX = {arr("armX", "arms")},
            ARMS_REACH = {arr("reach", "arms")}, ARMS_POD_X = {arr("podX", "arms")}, ARMS_POD_Y = {arr("podY", "arms")}, ARMS_POD_Z = {arr("podZ", "arms")};
    public static final double[] LEGS_HIP = {arr("hip", "legs")}, LEGS_FOOT_X = {arr("footX", "legs")};

    private MechPartsData() {{}}
}}
"""
    open("../src/main/java/com/ironcolossi/entity/MechPartsData.java", "w").write(src)


def halve_overlays():
    """The custom mech's damage overlays at half resolution: the geo's declared texture size keeps the UVs right."""
    from PIL import Image
    for p in [f"{ASSETS}/textures/entity/custom_mech_damage{i}.png" for i in (1, 2, 3)] + \
             [f"{ASSETS}/textures/entity/custom_mech_paint{i}.png" for i in (2, 3)]:
        im = Image.open(p)
        im.resize((im.width // 2, im.height // 2), Image.NEAREST).save(p, optimize=False, compress_level=9)


def build():
    bones, table = build_custom()
    halve_overlays()
    custom_anims(bones)
    write_java(table)
    return bones, table


if __name__ == "__main__":
    build()
