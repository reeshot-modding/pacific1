"""GeckoLib animations for every titan. Conventions (match Blockbench):
+X rotation tips a bone's top toward the front (arms: -X swings forward), right-side bones mirror Y and Z.
"""
import json, os
from gen_core import ASSETS

Z = [0, 0, 0]


def kf(frames, ease="easeInOutSine"):
    return {("0.0" if t == 0 else f"{t:.4f}".rstrip("0").rstrip(".")): {"vector": v, "easing": ease} for t, v in frames}


def cyc(Tm, vals):
    n = len(vals)
    return [(Tm * i / n, v) for i, v in enumerate(vals)] + [(Tm, vals[0])]


def anim(length, loop, bones, have):
    a = {"animation_length": length, "bones": {}}
    if loop is True: a["loop"] = True
    elif loop == "hold": a["loop"] = "hold_on_last_frame"
    for b, ch in bones.items():
        if b in have:
            a["bones"][b] = {k: kf(v) for k, v in ch.items()}
    return a


def save(name, A):
    os.makedirs(f"{ASSETS}/animations/entity", exist_ok=True)
    with open(f"{ASSETS}/animations/entity/{name}.animation.json", "w") as fh:
        json.dump({"format_version": "1.8.0", "animations": {f"animation.{name}.{k}": v for k, v in A.items()}}, fh)


def leg_cycle(Tm, phase, swing, lift):
    keys = [(0.0, [-swing, 0, 0], [8, 0, 0]), (Tm / 4, [0, 0, 0], [5, 0, 0]),
            (Tm / 2, [swing, 0, 0], [12, 0, 0]), (3 * Tm / 4, [-5, 0, 0], [lift, 0, 0])]
    ks = sorted(((t + phase) % Tm, a, b) for t, a, b in keys)
    if ks[0][0] > 0: ks.insert(0, (0.0, ks[-1][1], ks[-1][2]))
    ks.append((Tm, ks[0][1], ks[0][2]))
    return ([(t, a) for t, a, b in ks], [(t, b) for t, a, b in ks], [(t, [-a[0] - b[0], 0, 0]) for t, a, b in ks])


def hand(side, frames):
    """frames: [(t, curl 0..1)] -> finger/thumb rotations for one hand."""
    out = {}
    for i in range(4):
        out[f"{side}_finger{i}"] = {"rotation": [(t, [75 * c, 0, 0]) for t, c in frames]}
        out[f"{side}_finger{i}_tip"] = {"rotation": [(t, [80 * c, 0, 0]) for t, c in frames]}
    sgn = 1 if side == "left" else -1
    out[f"{side}_thumb"] = {"rotation": [(t, [30 * c, 0, -40 * c * sgn]) for t, c in frames]}
    return out


def merge(*ds):
    out = {}
    for d in ds:
        for k, v in d.items():
            out.setdefault(k, {}).update(v)
    return out


