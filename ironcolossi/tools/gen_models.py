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
    te = S.get("torso_extra", [])
    T += te(yc1, cw, cd) if callable(te) else te          # callables get the chest top, so extras stay attached
    B.append(bone("torso", "hips", [0, yw, 0], T))

    # ---- head
    H = [C([-hw / 2, yh, -hd / 2], [hw, hh, hd], PL, north=S["visor"]),
         C([-hw / 2, yh + hh - 2, -hd / 2 - 1], [hw, 1, 1], AC),
         C([-hw / 2 + 1, yh, -hd / 2 - 1], [hw - 2, 2, 1], DK),
         C([-hw / 2 + 1, yh + 1, hd / 2], [hw - 2, hh - 2, 1], P2),
         C([hw / 2, yh + 2, -1], [1, 3, 3], DK, east="lamp"), C([-hw / 2 - 1, yh + 2, -1], [1, 3, 3], DK, west="lamp")]
    he = S.get("head_extra", [])
    H += he(yh + hh, hw, hd) if callable(he) else he    # callables get the head top, so helmets stay attached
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
             head_extra=lambda top, w, d: [C([-4, top, -4], [8, 1, 6], "plate2"), C([-1, top + 1, -4], [2, 3, 8], "accent"),
                                           C([3, top - 2, 2], [1, 6, 1], "dark"), C([-4, top - 2, 2], [1, 6, 1], "dark")],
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
             head_extra=lambda top, w, d: [C([-7, top, -9], [14, 2, 9], "plate2"), C([-1, top + 2, -5], [2, 3, 2], "accent"),
                                           C([-6, top - 1, -9], [12, 1, 1], "steel")],
             torso_extra=lambda top, w, d: [C([-17, 56, -12], [34, 2, 24], "moss"), C([-12, top - 4, 4], [3, 14, 3], "pipe", up="lamp"),
                                            C([9, top - 4, 4], [3, 14, 3], "pipe", up="lamp")],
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
             head_extra=lambda top, w, d: [C([-1, top, -5], [2, 6, 9], "accent"), C([2, top - 2, -1], [1, 8, 1], "dark"),
                                           C([-3, top - 2, -1], [1, 8, 1], "dark")],
             pauldron_extra=[C([11, 63, -2], [3, 4, 3], "accent"), C([12, 67, -1], [1, 3, 1], "accent")],
             shin_extra=[C([2, 20, -6], [5, 4, 2], "accent")])
    B = humanoid(S)
    wing = []
    for i, (x, h, z) in enumerate(((5, 22, 6), (8, 19, 7), (11, 15, 8), (14, 11, 9))):
        mat = "plate" if i % 2 == 0 else "accent"
        wing.append(C([x, 44 + (22 - h), z], [3, h, 2], mat, south="thruster") if i == 0 else C([x, 44 + (22 - h), z], [3, h, 2], mat))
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
             head_extra=lambda top, w, d: [C([-6, top - 2, -6], [1, 5, 4], "accent"), C([5, top - 2, -6], [1, 5, 4], "accent"),
                                           C([-6, top + 2, -5], [1, 2, 2], "accent"), C([5, top + 2, -5], [1, 2, 2], "accent")],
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

