"""Detailed hard-surface mechs (all original designs), built on the realistic pipeline in gen_real.py.

Same skeleton as the old block mechs (identical bone names and pivots, computed from the same frame numbers),
so every mech animation keeps working. The bodies are now made of bevelled, angled armour plates over exposed
machinery: octagonal joints and hydraulics, layered pauldrons, vents, thrusters, pistons, sensor fins and lights.

The skin shader paints each face from its own layout (face size in model pixels): panel seams and rivets,
per-panel paint variation, chipped edges showing bare metal, grime streaks, scratches, hazard stripes, brushed
metal, chrome hydraulics, glass visors and glowing lights.
"""
import math
import numpy as np

from gen_real import Sculpt, build_real, fbm, value_noise, voronoi, smooth, lerp, _hash
from gen_core import ASSETS

# ============================================================================== hard-surface helpers
def bevel(s, bone, c, size, mat, b=None, rot=None, pivot=None):
    """A box with chamfered edges: three overlapping boxes, each short of the full size on two axes."""
    sx, sy, sz = size
    b = b if b is not None else max(0.25, min(sx, sy, sz) * 0.12)
    piv = pivot if pivot is not None else c
    s.box(bone, c, [sx, max(0.2, sy - 2 * b), max(0.2, sz - 2 * b)], mat, rot=rot, pivot=piv)
    s.box(bone, c, [max(0.2, sx - 2 * b), sy, max(0.2, sz - 2 * b)], mat, rot=rot, pivot=piv)
    s.box(bone, c, [max(0.2, sx - 2 * b), max(0.2, sy - 2 * b), sz], mat, rot=rot, pivot=piv)


def cyl(s, bone, p0, p1, r, mat, flat=1.0):
    s.seg(bone, p0, p1, r, mat, flat=flat, overlap=0.05, bands=4 if r >= 0.6 else 2)


def piston(s, bone, p0, p1, r):
    """Hydraulic ram: dark sleeve for 60% of the length, chrome rod for the rest, collars at both ends."""
    p0, p1 = np.array(p0, float), np.array(p1, float)
    m = p0 + (p1 - p0) * 0.6
    cyl(s, bone, p0, m, r, "dark")
    cyl(s, bone, m - (p1 - p0) * 0.05, p1, r * 0.55, "pipe")
    s.box(bone, p0.tolist(), [r * 2.6, r * 2.6, r * 2.6], "metal")
    s.box(bone, p1.tolist(), [r * 2.2, r * 2.2, r * 2.2], "metal")


def joint(s, bone, c, r, axis, length, mat="dark"):
    """Octagonal joint drum along an axis ('x', 'y' or 'z') with metal end caps."""
    d = {"x": (1, 0, 0), "y": (0, 1, 0), "z": (0, 0, 1)}[axis]
    c = np.array(c, float); d = np.array(d, float)
    cyl(s, bone, c - d * length / 2, c + d * length / 2, r, mat)
    cyl(s, bone, c - d * (length / 2 + 0.3), c - d * (length / 2 - 0.2), r * 0.75, "metal")
    cyl(s, bone, c + d * (length / 2 - 0.2), c + d * (length / 2 + 0.3), r * 0.75, "metal")


def vent(s, bone, c, w, h, face="north", depth=0.6, mat="vent"):
    """A grille set into a surface (the slats are painted by the shader)."""
    if face in ("north", "south"):
        s.box(bone, c, [w, h, depth], mat)
    else:
        s.box(bone, c, [depth, h, w], mat)


def thruster(s, bone, p, direction, r, length):
    """Bell nozzle pointing along direction, with a glowing throat."""
    p = np.array(p, float); d = np.array(direction, float); d /= np.linalg.norm(d)
    cyl(s, bone, p, p + d * length * 0.45, r * 0.7, "dark")
    cyl(s, bone, p + d * length * 0.4, p + d * length, r, "metal")
    cyl(s, bone, p + d * length * 0.85, p + d * length * 1.02, r * 0.6, "glow")


def lamp(s, bone, c, size=0.8, mat="lamp"):
    s.box(bone, c, [size, size, size], mat)


# ============================================================================== frame (same numbers as gen_models)
SPECS = {
    "bastion_warden": dict(foot=(11, 15, 5, 3), shin=(7, 8, 17), thigh=(7, 8, 14), leg_x=6, pelvis=(16, 10, 6),
                           waist=(12, 8, 6), chest=(22, 14, 14), neck=1, head=(8, 8, 9), shoulder=(14, 59), pauldron=(10, 9, 14),
                           upper_arm=(6, 6, 11), forearm=(10, 10, 13), hand=(8, 8, 6), core_size=(7, 8), pack_d=4, pod=(8, 5, 9)),
    "ironroot_goliath": dict(foot=(15, 20, 5, 3), shin=(11, 14, 12), thigh=(11, 12, 13), leg_x=9, pelvis=(22, 14, 8),
                             waist=(24, 16, 8), chest=(34, 22, 20), neck=1, head=(12, 7, 10), shoulder=(19, 58), pauldron=(14, 12, 20),
                             upper_arm=(9, 10, 14), forearm=(14, 16, 17), hand=(12, 14, 8), core_size=(10, 10), pack_d=4, pod=(8, 6, 14)),
    "skylance": dict(foot=(9, 11, 4, 3), shin=(7, 6, 18), thigh=(6, 6, 16), leg_x=4, pelvis=(12, 8, 5),
                     waist=(8, 6, 8), chest=(20, 12, 12), neck=2, head=(6, 7, 7), shoulder=(11, 58), pauldron=(8, 7, 10),
                     upper_arm=(4, 4, 12), forearm=(6, 6, 14), hand=(5, 5, 4), core_size=(7, 7), pack_d=3, pod=(5, 5, 5)),
    "emberclad": dict(foot=(13, 17, 5, 3), shin=(9, 12, 15), thigh=(9, 10, 14), leg_x=7, pelvis=(18, 12, 7),
                      waist=(16, 10, 8), chest=(26, 18, 16), neck=1, head=(10, 8, 9), shoulder=(16, 58), pauldron=(11, 10, 16),
                      upper_arm=(7, 8, 12), forearm=(10, 12, 14), hand=(9, 9, 7), core_size=(14, 10), pack_d=4, pod=(7, 4, 8)),
}


class Frame:
    def __init__(self, S):
        self.fw, self.fd, self.fh, self.toe = S["foot"]
        self.sw, self.sd, self.sl = S["shin"]
        self.tw, self.td, self.tl = S["thigh"]
        self.lx = S["leg_x"]
        self.knee = self.fh + self.sl
        self.hip = self.knee + self.tl
        self.pw, self.pd, self.ph = S["pelvis"]
        self.ww, self.wd, self.wh = S["waist"]
        self.cw, self.cd, self.ch = S["chest"]
        self.yw = self.hip + 1
        self.yc0 = self.yw + self.wh
        self.yc1 = self.yc0 + self.ch
        self.hw, self.hh, self.hd = S["head"]
        self.yh = self.yc1 + S["neck"]
        self.sx, self.sy = S["shoulder"]
        self.pauw, self.pauh, self.paud = S["pauldron"]
        self.aw, self.ad, self.al = S["upper_arm"]
        self.faw, self.fad, self.fal = S["forearm"]
        self.hdw, self.hdd, self.hdh = S["hand"]
        self.crw, self.crh = S["core_size"]
        self.pack_d = S["pack_d"]
        self.pw2, self.ph2, self.pdp = S["pod"]
        self.py0 = self.sy - 4
        self.py1 = self.py0 + self.pauh
        self.ax = self.sx + 1
        self.ey = self.sy - 3 - self.al
        self.fx0 = self.ax - self.faw / 2
        self.wy = self.ey - self.fal - 2
        self.hx0 = self.ax - self.hdw / 2
        self.neck = S["neck"]


# ============================================================================== body
def build_body(s, F, st):
    """The shared humanoid body. st = style dict with per-mech touches."""
    sculpt_hips(s, F, st)
    sculpt_torso(s, F, st)
    sculpt_head(s, F, st)
    left = sculpt_left_arm(s, F, st) + sculpt_left_leg(s, F, st)
    s.mirror(left)