# =============================================================================== mechs
def mech_anims(name, have):
    A = {}
    A["idle"] = anim(4.0, True, merge({
        "torso": {"rotation": cyc(4, [Z, [1.5, 0, 0.5], Z, [1.0, 0, -0.5]])},
        "hips": {"position": cyc(4, [Z, [0, -0.3, 0]])},
        "left_arm": {"rotation": cyc(4, [[0, 0, -2], [3, 0, -4]])}, "right_arm": {"rotation": cyc(4, [[0, 0, 2], [3, 0, 4]])},
        "left_pod": {"rotation": cyc(4, [Z, [-3, 0, 0]])}, "right_pod": {"rotation": cyc(4, [[-3, 0, 0], Z])},
        "left_wing": {"rotation": cyc(4, [Z, [0, -4, 0]])}, "right_wing": {"rotation": cyc(4, [Z, [0, 4, 0]])}},
        hand("left", cyc(4, [0.25, 0.35])), hand("right", cyc(4, [0.3, 0.2]))), have)

    def gait(Tm, swing, lean, arm):
        l1, s1, f1 = leg_cycle(Tm, 0, swing, 55)
        l2, s2, f2 = leg_cycle(Tm, Tm / 2, swing, 55)
        return merge({
            "left_leg": {"rotation": l1}, "left_shin": {"rotation": s1}, "left_foot": {"rotation": f1},
            "right_leg": {"rotation": l2}, "right_shin": {"rotation": s2}, "right_foot": {"rotation": f2},
            "hips": {"position": cyc(Tm, [[-0.7, -1.6, 0], [0, 0.7, 0], [0.7, -1.6, 0], [0, 0.7, 0]]),
                     "rotation": cyc(Tm, [[0, 4, 3], Z, [0, -4, -3], Z])},
            "torso": {"rotation": cyc(Tm, [[lean + 1.5, -6, -1.5], [lean, 0, 0], [lean + 1.5, 6, 1.5], [lean, 0, 0]])},
            "head": {"rotation": cyc(Tm, [[-1, 5, 1], Z, [-1, -5, -1], Z])},
            "left_shoulder": {"rotation": cyc(Tm, [[0, 0, -2], [0, 0, 1], [0, 0, 2], [0, 0, 1]])},
            "right_shoulder": {"rotation": cyc(Tm, [[0, 0, -2], [0, 0, -1], [0, 0, 2], [0, 0, -1]])},
            "left_pod": {"rotation": cyc(Tm, [[-4, 0, 0], [1, 0, 0], [-4, 0, 0], [1, 0, 0]])},
            "right_pod": {"rotation": cyc(Tm, [[-4, 0, 0], [1, 0, 0], [-4, 0, 0], [1, 0, 0]])},
            "left_arm": {"rotation": cyc(Tm, [[arm, 0, -3], [0, 0, -3], [-arm, 0, -3], [0, 0, -3]])},
            "right_arm": {"rotation": cyc(Tm, [[-arm, 0, 3], [0, 0, 3], [arm, 0, 3], [0, 0, 3]])},
            "left_forearm": {"rotation": cyc(Tm, [[-10, 0, 0], [-20, 0, 0]])},
            "right_forearm": {"rotation": cyc(Tm, [[-20, 0, 0], [-10, 0, 0]])},
            "left_wing": {"rotation": cyc(Tm, [[0, -6, 0], [0, -2, 0]])}, "right_wing": {"rotation": cyc(Tm, [[0, 6, 0], [0, 2, 0]])}},
            hand("left", cyc(Tm, [0.5])), hand("right", cyc(Tm, [0.5])))
    A["walk"] = anim(2.4, True, gait(2.4, 26, 2, 18), have)
    A["run"] = anim(1.4, True, gait(1.4, 38, 12, 34), have)
    A["jump"] = anim(1.2, False, merge({
        "hips": {"position": [(0, Z), (0.2, [0, -4, 0]), (0.4, [0, 1, 0]), (1.2, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.2, [-35, 0, 0]), (0.4, [5, 0, 0]), (0.8, [-30, 0, 0]), (1.2, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.2, [-35, 0, 0]), (0.4, [5, 0, 0]), (0.8, [-20, 0, 0]), (1.2, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.2, [60, 0, 0]), (0.4, Z), (0.8, [50, 0, 0]), (1.2, Z)]},
        "right_shin": {"rotation": [(0, Z), (0.2, [60, 0, 0]), (0.4, Z), (0.8, [40, 0, 0]), (1.2, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.4, [20, 0, -25]), (1.2, Z)]}, "right_arm": {"rotation": [(0, Z), (0.4, [20, 0, 25]), (1.2, Z)]},
        "left_wing": {"rotation": [(0, Z), (0.4, [0, -30, 0]), (1.2, Z)]}, "right_wing": {"rotation": [(0, Z), (0.4, [0, 30, 0]), (1.2, Z)]}},
        hand("left", [(0, 0.3), (0.4, 1), (1.2, 0.3)]), hand("right", [(0, 0.3), (0.4, 1), (1.2, 0.3)])), have)
    A["death"] = anim(3.0, "hold", merge({
        "root": {"position": [(0, Z), (1.2, [0, -6, 0]), (2.2, [0, -16, 0]), (3.0, [0, -16, 0])]},
        "left_leg": {"rotation": [(0, Z), (2.2, [-80, 0, -5]), (3.0, [-80, 0, -5])]},
        "left_shin": {"rotation": [(0, Z), (2.2, [100, 0, 0]), (3.0, [100, 0, 0])]},
        "right_leg": {"rotation": [(0, Z), (2.2, [-80, 0, 5]), (3.0, [-80, 0, 5])]},
        "right_shin": {"rotation": [(0, Z), (2.2, [100, 0, 0]), (3.0, [100, 0, 0])]},
        "torso": {"rotation": [(0, Z), (1.0, [-8, 0, 3]), (2.4, [30, 0, -4]), (3.0, [32, 0, -4])]},
        "head": {"rotation": [(0, Z), (2.4, [35, 10, 0]), (3.0, [38, 10, 0])]},
        "left_arm": {"rotation": [(0, Z), (2.4, [10, 0, -6]), (3.0, [12, 0, -6])]},
        "right_arm": {"rotation": [(0, Z), (2.4, [10, 0, 6]), (3.0, [12, 0, 6])]}},
        hand("left", [(0, 0.3), (3.0, 0.0)]), hand("right", [(0, 0.3), (3.0, 0.0)])), have)

    # hanging from airlift cables: limp arms and legs, a slow sway (no walking)
    A["hang"] = anim(4.0, True, merge({
        "torso": {"rotation": cyc(4, [[2, 0, 1.5], [3, 0, -1.5]])},
        "head": {"rotation": cyc(4, [[8, -5, 0], [8, 5, 0]])},
        "left_arm": {"rotation": cyc(4, [[6, 0, -9], [10, 0, -12]])}, "right_arm": {"rotation": cyc(4, [[10, 0, 12], [6, 0, 9]])},
        "left_forearm": {"rotation": cyc(4, [[-14, 0, 0], [-18, 0, 0]])}, "right_forearm": {"rotation": cyc(4, [[-18, 0, 0], [-14, 0, 0]])},
        "left_leg": {"rotation": cyc(4, [[8, 0, -3], [12, 0, -4]])}, "right_leg": {"rotation": cyc(4, [[12, 0, 4], [8, 0, 3]])},
        "left_shin": {"rotation": cyc(4, [[16, 0, 0], [20, 0, 0]])}, "right_shin": {"rotation": cyc(4, [[20, 0, 0], [16, 0, 0]])},
        "left_foot": {"rotation": cyc(4, [[22, 0, 0], [26, 0, 0]])}, "right_foot": {"rotation": cyc(4, [[26, 0, 0], [22, 0, 0]])},
        "left_wing": {"rotation": cyc(4, [[0, -10, 0], [0, -14, 0]])}, "right_wing": {"rotation": cyc(4, [[0, 10, 0], [0, 14, 0]])}},
        hand("left", cyc(4, [0.15])), hand("right", cyc(4, [0.15]))), have)
    # dodges: a thruster-assisted side step or back step
    def dodge(sgn_x, back):
        P = lambda v: [(0, Z), (0.1, v), (0.38, [c * 0.6 for c in v]), (0.6, Z)]
        if back:
            body = {"torso": {"rotation": P([14, 0, 0])}, "hips": {"position": P([0, -2.5, 0])},
                    "left_leg": {"rotation": P([28, 0, -4])}, "right_leg": {"rotation": P([-14, 0, 4])},
                    "left_shin": {"rotation": P([30, 0, 0])}, "right_shin": {"rotation": P([20, 0, 0])},
                    "left_arm": {"rotation": P([-25, 0, -15])}, "right_arm": {"rotation": P([-25, 0, 15])}}
        else:
            body = {"torso": {"rotation": P([0, 0, 13 * sgn_x])}, "hips": {"position": P([0, -2.5, 0]), "rotation": P([0, 0, 6 * sgn_x])},
                    "left_leg": {"rotation": P([-18, 0, -14 if sgn_x > 0 else 20])}, "right_leg": {"rotation": P([-18, 0, 20 if sgn_x > 0 else -14])},
                    "left_shin": {"rotation": P([34 if sgn_x > 0 else 12, 0, 0])}, "right_shin": {"rotation": P([12 if sgn_x > 0 else 34, 0, 0])},
                    "left_arm": {"rotation": P([0, 0, -30 if sgn_x > 0 else -8])}, "right_arm": {"rotation": P([0, 0, 8 if sgn_x > 0 else 30])}}
        return anim(0.6, False, merge(body, hand("left", [(0, 0.3), (0.1, 1), (0.6, 0.3)]), hand("right", [(0, 0.3), (0.1, 1), (0.6, 0.3)])), have)
    A["dodge_left"] = dodge(1, False)
    A["dodge_right"] = dodge(-1, False)
    A["dodge_back"] = dodge(0, True)

    # ------------------------------------------------------------------ v0.9 melee, guard, grab and reactions
    def fist(side, t0, t1, end, rest=0.35):
        return hand(side, [(0, rest), (t0, 1), (t1, 1), (end, rest)])

    A["combo1"] = anim(0.7, False, merge({                       # left jab
        "left_arm": {"rotation": [(0, Z), (0.15, [15, 0, -12]), (0.35, [-92, -8, 4]), (0.45, [-88, -6, 4]), (0.7, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.15, [-75, 0, 0]), (0.35, [-8, 0, 0]), (0.45, [-12, 0, 0]), (0.7, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.15, [-30, 0, 10]), (0.45, [-25, 0, 8]), (0.7, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.15, [-85, 0, 0]), (0.45, [-80, 0, 0]), (0.7, Z)]},
        "torso": {"rotation": [(0, Z), (0.15, [2, -14, 0]), (0.35, [6, 18, 0]), (0.45, [5, 14, 0]), (0.7, Z)]},
        "head": {"rotation": [(0, Z), (0.15, [0, 10, 0]), (0.35, [-2, -14, 0]), (0.7, Z)]},
        "hips": {"rotation": [(0, Z), (0.35, [0, 6, 0]), (0.7, Z)], "position": [(0, Z), (0.35, [0, -1.2, -1]), (0.7, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.35, [-12, 0, 0]), (0.7, Z)]}, "left_shin": {"rotation": [(0, Z), (0.35, [10, 0, 0]), (0.7, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.35, [8, 0, 0]), (0.7, Z)]}, "right_shin": {"rotation": [(0, Z), (0.35, [8, 0, 0]), (0.7, Z)]}},
        fist("left", 0.1, 0.5, 0.7), fist("right", 0.15, 0.55, 0.7)), have)
    A["combo2"] = anim(0.75, False, merge({                      # right cross, the whole body turning into it
        "right_arm": {"rotation": [(0, Z), (0.15, [18, 0, 12]), (0.35, [-95, 10, -4]), (0.47, [-90, 8, -4]), (0.75, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.15, [-80, 0, 0]), (0.35, [-6, 0, 0]), (0.47, [-10, 0, 0]), (0.75, Z)]},
        "left_arm": {"rotation": [(0, [-40, 0, -6]), (0.15, [-35, 0, -12]), (0.47, [-30, 0, -10]), (0.75, Z)]},
        "left_forearm": {"rotation": [(0, [-30, 0, 0]), (0.15, [-90, 0, 0]), (0.47, [-85, 0, 0]), (0.75, Z)]},
        "torso": {"rotation": [(0, [6, 14, 0]), (0.15, [3, 18, 0]), (0.35, [8, -22, 0]), (0.47, [7, -18, 0]), (0.75, Z)]},
        "head": {"rotation": [(0, Z), (0.15, [0, -10, 0]), (0.35, [-2, 16, 0]), (0.75, Z)]},
        "hips": {"rotation": [(0, Z), (0.35, [0, -8, 0]), (0.75, Z)], "position": [(0, Z), (0.35, [0, -1.6, -1.2]), (0.75, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.35, [-10, 0, 0]), (0.75, Z)]}, "right_shin": {"rotation": [(0, Z), (0.35, [12, 0, 0]), (0.75, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.35, [10, 0, 0]), (0.75, Z)]}},
        fist("right", 0.1, 0.55, 0.75), fist("left", 0.05, 0.6, 0.75)), have)
    A["combo3"] = anim(1.2, False, merge({                       # rising uppercut finisher
        "right_arm": {"rotation": [(0, Z), (0.4, [32, 0, 12]), (0.65, [-165, 8, -6]), (0.85, [-158, 6, -6]), (1.2, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.4, [-100, 0, 0]), (0.65, [-30, 0, 0]), (0.85, [-38, 0, 0]), (1.2, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.4, [-45, 0, -12]), (0.85, [-40, 0, -10]), (1.2, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.4, [-95, 0, 0]), (0.85, [-90, 0, 0]), (1.2, Z)]},
        "torso": {"rotation": [(0, Z), (0.4, [16, -24, 0]), (0.65, [-16, 20, 0]), (0.85, [-12, 16, 0]), (1.2, Z)]},
        "head": {"rotation": [(0, Z), (0.4, [6, 14, 0]), (0.65, [-18, -8, 0]), (1.2, Z)]},
        "hips": {"position": [(0, Z), (0.4, [0, -3.2, 0]), (0.65, [0, 1.2, -1.8]), (0.85, [0, 0.6, -1.5]), (1.2, Z)],
                 "rotation": [(0, Z), (0.4, [0, -8, 0]), (0.65, [0, 10, 0]), (1.2, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.4, [-26, 0, -3]), (0.65, [-14, 0, -3]), (1.2, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.4, [38, 0, 0]), (0.65, [12, 0, 0]), (1.2, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.4, [-8, 0, 3]), (0.65, [14, 0, 3]), (1.2, Z)]},
        "right_shin": {"rotation": [(0, Z), (0.4, [30, 0, 0]), (0.65, [6, 0, 0]), (1.2, Z)]},
        "left_pod": {"rotation": [(0, Z), (0.65, [-8, 0, 0]), (1.2, Z)]}, "right_pod": {"rotation": [(0, Z), (0.65, [-8, 0, 0]), (1.2, Z)]}},
        fist("right", 0.2, 0.95, 1.2), fist("left", 0.2, 0.95, 1.2)), have)

    guard = {"left_arm": [-32, 0, 30], "right_arm": [-32, 0, -30], "left_forearm": [-122, 0, 0], "right_forearm": [-122, 0, 0],
             "torso": [8, 0, 0], "head": [12, 0, 0]}
    breathe = lambda v, d: cyc(1.2, [v, [v[0] + d, v[1], v[2]]])
    A["block"] = anim(1.2, True, merge({b: {"rotation": breathe(v, 1.5 if "arm" in b else 0.8)} for b, v in guard.items()},
                                       hand("left", cyc(1.2, [1.0])), hand("right", cyc(1.2, [1.0]))), have)
    A["block_end"] = anim(0.3, False, merge({b: {"rotation": [(0, v), (0.3, Z)]} for b, v in guard.items()},
                                            hand("left", [(0, 1), (0.3, 0.35)]), hand("right", [(0, 1), (0.3, 0.35)])), have)

    # clinch: the left hand grips the kaiju high, the right fist is cocked back ready to hammer it
    holdp = {"left_arm": [-95, 0, -6], "right_arm": [28, 0, 20], "left_forearm": [-20, 0, 0], "right_forearm": [-112, 0, 0],
             "torso": [-4, 12, 0], "head": [-6, -8, 0]}
    def jitter(v, amp):
        return [(0, v), (0.4, [v[0] + amp, v[1], v[2] + amp * 0.5]), (0.8, [v[0] - amp * 0.5, v[1], v[2] - amp * 0.5]),
                (1.2, [v[0] + amp * 0.7, v[1], v[2]]), (1.6, v)]
    A["hold"] = anim(1.6, True, merge({b: {"rotation": jitter(v, 2.0 if "arm" in b else 1.0)} for b, v in holdp.items()},
                                      hand("left", cyc(1.6, [0.95])), hand("right", cyc(1.6, [0.95]))), have)
    A["grab"] = anim(0.6, False, merge({
        "left_arm": {"rotation": [(0, Z), (0.25, [-85, 0, -30]), (0.38, [-84, 0, -18]), (0.6, holdp["left_arm"])]},
        "right_arm": {"rotation": [(0, Z), (0.25, [-85, 0, 30]), (0.38, [-84, 0, 18]), (0.6, holdp["right_arm"])]},
        "left_forearm": {"rotation": [(0, Z), (0.25, [-10, 0, 0]), (0.6, holdp["left_forearm"])]},
        "right_forearm": {"rotation": [(0, Z), (0.25, [-10, 0, 0]), (0.6, holdp["right_forearm"])]},
        "torso": {"rotation": [(0, Z), (0.25, [14, 0, 0]), (0.38, [10, 0, 0]), (0.6, holdp["torso"])]},
        "hips": {"position": [(0, Z), (0.25, [0, -2.5, -1]), (0.6, [0, -1.6, 0])]}},
        hand("left", [(0, 0.35), (0.2, 0.0), (0.36, 1.0), (0.6, 0.95)]), hand("right", [(0, 0.35), (0.2, 0.0), (0.36, 1.0), (0.6, 0.95)])), have)
    A["throw"] = anim(0.8, False, merge({
        "left_arm": {"rotation": [(0, holdp["left_arm"]), (0.25, [-125, -20, -10]), (0.45, [-55, 15, -5]), (0.8, Z)]},
        "right_arm": {"rotation": [(0, holdp["right_arm"]), (0.25, [-125, 20, 10]), (0.45, [-55, -15, 5]), (0.8, Z)]},
        "left_forearm": {"rotation": [(0, holdp["left_forearm"]), (0.25, [-50, 0, 0]), (0.45, [-5, 0, 0]), (0.8, Z)]},
        "right_forearm": {"rotation": [(0, holdp["right_forearm"]), (0.25, [-50, 0, 0]), (0.45, [-5, 0, 0]), (0.8, Z)]},
        "torso": {"rotation": [(0, holdp["torso"]), (0.25, [-16, -18, 0]), (0.45, [24, 14, 0]), (0.6, [18, 10, 0]), (0.8, Z)]},
        "hips": {"position": [(0, [0, -1.6, 0]), (0.25, [0, -2.2, 1]), (0.45, [0, -3.2, -1.8]), (0.8, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.25, [4, 0, 0]), (0.45, [-24, 0, 0]), (0.8, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.45, [28, 0, 0]), (0.8, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.45, [16, 0, 0]), (0.8, Z)]}},
        hand("left", [(0, 0.95), (0.4, 1.0), (0.47, 0.0), (0.8, 0.35)]), hand("right", [(0, 0.95), (0.4, 1.0), (0.47, 0.0), (0.8, 0.35)])), have)
    A["slam_held"] = anim(1.0, False, merge({
        "left_arm": {"rotation": [(0, holdp["left_arm"]), (0.3, [-168, 0, -12]), (0.55, [-45, 0, -10]), (0.75, [-42, 0, -10]), (1.0, Z)]},
        "right_arm": {"rotation": [(0, holdp["right_arm"]), (0.3, [-168, 0, 12]), (0.55, [-45, 0, 10]), (0.75, [-42, 0, 10]), (1.0, Z)]},
        "left_forearm": {"rotation": [(0, holdp["left_forearm"]), (0.3, [-20, 0, 0]), (0.55, [-5, 0, 0]), (1.0, Z)]},
        "right_forearm": {"rotation": [(0, holdp["right_forearm"]), (0.3, [-20, 0, 0]), (0.55, [-5, 0, 0]), (1.0, Z)]},
        "torso": {"rotation": [(0, holdp["torso"]), (0.3, [-16, 0, 0]), (0.55, [34, 0, 0]), (0.75, [30, 0, 0]), (1.0, Z)]},
        "head": {"rotation": [(0, Z), (0.3, [-20, 0, 0]), (0.55, [20, 0, 0]), (1.0, Z)]},
        "hips": {"position": [(0, [0, -1.6, 0]), (0.3, [0, 1.2, 0]), (0.55, [0, -4.8, -1]), (0.75, [0, -4.2, -1]), (1.0, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.55, [-30, 0, -5]), (1.0, Z)]}, "right_leg": {"rotation": [(0, Z), (0.55, [-22, 0, 5]), (1.0, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.55, [45, 0, 0]), (1.0, Z)]}, "right_shin": {"rotation": [(0, Z), (0.55, [38, 0, 0]), (1.0, Z)]}},
        hand("left", [(0, 0.95), (0.55, 1.0), (0.6, 0.1), (1.0, 0.35)]), hand("right", [(0, 0.95), (0.55, 1.0), (0.6, 0.1), (1.0, 0.35)])), have)
    for side, sg in (("left", 1), ("right", -1)):                # clinch: one fist hammers while the other holds on
        hp = holdp[f"{side}_arm"]
        A[f"clinch_punch_{side[0]}"] = anim(0.35, False, merge({
            f"{side}_arm": {"rotation": [(0, hp), (0.1, [12, 0, -22 * sg]), (0.2, [-92, -10 * sg, 2 * sg]), (0.35, hp)]},
            f"{side}_forearm": {"rotation": [(0, [-12, 0, 0]), (0.1, [-95, 0, 0]), (0.2, [-4, 0, 0]), (0.35, [-12, 0, 0])]},
            "torso": {"rotation": [(0, [-8, 0, 0]), (0.1, [-6, -14 * sg, 0]), (0.2, [4, 16 * sg, 0]), (0.35, [-8, 0, 0])]}},
            hand(side, [(0, 0.95), (0.08, 1.0), (0.35, 1.0)])), have)
    A["counter_grab"] = anim(1.0, False, merge({                # catch the lunge by the throat, knee it, settle into the clinch
        "left_arm": {"rotation": [(0, Z), (0.15, [-112, 0, -4]), (0.3, [-95, 0, -6]), (0.55, [-72, 0, -6]), (0.75, [-92, 0, -6]), (1.0, holdp["left_arm"])]},
        "left_forearm": {"rotation": [(0, Z), (0.15, [-4, 0, 0]), (0.3, [-18, 0, 0]), (1.0, holdp["left_forearm"])]},
        "right_arm": {"rotation": [(0, Z), (0.15, [32, 0, 22]), (0.55, [20, 0, 18]), (1.0, holdp["right_arm"])]},
        "right_forearm": {"rotation": [(0, Z), (0.15, [-115, 0, 0]), (1.0, holdp["right_forearm"])]},
        "torso": {"rotation": [(0, Z), (0.15, [6, 14, 0]), (0.3, [-6, 10, 0]), (0.55, [12, 0, 0]), (0.75, [-4, 12, 0]), (1.0, holdp["torso"])]},
        "head": {"rotation": [(0, Z), (0.15, [4, -10, 0]), (0.55, [10, 0, 0]), (1.0, holdp["head"])]},
        "hips": {"position": [(0, Z), (0.15, [0, -2, -1.5]), (0.3, [0, -1.5, 1]), (0.55, [0, 0.5, -1]), (1.0, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.35, [-8, 0, 0]), (0.55, [-72, 0, 0]), (0.75, [-14, 0, 0]), (1.0, Z)]},
        "right_shin": {"rotation": [(0, Z), (0.35, [20, 0, 0]), (0.55, [95, 0, 0]), (0.75, [25, 0, 0]), (1.0, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.55, [8, 0, 0]), (1.0, Z)]}},
        hand("left", [(0, 0.35), (0.1, 0.0), (0.18, 1.0), (1.0, 0.95)]), hand("right", [(0, 0.35), (0.15, 1.0), (1.0, 1.0)])), have)
    for side, sg in (("left", 1), ("right", -1)):                # seized: yanked, struggling, the arm rips away at 0.8 s
        other = "right" if side == "left" else "left"
        A[f"arm_torn_{side[0]}"] = anim(1.4, False, merge({
            f"{side}_arm": {"rotation": [(0, Z), (0.15, [-100, 0, -25 * sg]), (0.5, [-95, 0, -32 * sg]), (0.78, [-104, 0, -36 * sg])]},
            f"{side}_forearm": {"rotation": [(0, Z), (0.15, [0, 0, 0])]},
            f"{other}_arm": {"rotation": [(0, Z), (0.15, [-20, 0, 14 * sg]), (0.4, [-80, 30 * sg, 25 * sg]), (0.6, [-76, 26 * sg, 22 * sg]),
                                          (0.8, [12, 0, 28 * sg]), (1.1, [4, 0, 12 * sg]), (1.4, Z)]},
            f"{other}_forearm": {"rotation": [(0, Z), (0.4, [-60, 0, 0]), (0.8, [-10, 0, 0]), (1.4, Z)]},
            "torso": {"rotation": [(0, Z), (0.15, [22, 18 * sg, 6 * sg]), (0.4, [-4, -14 * sg, -4 * sg]), (0.6, [6, 10 * sg, 4 * sg]),
                                   (0.8, [-22, -26 * sg, -10 * sg]), (1.1, [-8, -8 * sg, -4 * sg]), (1.4, Z)]},
            "head": {"rotation": [(0, Z), (0.15, [14, 10 * sg, 0]), (0.8, [-22, -16 * sg, 0]), (1.4, Z)]},
            "hips": {"position": [(0, Z), (0.15, [0, -1.5, -3]), (0.6, [0, -2, -2]), (0.8, [0, -2.5, 3.5]), (1.1, [0, -1, 1.5]), (1.4, Z)]},
            "left_leg": {"rotation": [(0, Z), (0.15, [-16, 0, 0]), (0.8, [14, 0, 0]), (1.4, Z)]},
            "right_leg": {"rotation": [(0, Z), (0.15, [12, 0, 0]), (0.8, [-10, 0, 0]), (1.4, Z)]},
            "left_shin": {"rotation": [(0, Z), (0.15, [20, 0, 0]), (0.8, [12, 0, 0]), (1.4, Z)]}},
            hand(side, [(0, 0.35), (0.15, 0.0)]), hand(other, [(0, 0.35), (0.4, 1.0), (0.8, 0.0), (1.4, 0.35)])), have)
    A["finisher"] = anim(3.0, False, merge({                     # v0.13: seize the head, wrench it back, drive a fist through the chest
        "left_arm": {"rotation": [(0, Z), (0.35, [-115, 0, -10]), (0.6, [-105, 0, -12]), (1.2, [-140, 0, -14]), (2.4, [-135, 0, -12]), (3.0, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.35, [-10, 0, 0]), (1.2, [-30, 0, 0]), (2.4, [-25, 0, 0]), (3.0, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.35, [-115, 0, 10]), (0.6, [-105, 0, 12]), (1.2, [-120, 0, 12]), (1.45, [40, 0, 24]),
                                   (1.7, [-92, 0, 4]), (2.2, [-90, 0, 4]), (2.45, [-20, 0, 18]), (3.0, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.35, [-10, 0, 0]), (1.2, [-20, 0, 0]), (1.45, [-115, 0, 0]), (1.7, [-4, 0, 0]),
                                       (2.2, [-6, 0, 0]), (2.45, [-60, 0, 0]), (3.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.35, [6, 0, 0]), (1.2, [-10, -14, 0]), (1.45, [-4, -26, 0]), (1.7, [14, 22, 0]),
                               (2.2, [12, 18, 0]), (2.45, [-6, -10, 0]), (3.0, Z)]},
        "head": {"rotation": [(0, Z), (1.2, [-8, 10, 0]), (1.7, [8, -10, 0]), (3.0, Z)]},
        "hips": {"position": [(0, Z), (0.35, [0, -1, -3]), (1.2, [0, -1.5, 2]), (1.7, [0, -2.5, -4]), (2.45, [0, -1, 2]), (3.0, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.35, [-30, 0, 0]), (1.7, [-36, 0, 0]), (3.0, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.35, [24, 0, 0]), (1.7, [30, 0, 0]), (3.0, Z)]},
        "right_leg": {"rotation": [(0, Z), (1.7, [18, 0, 0]), (3.0, Z)]}},
        hand("left", [(0, 0.35), (0.3, 0.0), (0.45, 1.0), (2.4, 1.0), (2.7, 0.35)]),
        hand("right", [(0, 0.35), (0.3, 0.0), (0.45, 1.0), (1.3, 1.0), (1.5, 1.0), (2.45, 0.4), (3.0, 0.35)])), have)
    A["hit_react"] = anim(0.6, False, merge({
        "torso": {"rotation": [(0, Z), (0.08, [-14, 10, 5]), (0.25, [-6, 4, 2]), (0.6, Z)]},
        "head": {"rotation": [(0, Z), (0.08, [-18, 14, 0]), (0.3, [-6, 4, 0]), (0.6, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.08, [12, 0, -20]), (0.3, [4, 0, -8]), (0.6, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.08, [12, 0, 20]), (0.3, [4, 0, 8]), (0.6, Z)]},
        "hips": {"position": [(0, Z), (0.08, [0, -1.8, 1.8]), (0.3, [0, -0.8, 0.8]), (0.6, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.1, [10, 0, 0]), (0.6, Z)]}, "left_shin": {"rotation": [(0, Z), (0.1, [14, 0, 0]), (0.6, Z)]}},
        hand("left", [(0, 0.35), (0.08, 0.0), (0.6, 0.35)]), hand("right", [(0, 0.35), (0.08, 0.0), (0.6, 0.35)])), have)
    A["pinned"] = anim(0.9, True, merge({
        "torso": {"rotation": cyc(0.9, [[6, 12, 3], [8, -4, 0], [6, -12, -3], [8, 4, 0]])},
        "head": {"rotation": cyc(0.9, [[8, -10, 0], [10, 0, 0], [8, 10, 0], [10, 0, 0]])},
        "left_arm": {"rotation": cyc(0.9, [[-72, 0, -26], [-66, 0, -14], [-74, 0, -22], [-64, 0, -12]])},
        "right_arm": {"rotation": cyc(0.9, [[-64, 0, 12], [-74, 0, 22], [-66, 0, 14], [-72, 0, 26]])},
        "left_forearm": {"rotation": cyc(0.9, [[-50, 0, 0], [-30, 0, 0]])}, "right_forearm": {"rotation": cyc(0.9, [[-30, 0, 0], [-50, 0, 0]])},
        "hips": {"position": cyc(0.9, [[0, -2.2, 0.6], [0, -1.8, 0.3]])},
        "left_leg": {"rotation": cyc(0.9, [[-14, 0, -4], [-10, 0, -4]])}, "right_leg": {"rotation": cyc(0.9, [[10, 0, 4], [14, 0, 4]])},
        "left_shin": {"rotation": cyc(0.9, [[20, 0, 0]])}, "right_shin": {"rotation": cyc(0.9, [[12, 0, 0]])}},
        hand("left", cyc(0.9, [1.0])), hand("right", cyc(0.9, [1.0]))), have)
    # critical damage: the right leg drags, the body lists to the right, the right arm hangs
    Tl = 3.0
    l1, s1, f1 = leg_cycle(Tl, 0, 24, 50)
    A["limp"] = anim(Tl, True, merge({
        "left_leg": {"rotation": l1}, "left_shin": {"rotation": s1}, "left_foot": {"rotation": f1},
        "right_leg": {"rotation": cyc(Tl, [[10, 0, 4], [4, 0, 4], [-10, 0, 4], [2, 0, 4]])},
        "right_shin": {"rotation": cyc(Tl, [[6, 0, 0], [8, 0, 0], [10, 0, 0], [6, 0, 0]])},
        "right_foot": {"rotation": cyc(Tl, [[-14, 0, 0], [-10, 0, 0], [0, 0, 0], [-10, 0, 0]])},
        "hips": {"position": cyc(Tl, [[0.8, -1.4, 0], [0, 0.4, 0], [-1.0, -2.8, 0], [0, -0.6, 0]]),
                 "rotation": cyc(Tl, [[0, 3, 2], [0, 0, 0], [0, -3, -5], [0, 0, -2]])},
        "torso": {"rotation": cyc(Tl, [[5, -4, -3], [4, 0, -4], [7, 4, -7], [4, 0, -4]])},
        "head": {"rotation": cyc(Tl, [[4, 4, 3], [2, 0, 3], [6, -4, 5], [2, 0, 3]])},
        "left_arm": {"rotation": cyc(Tl, [[16, 0, -5], [0, 0, -5], [-16, 0, -5], [0, 0, -5]])},
        "right_arm": {"rotation": cyc(Tl, [[8, 0, 9], [9, 0, 10]])}, "right_forearm": {"rotation": cyc(Tl, [[-6, 0, 0]])},
        "left_forearm": {"rotation": cyc(Tl, [[-14, 0, 0], [-22, 0, 0]])}},
        hand("left", cyc(Tl, [0.5])), hand("right", cyc(Tl, [0.15]))), have)

    fistL = lambda t0, t1, end: hand("left", [(0, 0.3), (t0, 1), (t1, 1), (end, 0.3)])
    fistR = lambda t0, t1, end: hand("right", [(0, 0.3), (t0, 1), (t1, 1), (end, 0.3)])
    W = {
        "punch": (1.0, merge({
            "left_arm": {"rotation": [(0, Z), (0.3, [25, 0, -12]), (0.45, [-95, 0, 0]), (0.7, [-90, 0, 0]), (1.0, Z)]},
            "left_forearm": {"rotation": [(0, Z), (0.3, [-70, 0, 0]), (0.45, Z), (1.0, Z)]},
            "torso": {"rotation": [(0, Z), (0.3, [0, -18, 0]), (0.45, [6, 16, 0]), (0.7, [4, 12, 0]), (1.0, Z)]},
            "hips": {"position": [(0, Z), (0.45, [0, -1.5, 0]), (1.0, Z)]}}, fistL(0.2, 0.8, 1.0))),
        "cannon": (1.25, merge({
            "right_arm": {"rotation": [(0, Z), (0.3, [-88, 0, 0]), (0.7, [-90, 0, 0]), (0.78, [-74, 0, 0]), (1.0, [-86, 0, 0]), (1.25, Z)]},
            "right_cannon": {"position": [(0, Z), (0.7, Z), (0.78, [0, 0, 3]), (1.0, Z)]},
            "torso": {"rotation": [(0, Z), (0.3, [0, 12, 0]), (0.78, [-4, 14, 0]), (1.25, Z)]}}, fistR(0.2, 1.0, 1.25))),
        "blade": (1.5, merge({
            "left_blade": {"scale": [(0, [1, 0.05, 1]), (0.25, [1, 1, 1]), (1.2, [1, 1, 1]), (1.5, [1, 0.05, 1])]},
            "left_arm": {"rotation": [(0, Z), (0.35, [-90, 70, 0]), (0.6, [-90, -55, 0]), (0.9, [-80, -60, 0]), (1.5, Z)]},
            "left_forearm": {"rotation": [(0, Z), (0.35, [-25, 0, 0]), (0.6, Z), (1.5, Z)]},
            "torso": {"rotation": [(0, Z), (0.35, [0, 22, 0]), (0.6, [6, -28, 0]), (0.9, [4, -25, 0]), (1.5, Z)]},
            "hips": {"rotation": [(0, Z), (0.35, [0, 8, 0]), (0.6, [0, -10, 0]), (1.5, Z)]}}, fistL(0.2, 1.2, 1.5))),
        "missiles": (2.0, {
            "left_pod": {"rotation": [(0, Z), (0.35, [40, 0, 0]), (1.7, [40, 0, 0]), (2.0, Z)]},
            "right_pod": {"rotation": [(0, Z), (0.35, [40, 0, 0]), (1.7, [40, 0, 0]), (2.0, Z)]},
            "torso": {"rotation": [(0, Z), (0.35, [-5, 0, 0]), (0.6, [-3, 0, 0]), (0.8, [-5, 0, 0]), (1.0, [-3, 0, 0]),
                                   (1.2, [-5, 0, 0]), (1.4, [-3, 0, 0]), (1.7, [-4, 0, 0]), (2.0, Z)]}}),
        "stomp": (1.5, {
            "left_leg": {"rotation": [(0, Z), (0.5, [-65, 0, 0]), (0.75, Z), (1.5, Z)]},
            "left_shin": {"rotation": [(0, Z), (0.5, [75, 0, 0]), (0.75, Z), (1.5, Z)]},
            "left_foot": {"rotation": [(0, Z), (0.5, [-10, 0, 0]), (0.75, Z), (1.5, Z)]},
            "right_leg": {"rotation": [(0, Z), (0.5, [5, 0, 0]), (0.75, [-10, 0, 0]), (1.5, Z)]},
            "right_shin": {"rotation": [(0, Z), (0.5, [10, 0, 0]), (0.75, [25, 0, 0]), (1.5, Z)]},
            "hips": {"position": [(0, Z), (0.5, [0, 2, 0]), (0.75, [0, -3, 0]), (1.5, Z)]},
            "torso": {"rotation": [(0, Z), (0.5, [-6, 0, 0]), (0.75, [12, 0, 0]), (1.5, Z)]},
            "left_arm": {"rotation": [(0, Z), (0.5, [0, 0, -30]), (0.75, [-20, 0, -10]), (1.5, Z)]},
            "right_arm": {"rotation": [(0, Z), (0.5, [0, 0, 30]), (0.75, [-20, 0, 10]), (1.5, Z)]}}),
        "slam": (1.6, merge({
            "left_arm": {"rotation": [(0, Z), (0.5, [-165, 0, -8]), (0.75, [-40, 0, 0]), (1.1, [-35, 0, 0]), (1.6, Z)]},
            "right_arm": {"rotation": [(0, Z), (0.5, [-165, 0, 8]), (0.75, [-40, 0, 0]), (1.1, [-35, 0, 0]), (1.6, Z)]},
            "left_forearm": {"rotation": [(0, Z), (0.5, [-25, 0, 0]), (0.75, Z), (1.6, Z)]},
            "right_forearm": {"rotation": [(0, Z), (0.5, [-25, 0, 0]), (0.75, Z), (1.6, Z)]},
            "torso": {"rotation": [(0, Z), (0.5, [-12, 0, 0]), (0.75, [28, 0, 0]), (1.1, [25, 0, 0]), (1.6, Z)]},
            "hips": {"position": [(0, Z), (0.5, [0, 1.5, 0]), (0.75, [0, -4, 0]), (1.6, Z)]}},
            fistL(0.3, 1.2, 1.6), fistR(0.3, 1.2, 1.6))),
        "flak": (2.0, {
            "left_pod": {"rotation": [(0, Z)] + [(0.3 + i * 0.1, [-9 if i % 2 == 0 else -2, 0, 0]) for i in range(14)] + [(2.0, Z)]},
            "right_pod": {"rotation": [(0, Z)] + [(0.3 + i * 0.1, [-2 if i % 2 == 0 else -9, 0, 0]) for i in range(14)] + [(2.0, Z)]},
            "torso": {"rotation": [(0, Z), (0.3, [-3, 0, 0]), (1.7, [-3, 0, 0]), (2.0, Z)]}}),
        "fortify": (1.5, merge({
            "left_arm": {"rotation": [(0, Z), (0.35, [-80, -40, 0]), (1.2, [-80, -40, 0]), (1.5, Z)]},
            "right_arm": {"rotation": [(0, Z), (0.35, [-80, 40, 0]), (1.2, [-80, 40, 0]), (1.5, Z)]},
            "left_forearm": {"rotation": [(0, Z), (0.35, [-60, 0, 0]), (1.2, [-60, 0, 0]), (1.5, Z)]},
            "right_forearm": {"rotation": [(0, Z), (0.35, [-60, 0, 0]), (1.2, [-60, 0, 0]), (1.5, Z)]},
            "torso": {"rotation": [(0, Z), (0.35, [10, 0, 0]), (1.2, [10, 0, 0]), (1.5, Z)]},
            "hips": {"position": [(0, Z), (0.35, [0, -2, 0]), (1.2, [0, -2, 0]), (1.5, Z)]}},
            fistL(0.3, 1.2, 1.5), fistR(0.3, 1.2, 1.5))),
        "dual": (1.4, merge({
            "left_blade": {"scale": [(0, [1, 0.05, 1]), (0.2, [1, 1, 1]), (1.1, [1, 1, 1]), (1.4, [1, 0.05, 1])]},
            "right_blade": {"scale": [(0, [1, 0.05, 1]), (0.2, [1, 1, 1]), (1.1, [1, 1, 1]), (1.4, [1, 0.05, 1])]},
            "left_arm": {"rotation": [(0, Z), (0.35, [-90, 70, 0]), (0.55, [-90, -45, 0]), (0.85, [-85, -50, 0]), (1.4, Z)]},
            "right_arm": {"rotation": [(0, Z), (0.35, [-90, -70, 0]), (0.55, [-90, 45, 0]), (0.85, [-85, 50, 0]), (1.4, Z)]},
            "torso": {"rotation": [(0, Z), (0.35, [-6, 0, 0]), (0.55, [10, 0, 0]), (1.4, Z)]},
            "hips": {"position": [(0, Z), (0.55, [0, -2, 0]), (1.4, Z)]}}, fistL(0.2, 1.1, 1.4), fistR(0.2, 1.1, 1.4))),
        "dash": (1.0, {
            "torso": {"rotation": [(0, Z), (0.15, [30, 0, 0]), (0.7, [28, 0, 0]), (1.0, Z)]},
            "left_arm": {"rotation": [(0, Z), (0.15, [45, 0, -12]), (0.7, [45, 0, -12]), (1.0, Z)]},
            "right_arm": {"rotation": [(0, Z), (0.15, [45, 0, 12]), (0.7, [45, 0, 12]), (1.0, Z)]},
            "left_leg": {"rotation": [(0, Z), (0.15, [-40, 0, 0]), (0.7, [-40, 0, 0]), (1.0, Z)]},
            "right_leg": {"rotation": [(0, Z), (0.15, [30, 0, 0]), (0.7, [30, 0, 0]), (1.0, Z)]},
            "left_wing": {"rotation": [(0, Z), (0.15, [0, -25, 0]), (0.7, [0, -25, 0]), (1.0, Z)]},
            "right_wing": {"rotation": [(0, Z), (0.15, [0, 25, 0]), (0.7, [0, 25, 0]), (1.0, Z)]}}),
        "beam": (1.6, merge({
            "right_arm": {"rotation": [(0, Z), (0.25, [-90, 0, 0])] + [(0.3 + i * 0.15, [-84 if i % 2 == 0 else -90, 0, 0]) for i in range(7)] + [(1.6, Z)]},
            "torso": {"rotation": [(0, Z), (0.25, [0, 14, 0]), (1.35, [0, 14, 0]), (1.6, Z)]}}, fistR(0.2, 1.4, 1.6))),
        "leap": (3.0, {
            "hips": {"position": [(0, Z), (0.3, [0, -5, 0]), (0.45, [0, 1, 0]), (2.6, Z), (2.75, [0, -4, 0]), (3.0, Z)]},
            "left_leg": {"rotation": [(0, Z), (0.3, [-40, 0, 0]), (0.45, [10, 0, 0]), (1.2, [-50, 0, 0]), (2.6, [-20, 0, 0]), (3.0, Z)]},
            "right_leg": {"rotation": [(0, Z), (0.3, [-40, 0, 0]), (0.45, [10, 0, 0]), (1.2, [-30, 0, 0]), (2.6, [-20, 0, 0]), (3.0, Z)]},
            "left_shin": {"rotation": [(0, Z), (0.3, [70, 0, 0]), (0.45, Z), (1.2, [80, 0, 0]), (2.6, [30, 0, 0]), (3.0, Z)]},
            "right_shin": {"rotation": [(0, Z), (0.3, [70, 0, 0]), (0.45, Z), (1.2, [60, 0, 0]), (2.6, [30, 0, 0]), (3.0, Z)]},
            "left_arm": {"rotation": [(0, Z), (0.45, [-150, 0, -15]), (1.2, [-60, 0, -40]), (3.0, Z)]},
            "right_arm": {"rotation": [(0, Z), (0.45, [-150, 0, 15]), (1.2, [-60, 0, 40]), (3.0, Z)]},
            "left_wing": {"rotation": [(0, Z), (0.45, [0, -35, 0]), (2.6, [0, -35, 0]), (3.0, Z)]},
            "right_wing": {"rotation": [(0, Z), (0.45, [0, 35, 0]), (2.6, [0, 35, 0]), (3.0, Z)]}}),
        "flame": (2.5, merge({
            "right_arm": {"rotation": [(0, Z), (0.3, [-88, 0, 0]), (0.8, [-90, 6, 0]), (1.3, [-86, -6, 0]), (1.8, [-90, 5, 0]), (2.2, [-88, 0, 0]), (2.5, Z)]},
            "torso": {"rotation": [(0, Z), (0.3, [-3, 10, 0]), (2.2, [-3, 10, 0]), (2.5, Z)]},
            "left_arm": {"rotation": [(0, Z), (0.3, [-20, 0, -15]), (2.2, [-20, 0, -15]), (2.5, Z)]}}, fistR(0.2, 2.2, 2.5))),
        "mortar": (1.6, {
            "right_arm": {"rotation": [(0, Z), (0.45, [-140, 0, 0]), (0.8, [-128, 0, 0]), (1.0, [-140, 0, 0]), (1.2, [-128, 0, 0]), (1.6, Z)]},
            "torso": {"rotation": [(0, Z), (0.45, [-8, 10, 0]), (1.2, [-6, 10, 0]), (1.6, Z)]},
            "hips": {"position": [(0, Z), (0.45, [0, -1.5, 0]), (1.6, Z)]}}),
        "burst": (1.8, merge({
            "left_arm": {"rotation": [(0, Z), (0.6, [-30, 0, 20]), (0.8, [-10, 0, -80]), (1.4, [-10, 0, -75]), (1.8, Z)]},
            "right_arm": {"rotation": [(0, Z), (0.6, [-30, 0, -20]), (0.8, [-10, 0, 80]), (1.4, [-10, 0, 75]), (1.8, Z)]},
            "torso": {"rotation": [(0, Z), (0.6, [15, 0, 0]), (0.8, [-15, 0, 0]), (1.4, [-12, 0, 0]), (1.8, Z)]},
            "hips": {"position": [(0, Z), (0.6, [0, -3, 0]), (0.8, [0, 2, 0]), (1.8, Z)]}},
            hand("left", [(0, 0.3), (0.6, 1), (0.8, 0), (1.8, 0.3)]), hand("right", [(0, 0.3), (0.6, 1), (0.8, 0), (1.8, 0.3)]))),
    }
    # every mech carries every weapon animation, so any weapon can be fitted at the Loadout Console
    for k, (length, bones) in W.items():
        A[k] = anim(length, False, bones, have)
    save(name, A)


