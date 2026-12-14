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
                           sculpt_left_leg, visor_band, shade_mech, damage_overlays)

STD_HIP, STD_NECK = 36.0, 58.0
SKELETON = ["root", "lift", "hips", "torso", "left_socket", "right_socket", "neck_socket", "head"]
PRESETS = ["bastion_warden", "ironroot_goliath", "skylance", "emberclad"]
SLOT_ORDER = ["head", "torso", "arms", "legs"]
NEW_PARTS = {"head": ["sentinel", "hunter"], "arms": ["vanguard", "breaker"], "legs": ["strider", "bulwark"]}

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
}
NEW_PALS = {
    "sentinel": {"paint": "#5d6b78", "paint2": "#46525e", "accent": "#f2c230", "glow": "#ff6a4a"},
    "hunter": {"paint": "#2f3b52", "paint2": "#243046", "accent": "#e04a4a", "glow": "#7affff"},
    "vanguard": {"paint": "#8c939a", "paint2": "#6f767d", "accent": "#3d7bd9", "glow": "#7ad0ff"},
    "breaker": {"paint": "#d9a521", "paint2": "#b0851a", "accent": "#2a2a2a", "glow": "#ffb347"},
    "strider": {"paint": "#3c3f44", "paint2": "#2d3035", "accent": "#3ad18c", "glow": "#5dff9a"},
    "bulwark": {"paint": "#6e7563", "paint2": "#575d4e", "accent": "#c9541f", "glow": "#ff9a3c"},
}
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


NEW_BUILDERS = {"sentinel": sentinel, "hunter": hunter, "vanguard": vanguard, "breaker": breaker, "strider": strider, "bulwark": bulwark}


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
            dy = STD_NECK - F.yh if slot == "head" else 0.0
            add_variant(out, sc, slot, var, dy, pi, cube_pal, None)
            table[slot].append(socket_row(slot, var, F, dy))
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

    bones = build_real("custom_mech", out, pals[0], shader=shader, max_texels=12_500_000, max_w=4096, min_density=3.6,
                       overlays=damage_overlays)
    # walk-on collision for the custom mech: the Bastion shapes are a fair stand-in for any combination
    json.dump(json.load(open(f"{ASSETS}/collision/bastion_warden.json")), open(f"{ASSETS}/collision/custom_mech.json", "w"))
    return bones, table


def socket_row(slot, var, F, dy):
    if slot == "torso": return dict(var=var, sx=F.sx, sy=F.sy + dy, neck=F.yh + dy, hip=F.hip)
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
    public static final double[] TORSO_SX = {arr("sx", "torso")}, TORSO_SY = {arr("sy", "torso")}, TORSO_NECK = {arr("neck", "torso")};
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
    for i in (1, 2, 3):
        p = f"{ASSETS}/textures/entity/custom_mech_damage{i}.png"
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
