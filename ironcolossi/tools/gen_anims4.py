"""v0.13 animations: Voltspine (a sprawling, lizard-gaited quadruped)."""
import math
from gen_anims import Z, cyc, anim, save, merge

LEGS = ["left_front", "right_front", "left_back", "right_back"]


def gait(Tm, swing, lift, flex):
    """Lizard gait: diagonal pairs swing (about Y) and lift (about Z) while the spine flexes side to side."""
    out = {}
    n = 8
    for nm in LEGS:
        sd = 1 if nm.startswith("left") else -1
        ph = 0.0 if nm in ("left_front", "right_back") else 0.5
        rot, shin, foot = [], [], []
        for k in range(n + 1):
            u = 2 * math.pi * (k / n + ph)
            t = Tm * k / n
            rot.append((t, [0, sd * swing * math.cos(u), sd * lift * max(0, math.sin(u))]))
            shin.append((t, [0, 0, -sd * lift * 0.6 * max(0, math.sin(u))]))
            foot.append((t, [0, -sd * swing * 0.5 * math.cos(u), 0]))
        out[f"{nm}_leg"] = {"rotation": rot}; out[f"{nm}_shin"] = {"rotation": shin}; out[f"{nm}_foot"] = {"rotation": foot}
    out["body"] = {"rotation": cyc(Tm, [[0, flex, 0], [0, 0, 0], [0, -flex, 0], [0, 0, 0]]),
                   "position": cyc(Tm, [[0, -0.5, 0], [0, 0.4, 0], [0, -0.5, 0], [0, 0.4, 0]])}
    out["chest"] = {"rotation": cyc(Tm, [[0, -flex * 0.8, 0], Z, [0, flex * 0.8, 0], Z])}
    out["neck"] = {"rotation": cyc(Tm, [[0, flex * 0.6, 0], Z, [0, -flex * 0.6, 0], Z])}
    out["tail"] = {"rotation": cyc(Tm, [[0, -flex * 1.2, 0], Z, [0, flex * 1.2, 0], Z])}
    out["tail2"] = {"rotation": cyc(Tm, [[0, -flex * 1.6, 0], Z, [0, flex * 1.6, 0], Z])}
    out["tail3"] = {"rotation": cyc(Tm, [[0, -flex * 2.0, 0], Z, [0, flex * 2.0, 0], Z])}
    return out