# =============================================================================== Gravemaw
def claws(side, frames):
    out = {}
    for i in range(3):
        out[f"{side}_claw{i}"] = {"rotation": [(t, [-40 * c, 0, 0]) for t, c in frames]}
        out[f"{side}_claw{i}_tip"] = {"rotation": [(t, [-50 * c, 0, 0]) for t, c in frames]}
    return out


def gravemaw_anims(have):
    A = {}
    A["idle"] = anim(3.0, True, merge({
        "torso": {"rotation": cyc(3, [Z, [-2.5, 0, 0]])},
        "neck": {"rotation": cyc(3, [Z, [3, 3, 0], Z, [3, -3, 0]])},
        "jaw": {"rotation": cyc(3, [[2, 0, 0], [7, 0, 0]])},
        "left_arm": {"rotation": cyc(3, [[-8, 0, -4], [-4, 0, -6]])}, "right_arm": {"rotation": cyc(3, [[-8, 0, 4], [-4, 0, 6]])},
        "tail": {"rotation": cyc(3, [[6, 8, 0], [8, -8, 0]])}, "tail2": {"rotation": cyc(3, [[4, 6, 0], [4, -6, 0]])},
        "tail3": {"rotation": cyc(3, [[3, 10, 0], [3, -10, 0]])}, "tail_tip": {"rotation": cyc(3, [[0, 12, 0], [0, -12, 0]])}},
        claws("left", cyc(3, [0.2, 0.5])), claws("right", cyc(3, [0.5, 0.2]))), have)

    def gait(Tm, lean, swing):
        l1, s1, f1 = leg_cycle(Tm, 0, swing, 45)
        l2, s2, f2 = leg_cycle(Tm, Tm / 2, swing, 45)
        return {"left_leg": {"rotation": l1}, "left_shin": {"rotation": s1}, "left_foot": {"rotation": f1},
                "right_leg": {"rotation": l2}, "right_shin": {"rotation": s2}, "right_foot": {"rotation": f2},
                "hips": {"position": cyc(Tm, [[0, -1.5, 0], [0, 0.8, 0], [0, -1.5, 0], [0, 0.8, 0]]),
                         "rotation": cyc(Tm, [[0, 5, 2], Z, [0, -5, -2], Z])},
                "torso": {"rotation": cyc(Tm, [[lean, -6, -2], [lean - 2, 0, 0], [lean, 6, 2], [lean - 2, 0, 0]])},
                "neck": {"rotation": cyc(Tm, [[-lean * 0.5, 4, 0], [-lean * 0.5 + 4, 0, 0], [-lean * 0.5, -4, 0], [-lean * 0.5 + 4, 0, 0]])},
                "left_arm": {"rotation": cyc(Tm, [[swing * 0.6 - 10, 0, -4], [-10, 0, -4], [-swing * 0.6 - 10, 0, -4], [-10, 0, -4]])},
                "right_arm": {"rotation": cyc(Tm, [[-swing * 0.6 - 10, 0, 4], [-10, 0, 4], [swing * 0.6 - 10, 0, 4], [-10, 0, 4]])},
                "tail": {"rotation": cyc(Tm, [[8, -10, 0], [10, 0, 0], [8, 10, 0], [10, 0, 0]])},
                "tail2": {"rotation": cyc(Tm, [[2, -12, 0], [4, 0, 0], [2, 12, 0], [4, 0, 0]])},
                "tail3": {"rotation": cyc(Tm, [[0, -14, 0], [2, 0, 0], [0, 14, 0], [2, 0, 0]])},
                "jaw": {"rotation": cyc(Tm, [[4, 0, 0], [8, 0, 0]])}}
    A["walk"] = anim(2.0, True, gait(2.0, 4, 26), have)
    A["run"] = anim(1.0, True, gait(1.0, 22, 40), have)
    A["claw"] = anim(1.2, False, merge({
        "right_arm": {"rotation": [(0, Z), (0.4, [-140, -10, 20]), (0.6, [-35, 15, 0]), (0.85, [-20, 10, 0]), (1.2, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.4, [-40, 0, 0]), (0.6, [-5, 0, 0]), (1.2, Z)]},
        "torso": {"rotation": [(0, Z), (0.4, [-14, 15, 0]), (0.6, [20, -12, 0]), (1.2, Z)]},
        "neck": {"rotation": [(0, Z), (0.4, [-10, 0, 0]), (0.6, [10, 0, 0]), (1.2, Z)]},
        "jaw": {"rotation": [(0, Z), (0.4, [25, 0, 0]), (0.7, [10, 0, 0]), (1.2, Z)]}},
        claws("right", [(0, 0.2), (0.4, 0), (0.6, 1), (1.2, 0.2)])), have)
    A["bite"] = anim(1.0, False, {
        "neck": {"rotation": [(0, Z), (0.3, [-25, 0, 0]), (0.5, [32, 0, 0]), (0.7, [28, 0, 0]), (1.0, Z)]},
        "head": {"rotation": [(0, Z), (0.3, [-15, 0, 0]), (0.5, [10, 0, 0]), (1.0, Z)]},
        "jaw": {"rotation": [(0, Z), (0.3, [50, 0, 0]), (0.48, [55, 0, 0]), (0.55, Z), (1.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [-8, 0, 0]), (0.5, [18, 0, 0]), (1.0, Z)]}}, have)
    A["tail"] = anim(1.6, False, {
        "root": {"rotation": [(0, Z), (0.3, [0, -30, 0]), (1.0, [0, 330, 0]), (1.3, [0, 360, 0]), (1.6, [0, 360, 0])]},
        "tail": {"rotation": [(0, Z), (0.3, [0, 20, 0]), (0.7, [10, -25, 0]), (1.3, Z)]},
        "tail2": {"rotation": [(0, Z), (0.3, [0, 15, 0]), (0.7, [0, -30, 0]), (1.3, Z)]},
        "tail3": {"rotation": [(0, Z), (0.3, [0, 15, 0]), (0.7, [0, -35, 0]), (1.3, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [6, 0, 0]), (0.7, [12, 0, -6]), (1.3, Z)]}}, have)
    A["spit"] = anim(1.4, False, {
        "neck": {"rotation": [(0, Z), (0.4, [-28, 0, 0]), (0.75, [12, 0, 0]), (1.05, [8, 0, 0]), (1.4, Z)]},
        "head": {"rotation": [(0, Z), (0.4, [-10, 0, 0]), (0.75, [5, 0, 0]), (1.4, Z)]},
        "jaw": {"rotation": [(0, Z), (0.55, [10, 0, 0]), (0.75, [45, 0, 0]), (1.05, [40, 0, 0]), (1.4, Z)]},
        "torso": {"rotation": [(0, Z), (0.4, [-10, 0, 0]), (0.75, [8, 0, 0]), (1.4, Z)]}}, have)
    A["roar"] = anim(2.5, False, merge({
        "torso": {"rotation": [(0, Z), (0.5, [-18, 0, 0]), (1.0, [-16, 2, 0]), (1.1, [-16, -2, 0]), (1.2, [-16, 2, 0]),
                               (1.3, [-16, -2, 0]), (1.8, [-15, 0, 0]), (2.5, Z)]},
        "neck": {"rotation": [(0, Z), (0.5, [-32, 0, 0]), (1.8, [-28, 0, 0]), (2.5, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-18, 0, 0]), (1.8, [-15, 0, 0]), (2.5, Z)]},
        "jaw": {"rotation": [(0, Z), (0.6, [55, 0, 0]), (1.8, [52, 0, 0]), (2.2, [5, 0, 0]), (2.5, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.6, [-40, 0, -45]), (1.8, [-40, 0, -45]), (2.5, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-40, 0, 45]), (1.8, [-40, 0, 45]), (2.5, Z)]},
        "tail": {"rotation": [(0, Z), (0.6, [20, 0, 0]), (1.8, [20, 0, 0]), (2.5, Z)]}},
        claws("left", [(0, 0.2), (0.6, 0), (1.8, 0), (2.5, 0.2)]), claws("right", [(0, 0.2), (0.6, 0), (1.8, 0), (2.5, 0.2)])), have)
    A["emerge"] = anim(4.0, False, {
        "root": {"position": [(0, [0, -88, 0]), (2.8, [0, -4, 0]), (3.2, Z), (4.0, Z)]},
        "torso": {"rotation": [(0, [20, 0, 0]), (2.8, [-12, 0, 0]), (3.4, [-18, 0, 0]), (4.0, Z)]},
        "neck": {"rotation": [(0, [20, 0, 0]), (3.0, [-30, 0, 0]), (4.0, Z)]},
        "jaw": {"rotation": [(0, Z), (2.8, [10, 0, 0]), (3.2, [55, 0, 0]), (3.8, [50, 0, 0]), (4.0, Z)]},
        "left_arm": {"rotation": [(0, [-160, 0, -10]), (2.5, [-120, 0, -20]), (3.2, [-30, 0, -40]), (4.0, Z)]},
        "right_arm": {"rotation": [(0, [-160, 0, 10]), (2.5, [-120, 0, 20]), (3.2, [-30, 0, 40]), (4.0, Z)]}}, have)
    A["death"] = anim(3.0, "hold", {
        "root": {"rotation": [(0, Z), (0.6, [-6, 0, -8]), (2.0, [0, 0, 90]), (2.3, [0, 0, 84]), (2.6, [0, 0, 90]), (3.0, [0, 0, 90])],
                 "position": [(0, Z), (2.0, [-6, 6, 0]), (3.0, [-6, 6, 0])]},
        "neck": {"rotation": [(0, Z), (0.6, [-35, 0, 0]), (2.0, [10, 0, -10]), (3.0, [12, 0, -10])]},
        "jaw": {"rotation": [(0, Z), (0.6, [55, 0, 0]), (2.0, [35, 0, 0]), (3.0, [30, 0, 0])]},
        "tail": {"rotation": [(0, Z), (2.0, [-5, 10, 0]), (3.0, [-5, 10, 0])]},
        "left_arm": {"rotation": [(0, Z), (0.6, [-60, 0, -30]), (2.0, [-20, 0, 0]), (3.0, [-20, 0, 0])]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-60, 0, 30]), (2.0, [-50, 0, 0]), (3.0, [-50, 0, 0])]}}, have)
    save("gravemaw", A)