def sculpt_hips(s, F, st):
    s.bone("root", None, [0, 0, 0])
    s.bone("hips", "root", [0, F.hip, 0])
    h = F.hip
    bevel(s, "hips", [0, h, 0], [F.pw * 0.8, F.ph, F.pd * 0.9], "dark")
    joint(s, "hips", [0, h - 0.5, 0], F.ph * 0.42, "x", F.pw * 0.95)
    bevel(s, "hips", [0, h - 0.8, -F.pd / 2 - 0.6], [F.pw * 0.42, F.ph + 1.5, 1.6], "paint", rot=[-10, 0, 0])   # codpiece
    s.box("hips", [0, h - 1.5, -F.pd / 2 - 1.5], [F.pw * 0.18, F.ph * 0.6, 0.5], "accent", rot=[-10, 0, 0], pivot=[0, h - 0.8, -F.pd / 2 - 0.6])
    for sx in (-1, 1):                                       # side skirts (tassets), two layers
        x = sx * (F.pw / 2 + 0.6)
        bevel(s, "hips", [x, h - 1.8, -0.2], [1.6, F.ph + 3, F.pd * 0.85], "paint2", rot=[0, 0, sx * 9])
        bevel(s, "hips", [x + sx * 0.6, h - 3.2, 0.3], [1.2, F.ph * 0.7, F.pd * 0.65], "paint", rot=[0, 0, sx * 14])
        lamp(s, "hips", [x + sx * 1.0, h + 0.8, -F.pd * 0.3], 0.6)
    bevel(s, "hips", [0, h - 0.5, F.pd / 2 + 0.6], [F.pw * 0.7, F.ph * 0.8, 1.4], "paint2", rot=[8, 0, 0])


def sculpt_torso(s, F, st):
    s.bone("torso", "hips", [0, F.yw, 0])
    yw, yc0, yc1, cw, cd, ch = F.yw, F.yc0, F.yc1, F.cw, F.cd, F.ch
    # waist: armoured spine column with segmented abdominal plates
    cyl(s, "torso", [0, yw - 0.5, 0], [0, yc0 + 1.5, 0], min(F.ww, F.wd) * 0.38, "dark")
    for i in range(3):
        y = yw + (i + 0.5) * F.wh / 3
        bevel(s, "torso", [0, y, -F.wd / 2 + 0.4], [F.ww * (0.75 - i * 0.04), F.wh / 3 - 0.2, 1.4], "paint2", rot=[-6, 0, 0])
        cyl(s, "torso", [-F.ww * 0.42, y, 0], [F.ww * 0.42, y, 0], F.wd * 0.36, "metal" if i % 2 else "dark")
    for sx in (-1, 1):
        piston(s, "torso", [sx * F.ww * 0.36, yw, F.wd * 0.25], [sx * F.ww * 0.3, yc0 + 1.5, F.wd * 0.2], 0.5)
    # chest block and angled armour
    cy = yc0 + ch / 2
    bevel(s, "torso", [0, cy, 0], [cw * 0.86, ch * 0.92, cd * 0.82], "paint2", b=1.0)
    for sx in (-1, 1):
        pec = "left_chest_plate" if sx > 0 else "right_chest_plate"
        s.bone(pec, "torso", [0, cy, 0])
        pcz = -cd * 0.36
        bevel(s, "torso", [sx * cw * 0.25, yc0 + ch * 0.64, pcz + 0.9], [cw * 0.4, ch * 0.42, 1.6], "dark", rot=[-14, sx * 12, 0], b=0.3)
        for k in range(3):                                                             # exposed conduits behind it
            yk = yc0 + ch * (0.52 + 0.1 * k)
            cyl(s, "torso", [sx * cw * 0.08, yk, pcz + 0.2], [sx * cw * 0.42, yk + 0.4, pcz + 0.5], 0.32, "pipe" if k % 2 else "metal")
        bevel(s, pec, [sx * cw * 0.25, yc0 + ch * 0.66, pcz], [cw * 0.47, ch * 0.5, 2.6], "paint",
              rot=[-14, sx * 12, 0], b=0.6)                                           # pectoral plates
        bevel(s, "torso", [sx * cw * 0.3, yc0 + ch * 0.27, -cd * 0.36], [cw * 0.36, ch * 0.34, 2.2], "paint",
              rot=[10, sx * 8, 0], b=0.5)                                             # lower rib plates
        bevel(s, "torso", [sx * cw * 0.43, cy, 0], [2.4, ch * 0.75, cd * 0.7], "paint", rot=[0, 0, -sx * 6])   # flanks
        vent(s, "torso", [sx * (cw * 0.43 + 1.25), cy - 1, -0.5], cd * 0.4, ch * 0.35, face="east")
        s.box(pec, [sx * cw * 0.25, yc0 + ch * 0.66 + ch * 0.2, -cd * 0.36 - 1.2], [cw * 0.36, 0.5, 0.6], "accent",
              rot=[-14, sx * 12, 0], pivot=[sx * cw * 0.25, yc0 + ch * 0.66, -cd * 0.36])
        joint(s, "torso", [sx * (cw / 2 - 0.5), F.sy - 1, 0], min(cd, ch) * 0.2, "x", 3)   # shoulder sockets
        lamp(s, "torso", [sx * cw * 0.4, yc1 - 1.2, -cd * 0.4], 0.7)
    bevel(s, "torso", [0, yc1 - 0.6, 0], [cw * 0.6, 2.2, cd * 0.6], "metal", rot=[0, 0, 0])   # collar
    # reactor core, recessed in the sternum (shape per mech)
    core_y = yc0 + 3 + F.crh / 2
    bevel(s, "torso", [0, core_y, -cd * 0.42], [F.crw + 1.6, F.crh + 1.6, 1.6], "dark", b=0.4)
    st["core"](s, [0, core_y, -cd * 0.42 - 0.9], F)
    # backpack with thrusters
    py = yc0 + ch / 2 + 0.5
    pz = cd * 0.41 + F.pack_d / 2
    bevel(s, "torso", [0, py, pz], [cw - 5, ch - 3, F.pack_d], "paint2", b=0.7)
    bevel(s, "torso", [0, py + ch * 0.2, pz + F.pack_d / 2 + 0.6], [cw * 0.5, ch * 0.35, 1.2], "paint")
    for sx in (-1, 1):
        thruster(s, "torso", [sx * cw * 0.2, py - ch * 0.28, pz + 0.3], [0, -0.35, 1], 1.6, 3.2)
        vent(s, "torso", [sx * cw * 0.3, py + 1, pz + F.pack_d / 2 + 0.3], cw * 0.12, ch * 0.4, face="south")
        cyl(s, "torso", [sx * (cw / 2 - 3), yc1 - 1, pz], [sx * (cw / 2 - 3), yc1 + 5, pz + 0.5], 0.35, "metal")   # antennas
        lamp(s, "torso", [sx * (cw / 2 - 3), yc1 + 5.3, pz + 0.5], 0.6, "lamp2")
    # neck
    cyl(s, "torso", [0, yc1 - 1, -0.5], [0, F.yh + 1, -0.8], 1.8, "dark")
    for sx in (-1, 1):
        piston(s, "torso", [sx * 2.2, yc1 - 0.5, 0.3], [sx * 1.6, F.yh + 0.6, -0.4], 0.3)
    st.get("torso_extra", lambda *a: None)(s, F)


def sculpt_head(s, F, st):
    s.bone("head", "torso", [0, F.yh, -1])
    yh, hw, hh, hd = F.yh, F.hw, F.hh, F.hd
    cy = yh + hh / 2
    bevel(s, "head", [0, cy, 0], [hw, hh, hd], "paint", b=min(hw, hh) * 0.15)
    bevel(s, "head", [0, yh + hh * 0.42, -hd / 2 - 0.2], [hw * 0.92, hh * 0.72, 1.4], "paint2", rot=[8, 0, 0], b=0.3)   # faceplate
    bevel(s, "head", [0, yh + 0.9, -hd / 2 - 0.1], [hw * 0.62, 1.8, 1.6], "dark", rot=[-12, 0, 0], b=0.3)            # chin guard
    st["visor"](s, F)
    for sx in (-1, 1):
        joint(s, "head", [sx * (hw / 2 + 0.3), yh + hh * 0.45, 0.2], min(hh, hd) * 0.18, "x", 1.4)                   # ear sensors
        lamp(s, "head", [sx * (hw / 2 + 1.1), yh + hh * 0.45, 0.2], 0.6)
        vent(s, "head", [sx * (hw / 2 + 0.05), yh + hh * 0.3, hd * 0.25], hd * 0.3, hh * 0.3, face="east", depth=0.3)
    bevel(s, "head", [0, yh + hh * 0.55, hd / 2 + 0.3], [hw * 0.7, hh * 0.6, 1], "dark", b=0.2)
    st.get("head_extra", lambda *a: None)(s, F, yh + hh)