def voltspine_anims(have):
    A = {}
    A["idle"] = anim(3.0, True, {
        "body": {"position": cyc(3.0, [Z, [0, -0.5, 0]])},
        "head": {"rotation": cyc(3.0, [[0, 6, 0], [3, 0, 0], [0, -6, 0], [3, 0, 0]])},
        "jaw": {"rotation": cyc(3.0, [[2, 0, 0], [6, 0, 0]])},
        "spines": {"scale": cyc(1.5, [[1, 1, 1], [1.02, 1.06, 1.02]])},
        "tail": {"rotation": cyc(3.0, [[0, 6, 0], [0, -6, 0]])}, "tail2": {"rotation": cyc(3.0, [[0, 10, 0], [0, -10, 0]])},
        "tail3": {"rotation": cyc(3.0, [[0, 14, 0], [0, -14, 0]])},
        "tail_fork": {"rotation": cyc(3.0, [[-6, 0, 0], [6, 0, 0]])}}, have)
    A["walk"] = anim(1.8, True, gait(1.8, 24, 14, 8), have)
    A["run"] = anim(0.9, True, merge(gait(0.9, 34, 22, 12), {"head": {"rotation": cyc(0.9, [[10, 0, 0], [12, 0, 0]])}}), have)
    A["bite"] = anim(1.1, False, {
        "neck": {"rotation": [(0, Z), (0.35, [-16, 0, 0]), (0.55, [18, 0, 0]), (0.8, [12, 0, 0]), (1.1, Z)]},
        "head": {"rotation": [(0, Z), (0.35, [-14, 0, 0]), (0.55, [10, 0, 0]), (1.1, Z)]},
        "jaw": {"rotation": [(0, Z), (0.35, [45, 0, 0]), (0.55, [2, 0, 0]), (1.1, Z)]},
        "chest": {"position": [(0, Z), (0.35, [0, 0, 3]), (0.55, [0, -1, -8]), (1.1, Z)]},
        "body": {"position": [(0, Z), (0.35, [0, 0, 2]), (0.55, [0, 0, -5]), (1.1, Z)]}}, have)
    A["whip"] = anim(1.5, False, {
        "body": {"rotation": [(0, Z), (0.45, [0, 18, 0]), (0.75, [0, -24, 0]), (1.5, Z)]},
        "tail": {"rotation": [(0, Z), (0.45, [0, 40, 0]), (0.75, [0, -55, 0]), (1.0, [0, -45, 0]), (1.5, Z)]},
        "tail2": {"rotation": [(0, Z), (0.45, [0, 30, 0]), (0.75, [0, -45, 0]), (1.5, Z)]},
        "tail3": {"rotation": [(0, Z), (0.45, [0, 25, 0]), (0.75, [0, -50, 0]), (1.5, Z)]},
        "tail_fork": {"rotation": [(0, Z), (0.45, [0, 20, 0]), (0.75, [0, -40, 0]), (1.5, Z)]}}, have)
    A["arc"] = anim(2.4, False, {                         # rears its head, spines flare, lightning pours from the jaws
        "spines": {"scale": [(0, [1, 1, 1]), (0.6, [1.1, 1.25, 1.1]), (1.0, [1.15, 1.3, 1.15]), (2.0, [1.1, 1.2, 1.1]), (2.4, [1, 1, 1])]},
        "neck": {"rotation": [(0, Z), (0.6, [-25, 0, 0]), (0.9, [8, 0, 0]), (2.0, [6, 0, 0]), (2.4, Z)]},
        "head": {"rotation": [(0, Z), (0.6, [-20, 0, 0]), (0.9, [6, 0, 0]), (2.0, [4, 0, 0]), (2.4, Z)]},
        "jaw": {"rotation": [(0, Z), (0.6, [20, 0, 0]), (0.9, [50, 0, 0]), (2.0, [48, 0, 0]), (2.4, Z)]},
        "chest": {"rotation": [(0, Z), (0.6, [-10, 0, 0]), (0.9, [4, 0, 0]), (2.4, Z)]}}, have)
    A["discharge"] = anim(2.2, False, {                   # hunkers down, then everything jolts as it discharges
        "body": {"position": [(0, Z), (0.8, [0, -4, 0]), (1.0, [0, 1.5, 0]), (1.15, [0, -1, 0]), (1.3, [0, 1, 0]), (2.2, Z)]},
        "spines": {"scale": [(0, [1, 1, 1]), (0.8, [0.9, 0.85, 0.9]), (1.0, [1.2, 1.4, 1.2]), (1.5, [1.1, 1.2, 1.1]), (2.2, [1, 1, 1])]},
        "head": {"rotation": [(0, Z), (0.8, [16, 0, 0]), (1.0, [-24, 0, 0]), (1.6, [-18, 0, 0]), (2.2, Z)]},
        "jaw": {"rotation": [(0, Z), (1.0, [40, 0, 0]), (1.6, [35, 0, 0]), (2.2, Z)]},
        "tail": {"rotation": [(0, Z), (0.8, [-10, 0, 0]), (1.0, [16, 0, 0]), (2.2, Z)]},
        **{f"{l}_leg": {"rotation": [(0, Z), (0.8, [0, 0, (-12 if l.startswith('left') else 12)]),
                                     (1.0, [0, 0, (10 if l.startswith('left') else -10)]), (2.2, Z)]} for l in LEGS}}, have)
    A["roar"] = anim(2.4, False, {
        "neck": {"rotation": [(0, Z), (0.5, [-30, 0, 0]), (1.8, [-28, 0, 0]), (2.4, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-22, 0, 0]), (1.0, [-20, 6, 0]), (1.4, [-20, -6, 0]), (1.8, [-20, 0, 0]), (2.4, Z)]},
        "jaw": {"rotation": [(0, Z), (0.5, [55, 0, 0]), (1.8, [52, 0, 0]), (2.4, Z)]},
        "chest": {"rotation": [(0, Z), (0.5, [-14, 0, 0]), (1.8, [-12, 0, 0]), (2.4, Z)]},
        "spines": {"scale": [(0, [1, 1, 1]), (0.6, [1.1, 1.25, 1.1]), (1.8, [1.1, 1.25, 1.1]), (2.4, [1, 1, 1])]},
        "left_front_leg": {"rotation": [(0, Z), (0.5, [0, 0, 16]), (1.8, [0, 0, 16]), (2.4, Z)]},
        "right_front_leg": {"rotation": [(0, Z), (0.5, [0, 0, -16]), (1.8, [0, 0, -16]), (2.4, Z)]}}, have)
    A["emerge"] = anim(4.0, False, merge(gait(1.0, 20, 18, 10), {
        "root": {"position": [(0, [0, -60, 0]), (2.8, [0, -2, 0]), (3.2, Z), (4.0, Z)]},
        "neck": {"rotation": [(0, [-30, 0, 0]), (3.0, [-25, 0, 0]), (4.0, Z)]},
        "jaw": {"rotation": [(0, Z), (2.8, [10, 0, 0]), (3.2, [50, 0, 0]), (3.8, [45, 0, 0]), (4.0, Z)]}}), have)
    A["death"] = anim(3.0, "hold", {
        "root": {"rotation": [(0, Z), (1.0, [0, 0, -8]), (2.2, [0, 0, 80]), (3.0, [0, 0, 82])],
                 "position": [(0, Z), (2.2, [0, -6, 0]), (3.0, [0, -7, 0])]},
        "neck": {"rotation": [(0, Z), (1.0, [-20, 0, 0]), (2.4, [10, 20, 0]), (3.0, [12, 22, 0])]},
        "jaw": {"rotation": [(0, Z), (1.0, [45, 0, 0]), (3.0, [30, 0, 0])]},
        "tail": {"rotation": [(0, Z), (2.2, [0, 25, 0]), (3.0, [0, 28, 0])]},
        "tail2": {"rotation": [(0, Z), (2.2, [0, 20, 0]), (3.0, [0, 24, 0])]},
        "left_front_leg": {"rotation": [(0, Z), (2.2, [0, 20, 40]), (3.0, [0, 22, 42])]},
        "left_back_leg": {"rotation": [(0, Z), (2.2, [0, -20, 40]), (3.0, [0, -22, 42])]},
        "right_front_leg": {"rotation": [(0, Z), (2.2, [0, -10, -10]), (3.0, [0, -10, -12])]},
        "right_back_leg": {"rotation": [(0, Z), (2.2, [0, 10, -10]), (3.0, [0, 10, -12])]}}, have)
    save("voltspine", A)