# =============================================================================== Cragback (quadruped)
def cragback_anims(have):
    A = {}
    A["idle"] = anim(3.2, True, {
        "body": {"position": cyc(3.2, [Z, [0, -0.6, 0]])},
        "head": {"rotation": cyc(3.2, [Z, [4, 6, 0], Z, [4, -6, 0]])},
        "jaw": {"rotation": cyc(3.2, [[2, 0, 0], [8, 0, 0]])},
        "tail": {"rotation": cyc(3.2, [[0, 8, 0], [2, -8, 0]])}, "tail2": {"rotation": cyc(3.2, [[0, 10, 0], [0, -10, 0]])},
        "crystals": {"scale": cyc(3.2, [[1, 1, 1], [1.03, 1.05, 1.03]])}}, have)

    def gait(Tm, swing, head_dip):
        out = {}
        for nm, ph in (("left_front", 0), ("right_back", 0), ("right_front", Tm / 2), ("left_back", Tm / 2)):
            l, s, f = leg_cycle(Tm, ph, swing, 40)
            out[f"{nm}_leg"] = {"rotation": l}; out[f"{nm}_shin"] = {"rotation": s}; out[f"{nm}_foot"] = {"rotation": f}
        out["body"] = {"position": cyc(Tm, [[0, -1, 0], [0, 0.5, 0], [0, -1, 0], [0, 0.5, 0]]),
                       "rotation": cyc(Tm, [[0, 0, 2], Z, [0, 0, -2], Z])}
        out["head"] = {"rotation": cyc(Tm, [[head_dip, 4, 0], [head_dip + 3, 0, 0], [head_dip, -4, 0], [head_dip + 3, 0, 0]])}
        out["tail"] = {"rotation": cyc(Tm, [[0, -10, 0], [2, 0, 0], [0, 10, 0], [2, 0, 0]])}
        out["tail2"] = {"rotation": cyc(Tm, [[0, -12, 0], [0, 0, 0], [0, 12, 0], [0, 0, 0]])}
        return out
    A["walk"] = anim(2.4, True, gait(2.4, 20, 0), have)
    A["run"] = anim(1.2, True, gait(1.2, 32, 14), have)
    A["gore"] = anim(1.2, False, {
        "head": {"rotation": [(0, Z), (0.4, [-22, 0, 0]), (0.6, [28, 0, 0]), (0.85, [24, 0, 0]), (1.2, Z)]},
        "jaw": {"rotation": [(0, Z), (0.4, [30, 0, 0]), (0.6, [5, 0, 0]), (1.2, Z)]},
        "body": {"position": [(0, Z), (0.4, [0, 0, 4]), (0.6, [0, -1, -6]), (1.2, Z)]},
        "left_front_leg": {"rotation": [(0, Z), (0.4, [10, 0, 0]), (0.6, [-15, 0, 0]), (1.2, Z)]},
        "right_front_leg": {"rotation": [(0, Z), (0.4, [10, 0, 0]), (0.6, [-15, 0, 0]), (1.2, Z)]}}, have)
    A["tail"] = anim(1.6, False, {
        "tail": {"rotation": [(0, Z), (0.5, [5, 45, 0]), (0.8, [0, -60, 0]), (1.1, [0, -55, 0]), (1.6, Z)]},
        "tail2": {"rotation": [(0, Z), (0.5, [0, 30, 0]), (0.8, [0, -40, 0]), (1.6, Z)]},
        "tail_club": {"rotation": [(0, Z), (0.5, [0, 20, 0]), (0.8, [0, -30, 0]), (1.6, Z)]},
        "body": {"rotation": [(0, Z), (0.5, [0, -10, 0]), (0.8, [0, 12, 0]), (1.6, Z)]}}, have)
    A["slam"] = anim(2.0, False, {
        "body": {"rotation": [(0, Z), (0.7, [-30, 0, 0]), (1.0, [-32, 0, 0]), (1.15, [6, 0, 0]), (1.5, [4, 0, 0]), (2.0, Z)],
                 "position": [(0, Z), (0.7, [0, 4, 0]), (1.15, [0, -2, 0]), (2.0, Z)]},
        "left_front_leg": {"rotation": [(0, Z), (0.7, [-60, 0, -10]), (1.15, [10, 0, 0]), (2.0, Z)]},
        "right_front_leg": {"rotation": [(0, Z), (0.7, [-60, 0, 10]), (1.15, [10, 0, 0]), (2.0, Z)]},
        "left_back_leg": {"rotation": [(0, Z), (0.7, [30, 0, 0]), (1.15, Z), (2.0, Z)]},
        "right_back_leg": {"rotation": [(0, Z), (0.7, [30, 0, 0]), (1.15, Z), (2.0, Z)]},
        "head": {"rotation": [(0, Z), (0.7, [-20, 0, 0]), (1.15, [20, 0, 0]), (2.0, Z)]},
        "jaw": {"rotation": [(0, Z), (0.7, [40, 0, 0]), (1.2, [35, 0, 0]), (2.0, Z)]},
        "tail": {"rotation": [(0, Z), (0.7, [20, 0, 0]), (1.15, [-10, 0, 0]), (2.0, Z)]}}, have)
    A["eruption"] = anim(2.0, False, {
        "head": {"rotation": [(0, Z), (0.4, [25, 0, 0]), (1.5, [25, 0, 0]), (2.0, Z)]},
        "jaw": {"rotation": [(0, Z), (0.4, [35, 0, 0]), (1.5, [35, 0, 0]), (2.0, Z)]},
        "left_front_leg": {"rotation": [(0, Z), (0.3, [-35, 0, 0]), (0.5, [5, 0, 0]), (0.8, [-35, 0, 0]), (1.0, [5, 0, 0]), (2.0, Z)]},
        "right_front_leg": {"rotation": [(0, Z), (0.55, [-35, 0, 0]), (0.75, [5, 0, 0]), (1.05, [-35, 0, 0]), (1.25, [5, 0, 0]), (2.0, Z)]},
        "crystals": {"scale": [(0, [1, 1, 1]), (0.5, [1.1, 1.2, 1.1]), (1.5, [1.1, 1.2, 1.1]), (2.0, [1, 1, 1])]}}, have)
    A["volley"] = anim(1.6, False, {
        "body": {"rotation": [(0, Z), (0.5, [6, 0, 0]), (0.7, [-6, 0, 0]), (1.6, Z)], "position": [(0, Z), (0.5, [0, -3, 0]), (0.7, [0, 1, 0]), (1.6, Z)]},
        "crystals": {"scale": [(0, [1, 1, 1]), (0.5, [0.9, 0.85, 0.9]), (0.7, [1.15, 1.3, 1.15]), (1.6, [1, 1, 1])]},
        "tail": {"rotation": [(0, Z), (0.5, [-15, 0, 0]), (0.7, [10, 0, 0]), (1.6, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-10, 0, 0]), (1.6, Z)]}}, have)
    A["roar"] = anim(2.4, False, {
        "head": {"rotation": [(0, Z), (0.5, [-30, 0, 0]), (1.1, [-28, 4, 0]), (1.3, [-28, -4, 0]), (1.8, [-25, 0, 0]), (2.4, Z)]},
        "jaw": {"rotation": [(0, Z), (0.5, [50, 0, 0]), (1.8, [48, 0, 0]), (2.4, Z)]},
        "body": {"rotation": [(0, Z), (0.5, [-8, 0, 0]), (1.8, [-8, 0, 0]), (2.4, Z)]},
        "crystals": {"scale": [(0, [1, 1, 1]), (0.6, [1.08, 1.15, 1.08]), (1.8, [1.08, 1.15, 1.08]), (2.4, [1, 1, 1])]}}, have)
    A["emerge"] = anim(4.0, False, {
        "root": {"position": [(0, [0, -70, 0]), (2.8, [0, -3, 0]), (3.2, Z), (4.0, Z)]},
        "body": {"rotation": [(0, [-25, 0, 0]), (2.8, [-10, 0, 0]), (4.0, Z)]},
        "head": {"rotation": [(0, [-30, 0, 0]), (3.0, [-25, 0, 0]), (4.0, Z)]},
        "jaw": {"rotation": [(0, Z), (2.8, [10, 0, 0]), (3.2, [50, 0, 0]), (3.8, [45, 0, 0]), (4.0, Z)]}}, have)
    A["death"] = anim(3.0, "hold", {
        "root": {"rotation": [(0, Z), (1.0, [0, 0, -10]), (2.2, [0, 0, 70]), (3.0, [0, 0, 70])],
                 "position": [(0, Z), (2.2, [0, -4, 0]), (3.0, [0, -4, 0])]},
        "head": {"rotation": [(0, Z), (0.8, [-30, 0, 0]), (2.2, [20, 0, 10]), (3.0, [20, 0, 10])]},
        "jaw": {"rotation": [(0, Z), (0.8, [45, 0, 0]), (3.0, [30, 0, 0])]},
        "left_front_leg": {"rotation": [(0, Z), (2.2, [-40, 0, 20]), (3.0, [-40, 0, 20])]},
        "right_front_leg": {"rotation": [(0, Z), (2.2, [-30, 0, -10]), (3.0, [-30, 0, -10])]},
        "crystals": {"scale": [(0, [1, 1, 1]), (2.5, [0.9, 0.7, 0.9]), (3.0, [0.9, 0.7, 0.9])]}}, have)
    save("cragback", A)