def sculpt_left_arm(s, F, st):
    names = []
    sx, sy = F.sx, F.sy
    # pauldron: layered, angled shell over a ball joint
    s.bone("left_shoulder", "torso", [sx, sy, 0]); names.append("left_shoulder")
    s.blob("left_shoulder", [sx, sy - 1, 0], [3.2, 3.2, 3.2], "dark", n=3)
    pcx, pcy = F.sx - 3 + F.pauw / 2, F.py0 + F.pauh / 2
    # inner frame (what's left when the shell is blown off): armature, cable runs and the pod mount
    bevel(s, "left_shoulder", [pcx - 0.5, pcy, 0], [F.pauw * 0.62, F.pauh * 0.8, F.paud * 0.62], "dark", rot=[0, 0, -10], b=0.4)
    for z in (-F.paud * 0.22, F.paud * 0.22):
        cyl(s, "left_shoulder", [pcx - F.pauw * 0.3, F.py0, z], [pcx + F.pauw * 0.25, F.py1 - 0.5, z], 0.35, "pipe")
    cyl(s, "left_shoulder", [sx + 1, pcy, 1], [sx + 1, F.py1 + 1.2, 1.5], 0.7, "metal")          # pod pylon
    # the armour shell: a detachable plate (blown off in the first damage stage)
    s.bone("left_pauldron_plate", "left_shoulder", [sx, sy, 0]); names.append("left_pauldron_plate")
    pp = "left_pauldron_plate"
    bevel(s, pp, [pcx, pcy + 0.5, 0], [F.pauw, F.pauh, F.paud], "paint", rot=[0, 0, -10], b=1.0)
    bevel(s, pp, [pcx + 1.2, F.py0 + 0.6, 0], [F.pauw * 0.85, 2.2, F.paud * 0.92], "paint2", rot=[0, 0, -18], b=0.5)
    bevel(s, pp, [pcx + 2.0, F.py0 - 1.2, 0], [F.pauw * 0.7, 1.8, F.paud * 0.8], "paint", rot=[0, 0, -26], b=0.4)
    s.box(pp, [pcx + F.pauw * 0.45, pcy + 0.5, 0], [0.6, F.pauh * 0.6, F.paud * 0.75], "hazard", rot=[0, 0, -10], pivot=[pcx, pcy + 0.5, 0])
    s.box(pp, [pcx, F.py1 + 0.3, 0], [F.pauw * 0.8, 0.5, F.paud * 0.85], "accent", rot=[0, 0, -10], pivot=[pcx, pcy + 0.5, 0])
    for z in (-F.paud * 0.35, F.paud * 0.35):
        lamp(s, pp, [pcx + F.pauw * 0.48, pcy + 1.5, z], 0.6)
    st.get("pauldron_extra", lambda *a: None)(s, F)
    # missile pod on top
    s.bone("left_pod", "left_shoulder", [sx + 1, F.py1 + 1, 2]); names.append("left_pod")
    pw2, ph2, pdp = F.pw2, F.ph2, F.pdp
    pc = [sx - 2 + pw2 / 2, F.py1 + 1 + ph2 / 2, 0]
    bevel(s, "left_pod", pc, [pw2, ph2, pdp], "paint2", b=0.5)
    cols, rows = max(2, int(pw2 // 2)), max(1, int(ph2 // 2))
    for i in range(cols):
        for j in range(rows):
            x = pc[0] - pw2 / 2 + (i + 0.5) * pw2 / cols
            y = pc[1] - ph2 / 2 + (j + 0.5) * ph2 / rows
            cyl(s, "left_pod", [x, y, -pdp / 2 - 0.3], [x, y, -pdp / 2 + 0.6], min(pw2 / cols, ph2 / rows) * 0.36, "dark")
            lamp(s, "left_pod", [x, y, -pdp / 2 - 0.15], 0.4, "lamp2")
    s.box("left_pod", [pc[0], pc[1] + ph2 / 2 + 0.2, 0], [pw2 * 0.8, 0.4, pdp * 0.9], "hazard")
    # upper arm: mechanical core in an armour sleeve, bicep piston
    ax, ey = F.ax, F.ey
    s.bone("left_arm", "left_shoulder", [ax, sy - 3, 0]); names.append("left_arm")
    cyl(s, "left_arm", [ax, sy - 3, 0], [ax, ey, 0], min(F.aw, F.ad) * 0.36, "dark")
    mid = (sy - 3 + ey) / 2
    for zz in (-F.ad * 0.3, F.ad * 0.3):                                            # frame rails and cable bundle
        s.box("left_arm", [ax + F.aw * 0.18, mid, zz], [F.aw * 0.18, F.al * 0.75, 0.5], "metal")
    cyl(s, "left_arm", [ax + F.aw * 0.3, sy - 4, -F.ad * 0.1], [ax + F.aw * 0.28, ey + 1.5, -F.ad * 0.1], 0.3, "pipe")
    piston(s, "left_arm", [ax - F.aw * 0.45, sy - 5, F.ad * 0.35], [ax - F.aw * 0.4, ey + 1, F.ad * 0.3], 0.5)
    s.bone("left_arm_plate", "left_arm", [ax, sy - 3, 0]); names.append("left_arm_plate")
    bevel(s, "left_arm_plate", [ax + 0.3, mid + 0.5, 0], [F.aw * 0.95, F.al * 0.7, F.ad * 0.95], "paint", b=0.7)
    bevel(s, "left_arm_plate", [ax + F.aw * 0.5, mid, 0], [1.2, F.al * 0.55, F.ad * 0.7], "paint2", b=0.3)
    joint(s, "left_arm", [ax, ey, 0], min(F.ad, F.aw) * 0.42, "x", F.aw * 1.05)
    # forearm: heavy armoured gauntlet
    s.bone("left_forearm", "left_arm", [ax, ey, 0]); names.append("left_forearm")
    fcy = ey - F.fal / 2
    bevel(s, "left_forearm", [ax, fcy, 0], [F.faw * 0.9, F.fal * 0.95, F.fad * 0.9], "paint", b=1.0)
    bevel(s, "left_forearm", [ax + F.faw * 0.47, fcy + 0.5, 0], [1.4, F.fal * 0.75, F.fad * 0.75], "paint2", rot=[0, 0, -4], b=0.3)
    bevel(s, "left_forearm", [ax, ey - 1.5, -F.fad * 0.47], [F.faw * 0.7, 3, 1.2], "accent", rot=[-10, 0, 0], b=0.3)   # elbow guard
    s.box("left_forearm", [ax + F.faw * 0.47 + 0.75, fcy, 0], [0.3, F.fal * 0.5, 0.8], "lamp")
    vent(s, "left_forearm", [ax, fcy - 1, F.fad * 0.45 + 0.05], F.faw * 0.5, F.fal * 0.3, face="south", depth=0.3)
    for z in (-F.fad * 0.25, F.fad * 0.25):
        piston(s, "left_forearm", [ax - F.faw * 0.46, ey - 2, z], [ax - F.faw * 0.42, F.wy + 2, z], 0.4)
    cyl(s, "left_forearm", [ax, F.wy + 1.8, 0], [ax, F.wy - 0.2, 0], min(F.faw, F.fad) * 0.4, "metal")   # wrist ring
    st.get("forearm_extra", lambda *a: None)(s, F)
    # hand: a flat palm with an armoured back, a knuckle bar, four tapered two-segment fingers and a jointed thumb
    s.bone("left_hand", "left_forearm", [ax, F.wy, 0]); names.append("left_hand")
    hw = F.hdw
    pd = max(2.2, min(F.hdd * 0.5, hw * 0.5))                # palm thickness (front to back)
    ph = F.hdh * 0.62                                         # palm height
    ky = F.wy - ph                                            # knuckle line
    bevel(s, "left_hand", [ax, F.wy - ph / 2, 0], [hw * 0.96, ph, pd], "dark", b=min(0.5, pd * 0.15))
    bevel(s, "left_hand", [ax, F.wy - ph * 0.45, -pd / 2 - 0.3], [hw * 0.9, ph * 0.8, 0.8], "paint", rot=[4, 0, 0], b=0.25)   # back of hand
    s.box("left_hand", [ax, F.wy - ph * 0.25, -pd / 2 - 0.75], [hw * 0.5, 0.35, 0.3], "accent")
    s.box("left_hand", [ax, F.wy - ph * 0.5, pd / 2 + 0.12], [hw * 0.78, ph * 0.7, 0.3], "rubber")              # palm pad
    for zz in (-pd * 0.18, pd * 0.18):                                                                           # tendon rods
        cyl(s, "left_hand", [ax - hw * 0.25, F.wy - 0.2, zz], [ax - hw * 0.25, ky + 0.4, zz], 0.22, "pipe")
        cyl(s, "left_hand", [ax + hw * 0.25, F.wy - 0.2, zz], [ax + hw * 0.25, ky + 0.4, zz], 0.22, "pipe")
    step = hw / 4
    fwid = step * 0.78
    fdep = min(pd * 0.8, fwid * 1.2)
    joint(s, "left_hand", [ax, ky + 0.15, 0], min(fdep * 0.42, 1.2), "x", hw * 0.92, "metal")                    # knuckle bar
    L = F.hdh * 0.9
    for i in range(4):
        fxc = F.hx0 + (i + 0.5) * step
        k = (0.88, 1.0, 0.96, 0.82)[i]                        # index (thumb side) to little finger
        L1, L2 = L * 0.52 * k, L * 0.46 * k
        n0, n1 = f"left_finger{i}", f"left_finger{i}_tip"
        s.bone(n0, "left_hand", [fxc, ky, 0]); names.append(n0)
        bevel(s, n0, [fxc, ky - L1 / 2, 0], [fwid * 0.82, L1, fdep * 0.82], "dark", b=min(0.25, fwid * 0.12))
        bevel(s, n0, [fxc, ky - L1 * 0.48, -fdep * 0.3], [fwid, L1 * 0.84, fdep * 0.46], "paint2", rot=[-3, 0, 0], b=min(0.2, fwid * 0.1))
        s.box(n0, [fxc, ky - 0.15, -fdep * 0.52], [fwid * 0.8, 0.5, 0.4], "paint")                             # knuckle guard
        s.bone(n1, n0, [fxc, ky - L1, 0]); names.append(n1)
        joint(s, n1, [fxc, ky - L1, 0], fdep * 0.34, "x", fwid * 0.9, "metal")
        bevel(s, n1, [fxc, ky - L1 - L2 / 2, 0.05], [fwid * 0.74, L2, fdep * 0.74], "dark", b=min(0.2, fwid * 0.1))
        bevel(s, n1, [fxc, ky - L1 - L2 * 0.45, -fdep * 0.26], [fwid * 0.9, L2 * 0.78, fdep * 0.42], "paint2", rot=[-6, 0, 0], b=min(0.2, fwid * 0.1))
        s.box(n1, [fxc, ky - L1 - L2 + 0.15, 0.1], [fwid * 0.7, 0.55, fdep * 0.62], "metal", rot=[14, 0, 0])     # fingertip
    # thumb: from the inner edge of the palm, angled down and across toward the palm side
    tx, tz = F.hx0 + 0.2, pd * 0.2
    s.bone("left_thumb", "left_hand", [tx, F.wy - ph * 0.3, tz]); names.append("left_thumb")
    tr = max(0.45, fdep * 0.55)
    p0 = [tx, F.wy - ph * 0.3, tz]
    p1 = [tx - 0.6, F.wy - ph * 0.3 - F.hdh * 0.36, tz + pd * 0.35]
    p2 = [p1[0] + 0.15, p1[1] - F.hdh * 0.3, p1[2] + pd * 0.2]
    cyl(s, "left_thumb", p0, p1, tr, "dark")
    joint(s, "left_thumb", p1, tr * 0.8, "z", tr * 1.8, "metal")
    cyl(s, "left_thumb", p1, p2, tr * 0.82, "dark")
    bevel(s, "left_thumb", [(p0[0] + p1[0]) / 2 - tr * 0.6, (p0[1] + p1[1]) / 2, (p0[2] + p1[2]) / 2], [0.6, F.hdh * 0.3, tr * 1.6], "paint2", b=0.15)
    s.box("left_thumb", [p2[0], p2[1] + 0.2, p2[2]], [tr * 1.3, 0.5, tr * 1.3], "metal")
    # retractable arc blade on the outside of the forearm
    bx, by = F.fx0 + F.faw, F.ey - F.fal + 4
    s.bone("left_blade", "left_forearm", [bx, by, 0]); names.append("left_blade")
    s.box("left_blade", [bx + 1.5, by - 12, 0.5], [0.5, 26, 2.6], "blade")
    s.box("left_blade", [bx + 1.5, by - 26.5, 0.9], [0.5, 4, 1.8], "blade", rot=[22, 0, 0], pivot=[bx + 1.5, by - 25, 0.5])
    s.box("left_blade", [bx + 1.5, by - 8, 2.3], [0.8, 18, 0.9], "dark")
    s.box("left_blade", [bx + 1.5, by - 12, -0.85], [0.55, 24, 0.25], "glow")
    return names


def sculpt_left_leg(s, F, st):
    names = []
    lx, hip, knee, fh = F.lx, F.hip, F.knee, F.fh
    s.bone("left_leg", "root", [lx, hip, 0]); names.append("left_leg")
    s.blob("left_leg", [lx, hip - 0.5, 0], [2.6, 2.6, 2.6], "dark", n=3)
    tcy = knee + F.tl / 2 + 0.5
    cyl(s, "left_leg", [lx, hip - 1, 0], [lx, knee + 1, 0], min(F.tw, F.td) * 0.33, "dark")
    bevel(s, "left_leg", [lx, tcy, 0], [F.tw * 0.58, F.tl * 0.72, F.td * 0.58], "dark", b=0.4)              # inner frame
    for sxx in (-1, 1):
        cyl(s, "left_leg", [lx + sxx * F.tw * 0.25, hip - 2, -F.td * 0.3], [lx + sxx * F.tw * 0.22, knee + 2, -F.td * 0.28], 0.3, "pipe")
    piston(s, "left_leg", [lx, hip - 2, F.td * 0.45], [lx, knee + 1.5, F.td * 0.42], 0.6)
    s.bone("left_thigh_plate", "left_leg", [lx, hip, 0]); names.append("left_thigh_plate")
    tp = "left_thigh_plate"
    bevel(s, tp, [lx, tcy, -0.3], [F.tw * 0.95, F.tl * 0.82, F.td * 0.9], "paint", b=0.9)
    bevel(s, tp, [lx, tcy + 0.5, -F.td * 0.47], [F.tw * 0.7, F.tl * 0.6, 1.4], "paint2", rot=[-5, 0, 0], b=0.4)
    bevel(s, tp, [lx + F.tw * 0.48, tcy, 0], [1.2, F.tl * 0.6, F.td * 0.6], "paint2", b=0.3)
    s.box(tp, [lx, tcy + F.tl * 0.25, -F.td * 0.47 - 0.8], [F.tw * 0.5, 0.5, 0.4], "accent")
    joint(s, "left_leg", [lx, knee, 0], min(F.td, F.tw) * 0.42, "x", F.tw * 1.02)
    s.bone("left_shin", "left_leg", [lx, knee, 0]); names.append("left_shin")
    scy = fh + F.sl / 2
    bevel(s, "left_shin", [lx, scy, 0.4], [F.sw, F.sl - 2, F.sd], "paint", b=1.0)
    s.bone("left_shin_plate", "left_shin", [lx, knee, 0]); names.append("left_shin_plate")
    bevel(s, "left_shin_plate", [lx, knee - 1.2, -F.sd / 2 - 0.6], [F.sw + 0.8, 4.5, 2.2], "accent", rot=[16, 0, 0], b=0.5)   # knee cap
    bevel(s, "left_shin_plate", [lx, scy - 1, -F.sd / 2 - 0.3], [F.sw * 0.8, F.sl * 0.55, 1.1], "paint2", rot=[-4, 0, 0], b=0.3)
    vent(s, "left_shin", [lx, scy - 1, -F.sd / 2 + 0.1], F.sw * 0.6, F.sl * 0.4, face="north", depth=0.4)       # exposed under the plate
    bevel(s, "left_shin", [lx, scy + 1, F.sd / 2 + 0.6], [F.sw * 0.75, F.sl * 0.6, 1.6], "paint2", rot=[6, 0, 0], b=0.4)   # calf
    thruster(s, "left_shin", [lx, fh + 3, F.sd / 2 + 0.8], [0, -0.6, 0.8], 1.0, 2.2)
    for sx in (-1, 1):
        vent(s, "left_shin", [lx + sx * (F.sw / 2 + 0.05), scy + 1, 0], F.sd * 0.45, F.sl * 0.3, face="east", depth=0.3)
    s.box("left_shin", [lx, fh + F.sl * 0.65, -F.sd / 2 - 0.95], [F.sw * 0.5, 0.4, 0.4], "lamp")
    st.get("shin_extra", lambda *a: None)(s, F)
    joint(s, "left_shin", [lx, fh, 0], min(F.sw, F.sd) * 0.33, "x", F.sw * 0.9)
    s.bone("left_foot", "left_shin", [lx, fh, 0]); names.append("left_foot")
    fw, fd, toe = F.fw, F.fd, F.toe
    # a sculpted armoured foot: thin tread, painted upper with an ankle guard, three armoured toes, heel spur
    s.box("left_foot", [lx, 0.55, 0], [fw - 0.6, 1.1, fd - 1.2], "rubber")
    bevel(s, "left_foot", [lx, 1.9, 0.3], [fw - 0.8, 2.2, fd - 2.2], "dark", b=0.4)
    bevel(s, "left_foot", [lx, fh / 2 + 1.2, 0.8], [fw - 2.4, fh - 1.4, fd - 4.5], "paint", b=0.8)                 # instep
    bevel(s, "left_foot", [lx, fh - 0.2, -0.6], [fw * 0.62, 2.4, fd * 0.45], "paint2", rot=[-12, 0, 0], b=0.5)     # ankle guard
    bevel(s, "left_foot", [lx, 2.8, -fd / 2 + 1.6], [fw - 1.2, 2.2, 4.2], "paint2", rot=[-16, 0, 0], b=0.5)        # toe box
    s.box("left_foot", [lx, 3.6, -fd / 2 + 0.2], [fw * 0.7, 0.4, 0.5], "hazard", rot=[-16, 0, 0], pivot=[lx, 2.8, -fd / 2 + 1.6])
    for sxx in (-1, 1):                                                                                     # side plates
        bevel(s, "left_foot", [lx + sxx * (fw / 2 - 0.5), 1.8, 0.2], [0.9, 2.6, fd * 0.7], "paint", rot=[0, 0, -sxx * 6], b=0.25)
    tws = fw / 3
    for i in range(3):
        x = lx - fw / 2 + (i + 0.5) * tws
        joint(s, "left_foot", [x, 1.2, -fd / 2 + 0.4], 0.8, "x", tws - 0.6, "dark")
        bevel(s, "left_foot", [x, 1.0, -fd / 2 - toe / 2 + 0.3], [tws - 0.5, 1.7, toe + 0.4], "dark", rot=[-4, 0, 0], b=0.3)
        bevel(s, "left_foot", [x, 1.7, -fd / 2 - toe / 2 + 0.1], [tws - 0.7, 1.0, toe * 0.9], "paint", rot=[-8, 0, 0], b=0.25)   # toe cap
        s.box("left_foot", [x, 0.8, -fd / 2 - toe + 0.2], [tws - 0.9, 0.9, 0.7], "metal", rot=[10, 0, 0])
    bevel(s, "left_foot", [lx, 1.6, fd / 2 + 0.4], [3.6, 2.8, 2.4], "paint2", rot=[8, 0, 0], b=0.3)   # heel spur
    s.box("left_foot", [lx, 0.6, fd / 2 + 1.2], [2.6, 1.0, 1.0], "metal")
    return names


# ============================================================================== per-mech signature parts (original designs)
def core_bars(s, c, F):          # Bastion: vertical reactor bars
    for i in range(3):
        s.box("torso", [c[0] + (i - 1) * F.crw * 0.28, c[1], c[2]], [F.crw * 0.16, F.crh * 0.85, 0.6], "glow")


def core_grille(s, c, F):        # Ironroot: wide glowing grille
    s.box("torso", c, [F.crw, F.crh * 0.8, 0.4], "glow")
    for i in range(4):
        s.box("torso", [c[0], c[1] - F.crh * 0.3 + i * F.crh * 0.2, c[2] - 0.25], [F.crw + 0.4, 0.5, 0.4], "dark")


def core_diamond(s, c, F):       # Skylance: diamond-shaped crystal
    s.box("torso", c, [F.crw * 0.55, F.crw * 0.55, 0.7], "glow", rot=[0, 0, 45])
    s.box("torso", [c[0], c[1], c[2] - 0.3], [F.crw * 0.3, F.crw * 0.3, 0.6], "glass", rot=[0, 0, 45])


def core_furnace(s, c, F):       # Emberclad: furnace mouth with grate
    s.box("torso", c, [F.crw * 0.9, F.crh * 0.75, 0.5], "glow")
    for i in range(5):
        s.box("torso", [c[0] - F.crw * 0.36 + i * F.crw * 0.18, c[1], c[2] - 0.3], [0.5, F.crh * 0.8, 0.4], "dark")


def visor_band(s, F):
    s.box("head", [0, F.yh + F.hh * 0.58, -F.hd / 2 - 0.95], [F.hw * 0.78, F.hh * 0.18, 0.4], "glass", rot=[8, 0, 0], pivot=[0, F.yh + F.hh * 0.42, -F.hd / 2 - 0.2])


def visor_wide(s, F):
    s.box("head", [0, F.yh + F.hh * 0.55, -F.hd / 2 - 0.95], [F.hw * 0.88, F.hh * 0.26, 0.4], "glass", rot=[8, 0, 0], pivot=[0, F.yh + F.hh * 0.42, -F.hd / 2 - 0.2])


def visor_slit(s, F):
    s.box("head", [0, F.yh + F.hh * 0.6, -F.hd / 2 - 0.95], [F.hw * 0.7, 0.5, 0.4], "glass", rot=[8, 0, 0], pivot=[0, F.yh + F.hh * 0.42, -F.hd / 2 - 0.2])
    s.box("head", [0, F.yh + F.hh * 0.6, -F.hd / 2 - 1.0], [0.5, F.hh * 0.35, 0.4], "glass", rot=[8, 0, 0], pivot=[0, F.yh + F.hh * 0.42, -F.hd / 2 - 0.2])


def visor_eyes(s, F):
    for sx in (-1, 1):
        s.box("head", [sx * F.hw * 0.22, F.yh + F.hh * 0.58, -F.hd / 2 - 0.95], [F.hw * 0.28, F.hh * 0.14, 0.4], "glass",
              rot=[8, 0, sx * 10], pivot=[0, F.yh + F.hh * 0.42, -F.hd / 2 - 0.2])


def bastion_warden():
    F = Frame(SPECS["bastion_warden"])
    s = Sculpt()

    def head_extra(s, F, top):
        bevel(s, "head", [0, top + 0.4, 0], [F.hw * 0.9, 1, F.hd * 0.7], "paint2", b=0.2)          # cap
        bevel(s, "head", [0, top + 2.2, -0.5], [1.4, 3.2, F.hd * 0.85], "accent", rot=[-6, 0, 0], b=0.2)   # crest
        for sx in (-1, 1):
            cyl(s, "head", [sx * 3.4, top - 1.5, 2.5], [sx * 3.6, top + 4, 3.2], 0.3, "metal")     # antennas
            lamp(s, "head", [sx * 3.6, top + 4.2, 3.2], 0.5, "lamp2")

    def pauldron_extra(s, F):
        lamp(s, "left_pauldron_plate", [F.sx + 1, F.py1 + 0.2, 6], 0.8)

    st = dict(core=core_bars, visor=visor_band, head_extra=head_extra, pauldron_extra=pauldron_extra)
    build_body(s, F, st)
    # plasma cannon on the right forearm (a coil-wrapped barrel with a glowing muzzle)
    s.bone("right_cannon", "right_forearm", [-15, 36, 0])
    bevel(s, "right_cannon", [-20, 34, -3], [6, 8, 13], "paint2", b=0.8)
    bevel(s, "right_cannon", [-20, 38.5, -2], [4.5, 1.5, 10], "paint", b=0.3)
    cyl(s, "right_cannon", [-20, 34, -9], [-20, 34, -15], 2.2, "dark")
    for z in (-10, -11.8, -13.6):
        cyl(s, "right_cannon", [-20, 34, z], [-20, 34, z - 0.7], 2.6, "metal")
    cyl(s, "right_cannon", [-20, 34, -15], [-20, 34, -15.5], 1.4, "glow")
    s.box("right_cannon", [-20, 38.6, -4], [3.5, 0.3, 8], "glow")
    vent(s, "right_cannon", [-23.05, 34, -3], 8, 5, face="east", depth=0.3)
    cyl(s, "right_cannon", [-21, 31, 3], [-21, 31, 6.5], 0.9, "pipe")
    pal = {"paint": "#c9b27f", "paint2": "#9f8a5e", "accent": "#e2702a", "dark": "#3a3f46", "metal": "#9aa0a6",
           "glow": "#5dffcf", "glow2": "#ffb347", "rubber": "#222428", "moss": "#5b7d3a"}
    return s, pal


def ironroot_goliath():
    F = Frame(SPECS["ironroot_goliath"])
    s = Sculpt()

    def head_extra(s, F, top):
        bevel(s, "head", [0, top + 0.6, -2.5], [14, 1.8, 9.5], "paint2", rot=[-4, 0, 0], b=0.4)    # hood
        bevel(s, "head", [0, top + 2.5, -1], [1.6, 2.6, 4], "accent", b=0.2)
        s.box("head", [0, top - 0.6, -7], [12, 0.8, 0.8], "metal")                                 # brow bar under the hood

    def torso_extra(s, F):
        bevel(s, "torso", [0, 57, 0], [34, 1.8, 24], "moss", b=0.4)                                 # mossy shoulder mantle
        for sx in (-1, 1):
            x = sx * 10.5
            cyl(s, "torso", [x, F.yc1 - 5, 5.5], [x, F.yc1 + 10, 5.5], 1.6, "metal")                 # exhaust stacks
            cyl(s, "torso", [x, F.yc1 + 9.5, 5.5], [x, F.yc1 + 10.2, 5.5], 1.2, "lamp")
            for y in (F.yc1, F.yc1 + 4):
                cyl(s, "torso", [x, y, 5.5], [x, y + 0.8, 5.5], 2.0, "dark")

    def pauldron_extra(s, F):
        bevel(s, "left_pauldron_plate", [21, 66.5, 0], [10, 1, 20], "moss", b=0.3)

    def forearm_extra(s, F):
        bevel(s, "left_forearm", [16.5, 24, 0], [1.2, 12, 18], "hazard", b=0.3)                     # shield plate

    st = dict(core=core_grille, visor=visor_wide, head_extra=head_extra, torso_extra=torso_extra,
              pauldron_extra=pauldron_extra, forearm_extra=forearm_extra)
    build_body(s, F, st)
    for side, nm in ((1, "left_pod"), (-1, "right_pod")):      # twin flak barrels per pod
        for dx in (1, 5):
            x = (17 + dx + 1) if side > 0 else -(17 + dx) - 1
            bn = f"{nm}_barrel{dx}"
            s.bone(bn, nm, [0, 0, 0])
            cyl(s, bn, [x, 68, -6], [x, 68, -14], 1.0, "dark")
            cyl(s, bn, [x, 68, -12.5], [x, 68, -14.2], 1.3, "metal")
    pal = {"paint": "#7d8873", "paint2": "#5d6a55", "accent": "#c79a3a", "dark": "#2c3128", "metal": "#8c9488",
           "glow": "#b6ff4a", "glow2": "#ffcc55", "rubber": "#1e211c", "moss": "#4e7a2c"}
    return s, pal


def skylance():
    F = Frame(SPECS["skylance"])
    s = Sculpt()

    def head_extra(s, F, top):
        bevel(s, "head", [0, top + 2.6, -0.5], [1.2, 5.5, 8.5], "accent", rot=[-12, 0, 0], b=0.2)   # swept crest fin
        for sx in (-1, 1):
            cyl(s, "head", [sx * 2.4, top - 1.5, 0], [sx * 3.2, top + 5.5, 2], 0.25, "metal")
            lamp(s, "head", [sx * 3.2, top + 5.7, 2], 0.45, "lamp2")

    def pauldron_extra(s, F):
        bevel(s, "left_pauldron_plate", [12.5, 65, -0.5], [1.4, 6, 3], "accent", rot=[0, 0, -20], b=0.2)    # shoulder fins

    def shin_extra(s, F):
        bevel(s, "left_shin", [4.5, 22, -4.5], [4, 3.5, 1.6], "accent", rot=[18, 0, 0], b=0.2)

    st = dict(core=core_diamond, visor=visor_slit, head_extra=head_extra, pauldron_extra=pauldron_extra, shin_extra=shin_extra)
    build_body(s, F, st)
    # swept thruster wings on the back (one bone per side, mirrored)
    s.bone("left_wing", "torso", [6, 60, 6])
    root = np.array([6.0, 60.0, 7.0])
    for i, (ang, L) in enumerate(((58, 20), (40, 18), (24, 15), (10, 12))):
        a = math.radians(ang)
        tip = root + np.array([math.sin(a) * L, -math.cos(a) * L * 0.35 + 4 - i * 2.5, 2 + i])
        s.seg("left_wing", root + np.array([0, -i * 1.5, i * 0.6]), tip, 1.2 - i * 0.12, "paint" if i % 2 == 0 else "accent",
              flat=0.35, octa=False, spin=90.0)
        s.box("left_wing", tip.tolist(), [0.6, 0.6, 0.6], "lamp")
    s.seg("left_wing", root, root + np.array([14, 6, 2]), 0.35, "glow", octa=False)
    thruster(s, "left_wing", [8.5, 57, 8], [0.2, -0.5, 1], 1.2, 2.6)
    s.mirror(["left_wing"])
    pal = {"paint": "#e6e3dc", "paint2": "#c9c5bd", "accent": "#8a5cff", "dark": "#2b2d3a", "metal": "#a7a9bf",
           "glow": "#d08bff", "glow2": "#9fd8ff", "rubber": "#1d1e26", "moss": "#7a7a7a"}
    return s, pal


def emberclad():
    F = Frame(SPECS["emberclad"])
    s = Sculpt()

    def head_extra(s, F, top):
        for sx in (-1, 1):                                                    # swept-back horns
            s.spike("head", [sx * 4.8, top - 2, -2.5], [sx * 0.45, 0.8, 0.55], 6.5, 1.0, "accent", bend=(sx * 0.5, 0.5, 1.5), segs=3)

    def torso_extra(s, F):
        for sx in (-1, 1):                                                    # smokestacks with glowing mouths
            x = sx * 9
            cyl(s, "torso", [x, F.yc1 - 2, 8], [x, F.yc1 + 12, 8.5], 2.0, "dark")
            cyl(s, "torso", [x, F.yc1 + 11, 8.5], [x, F.yc1 + 12.6, 8.6], 2.4, "metal")
            cyl(s, "torso", [x, F.yc1 + 12.3, 8.6], [x, F.yc1 + 12.8, 8.6], 1.5, "glow")
        bevel(s, "torso", [0, 47, -6.8], [16, 2, 2.5], "magma", rot=[-8, 0, 0], b=0.3)

    def pauldron_extra(s, F):
        for (x, z, L) in ((15, -6, 4), (19, -2, 5), (15, 3, 3.5)):
            s.spike("left_pauldron_plate", [x, 68, z], [0.25, 1, 0], L, 1.0, "accent", segs=2)

    def shin_extra(s, F):
        bevel(s, "left_shin", [7.5, 13, 7], [7, 8, 1.4], "magma", b=0.3)

    st = dict(core=core_furnace, visor=visor_eyes, head_extra=head_extra, torso_extra=torso_extra,
              pauldron_extra=pauldron_extra, shin_extra=shin_extra)
    build_body(s, F, st)
    s.bone("right_cannon", "right_forearm", [-17, 33, 0])                    # flamethrower
    bevel(s, "right_cannon", [-19.5, 30.5, -9], [7, 7, 9], "dark", b=0.6)
    cyl(s, "right_cannon", [-19.5, 30.5, -13.5], [-19.5, 30.5, -17], 2.3, "metal")
    cyl(s, "right_cannon", [-19.5, 30.5, -17], [-19.5, 30.5, -17.5], 1.5, "glow")
    bevel(s, "right_cannon", [-24.5, 34, -1], [3, 10, 6], "accent", b=0.4)           # fuel tank
    cyl(s, "right_cannon", [-24.5, 39, -1], [-24.5, 41.5, -1], 0.8, "pipe")
    cyl(s, "right_cannon", [-22.5, 31, -3], [-22.5, 31, -8], 0.6, "pipe")
    pal = {"paint": "#7a2424", "paint2": "#4f1818", "accent": "#3b3b3f", "dark": "#1d1414", "metal": "#6d6d72",
           "glow": "#ff8a1e", "glow2": "#ffcf4a", "rubber": "#161212", "moss": "#5b7d3a"}
    return s, pal


def _without_forearm_gun(fn):
    """v0.13: the forearm gun barrels (Bastion's coil cannon, Emberclad's flamethrower) looked odd and were removed;
    the weapons still fire from the arm."""
    def wrapped():
        s, pal = fn()
        if "right_cannon" in s.by_name:
            s.bones = [b for b in s.bones if b["name"] != "right_cannon"]
            del s.by_name["right_cannon"]
        return s, pal
    return wrapped


ALL = {"bastion_warden": _without_forearm_gun(bastion_warden), "ironroot_goliath": ironroot_goliath, "skylance": skylance,
       "emberclad": _without_forearm_gun(emberclad)}


# ============================================================================== hard-surface skin shader
def _hex(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


def shade_mech(mat, P, N, U, V, FW, FH, CI, pal, ao):
    n = len(P)
    C = lambda k: _hex(pal.get(k, "#808080"))
    glow = np.zeros(n, bool)
    lx, ly = U * FW, V * FH                                      # position on the face, in model px
    edge = np.minimum(np.minimum(lx, FW - lx), np.minimum(ly, FH - ly))
    fine = value_noise(P * 2.3, 201)
    big = fbm(P / 9.0, 3, 203)
    ci = CI.astype(np.int64)
    # panel layout per cube: seam spacing 4..9 px, offset per cube
    sp = 4 + 5 * _hash(ci, ci * 3 + 1, ci * 7 + 2, 211)
    gx, gy = (lx + 1.3 * _hash(ci, ci, ci, 213)) / sp, (ly + 1.7 * _hash(ci, ci, ci, 217)) / (sp * 1.3)
    dgx = np.abs(gx - np.round(gx)) * sp
    dgy = np.abs(gy - np.round(gy)) * sp * 1.3
    seam = ((dgx < 0.11) | (dgy < 0.11)) & (edge > 0.5) & (FW > 3) & (FH > 3)
    cell = _hash(np.floor(gx).astype(np.int64) + ci * 31, np.floor(gy).astype(np.int64), ci, 219)
    rivet = (((dgx < 0.35) & (dgx > 0.18)) & (np.abs((ly % 1.6) - 0.8) < 0.16) & (edge > 0.6) & (FW > 4) & (FH > 4))
    up = N[:, 1]

    def painted(base):
        col = np.tile(base, (n, 1)) * (0.93 + 0.12 * cell)[:, None] * (0.94 + 0.1 * fine)[:, None]
        col *= (0.9 + 0.16 * big)[:, None]
        streak = value_noise(P * np.array([2.2, 0.18, 2.2]), 223)          # grime running down
        col *= (1 - 0.22 * smooth(0.55, 0.9, streak) * (1 - np.clip(up, 0, 1)))[:, None]
        scratch = value_noise(P * np.array([6.0, 0.6, 6.0]) + big[:, None] * 4, 227) > 0.86
        col[scratch] = col[scratch] * 0.75 + C("metal") * 0.25
        chip = (edge < 0.4) & (value_noise(P * 3.1, 229) > 0.62)             # worn edges show bare metal
        col[chip] = C("metal") * (0.85 + 0.25 * fine[chip])[:, None]
        hl = edge < 0.12                                                     # bevel highlight
        col[hl] = np.minimum(col[hl] * 1.25, 255)
        col[seam] *= 0.55
        col[rivet] = col[rivet] * 0.6 + 70
        return col

    if mat in ("paint", "paint2", "accent"):
        col = painted(C(mat))
        if mat == "accent":
            pin = (np.abs(edge - 0.35) < 0.06) & (FW > 3) & (FH > 3)          # pinstripe inset from the edge
            col[pin] = np.minimum(col[pin] * 1.5 + 40, 255)
    elif mat == "moss":
        col = painted(C("paint2"))
        m = fbm(P / 2.2, 3, 231)
        growth = (m > 0.5 - 0.25 * np.clip(up, 0, 1))
        col[growth] = C("moss") * (0.7 + 0.5 * value_noise(P[growth] * 4, 233))[:, None]
    elif mat == "hazard":
        stripe = ((lx + ly) / 1.4) % 2 < 1
        col = np.where(stripe[:, None], np.array([235, 190, 40], np.float32), np.array([30, 30, 32], np.float32))
        col = col * (0.85 + 0.2 * fine)[:, None]
        chip = (edge < 0.4) & (value_noise(P * 3.1, 229) > 0.55)
        col[chip] = C("metal") * 0.9
    elif mat in ("dark", "metal", "rubber"):
        base = C(mat)
        long_axis = np.where(FW > FH, lx, ly)
        brushed = value_noise(np.stack([long_axis * 0.4, (np.where(FW > FH, ly, lx)) * 9, CI * 1.0], 1), 237)
        col = np.tile(base, (n, 1)) * (0.88 + 0.18 * brushed)[:, None] * (0.92 + 0.12 * fine)[:, None]
        if mat == "dark":
            col[seam] *= 0.6
        if mat == "metal":
            col[edge < 0.15] = np.minimum(col[edge < 0.15] * 1.35, 255)
        if mat == "rubber":
            col *= 0.8
    elif mat == "pipe":                                          # chrome hydraulics: bright band across the short side
        across = np.where(FW < FH, lx / np.maximum(FW, 1e-3), ly / np.maximum(FH, 1e-3))
        col = np.tile(C("metal"), (n, 1)) * (0.7 + 0.7 * np.exp(-((across - 0.35) / 0.18) ** 2))[:, None]
        col = np.minimum(col, 255)
    elif mat == "vent":
        slat = (ly % 0.7) < 0.32
        col = np.tile(C("dark"), (n, 1)) * np.where(slat, 0.35, 0.8)[:, None]
        if pal.get("vent_glow"):
            g = ~slat & (fine > 0.3)
            col[g] = C("glow") * 0.8
            glow |= g
    elif mat == "glass":
        t = np.clip(ly / np.maximum(FH, 1e-3), 0, 1)
        col = np.tile(C("glow"), (n, 1)) * (1.15 - 0.45 * t)[:, None]
        streak = np.abs(((lx - ly * 0.6) % 3.0) - 1.5) < 0.18
        col[streak] = np.minimum(col[streak] * 1.4 + 40, 255)
        col = np.minimum(col, 255)
        glow[:] = True
    elif mat in ("lamp", "lamp2"):
        c = C("glow" if mat == "lamp" else "glow2")
        r = np.hypot(U - 0.5, V - 0.5)
        col = np.tile(c, (n, 1)) * (1.3 - 0.9 * r)[:, None]
        col = np.minimum(col, 255)
        glow[:] = True
    elif mat == "glow":
        r = np.hypot(U - 0.5, V - 0.5)
        col = np.minimum(np.tile(C("glow"), (n, 1)) * (1.35 - 0.6 * r)[:, None] * (0.9 + 0.2 * fine)[:, None], 255)
        glow[:] = True
    elif mat == "magma":
        crack = np.abs(fbm(P / 1.6, 3, 241) - 0.5) < 0.05
        col = np.tile(C("dark"), (n, 1)) * (0.7 + 0.5 * big)[:, None]
        col[crack] = C("glow") * (0.9 + 0.3 * fine[crack])[:, None]
        col = np.minimum(col, 255)
        glow |= crack
    elif mat == "blade":
        across = np.where(FW < FH, lx / np.maximum(FW, 1e-3), ly / np.maximum(FH, 1e-3))
        col = np.tile(np.array([215, 225, 232], np.float32), (n, 1)) * (0.75 + 0.4 * across)[:, None]
        thin = (FW < 0.7) | (FH < 0.7)
        col[thin] = C("glow")
        glow |= thin
        col = np.minimum(col, 255)
    else:
        raise ValueError(mat)
    if mat not in ("glass", "lamp", "lamp2", "glow") and not (mat == "blade"):
        key = np.clip(N @ np.array([0.25, 0.85, -0.45]) / 0.98, 0, 1)
        col = col * (0.86 + 0.3 * key)[:, None] * (0.55 + 0.45 * ao)[:, None]
        col[glow] = np.maximum(col[glow], C("glow") * 0.9)
    return np.clip(col, 0, 255), glow


# ============================================================================== battle damage overlays
def damage_overlays(mat, P, N, ao, col, glow, pal):
    """Three cut-out overlays (damage stages 1-3), each a superset of the one before: soot and scorch, scratches and
    gouges down to bare metal, chipped paint, then torn holes with bright ragged rims, heat-tinted metal and, in the
    last stage, embers glowing in the tears. Marks follow 3D noise, so they run continuously across neighbouring faces."""
    n = len(P)
    outs = []
    light = (0.55 + 0.45 * ao)[:, None]
    if mat in ("lamp", "lamp2", "glow", "magma", "blade"):
        return [np.zeros((n, 4), np.float32) for _ in range(3)]
    soot_n = fbm(P * 0.11 + 3.1, 4, seed=901)
    chip_n = fbm(P * 0.28 + 7.7, 3, seed=902)
    hole_n = fbm(P * 0.17 + 1.3, 4, seed=903)
    q = P * np.array([0.9, 0.22, 0.9])                     # long, mostly vertical gouges
    gouge = np.abs(fbm(q + 11.0, 3, seed=904) - 0.5)
    q2 = P * np.array([0.25, 0.9, 0.6])                    # and some running across
    gouge2 = np.abs(fbm(q2 + 5.0, 3, seed=905) - 0.5)
    grain = value_noise(P * 3.0, seed=906)
    bare = np.array([168, 166, 160], np.float32)
    for st in (1, 2, 3):
        rgb = np.zeros((n, 3), np.float32)
        a = np.zeros(n, bool)
        if mat == "glass":
            if st >= 2:
                crack = (gouge < 0.012 + 0.006 * st) | (gouge2 < 0.008 * st)
                rgb[crack] = (np.array([24, 30, 36]) * light[crack]) if crack.any() else 0
                a |= crack
            outs.append(np.c_[rgb, a * 255.0])
            continue
        # soot / scorch: dark patches with a heat-tinted fringe
        ts = (0.70, 0.60, 0.50)[st - 1]
        soot = smooth(ts, ts + 0.07, soot_n)
        sm = soot > 0.05
        burnt = col * (1 - 0.78 * soot[:, None]) + np.array([16, 14, 12]) * (0.78 * soot[:, None])
        fringe = (soot > 0.05) & (soot < 0.45)
        tintc = np.array([110, 84, 120], np.float32)
        burnt[fringe] = burnt[fringe] * 0.75 + tintc * 0.25 * light[fringe, 0][:, None]
        rgb[sm] = burnt[sm]
        a |= sm
        # chipped paint down to bare metal (paint-like materials only)
        if mat in ("paint", "paint2", "accent", "hazard", "moss"):
            tc = (0.84, 0.78, 0.72)[st - 1]
            chip = chip_n > tc
            ccol = bare * (0.85 + 0.25 * grain[:, None]) * light
            edge = chip & (chip_n < tc + 0.025)
            ccol[edge] *= 0.55
            rgb[chip] = ccol[chip]
            a |= chip
        # gouges and scratches: bright scored metal with a dark lip
        gw = (0.004, 0.007, 0.010)[st - 1]
        g = (gouge < gw) | (gouge2 < gw * 0.6)
        lip = ((gouge >= gw) & (gouge < gw * 1.7)) | ((gouge2 >= gw * 0.6) & (gouge2 < gw))
        rgb[lip & ~g] = (col[lip & ~g] * 0.35)
        rgb[g] = (np.array([205, 204, 198]) * (0.75 + 0.3 * grain[g, None]) * light[g])
        a |= g | lip
        # torn holes with ragged rims (stage 2+), embers in the tears (stage 3)
        if st >= 2:
            th = (0.0, 0.79, 0.71)[st - 1]
            hole = hole_n > th
            rim = (hole_n > th - 0.03) & ~hole
            rgb[hole] = np.array([14, 11, 10]) * (0.7 + 0.6 * grain[hole, None])
            rgb[rim] = np.array([196, 186, 172]) * light[rim]
            if st == 3:
                hot = (hole_n > th + 0.005) & (hole_n < th + 0.03)
                rgb[hot] = np.array([255, 120, 38]) * (0.8 + 0.4 * grain[hot, None])
                rust = (chip_n > 0.6) & (soot_n > 0.42) & ~hole & ~rim
                rgb[rust] = col[rust] * 0.4 + np.array([120, 58, 30]) * 0.6 * light[rust]
                a |= rust
            a |= hole | rim
        a &= ~glow
        outs.append(np.c_[np.clip(rgb, 0, 255), a * 255.0])
    return outs


def build_mech(name):
    s, pal = ALL[name]()
    if name == "emberclad":
        pal["vent_glow"] = True
    bones = build_real(name, s, pal, shader=shade_mech, max_texels=3_400_000, min_density=4.5, overlays=paint_and_damage)
    import os
    from PIL import Image
    for i in (1, 2, 3):                            # v0.13: paint masks for the presets too (half size: UVs are normalised)
        src = f"{ASSETS}/textures/entity/{name}_damage{i + 3}.png"
        im = Image.open(src)
        im.resize((im.width // 2, im.height // 2), Image.NEAREST).save(f"{ASSETS}/textures/entity/{name}_paint{i}.png", compress_level=9)
        os.remove(src)
    return bones, pal


def paint_masks(mat, col, pal, n):
    """Grey shading of each painted texel relative to its paint colour (stored / 1.25), one mask per paint layer."""
    out = []
    for key in ("paint", "paint2", "accent"):
        m = np.zeros((n, 4), np.float32)
        if mat == key:
            base = _hex(pal.get(key, "#808080"))
            lum = lambda c: c[..., 0] * 0.3 + c[..., 1] * 0.59 + c[..., 2] * 0.11
            g = np.clip(lum(np.asarray(col, np.float32)) / max(lum(np.asarray(base, np.float32)), 1) / 1.25, 0, 1) * 255
            m[:, 0] = m[:, 1] = m[:, 2] = g
            m[:, 3] = 255
        out.append(m)
    return out


def paint_and_damage(mat, P, N, ao, col, glow, pal):
    return damage_overlays(mat, P, N, ao, col, glow, pal) + paint_masks(mat, col, pal, len(P))
