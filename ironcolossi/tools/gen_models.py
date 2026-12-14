"""Detailed model definitions for every titan (all original designs).

Mechs share one parametric humanoid frame (so animations work on all of them) and each adds its own
signature parts. Every hand has jointed fingers, every limb has pistons, joints and layered armour,
and random "greebles" (lamps, vents, bolts) are scattered over the big panels.
"""
import numpy as np
from gen_core import C, bone, mirrored


def greebles(rng, cube, n, faces=("north", "east", "west", "south"), mats=("dark", "lamp", "vent", "steel", "panel_lit")):
    out = []
    o, s = cube["origin"], cube["size"]
    for _ in range(n):
        f = faces[int(rng.integers(0, len(faces)))]
        m = mats[int(rng.integers(0, len(mats)))]
        gw = 1 if m == "lamp" else int(rng.integers(1, 3))
        gh = 1 if m == "lamp" else int(rng.integers(1, 3))
        if f in ("north", "south"):
            if s[0] < gw + 2 or s[1] < gh + 2: continue
            x = o[0] + int(rng.integers(1, s[0] - gw)); y = o[1] + int(rng.integers(1, s[1] - gh))
            z = o[2] - 1 if f == "north" else o[2] + s[2]
            out.append(C([x, y, z], [gw, gh, 1], m))
        else:
            if s[2] < gw + 2 or s[1] < gh + 2: continue
            z = o[2] + int(rng.integers(1, s[2] - gw)); y = o[1] + int(rng.integers(1, s[1] - gh))
            x = o[0] + s[0] if f == "east" else o[0] - 1
            out.append(C([x, y, z], [1, gh, gw], m))
    return out