# =============================================================================== Skyreaver (flyer)
def wings(Tm, up, down, fold=0.0):
    """Flap cycle for both wings: positive up -> wingtips raise."""
    def w(sign):
        return {
            "wing": {"rotation": cyc(Tm, [[0, fold * 40 * sign, up * sign], [0, fold * 40 * sign, -down * sign]])},
            "fore": {"rotation": cyc(Tm, [[0, fold * 60 * sign, up * 0.5 * sign], [0, fold * 60 * sign, -down * 0.6 * sign]])},
            "tip": {"rotation": cyc(Tm, [[0, 0, up * 0.3 * sign], [0, 0, -down * 0.5 * sign]])}}
    L, R = w(1), w(-1)
    return {"left_wing": L["wing"], "left_wing_fore": L["fore"], "left_wing_tip": L["tip"],
            "right_wing": R["wing"], "right_wing_fore": R["fore"], "right_wing_tip": R["tip"]}


def skyreaver_anims(have):
    A = {}
    tail_sway = lambda Tm, a: {"tail": {"rotation": cyc(Tm, [[8, a, 0], [10, -a, 0]])},
                               "tail2": {"rotation": cyc(Tm, [[4, a, 0], [4, -a, 0]])},
                               "tail3": {"rotation": cyc(Tm, [[2, a, 0], [2, -a, 0]])}}
    legs_hang = lambda Tm: {"left_leg": {"rotation": cyc(Tm, [[20, 0, 0], [26, 0, 0]])}, "right_leg": {"rotation": cyc(Tm, [[26, 0, 0], [20, 0, 0]])},
                            "left_shin": {"rotation": cyc(Tm, [[-20, 0, 0], [-25, 0, 0]])}, "right_shin": {"rotation": cyc(Tm, [[-25, 0, 0], [-20, 0, 0]])}}
    A["idle"] = anim(1.6, True, merge(wings(1.6, 25, 35), tail_sway(1.6, 8), legs_hang(1.6), {
        "body": {"position": cyc(1.6, [[0, 2, 0], [0, -2, 0]]), "rotation": cyc(1.6, [[-5, 0, 0], [-3, 0, 0]])},
        "neck1": {"rotation": cyc(1.6, [[-8, 0, 0], [-5, 0, 0]])}, "head": {"rotation": cyc(1.6, [[5, 3, 0], [8, -3, 0]])},
        "jaw": {"rotation": cyc(1.6, [[3, 0, 0], [6, 0, 0]])}}), have)
    A["walk"] = anim(1.0, True, merge(wings(1.0, 30, 40), tail_sway(1.0, 5), {
        "body": {"rotation": cyc(1.0, [[14, 0, 0], [12, 0, 0]]), "position": cyc(1.0, [[0, 1.5, 0], [0, -1.5, 0]])},
        "neck1": {"rotation": cyc(1.0, [[-12, 0, 0], [-10, 0, 0]])},
        "left_leg": {"rotation": cyc(1.0, [[60, 0, 0], [62, 0, 0]])}, "right_leg": {"rotation": cyc(1.0, [[60, 0, 0], [62, 0, 0]])},
        "left_shin": {"rotation": cyc(1.0, [[-40, 0, 0], [-42, 0, 0]])}, "right_shin": {"rotation": cyc(1.0, [[-40, 0, 0], [-42, 0, 0]])}}), have)
    A["run"] = anim(0.8, True, merge(wings(0.8, 8, 12, fold=1.0), {
        "body": {"rotation": cyc(0.8, [[40, 0, 0], [38, 0, 0]])}, "neck1": {"rotation": cyc(0.8, [[-30, 0, 0], [-28, 0, 0]])},
        "head": {"rotation": cyc(0.8, [[-8, 0, 0], [-6, 0, 0]])},
        "left_leg": {"rotation": cyc(0.8, [[70, 0, 0], [72, 0, 0]])}, "right_leg": {"rotation": cyc(0.8, [[70, 0, 0], [72, 0, 0]])},
        "tail": {"rotation": cyc(0.8, [[-10, 0, 0], [-12, 0, 0]])}}), have)
    A["gale"] = anim(1.6, False, {
        "left_wing": {"rotation": [(0, Z), (0.6, [0, 10, 60]), (0.8, [0, -10, -45]), (1.1, [0, 0, -30]), (1.6, Z)]},
        "right_wing": {"rotation": [(0, Z), (0.6, [0, -10, -60]), (0.8, [0, 10, 45]), (1.1, [0, 0, 30]), (1.6, Z)]},
        "left_wing_fore": {"rotation": [(0, Z), (0.6, [0, 0, 30]), (0.8, [0, 0, -30]), (1.6, Z)]},
        "right_wing_fore": {"rotation": [(0, Z), (0.6, [0, 0, -30]), (0.8, [0, 0, 30]), (1.6, Z)]},
        "body": {"rotation": [(0, Z), (0.6, [-18, 0, 0]), (0.8, [5, 0, 0]), (1.6, Z)]},
        "neck1": {"rotation": [(0, Z), (0.6, [-15, 0, 0]), (0.8, [10, 0, 0]), (1.6, Z)]},
        "jaw": {"rotation": [(0, Z), (0.7, [40, 0, 0]), (1.2, [10, 0, 0]), (1.6, Z)]}}, have)
    A["breath"] = anim(2.4, False, merge(wings(0.8, 15, 20), {
        "neck1": {"rotation": [(0, Z), (0.5, [-20, 0, 0]), (0.7, [10, 0, 0]), (2.0, [12, 0, 0]), (2.4, Z)]},
        "neck2": {"rotation": [(0, Z), (0.5, [-15, 0, 0]), (0.7, [15, 0, 0]), (2.0, [15, 0, 0]), (2.4, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-10, 0, 0]), (0.7, [10, 0, 0]), (2.0, [10, 0, 0]), (2.4, Z)]},
        "jaw": {"rotation": [(0, Z), (0.55, [10, 0, 0]), (0.7, [50, 0, 0]), (2.0, [50, 0, 0]), (2.4, Z)]}}), have)
    A["rake"] = anim(1.2, False, merge(wings(0.6, 30, 30), {
        "body": {"rotation": [(0, Z), (0.4, [-30, 0, 0]), (0.6, [-10, 0, 0]), (1.2, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.4, [-50, 0, 0]), (0.6, [40, 0, 0]), (1.2, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.45, [-60, 0, 0]), (0.65, [35, 0, 0]), (1.2, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.4, [20, 0, 0]), (0.6, [-30, 0, 0]), (1.2, Z)]},
        "right_shin": {"rotation": [(0, Z), (0.45, [20, 0, 0]), (0.65, [-30, 0, 0]), (1.2, Z)]}}), have)
    A["roar"] = anim(2.0, False, {
        "left_wing": {"rotation": [(0, Z), (0.5, [0, -10, 35]), (1.6, [0, -10, 35]), (2.0, Z)]},
        "right_wing": {"rotation": [(0, Z), (0.5, [0, 10, -35]), (1.6, [0, 10, -35]), (2.0, Z)]},
        "neck1": {"rotation": [(0, Z), (0.5, [-25, 0, 0]), (1.6, [-22, 0, 0]), (2.0, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-25, 0, 0]), (1.6, [-20, 0, 0]), (2.0, Z)]},
        "jaw": {"rotation": [(0, Z), (0.6, [55, 0, 0]), (1.6, [52, 0, 0]), (2.0, Z)]},
        "body": {"rotation": [(0, Z), (0.5, [-15, 0, 0]), (1.6, [-12, 0, 0]), (2.0, Z)]}}, have)
    A["emerge"] = anim(3.0, False, merge(wings(0.75, 35, 35), {
        "body": {"rotation": [(0, [40, 0, 0]), (2.0, [5, 0, 0]), (3.0, Z)]},
        "neck1": {"rotation": [(0, [-30, 0, 0]), (2.5, [-25, 0, 0]), (3.0, Z)]},
        "jaw": {"rotation": [(0, Z), (2.0, [50, 0, 0]), (2.8, [45, 0, 0]), (3.0, Z)]}}), have)
    A["death"] = anim(3.0, "hold", {
        "root": {"rotation": [(0, Z), (1.0, [20, 0, 30]), (2.0, [10, 0, 80]), (3.0, [10, 0, 85])]},
        "left_wing": {"rotation": [(0, Z), (1.0, [0, 20, -40]), (3.0, [0, 30, -60])]},
        "right_wing": {"rotation": [(0, Z), (1.0, [0, -20, 50]), (3.0, [0, -40, 20])]},
        "left_wing_fore": {"rotation": [(0, Z), (2.0, [0, 60, 0]), (3.0, [0, 70, 0])]},
        "right_wing_fore": {"rotation": [(0, Z), (2.0, [0, -50, 0]), (3.0, [0, -60, 0])]},
        "neck1": {"rotation": [(0, Z), (1.0, [-30, 0, 0]), (2.0, [20, 0, 0]), (3.0, [25, 0, 0])]},
        "jaw": {"rotation": [(0, Z), (1.0, [55, 0, 0]), (3.0, [30, 0, 0])]}}, have)
    save("skyreaver", A)