# =============================================================================== mechs
def humanoid(S):
    rng = np.random.default_rng(S["seed"])
    PL, P2, FR, DK, AC, HZ, ST = "plate", "plate2", "vent", "dark", "accent", "hazard", "steel"
    fw, fd, fh, toe = S["foot"]
    sw, sd, sl = S["shin"]
    tw, td, tl = S["thigh"]
    lx = S["leg_x"]
    knee = fh + sl
    hip = knee + tl
    pw, pd, ph = S["pelvis"]
    ww, wd, wh = S["waist"]
    cw, cd, ch = S["chest"]
    yw = hip + 1
    yc0 = yw + wh
    yc1 = yc0 + ch
    hw, hh, hd = S["head"]
    yh = yc1 + S["neck"]
    sx, sy = S["shoulder"]
    pauw, pauh, paud = S["pauldron"]
    aw, ad, al = S["upper_arm"]
    faw, fad, fal = S["forearm"]
    hdw, hdd, hdh = S["hand"]
    crw, crh = S["core_size"]
    G = lambda c, n, **k: [c] + greebles(rng, c, n, **k)

    B = [bone("root", None, [0, 0, 0])]

    # ---- hips
    hips = [C([-pw / 2, hip - ph / 2, -pd / 2], [pw, ph, pd], DK),
            C([-3, hip - ph / 2 - 3, -pd / 2 - 2], [6, ph + 1, 2], PL, north="trim"),
            C([-pw / 2 + 1, hip - ph / 2 - 2, pd / 2], [pw - 2, 4, 1], P2)]
    for side in (1, -1):
        hips.append(C([1 if side > 0 else -pw / 2 + 1, hip - ph / 2 - 4, -pd / 2 - 1], [pw // 2 - 2, 5, 1], P2, north="panel_lit"))
        hips.append(C([pw / 2 if side > 0 else -pw / 2 - 2, hip - ph / 2 - 3, -pd / 2 + 1], [2, 6, pd - 2], PL))
    B.append(bone("hips", "root", [0, hip, 0], hips))

    # ---- torso
    T = [C([-ww / 2 + 1, yw, -wd / 2 + 1], [ww - 2, wh, wd - 2], FR)]
    for i in range(0, wh, 2):
        T.append(C([-ww / 2, yw + i, -wd / 2], [ww, 1, wd], DK))
    T += G(C([-cw / 2, yc0, -cd / 2], [cw, ch, cd], PL, east="grille", west="grille"), 10)
    T.append(C([-cw / 2 - 1, yc0, -cd / 2 - 1], [cw + 2, 2, cd + 2], HZ))
    for side in (1, -1):
        x0 = 1 if side > 0 else -(cw // 2 - 1)
        T.append(C([x0, yc0 + ch // 2 - 1, -cd / 2 - 1], [cw // 2 - 2, ch // 2, 1], P2, north="panel_lit"))
        T.append(C([cw / 2 if side > 0 else -cw / 2 - 1, yc0 + 3, -2], [1, ch - 6, 4], DK, east="vent", west="vent"))
        T.append(C([(cw / 2 - 5) if side > 0 else -(cw / 2 - 3), yc1 - 3, cd / 2 + 1], [2, 9, 2], "pipe", up="lamp"))
    T.append(C([-crw / 2, yc0 + 3, -cd / 2 - 2], [crw, crh, 2], DK, north=S["core"]))
    T.append(C([-cw / 2 + 2, yc1, -cd / 2 + 1], [cw - 4, 2, cd - 2], DK))
    pack = C([-cw / 2 + 2, yc0 + 2, cd / 2], [cw - 4, ch - 3, S["pack_d"]], P2, south=S["pack_south"])
    T += G(pack, 6, faces=("east", "west"))
    T.append(C([-1, yc0 + 1, cd / 2 + S["pack_d"]], [2, ch - 2, 1], AC))
    T.append(C([-2, yc1, -2], [4, S["neck"] + 1, 4], DK))
    T.append(C([2, yc1, -1], [1, S["neck"], 1], "pipe")); T.append(C([-3, yc1, -1], [1, S["neck"], 1], "pipe"))
    T += S.get("torso_extra", [])
    B.append(bone("torso", "hips", [0, yw, 0], T))

    # ---- head
    H = [C([-hw / 2, yh, -hd / 2], [hw, hh, hd], PL, north=S["visor"]),
         C([-hw / 2, yh + hh - 2, -hd / 2 - 1], [hw, 1, 1], AC),
         C([-hw / 2 + 1, yh, -hd / 2 - 1], [hw - 2, 2, 1], DK),
         C([-hw / 2 + 1, yh + 1, hd / 2], [hw - 2, hh - 2, 1], P2),
         C([hw / 2, yh + 2, -1], [1, 3, 3], DK, east="lamp"), C([-hw / 2 - 1, yh + 2, -1], [1, 3, 3], DK, west="lamp")]
    H += S.get("head_extra", [])
    B.append(bone("head", "torso", [0, yh, -1], H))

    # ---- left arm chain (mirrored later)
    px0, py0 = sx - 3, sy - 4
    py1 = py0 + pauh
    L = []
    L.append(bone("left_shoulder", "torso", [sx, sy, 0], G(C([px0, py0, -paud / 2], [pauw, pauh, paud], PL, north="trim"), 5, faces=("north", "east", "south")) + [
        C([sx - 2, sy - 2, -2], [4, 4, 4], DK),
        C([px0 + 1, py1, -paud / 2 + 1], [pauw - 2, 1, paud - 2], P2),
        C([px0, py0 - 1, -paud / 2], [pauw, 1, paud], HZ),
        C([px0 + pauw, py0 + 1, -paud / 2 + 2], [1, pauh - 2, paud - 4], AC)] + S.get("pauldron_extra", [])))
    pw2, ph2, pdp = S["pod"]
    L.append(bone("left_pod", "left_shoulder", [sx + 1, py1 + 1, 2],
                  [C([sx - 2, py1 + 1, -pdp / 2], [pw2, ph2, pdp], P2, north="pods", up="pods"),
                   C([sx - 2, py1 + 1, pdp / 2], [pw2, ph2 - 1, 1], DK)]))
    ax = sx + 1
    ax0 = ax - aw / 2
    ey = sy - 3 - al
    L.append(bone("left_arm", "left_shoulder", [ax, sy - 3, 0], [
        C([ax0, ey, -ad / 2], [aw, al, ad], FR),
        C([ax0 + aw, ey + 2, -ad / 2 + 1], [1, al - 3, ad - 2], PL),
        C([ax0 + 1, ey + 2, -ad / 2 - 1], [aw - 2, al - 4, 1], P2),
        C([ax - 1, ey + 1, ad / 2], [2, al - 2, 1], "pipe"),
        C([ax0 - 1, ey - 2, -ad / 2], [aw + 2, 3, ad], DK)]))
    fx0 = ax - faw / 2
    wy = ey - fal - 2
    L.append(bone("left_forearm", "left_arm", [ax, ey, 0], G(C([fx0, ey - fal, -fad / 2], [faw, fal, fad], PL, north="trim"), 4) + [
        C([fx0 + faw, ey - fal + 2, -fad / 2 + 1], [1, fal - 4, fad - 2], P2, east="panel_lit"),
        C([fx0 + 1, ey - 3, fad / 2], [faw - 2, 4, 1], AC),
        C([fx0 + 1, wy, -fad / 2 + 1], [faw - 2, 2, fad - 2], DK),
        C([fx0 - 1, ey - fal + 3, -1], [1, fal - 6, 2], "pipe")] + S.get("forearm_extra", [])))
    hx0 = ax - hdw / 2
    L.append(bone("left_hand", "left_forearm", [ax, wy, 0], [
        C([hx0, wy - hdh, -hdd / 2], [hdw, hdh, hdd], P2),
        C([hx0, wy - hdh, -hdd / 2 - 1], [hdw, 2, 1], AC)]))
    step = hdw / 4
    fwid = max(1, int(step) - 1 if step >= 2 else 1)
    for i in range(4):
        fx = hx0 + i * step + (step - fwid) / 2
        L.append(bone(f"left_finger{i}", "left_hand", [fx + fwid / 2, wy - hdh, 0],
                      [C([fx, wy - hdh - 3, -hdd / 2 + 1], [fwid, 3, hdd - 2], DK)]))
        L.append(bone(f"left_finger{i}_tip", f"left_finger{i}", [fx + fwid / 2, wy - hdh - 3, 0],
                      [C([fx, wy - hdh - 5, -hdd / 2 + 1], [fwid, 2, hdd - 2], P2)]))
    L.append(bone("left_thumb", "left_hand", [hx0, wy - 2, -hdd / 2],
                  [C([hx0 - 1, wy - hdh - 2, -hdd / 2], [1, 4, 2], DK)]))
    L.append(bone("left_blade", "left_forearm", [fx0 + faw, ey - fal + 4, 0],
                  [C([fx0 + faw + 1, ey - fal - 22, -1], [1, 28, 3], "blade"),
                   C([fx0 + faw + 1, ey - fal - 14, 2], [1, 18, 1], DK)]))

    # ---- left leg chain
    L.append(bone("left_leg", "root", [lx, hip, 0], G(C([lx - tw / 2, knee + 2, -td / 2 - 1], [tw, tl - 3, 1], PL, north="panel"), 2) + [
        C([lx - 2, hip - 2, -2], [4, 4, 4], DK),
        C([lx - tw / 2, knee, -td / 2], [tw, tl, td], FR),
        C([lx + tw / 2, knee + 2, -td / 2 + 1], [1, tl - 4, td - 2], P2),
        C([lx - 1, knee + 1, td / 2], [2, tl - 2, 1], "pipe")]))
    L.append(bone("left_shin", "left_leg", [lx, knee, 0], G(C([lx - sw / 2, fh, -sd / 2], [sw, sl - 2, sd], PL, north="trim"), 4, faces=("east", "west")) + [
        C([lx - tw / 2 - 1, knee - 2, -2], [tw + 2, 3, 4], DK),
        C([lx - sw / 2, knee - 3, -sd / 2 - 2], [sw, 5, 2], AC),
        C([lx - sw / 2 + 1, fh + 2, -sd / 2 - 1], [sw - 2, sl - 6, 1], P2),
        C([lx - sw / 2 + 1, fh + 1, sd / 2], [2, sl - 4, 1], "pipe"),
        C([lx + sw / 2 - 3, fh + 1, sd / 2], [2, sl - 4, 1], DK),
        C([lx - 2, fh - 1, -2], [4, 2, 4], DK)] + S.get("shin_extra", [])))
    tws = fw // 3
    L.append(bone("left_foot", "left_shin", [lx, fh, 0], [
        C([lx - fw / 2, 0, -fd / 2], [fw, 2, fd], DK),
        C([lx - fw / 2 + 1, 2, -fd / 2 + 1], [fw - 2, fh - 2, fd - 3], PL),
        C([lx - 2, 0, fd / 2], [4, 3, 2], DK)] + [
        C([lx - fw / 2 + i * tws, 0, -fd / 2 - toe], [tws - 1 if tws > 1 else 1, 3, toe], P2) for i in range(3)]))
    B += mirrored(L)
    B += S.get("extra_bones", [])
    return B


def bastion_warden():
    S = dict(seed=11, foot=(11, 15, 5, 3), shin=(7, 8, 17), thigh=(7, 8, 14), leg_x=6, pelvis=(16, 10, 6),
             waist=(12, 8, 6), chest=(22, 14, 14), neck=1, head=(8, 8, 9), shoulder=(14, 59), pauldron=(10, 9, 14),
             upper_arm=(6, 6, 11), forearm=(10, 10, 13), hand=(8, 8, 6), core_size=(7, 8), core="reactor_bars",
             visor="visor", pack_d=4, pack_south="thruster", pod=(8, 5, 9),
             head_extra=[C([-1, 72, -4], [2, 3, 8], "accent"), C([3, 69, 2], [1, 6, 1], "dark"), C([-4, 69, 2], [1, 6, 1], "dark"),
                         C([-4, 71, -4], [8, 1, 6], "plate2")],
             pauldron_extra=[C([12, 64, 5], [6, 2, 2], "lamp")])
    B = humanoid(S)
    B.append(bone("right_cannon", "right_forearm", [-15, 36, 0], [
        C([-23, 30, -12], [6, 8, 16], "panel", north="muzzle"),
        C([-22, 38, -9], [4, 1, 10], "glow"),
        C([-24, 31, -10], [1, 6, 12], "vent"),
        C([-22, 29, -13], [4, 1, 1], "steel"), C([-22, 38, -13], [4, 1, 1], "steel"),
        C([-21, 32, 4], [2, 4, 3], "pipe")]))
    pal = {"plate": "#c4ad7c", "plate2": "#a8915f", "dark": "#3a3f46", "accent": "#e2702a", "steel": "#9aa0a6",
           "glow": "#5dffcf", "glow2": "#ffb347", "blade": "#d9e4ea", "moss": "#5b7d3a"}
    return B, pal


def ironroot_goliath():
    S = dict(seed=22, foot=(15, 20, 5, 3), shin=(11, 14, 12), thigh=(11, 12, 13), leg_x=9, pelvis=(22, 14, 8),
             waist=(24, 16, 8), chest=(34, 22, 20), neck=1, head=(12, 7, 10), shoulder=(19, 58), pauldron=(14, 12, 20),
             upper_arm=(9, 10, 14), forearm=(14, 16, 17), hand=(12, 14, 8), core_size=(10, 10), core="grille",
             visor="visor_wide", pack_d=4, pack_south="thruster", pod=(8, 6, 14),
             head_extra=[C([-7, 70, -9], [14, 2, 9], "plate2"), C([-1, 72, -5], [2, 3, 2], "accent"),
                         C([-6, 64, -11], [12, 1, 1], "steel")],
             torso_extra=[C([-17, 56, -12], [34, 2, 24], "moss"), C([-12, 66, 4], [3, 12, 3], "pipe", up="lamp"),
                          C([9, 66, 4], [3, 12, 3], "pipe", up="lamp")],
             pauldron_extra=[C([16, 66, -10], [10, 1, 20], "moss")],
             forearm_extra=[C([16, 18, -9], [1, 12, 18], "hazard")])
    B = humanoid(S)
    # twin flak barrels on both pods
    for side, nm in ((1, "left_pod"), (-1, "right_pod")):
        for dx in (1, 5):
            x = (17 + dx) if side > 0 else -(17 + dx) - 2
            B.append(bone(f"{nm}_barrel{dx}", nm, [0, 0, 0], [C([x, 67, -14], [2, 2, 8], "steel", north="muzzle")]))
    pal = {"plate": "#7d8873", "plate2": "#5d6a55", "dark": "#2c3128", "accent": "#c79a3a", "steel": "#8c9488",
           "glow": "#b6ff4a", "glow2": "#ffcc55", "blade": "#d9e4ea", "moss": "#4e7a2c"}
    return B, pal


def skylance():
    S = dict(seed=33, foot=(9, 11, 4, 3), shin=(7, 6, 18), thigh=(6, 6, 16), leg_x=4, pelvis=(12, 8, 5),
             waist=(8, 6, 8), chest=(20, 12, 12), neck=2, head=(6, 7, 7), shoulder=(11, 58), pauldron=(8, 7, 10),
             upper_arm=(4, 4, 12), forearm=(6, 6, 14), hand=(5, 5, 4), core_size=(7, 7), core="diamond",
             visor="visor_slit", pack_d=3, pack_south="thruster", pod=(5, 5, 5),
             head_extra=[C([-1, 73, -5], [2, 6, 9], "accent"), C([2, 71, -1], [1, 8, 1], "dark"), C([-3, 71, -1], [1, 8, 1], "dark")],
             pauldron_extra=[C([11, 63, -2], [3, 4, 3], "accent"), C([12, 67, -1], [1, 3, 1], "accent")],
             shin_extra=[C([2, 20, -6], [5, 4, 2], "accent")])
    B = humanoid(S)
    wing = []
    for i, (x, h, z) in enumerate(((5, 22, 6), (8, 19, 7), (11, 15, 8), (14, 11, 9))):
        mat = "plate" if i % 2 == 0 else "accent"
        wing.append(C([x, 44 + (22 - h), z], [2, h, 2], mat, south="thruster") if i == 0 else C([x, 44 + (22 - h), z], [2, h, 2], mat))
    wing.append(C([5, 66, 6], [11, 1, 2], "glow"))
    B += mirrored([bone("left_wing", "torso", [6, 60, 6], wing)])
    pal = {"plate": "#e6e3dc", "plate2": "#c9c5bd", "dark": "#2b2d3a", "accent": "#8a5cff", "steel": "#a7a9bf",
           "glow": "#d08bff", "glow2": "#9fd8ff", "blade": "#f2f0ff", "moss": "#7a7a7a"}
    return B, pal


def emberclad():
    S = dict(seed=44, foot=(13, 17, 5, 3), shin=(9, 12, 15), thigh=(9, 10, 14), leg_x=7, pelvis=(18, 12, 7),
             waist=(16, 10, 8), chest=(26, 18, 16), neck=1, head=(10, 8, 9), shoulder=(16, 58), pauldron=(11, 10, 16),
             upper_arm=(7, 8, 12), forearm=(10, 12, 14), hand=(9, 9, 7), core_size=(14, 10), core="furnace",
             visor="visor_eyes", pack_d=4, pack_south="grille", pod=(7, 4, 8),
             torso_extra=[C([-11, 62, 6], [4, 14, 4], "brick", up="glowtop"), C([7, 62, 6], [4, 14, 4], "brick", up="glowtop"),
                          C([-8, 46, -6], [16, 2, 12], "magma")],
             head_extra=[C([-6, 70, -6], [1, 5, 4], "accent"), C([5, 70, -6], [1, 5, 4], "accent"),
                         C([-6, 74, -5], [1, 2, 2], "accent"), C([5, 74, -5], [1, 2, 2], "accent")],
             pauldron_extra=[C([14, 68, -6], [2, 4, 2], "accent"), C([18, 68, -2], [2, 5, 2], "accent"), C([14, 68, 3], [2, 3, 2], "accent")],
             shin_extra=[C([4, 9, 6], [7, 8, 2], "magma")])
    B = humanoid(S)
    B.append(bone("right_cannon", "right_forearm", [-17, 33, 0], [
        C([-21, 27, -15], [7, 7, 9], "dark", north="flame_muzzle"),
        C([-26, 29, -4], [3, 10, 6], "accent"), C([-26, 40, -2], [3, 2, 2], "pipe"),
        C([-23, 30, -6], [1, 4, 6], "pipe"), C([-20, 26, -14], [5, 1, 7], "steel")]))
    pal = {"plate": "#6b2121", "plate2": "#4f1818", "dark": "#1d1414", "accent": "#3b3b3f", "steel": "#6d6d72",
           "glow": "#ff8a1e", "glow2": "#ffcf4a", "blade": "#d9e4ea", "moss": "#5b7d3a"}
    return B, pal


# =============================================================================== kaiju
def teeth_row(x0, x1, y, z, down=True, step=2, h=2):
    return [C([x, y - h if down else y, z], [1, h, 1], "teeth") for x in range(x0, x1 + 1, step)]


def gravemaw():
    rng = np.random.default_rng(55)
    L = [bone("root", None, [0, 0, 0]),
         bone("hips", "root", [0, 32, 6], [C([-10, 26, 0], [20, 12, 14], "hide"), C([-11, 30, 4], [22, 6, 8], "bone")])]
    torso = [C([-11, 34, -8], [22, 14, 16], "hide", north="belly_bands", down="belly_bands"),
             C([-14, 46, -14], [28, 15, 22], "scale", north="belly_bands"),
             C([-12, 61, -11], [24, 6, 18], "bone"), C([-8, 66, -7], [16, 4, 12], "hide"),
             C([-17, 58, -13], [7, 8, 14], "bone"), C([10, 58, -13], [7, 8, 14], "bone"),
             C([-15, 47, -15], [6, 8, 1], "scale"), C([9, 47, -15], [6, 8, 1], "scale")]
    for i, (z, h) in enumerate(((-6, 7), (-1, 9), (4, 7), (9, 5))):          # central crystal ridge
        torso.append(C([-1, 70 if i < 3 else 66, z], [2, h, 3], "crystal"))
    for z in (-8, -3, 2, 7):                                                   # side crystal rows
        torso.append(C([-6, 66, z], [2, int(rng.integers(3, 7)), 2], "crystal"))
        torso.append(C([4, 66, z], [2, int(rng.integers(3, 7)), 2], "crystal"))
    for y in range(36, 58, 4):                                                 # ribs
        torso.append(C([-15, y, -4], [1, 2, 10], "bone")); torso.append(C([14, y, -4], [1, 2, 10], "bone"))
    for x in (-17, 16):
        torso.append(C([x, 66, -10], [1, 4, 2], "claw")); torso.append(C([x, 66, -4], [1, 3, 2], "claw"))
    L.append(bone("torso", "hips", [0, 36, 2], torso))
    neck = [C([-7, 52, -23], [14, 12, 12], "scale", down="belly_bands"),
            C([-4, 49, -22], [8, 4, 8], "flesh", down="lamp"),
            C([-8, 60, -18], [16, 2, 6], "bone"), C([-6, 62, -16], [12, 2, 4], "bone")]
    L.append(bone("neck", "torso", [0, 58, -12], neck))
    head = [C([-8, 56, -38], [16, 11, 18], "hide", north="face", down="mouth"),
            C([-6, 57, -42], [12, 8, 4], "scale"),
            C([-9, 64, -36], [18, 4, 14], "bone"),
            C([-9, 66, -38], [4, 2, 4], "bone"), C([5, 66, -38], [4, 2, 4], "bone"),
            C([-3, 61, -43], [2, 1, 1], "dark"), C([1, 61, -43], [2, 1, 1], "dark"),
            C([-9, 60, -34], [1, 3, 2], "eye"), C([8, 60, -34], [1, 3, 2], "eye"),
            C([-10, 67, -28], [3, 6, 3], "bone"), C([7, 67, -28], [3, 6, 3], "bone"),
            C([-10, 73, -27], [2, 5, 2], "claw"), C([8, 73, -27], [2, 5, 2], "claw"),
            C([-1, 68, -34], [2, 6, 2], "crystal"), C([-1, 68, -30], [2, 8, 2], "crystal"),
            C([-10, 58, -32], [2, 2, 4], "claw"), C([8, 58, -32], [2, 2, 4], "claw")]
    head += teeth_row(-5, 5, 57, -42) + teeth_row(-7, -7, 57, -38, step=3) + teeth_row(6, 6, 57, -38, step=3)
    head += [C([-7, 55, z], [1, 2, 1], "teeth") for z in range(-37, -26, 3)] + [C([6, 55, z], [1, 2, 1], "teeth") for z in range(-37, -26, 3)]
    L.append(bone("head", "neck", [0, 60, -21], head))
    jaw = [C([-7, 50, -37], [14, 5, 15], "hide", up="mouth", down="belly_bands"),
           C([-5, 51, -41], [10, 4, 4], "scale"),
           C([-4, 54, -35], [8, 1, 9], "flesh")]
    jaw += [C([x, 55, -41], [1, 2, 1], "teeth") for x in range(-4, 5, 2)]
    jaw += [C([-6, 55, z], [1, 2, 1], "teeth") for z in range(-36, -25, 3)] + [C([5, 55, z], [1, 2, 1], "teeth") for z in range(-36, -25, 3)]
    L.append(bone("jaw", "head", [0, 56, -23], jaw))
    left = [
        bone("left_arm", "torso", [15, 58, -6], [C([12, 40, -12], [10, 19, 12], "scale"), C([13, 50, -13], [8, 6, 1], "bone"),
                                                 C([21, 46, -8], [2, 8, 2], "claw"), C([21, 54, -6], [2, 4, 2], "claw")]),
        bone("left_forearm", "left_arm", [17, 41, -6], [C([12, 22, -12], [10, 19, 12], "hide"), C([22, 24, -11], [2, 14, 10], "bone"),
                                                        C([24, 28, -9], [1, 8, 2], "claw"), C([24, 32, -4], [1, 6, 2], "claw"),
                                                        C([14, 38, -1], [6, 4, 2], "claw")]),
        bone("left_hand", "left_forearm", [17, 22, -6], [C([11, 16, -14], [12, 6, 14], "hide"), C([11, 20, -15], [12, 2, 1], "scale")])]
    for i, x in enumerate((11, 16, 21)):
        left.append(bone(f"left_claw{i}", "left_hand", [x + 1, 16, -14], [C([x, 10, -16], [2, 6, 3], "hide")]))
        left.append(bone(f"left_claw{i}_tip", f"left_claw{i}", [x + 1, 10, -15], [C([x, 4, -16], [2, 6, 2], "claw")]))
    left.append(bone("left_thumb", "left_hand", [11, 18, -4], [C([10, 10, -4], [2, 8, 2], "claw")]))
    left += [
        bone("left_leg", "root", [9, 30, 6], [C([5, 18, -2], [11, 16, 16], "scale"), C([4, 22, 2], [1, 8, 10], "bone"),
                                              C([6, 30, -3], [9, 3, 1], "bone")]),
        bone("left_shin", "left_leg", [10, 18, 6], [C([6, 6, 6], [9, 14, 9], "hide"), C([9, 10, 15], [3, 6, 3], "claw"),
                                                    C([7, 16, 4], [7, 3, 2], "bone")]),
        bone("left_foot", "left_shin", [10, 6, 8], [C([4, 0, -10], [13, 6, 22], "hide"), C([5, 4, -6], [11, 2, 12], "scale"),
                                                     C([4, 0, -14], [3, 3, 4], "claw"), C([9, 0, -14], [3, 3, 4], "claw"),
                                                     C([14, 0, -14], [3, 3, 4], "claw"), C([9, 0, 12], [3, 2, 3], "claw")])]
    L += mirrored(left)
    L += [bone("tail", "hips", [0, 32, 14], [C([-7, 25, 12], [14, 12, 18], "scale"), C([-1, 37, 14], [2, 5, 3], "crystal"),
                                              C([-1, 37, 22], [2, 4, 3], "crystal"), C([-8, 28, 16], [1, 4, 10], "bone"), C([7, 28, 16], [1, 4, 10], "bone")]),
          bone("tail2", "tail", [0, 30, 30], [C([-5, 26, 30], [10, 9, 18], "hide"), C([-1, 35, 34], [2, 4, 3], "crystal"),
                                              C([-1, 35, 41], [2, 3, 3], "crystal"), C([-6, 28, 34], [1, 3, 8], "bone"), C([5, 28, 34], [1, 3, 8], "bone")]),
          bone("tail3", "tail2", [0, 29, 48], [C([-4, 27, 48], [8, 6, 18], "scale"), C([-1, 33, 52], [2, 3, 2], "crystal"),
                                               C([-1, 33, 59], [2, 2, 2], "crystal")]),
          bone("tail_tip", "tail3", [0, 30, 66], [C([-2, 28, 66], [4, 4, 12], "hide"), C([-1, 27, 72], [2, 6, 8], "crystal"),
                                                  C([-4, 29, 72], [8, 2, 4], "crystal")])]
    pal = {"hide": "#26302f", "scale": "#2f4a46", "bone": "#b3ad98", "glow": "#c8ff3a", "belly": "#66705a",
           "flesh": "#7a2634", "teeth": "#e4dcc2", "eye": "#ffef5a", "dark": "#0e1414", "steel": "#888888"}
    return L, pal


def cragback():
    rng = np.random.default_rng(66)
    L = [bone("root", None, [0, 0, 0])]
    body = [C([-15, 22, -28], [30, 12, 56], "hide", down="belly_bands"),
            C([-19, 34, -32], [38, 10, 64], "shell"),
            C([-17, 44, -28], [34, 8, 56], "rock"),
            C([-13, 52, -22], [26, 6, 44], "shell"),
            C([-8, 58, -14], [16, 4, 28], "rock"),
            C([-14, 28, -41], [28, 16, 13], "hide"),
            C([-20, 33, -33], [40, 2, 66], "bone")]
    for z in range(-28, 30, 8):                                       # rim spikes
        body.append(C([-21, 36, z], [2, 3, 3], "bone")); body.append(C([19, 36, z], [2, 3, 3], "bone"))
    crystals = []
    for (x, z, h, w) in ((-2, -6, 20, 4), (4, 2, 15, 3), (-7, 6, 13, 3), (1, -14, 11, 3), (-9, -8, 9, 3), (8, -12, 9, 3),
                         (-12, 14, 8, 3), (10, 12, 10, 3), (-4, 18, 9, 3), (5, 20, 7, 2), (-14, -18, 6, 2), (13, -20, 6, 2)):
        y0 = 62 if abs(x) < 9 and abs(z) < 14 else 56 if abs(x) < 13 else 52
        crystals.append(C([x, y0, z], [w, h, w], "crystal"))
        crystals.append(C([x - 1, y0, z - 1], [w + 2, 1, w + 2], "rock"))
    for _ in range(10):
        x = int(rng.integers(-17, 15)); z = int(rng.integers(-26, 24))
        crystals.append(C([x, 44 if abs(x) > 14 else 52, z], [2, int(rng.integers(3, 6)), 2], "crystal"))
    L.append(bone("body", "root", [0, 30, 0], body))
    L.append(bone("crystals", "body", [0, 58, 0], crystals))
    head = [C([-10, 28, -58], [20, 12, 18], "rock", north="face", down="mouth"),
            C([-11, 38, -56], [22, 3, 14], "shell"),
            C([-12, 36, -48], [3, 6, 6], "bone"), C([9, 36, -48], [3, 6, 6], "bone"),
            C([-8, 34, -59], [3, 2, 1], "eye"), C([5, 34, -59], [3, 2, 1], "eye"),
            C([6, 24, -64], [3, 3, 10], "teeth"), C([7, 27, -70], [2, 3, 4], "teeth"),
            C([-9, 24, -64], [3, 3, 10], "teeth"), C([-9, 27, -70], [2, 3, 4], "teeth"),
            C([-3, 41, -54], [2, 4, 2], "crystal"), C([1, 41, -52], [2, 6, 2], "crystal")]
    head += teeth_row(-7, 7, 29, -58)
    L.append(bone("head", "body", [0, 34, -40], head))
    jaw = [C([-8, 22, -57], [16, 6, 15], "rock", up="mouth"), C([-6, 22, -59], [12, 3, 2], "bone")]
    jaw += [C([x, 28, -57], [1, 2, 1], "teeth") for x in range(-7, 8, 2)]
    L.append(bone("jaw", "head", [0, 28, -44], jaw))
    legs = []
    for nm, z, piv in (("left_front", -22, -22), ("left_back", 20, 22)):
        legs += [bone(f"{nm}_leg", "body", [16, 32, piv], [C([12, 16, z - 5], [10, 18, 10], "hide"), C([11, 26, z - 6], [12, 8, 12], "shell"),
                                                            C([22, 20, z - 2], [1, 8, 4], "bone")]),
                 bone(f"{nm}_shin", f"{nm}_leg", [17, 16, piv], [C([13, 4, z - 4], [9, 13, 9], "rock"), C([12, 10, z - 5], [11, 4, 1], "bone")]),
                 bone(f"{nm}_foot", f"{nm}_shin", [17, 4, piv], [C([11, 0, z - 8], [13, 5, 14], "hide"),
                                                                 C([11, 0, z - 10], [3, 3, 3], "claw"), C([16, 0, z - 10], [3, 3, 3], "claw"),
                                                                 C([21, 0, z - 10], [3, 3, 3], "claw")])]
    L += mirrored(legs)
    L += [bone("tail", "body", [0, 34, 30], [C([-7, 28, 30], [14, 10, 16], "shell"), C([-1, 38, 33], [2, 5, 2], "crystal"),
                                             C([-1, 38, 39], [2, 4, 2], "crystal")]),
          bone("tail2", "tail", [0, 32, 46], [C([-5, 29, 46], [10, 7, 16], "rock"), C([-1, 36, 50], [2, 4, 2], "crystal")]),
          bone("tail_club", "tail2", [0, 31, 62], [C([-8, 25, 62], [16, 12, 12], "rock"), C([-10, 29, 64], [2, 4, 4], "crystal"),
                                                   C([8, 29, 64], [2, 4, 4], "crystal"), C([-2, 37, 64], [4, 4, 4], "crystal"),
                                                   C([-2, 28, 74], [4, 4, 3], "crystal")])]
    pal = {"hide": "#4a3f35", "scale": "#57493a", "rock": "#6b6258", "shell": "#5a5046", "bone": "#bdb39b", "glow": "#3dffe0",
           "belly": "#8a7a52", "flesh": "#6e2f2a", "teeth": "#e8e0c8", "eye": "#ff9a2e", "dark": "#15120f", "steel": "#888888"}
    return L, pal


def skyreaver():
    L = [bone("root", None, [0, 0, 0])]
    body = [C([-10, 38, -14], [20, 16, 22], "hide", down="belly_bands"),
            C([-8, 36, 8], [16, 12, 14], "scale"),
            C([-3, 54, -12], [6, 3, 26], "bone"),
            C([-11, 44, -12], [1, 8, 16], "scale"), C([10, 44, -12], [1, 8, 16], "scale")]
    for z in range(-10, 14, 5):
        body.append(C([-1, 57, z], [2, 4 if z % 2 else 6, 2], "crystal"))
    L.append(bone("body", "root", [0, 44, 0], body))
    L.append(bone("neck1", "body", [0, 52, -14], [C([-5, 50, -24], [10, 10, 12], "scale"), C([-1, 60, -22], [2, 3, 2], "crystal")]))
    L.append(bone("neck2", "neck1", [0, 56, -24], [C([-4, 56, -31], [8, 12, 8], "hide"), C([-1, 68, -28], [2, 3, 2], "crystal"),
                                                    C([-3, 55, -32], [6, 8, 1], "belly")]))
    head = [C([-6, 66, -44], [12, 9, 16], "hide", north="face", down="mouth"),
            C([-4, 67, -50], [8, 6, 6], "scale"),
            C([-1, 75, -42], [2, 7, 16], "bone"), C([-4, 74, -36], [2, 4, 10], "bone"), C([2, 74, -36], [2, 4, 10], "bone"),
            C([-6, 71, -30], [2, 3, 10], "claw"), C([4, 71, -30], [2, 3, 10], "claw"),
            C([-7, 70, -41], [1, 2, 3], "eye"), C([6, 70, -41], [1, 2, 3], "eye")]
    head += teeth_row(-3, 3, 67, -50, step=2)
    L.append(bone("head", "neck2", [0, 68, -28], head))
    jaw = [C([-5, 62, -48], [10, 4, 17], "hide", up="mouth"), C([-3, 62, -51], [6, 3, 3], "scale")]
    jaw += [C([x, 66, -50], [1, 2, 1], "teeth") for x in range(-3, 4, 2)]
    L.append(bone("jaw", "head", [0, 67, -32], jaw))
    wing = [bone("left_wing", "body", [10, 50, -6], [C([10, 48, -9], [20, 5, 6], "hide"), C([10, 49, -3], [20, 1, 18], "membrane"),
                                                     C([14, 53, -8], [3, 2, 3], "claw")]),
            bone("left_wing_fore", "left_wing", [30, 50, -6], [C([30, 49, -8], [22, 4, 4], "bone"), C([30, 49, -4], [22, 1, 24], "membrane"),
                                                              C([50, 52, -9], [2, 4, 2], "claw")]),
            bone("left_wing_tip", "left_wing_fore", [52, 51, -6], [C([52, 50, -7], [24, 2, 2], "bone"), C([52, 50, -5], [24, 1, 18], "membrane"),
                                                                  C([74, 49, -7], [3, 2, 2], "claw")]),
            bone("left_wing_spar", "left_wing_fore", [51, 51, -6], [C([50, 50, -5], [2, 2, 26], "bone"), C([44, 49, 20], [8, 1, 4], "membrane")])]
    legs = [bone("left_leg", "body", [7, 38, 10], [C([4, 26, 6], [7, 14, 8], "scale"), C([3, 32, 8], [1, 6, 4], "bone")]),
            bone("left_shin", "left_leg", [7, 26, 10], [C([5, 12, 8], [5, 14, 5], "hide")]),
            bone("left_foot", "left_shin", [7, 12, 10], [C([3, 6, 4], [9, 6, 9], "hide"), C([3, 2, 2], [2, 5, 2], "claw"),
                                                         C([6, 2, 2], [2, 5, 2], "claw"), C([9, 2, 2], [2, 5, 2], "claw"),
                                                         C([6, 3, 12], [2, 4, 2], "claw")])]
    L += mirrored(wing + legs)
    L += [bone("tail", "body", [0, 42, 20], [C([-5, 38, 20], [10, 8, 16], "scale"), C([-1, 46, 24], [2, 3, 2], "crystal")]),
          bone("tail2", "tail", [0, 41, 36], [C([-4, 38, 36], [8, 6, 16], "hide"), C([-1, 44, 40], [2, 2, 2], "crystal")]),
          bone("tail3", "tail2", [0, 40, 52], [C([-3, 38, 52], [6, 5, 16], "scale")]),
          bone("tail_tip", "tail3", [0, 40, 68], [C([-1, 34, 68], [2, 12, 12], "membrane"), C([-7, 39, 70], [14, 1, 8], "membrane"),
                                                  C([-1, 39, 80], [2, 2, 4], "claw")])]
    pal = {"hide": "#23233a", "scale": "#2e3352", "bone": "#cfd3e0", "glow": "#5fd6ff", "belly": "#4c5470", "membrane": "#3b2a4f",
           "flesh": "#5a2a4a", "teeth": "#eef0f6", "eye": "#e8f6ff", "dark": "#0c0c16", "steel": "#888888"}
    return L, pal
