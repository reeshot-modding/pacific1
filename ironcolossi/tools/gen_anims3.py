import math
"""v0.9 kaiju reactions, added to each kaiju's existing animation file:
flinch (light hit), stagger (reeling), knockdown (thrown / slammed: falls on its side and climbs back up),
held (struggling while a mech holds it up, also used while it flies from a throw) and grapple (holding a pinned mech).
Bones are grouped by role per body plan so one set of motions works for bipeds, quadrupeds, the wyvern, the
serpent and the spider."""
import json, math
import numpy as np
from gen_core import ASSETS
from gen_anims import kf, Z
from gen_carcass import _bone_matrices, _pose_at, _body_points

ROLES = {
    "voltspine": dict(core="body", spine=["chest", "neck"], head="head", jaw=["jaw"], arms=[],
                      legs=[("left_front_leg", "left_front_shin", 1), ("right_front_leg", "right_front_shin", -1),
                            ("left_back_leg", "left_back_shin", 1), ("right_back_leg", "right_back_shin", -1)],
                      tail=["tail", "tail2", "tail3", "tail_fork"]),
    "gravemaw": dict(core="hips", spine=["torso", "neck"], head="head", jaw=["jaw"],
                     arms=[("left_arm", "left_forearm", 1), ("right_arm", "right_forearm", -1)],
                     legs=[("left_leg", "left_shin", 1), ("right_leg", "right_shin", -1)],
                     tail=["tail", "tail2", "tail3", "tail_tip"]),
    "magmaroth": dict(core="hips", spine=["torso"], head="head", jaw=["jaw"],
                      arms=[("left_arm", "left_forearm", 1), ("right_arm", "right_forearm", -1)],
                      legs=[("left_leg", "left_shin", 1), ("right_leg", "right_shin", -1)], tail=["tail"]),
    "cragback": dict(core="body", spine=[], head="head", jaw=["jaw"], arms=[],
                     legs=[("left_front_leg", "left_front_shin", 1), ("right_front_leg", "right_front_shin", -1),
                           ("left_back_leg", "left_back_shin", 1), ("right_back_leg", "right_back_shin", -1)],
                     tail=["tail", "tail2", "tail_club"]),
    "skyreaver": dict(core="body", spine=["neck1", "neck2"], head="head", jaw=["jaw"],
                      arms=[("left_wing", "left_wing_fore", 1), ("right_wing", "right_wing_fore", -1)], wings=True,
                      legs=[("left_leg", "left_shin", 1), ("right_leg", "right_shin", -1)],
                      tail=["tail", "tail2", "tail3", "tail_tip"]),
    "tidewrath": dict(core="body0", spine=["rise1", "rise2", "rise3"], head="head", jaw=["jaw"], arms=[], legs=[],
                      tail=["tail1", "tail2", "tail3", "tail4", "tail5", "tail_fin"]),
    "broodmother": dict(core="body", spine=[], head="head", jaw=[], mandibles=["left_mandible", "right_mandible"],
                        arms=[("left_pincer", "left_pincer_claw", 1), ("right_pincer", "right_pincer_claw", -1)],
                        legs=[(f"{s}_leg{i}", f"{s}_leg{i}_tip", 1 if s == "left" else -1) for i in range(3) for s in ("left", "right")],
                        tail=["abdomen"]),
}


def ch(frames, channel="rotation"):
    return {channel: frames}


def put(bones, name, channel, frames):
    bones.setdefault(name, {})[channel] = frames


def flinch(R):
    B = {}
    T = 0.6
    P = lambda v: [(0, Z), (0.1, v), (0.3, [c * 0.4 for c in v]), (T, Z)]
    put(B, R["core"], "rotation", P([-5, 0, 2]))
    put(B, R["core"], "position", P([0, 0, 2.5]))
    for b in R["spine"]: put(B, b, "rotation", P([-6, 4, 0]))
    put(B, R["head"], "rotation", P([-14, 12, 4]))
    for j in R["jaw"]: put(B, j, "rotation", P([22, 0, 0]))
    for m in R.get("mandibles", []): put(B, m, "rotation", P([0, 20 if "left" in m else -20, 0]))
    for up, lo, sd in R["arms"]:
        put(B, up, "rotation", P([10, 0, -16 * sd] if not R.get("wings") else [0, 0, 25 * sd]))
    for i, t in enumerate(R["tail"]): put(B, t, "rotation", P([0, 10 + 4 * i, 0]))
    return {"animation_length": T, "bones": B}


def stagger(R):
    B, T = {}, 1.6
    def P(*vals):                       # reel back at 0.15, sag at 0.6, shake, recover
        ts = [0, 0.15, 0.6, 0.9, 1.2, T]
        return [(t, v) for t, v in zip(ts, [Z, *vals, Z])]
    put(B, R["core"], "rotation", P([-10, 0, 4], [12, 0, -3], [10, 0, 3], [4, 0, 0]))
    put(B, R["core"], "position", P([0, 0, 6], [0, -4, 3], [0, -3.5, 2], [0, -1, 1]))
    for b in R["spine"]: put(B, b, "rotation", P([-10, 0, 0], [14, 0, 0], [12, 0, 0], [5, 0, 0]))
    put(B, R["head"], "rotation", P([-24, 10, 0], [18, -18, 6], [16, 18, -6], [6, -6, 0]))
    for j in R["jaw"]: put(B, j, "rotation", P([35, 0, 0], [28, 0, 0], [30, 0, 0], [10, 0, 0]))
    for m in R.get("mandibles", []):
        s = 1 if "left" in m else -1
        put(B, m, "rotation", P([0, 28 * s, 0], [0, 20 * s, 0], [0, 24 * s, 0], [0, 6 * s, 0]))
    for up, lo, sd in R["arms"]:
        if R.get("wings"):
            put(B, up, "rotation", P([0, 0, 40 * sd], [0, 0, -20 * sd], [0, 0, -15 * sd], [0, 0, 5 * sd]))
        else:
            put(B, up, "rotation", P([16, 0, -22 * sd], [24, 0, -6 * sd], [20, 0, -8 * sd], [6, 0, 0]))
            put(B, lo, "rotation", P([-10, 0, 0], [-4, 0, 0], [-6, 0, 0], [0, 0, 0]))
    for up, lo, sd in R["legs"]:
        put(B, up, "rotation", P([8, 0, 0], [-16, 0, 0], [-14, 0, 0], [-4, 0, 0]))
        put(B, lo, "rotation", P([4, 0, 0], [26, 0, 0], [22, 0, 0], [6, 0, 0]))
    for i, t in enumerate(R["tail"]):
        put(B, t, "rotation", P([0, 12 + 4 * i, 0], [0, -16 - 4 * i, 0], [0, 14 + 3 * i, 0], [0, -4, 0]))
    return {"animation_length": T, "bones": B}


def knockdown(R):
    """Toppled: rolls onto its side with limbs flailing, lies stunned (twitching), then shoves itself back up."""
    B, T = {}, 3.6
    ts = [0, 0.25, 0.6, 0.8, 1.6, 2.4, 2.9, 3.3, T]
    def P(vals):
        return list(zip(ts, vals))
    roll = [Z, [-8, 0, 20], [0, 0, 78], [0, 0, 72], [0, 0, 75], [0, 0, 72], [-6, 0, 50], [4, 0, 10], Z]
    put(B, "root", "rotation", P(roll))
    for b in R["spine"]:
        put(B, b, "rotation", P([Z, [-12, 0, 0], [10, 0, -8], [8, 0, -6], [10, 0, -8], [6, 0, -6], [-10, 0, 0], [-4, 0, 0], Z]))
    put(B, R["head"], "rotation", P([Z, [-30, 10, 0], [20, -20, -10], [14, -16, -8], [18, -20, -10], [10, -10, -6], [-24, 0, 0], [-8, 0, 0], Z]))
    for j in R["jaw"]:
        put(B, j, "rotation", P([Z, [40, 0, 0], [30, 0, 0], [24, 0, 0], [28, 0, 0], [20, 0, 0], [45, 0, 0], [15, 0, 0], Z]))
    for up, lo, sd in R["arms"]:
        if R.get("wings"):
            put(B, up, "rotation", P([Z, [0, 0, 50 * sd], [0, 0, -30 * sd], [0, 0, -25 * sd], [0, 0, -30 * sd], [0, 0, -20 * sd],
                                      [0, 0, 45 * sd], [0, 0, 15 * sd], Z]))
        else:
            put(B, up, "rotation", P([Z, [-60, 0, -30 * sd], [20, 0, -40 * sd], [16, 0, -36 * sd], [20, 0, -40 * sd],
                                      [10, 0, -30 * sd], [-50, 0, -10 * sd], [-20, 0, 0], Z]))
            put(B, lo, "rotation", P([Z, [-30, 0, 0], [-10, 0, 0], [-8, 0, 0], [-12, 0, 0], [-10, 0, 0], [-40, 0, 0], [-10, 0, 0], Z]))
    for k, (up, lo, sd) in enumerate(R["legs"]):
        ph = 1 if k % 2 == 0 else -1
        put(B, up, "rotation", P([Z, [-30 * ph, 0, 0], [-20, 0, 10 * sd], [-16, 0, 8 * sd], [-20, 0, 10 * sd], [-18, 0, 8 * sd],
                                  [-40, 0, 0], [-10, 0, 0], Z]))
        put(B, lo, "rotation", P([Z, [30, 0, 0], [40, 0, 0], [34, 0, 0], [40, 0, 0], [36, 0, 0], [60, 0, 0], [20, 0, 0], Z]))
    for i, t in enumerate(R["tail"]):
        put(B, t, "rotation", P([Z, [0, 20 + 5 * i, 0], [0, -10, 0], [0, -6, 0], [0, -12, 0], [0, -4, 0], [0, 18, 0], [0, 6, 0], Z]))
    return {"animation_length": T, "bones": B}


def held(R):
    """Struggling in a mech's grip (loop): kicking, flailing, thrashing its head and tail."""
    B, T = {}, 1.2
    n = 6
    def wave(amp_vec, phase=0.0, base=(0, 0, 0)):
        out = []
        for k in range(n + 1):
            t = T * k / n
            s = math.sin(2 * math.pi * k / n + phase)
            out.append((t, [base[i] + amp_vec[i] * s for i in range(3)]))
        return out
    put(B, R["core"], "rotation", wave([6, 10, 6]))
    for i, b in enumerate(R["spine"]): put(B, b, "rotation", wave([8, 10, 0], 0.6 * (i + 1), base=(-6, 0, 0)))
    put(B, R["head"], "rotation", wave([14, 26, 8], 1.4, base=(-10, 0, 0)))
    for j in R["jaw"]: put(B, j, "rotation", wave([16, 0, 0], 2.1, base=(26, 0, 0)))
    for m in R.get("mandibles", []):
        s = 1 if "left" in m else -1
        put(B, m, "rotation", wave([0, 16 * s, 0], 1.0, base=(0, 14 * s, 0)))
    for up, lo, sd in R["arms"]:
        if R.get("wings"):
            put(B, up, "rotation", wave([0, 10, 40 * sd], 0.0 if sd > 0 else 0.4, base=(0, 0, 10 * sd)))
            put(B, lo, "rotation", wave([0, 0, 20 * sd], 0.8, base=(0, 0, 0)))
        else:
            put(B, up, "rotation", wave([36, 0, 16 * sd], 0.0 if sd > 0 else math.pi, base=(-30, 0, -20 * sd)))
            put(B, lo, "rotation", wave([24, 0, 0], 0.8 if sd > 0 else math.pi + 0.8, base=(-20, 0, 0)))
    for k, (up, lo, sd) in enumerate(R["legs"]):
        ph = (k % 2) * math.pi + k * 0.5
        put(B, up, "rotation", wave([32, 0, 6 * sd], ph, base=(-10, 0, 0)))
        put(B, lo, "rotation", wave([26, 0, 0], ph + 0.9, base=(22, 0, 0)))
    for i, t in enumerate(R["tail"]): put(B, t, "rotation", wave([6, 22 + 5 * i, 0], -0.7 * i))
    return {"animation_length": T, "loop": True, "bones": B}


def grapple(name, R):
    """Holding a pinned mech (loop): bite-and-shake, coil-and-squeeze or clamp-and-wrench, per body plan."""
    B, T = {}, 1.0
    n = 4
    def osc(amp, base, phase=0.0):
        return [(T * k / n, [base[i] + amp[i] * math.sin(2 * math.pi * k / n + phase) for i in range(3)]) for k in range(n + 1)]
    if name == "tidewrath":
        put(B, "body0", "rotation", osc([0, 14, 0], [0, 0, 0]))
        for i, b in enumerate(R["spine"]): put(B, b, "rotation", osc([4, 8, 0], [18, 0, 0], 0.5 * i))
        put(B, "head", "rotation", osc([6, 12, 0], [20, 0, 0], 1.2))
        put(B, "jaw", "rotation", osc([4, 0, 0], [10, 0, 0], 2.0))
        put(B, "hood", "scale", [(0, [1.2, 1.15, 1]), (T / 2, [1.3, 1.22, 1]), (T, [1.2, 1.15, 1])])
        for i, t in enumerate(R["tail"]): put(B, t, "rotation", osc([0, 14 + 3 * i, 0], [0, 30 + 6 * i, 0], -0.6 * i))
    elif name == "broodmother":
        put(B, "body", "rotation", osc([3, 4, 0], [10, 0, 0]))
        put(B, "head", "rotation", osc([4, 10, 0], [16, 0, 0], 1.0))
        for up, lo, sd in R["arms"]:
            put(B, up, "rotation", osc([6, 4 * sd, 0], [-35, 15 * sd, 0], 0 if sd > 0 else math.pi))
            put(B, lo, "rotation", osc([0, 8 * sd, 0], [0, -22 * sd, 0], 0.5))
        for m in R["mandibles"]:
            s = 1 if "left" in m else -1
            put(B, m, "rotation", osc([0, 10 * s, 0], [0, -8 * s, 0], 0.3))
    else:                                     # bite and shake
        put(B, R["core"], "rotation", osc([2, 6, 0], [8, 0, 0]))
        for b in R["spine"]: put(B, b, "rotation", osc([2, 10, 0], [16, 0, 0], 0.4))
        put(B, R["head"], "rotation", osc([4, 18, 8], [18, 0, 0], 0.9))
        for j in R["jaw"]: put(B, j, "rotation", osc([3, 0, 0], [8, 0, 0], 1.5))
        for up, lo, sd in R["arms"]:
            put(B, up, "rotation", osc([8, 0, 4 * sd], [-60, 0, 6 * sd], 0 if sd > 0 else math.pi))
            put(B, lo, "rotation", osc([6, 0, 0], [-30, 0, 0], 0.7))
        for i, t in enumerate(R["tail"]): put(B, t, "rotation", osc([0, 16, 0], [0, 0, 0], -0.8 * i))
    return {"animation_length": T, "loop": True, "bones": B}


def seize(name, R):
    """Lunge to grab a mech: rear back, then throw the arms (or jaws / pincers / coils) forward at 0.9 s, hold, recover."""
    B, T = {}, 2.0
    ts = [0, 0.55, 0.9, 1.25, T]
    def P(*vals): return list(zip(ts, [Z, *vals, Z]))
    put(B, R["core"], "rotation", P([-10, 0, 0], [16, 0, 0], [12, 0, 0]))
    put(B, R["core"], "position", P([0, 0, 4], [0, -2, -8], [0, -2, -6]))
    for b in R["spine"]: put(B, b, "rotation", P([-12, 0, 0], [14, 0, 0], [10, 0, 0]))
    put(B, R["head"], "rotation", P([-20, 0, 0], [14, 0, 0], [10, 0, 0]))
    for j in R["jaw"]: put(B, j, "rotation", P([30, 0, 0], [40, 0, 0], [12, 0, 0]))
    for m in R.get("mandibles", []):
        s_ = 1 if "left" in m else -1
        put(B, m, "rotation", P([0, 30 * s_, 0], [0, -10 * s_, 0], [0, -12 * s_, 0]))
    for up, lo, sd in R["arms"]:
        if R.get("wings"):
            put(B, up, "rotation", P([0, 0, 50 * sd], [-30, 0, -20 * sd], [-25, 0, -15 * sd]))
            put(B, lo, "rotation", P([0, 0, 20 * sd], [0, 0, -30 * sd], [0, 0, -25 * sd]))
        else:
            put(B, up, "rotation", P([30, 0, -35 * sd], [-95, 0, 10 * sd], [-85, 0, 14 * sd]))
            put(B, lo, "rotation", P([-60, 0, 0], [-10, 0, 0], [-35, 0, 0]))
    for up, lo, sd in R["legs"][:2]:
        put(B, up, "rotation", P([8, 0, 0], [-22, 0, 0], [-18, 0, 0]))
        put(B, lo, "rotation", P([10, 0, 0], [24, 0, 0], [20, 0, 0]))
    for i, t in enumerate(R["tail"]): put(B, t, "rotation", P([0, 8 + 3 * i, 0], [0, -12 - 4 * i, 0], [0, -6, 0]))
    return {"animation_length": T, "bones": B}


def seize_rip(name, R):
    """Got the mech: grip, wrench one way, wrench back, rip the arm off at 0.8 s and rear up with it."""
    B, T = {}, 1.6
    ts = [0, 0.3, 0.6, 0.8, 1.2, T]
    def P(*v): return list(zip(ts, [*v, Z]))
    put(B, R["core"], "rotation", P([14, 0, 0], [12, 18, 4], [8, -22, -4], [-14, 6, 0], [-10, 0, 0]))
    put(B, R["core"], "position", P([0, -2, -6], [0, -2, -5], [0, -1, -3], [0, 0, 4], [0, 0, 3]))
    for b in R["spine"]: put(B, b, "rotation", P([12, 0, 0], [10, 12, 0], [8, -14, 0], [-16, 0, 0], [-12, 0, 0]))
    put(B, R["head"], "rotation", P([12, 0, 0], [16, 24, 8], [16, -28, -8], [-28, 0, 0], [-22, 6, 0]))
    for j in R["jaw"]: put(B, j, "rotation", P([10, 0, 0], [6, 0, 0], [6, 0, 0], [48, 0, 0], [40, 0, 0]))
    for m in R.get("mandibles", []):
        s_ = 1 if "left" in m else -1
        put(B, m, "rotation", P([0, -12 * s_, 0], [0, -14 * s_, 0], [0, -14 * s_, 0], [0, 30 * s_, 0], [0, 24 * s_, 0]))
    for up, lo, sd in R["arms"]:
        if R.get("wings"):
            put(B, up, "rotation", P([-25, 0, -15 * sd], [-20, 0, -10 * sd], [-20, 0, -10 * sd], [0, 0, 55 * sd], [0, 0, 45 * sd]))
        else:
            put(B, up, "rotation", P([-85, 0, 12 * sd], [-60, 0, 20 * sd], [-30, 0, 26 * sd], [-140, 0, 30 * sd], [-120, 0, 24 * sd]))
            put(B, lo, "rotation", P([-35, 0, 0], [-50, 0, 0], [-60, 0, 0], [-20, 0, 0], [-30, 0, 0]))
    for up, lo, sd in R["legs"][:2]:
        put(B, up, "rotation", P([-18, 0, 0], [-10, 0, 0], [-10, 0, 0], [10, 0, 0], [6, 0, 0]))
        put(B, lo, "rotation", P([20, 0, 0], [14, 0, 0], [14, 0, 0], [8, 0, 0], [6, 0, 0]))
    for i, t in enumerate(R["tail"]): put(B, t, "rotation", P([0, -6, 0], [0, 14 + 4 * i, 0], [0, -18 - 4 * i, 0], [0, 10, 0], [0, 6, 0]))
    return {"animation_length": T, "bones": B}


def caught(name, R):
    """Countered: yanked forward by the throat, then a knee to the gut at 0.55 s."""
    B, T = {}, 0.85
    ts = [0, 0.15, 0.4, 0.58, T]
    def P(*v): return list(zip(ts, [Z, *v, Z]))
    put(B, R["core"], "rotation", P([16, 0, 0], [12, 0, 0], [-12, 0, 4], [-4, 0, 0]))
    for b in R["spine"]: put(B, b, "rotation", P([14, 0, 0], [10, 0, 0], [-12, 0, 0], [-4, 0, 0]))
    put(B, R["head"], "rotation", P([24, 0, 0], [18, -6, 0], [-26, 12, 6], [-8, 0, 0]))
    for j in R["jaw"]: put(B, j, "rotation", P([32, 0, 0], [26, 0, 0], [45, 0, 0], [15, 0, 0]))
    for up, lo, sd in R["arms"]:
        if not R.get("wings"): put(B, up, "rotation", P([-50, 0, -20 * sd], [-60, 0, -14 * sd], [10, 0, -30 * sd], [0, 0, -10 * sd]))
    for i, t in enumerate(R["tail"]): put(B, t, "rotation", P([0, -8, 0], [0, 6, 0], [0, 18 + 4 * i, 0], [0, 4, 0]))
    return {"animation_length": T, "bones": B}


def charge(name, R):
    """Bull rush: head down and pawing for 1.1 s, a pounding run until 3.2 s, then pull up."""
    B, T = {}, 3.6
    run = [1.1 + 0.15 * k for k in range(15)]                      # galloping keys up to 3.2 s
    def ch(base, amp, ph=0.0, wind=None, end=Z):
        """keyframes: wind-up pose, then base + amp * sin(cycle) while running"""
        w = wind if wind is not None else base
        fr = [(0, Z), (0.5, w), (1.1, base)]
        for k, t in enumerate(run[1:], 1):
            c = math.sin(k * math.pi / 2 + ph)
            fr.append((round(t, 3), [base[i] + amp[i] * c for i in range(3)]))
        fr.append((T, end))
        return fr
    put(B, R["core"], "rotation", ch([14, 0, 0], [3, 0, 2], wind=[18, 0, 0]))
    put(B, R["core"], "position", ch([0, -3, -4], [0, 1.2, 0], wind=[0, -4, 3]))
    for b in R["spine"]: put(B, b, "rotation", ch([10, 0, 0], [3, 0, 0], wind=[12, 0, 0]))
    put(B, R["head"], "rotation", ch([22, 0, 0], [4, 0, 0], ph=1.0, wind=[28, 0, 0]))
    for j in R["jaw"]: put(B, j, "rotation", ch([18, 0, 0], [6, 0, 0], ph=0.5, wind=[30, 0, 0]))
    for up, lo, sd in R["arms"]:
        if R.get("wings"):
            put(B, up, "rotation", ch([-10, 0, 25 * sd], [0, 0, 8 * sd]))
        else:
            put(B, up, "rotation", ch([-40, 0, -10 * sd], [35, 0, 0], ph=(0 if sd > 0 else math.pi), wind=[-20, 0, -15 * sd]))
            put(B, lo, "rotation", ch([-30, 0, 0], [20, 0, 0], ph=(0.6 if sd > 0 else math.pi + 0.6)))
    for k, (up, lo, sd) in enumerate(R["legs"]):
        ph = (0 if sd > 0 else math.pi) + k * 1.3
        put(B, up, "rotation", ch([-12, 0, 0], [32, 0, 0], ph=ph, wind=[-20 if k == 0 else 10, 0, 0]))
        put(B, lo, "rotation", ch([15, 0, 0], [22, 0, 0], ph=ph + 0.8, wind=[25, 0, 0]))
    for i, t in enumerate(R["tail"]): put(B, t, "rotation", ch([-8, 0, 0], [0, 10 + 3 * i, 0], ph=i * 0.6, wind=[-14, 8, 0]))
    return {"animation_length": T, "bones": B}


def quake(name, R):
    """Ground pound: rear up with everything raised, crash down at 1.2 s, hold in the crater, recover."""
    B, T = {}, 3.1
    ts = [0, 0.7, 1.05, 1.2, 1.6, 2.4, T]
    def P(*v): return list(zip(ts, [Z, *v, Z]))
    put(B, R["core"], "rotation", P([-22, 0, 0], [-28, 0, 0], [20, 0, 0], [16, 0, 0], [8, 0, 0]))
    put(B, R["core"], "position", P([0, 6, 3], [0, 8, 4], [0, -4, -3], [0, -4, -2], [0, -1, 0]))
    for b in R["spine"]: put(B, b, "rotation", P([-14, 0, 0], [-18, 0, 0], [16, 0, 0], [12, 0, 0], [5, 0, 0]))
    put(B, R["head"], "rotation", P([-30, 0, 0], [-36, 0, 0], [18, 0, 0], [10, 0, 0], [0, 0, 0]))
    for j in R["jaw"]: put(B, j, "rotation", P([40, 0, 0], [45, 0, 0], [20, 0, 0], [30, 0, 0], [10, 0, 0]))
    for m in R.get("mandibles", []):
        s_ = 1 if "left" in m else -1
        put(B, m, "rotation", P([0, 30 * s_, 0], [0, 34 * s_, 0], [0, -8 * s_, 0], [0, -6 * s_, 0], [0, 0, 0]))
    for up, lo, sd in R["arms"]:
        if R.get("wings"):
            put(B, up, "rotation", P([0, 0, 70 * sd], [0, 0, 80 * sd], [0, 0, -30 * sd], [0, 0, -20 * sd], [0, 0, 0]))
        else:
            put(B, up, "rotation", P([-150, 0, 20 * sd], [-165, 0, 15 * sd], [-40, 0, 5 * sd], [-45, 0, 8 * sd], [-15, 0, 0]))
            put(B, lo, "rotation", P([-40, 0, 0], [-30, 0, 0], [-15, 0, 0], [-20, 0, 0], [-10, 0, 0]))
    for k, (up, lo, sd) in enumerate(R["legs"]):
        if k == 0:
            put(B, up, "rotation", P([-30, 0, 0], [-38, 0, 0], [10, 0, 0], [8, 0, 0], [0, 0, 0]))
            put(B, lo, "rotation", P([25, 0, 0], [30, 0, 0], [10, 0, 0], [8, 0, 0], [0, 0, 0]))
        else:
            put(B, up, "rotation", P([10, 0, 0], [14, 0, 0], [-10, 0, 0], [-8, 0, 0], [0, 0, 0]))
            put(B, lo, "rotation", P([-10, 0, 0], [-12, 0, 0], [20, 0, 0], [16, 0, 0], [0, 0, 0]))
    for i, t in enumerate(R["tail"]): put(B, t, "rotation", P([12, 0, 0], [16, 0, 0], [-14, 0, 0], [-8, 0, 0], [0, 0, 0]))
    return {"animation_length": T, "bones": B}


def frenzy(name, R):
    """Enraged flurry: left claw at 0.6 s, right claw at 1.3 s, a lunging bite at 2.0 s."""
    B, T = {}, 2.7
    ts = [0, 0.4, 0.6, 0.9, 1.1, 1.3, 1.6, 1.8, 2.0, 2.3, T]
    def P(*v): return list(zip(ts, [Z, *v, Z]))
    put(B, R["core"], "rotation", P([-6, 14, 0], [10, -14, 0], [0, -10, 0], [-6, -14, 0], [10, 14, 0], [0, 6, 0], [-10, 0, 0], [18, 0, 0], [10, 0, 0]))
    put(B, R["core"], "position", P([0, 0, 2], [0, -1, -4], [0, 0, 0], [0, 0, 2], [0, -1, -4], [0, 0, 0], [0, 1, 3], [0, -2, -8], [0, -1, -4]))
    for b in R["spine"]: put(B, b, "rotation", P([-4, 10, 0], [8, -10, 0], [0, -6, 0], [-4, -10, 0], [8, 10, 0], [0, 4, 0], [-8, 0, 0], [14, 0, 0], [8, 0, 0]))
    put(B, R["head"], "rotation", P([-8, 10, 0], [6, -16, 0], [0, -8, 0], [-8, -10, 0], [6, 16, 0], [0, 6, 0], [-25, 0, 0], [18, 0, 0], [10, 0, 0]))
    for j in R["jaw"]: put(B, j, "rotation", P([20, 0, 0], [30, 0, 0], [10, 0, 0], [20, 0, 0], [30, 0, 0], [10, 0, 0], [50, 0, 0], [5, 0, 0], [10, 0, 0]))
    for up, lo, sd in R["arms"]:
        first = sd > 0
        if R.get("wings"):
            a = [0, 0, 50 * sd]; b = [-30, 0, -30 * sd]; r = [0, 0, 10 * sd]
            seq = [a, b, r, r, r, r, r, r, r] if first else [r, r, r, a, b, r, r, r, r]
            put(B, up, "rotation", P(*seq))
        else:
            wind, swipe, rest = [40, 0, -60 * sd], [-100, 0, 30 * sd], [-30, 0, -5 * sd]
            seq = [wind, swipe, rest, rest, rest, rest, [-50, 0, -10 * sd], [-70, 0, 0], rest] if first else \
                  [rest, rest, rest, wind, swipe, rest, [-50, 0, -10 * sd], [-70, 0, 0], rest]
            put(B, up, "rotation", P(*seq))
            put(B, lo, "rotation", P(*([[-50, 0, 0], [-5, 0, 0]] + [[-25, 0, 0]] * 7 if first else
                                        [[-25, 0, 0]] * 3 + [[-50, 0, 0], [-5, 0, 0]] + [[-25, 0, 0]] * 4)))
    for up, lo, sd in R["legs"][:2]:
        put(B, up, "rotation", P(*([[-6, 0, 0]] * 7 + [[-20, 0, 0], [-10, 0, 0]])))
        put(B, lo, "rotation", P(*([[8, 0, 0]] * 7 + [[22, 0, 0], [12, 0, 0]])))
    for i, t in enumerate(R["tail"]):
        put(B, t, "rotation", P(*[[0, (14 + 4 * i) * (1 if k % 2 == 0 else -1), 0] for k in range(9)]))
    return {"animation_length": T, "bones": B}


def finished(name, R):
    """Finished off by a mech: head seized and wrenched back, then a fist through the chest at 1.7 s; it sags."""
    B, T = {}, 3.0
    ts = [0, 0.35, 1.2, 1.45, 1.7, 1.9, 2.5, T]
    def P(*v): return list(zip(ts, [Z, *v]))
    put(B, R["core"], "rotation", P([8, 0, 0], [-10, 8, 0], [-8, 10, 0], [16, -4, 0], [12, -2, 0], [20, 0, 6], [24, 0, 8]))
    put(B, R["core"], "position", P([0, 0, -3], [0, 1, -2], [0, 1, -2], [0, -1, 4], [0, -1, 3], [0, -4, 2], [0, -6, 2]))
    for b in R["spine"]: put(B, b, "rotation", P([6, 0, 0], [-16, 10, 0], [-14, 12, 0], [12, -6, 0], [10, -4, 0], [16, 0, 0], [18, 0, 0]))
    put(B, R["head"], "rotation", P([10, 0, 0], [-34, 22, 8], [-30, 24, 8], [-10, 0, 0], [-6, 0, 0], [20, 6, 4], [26, 8, 6]))
    for j in R["jaw"]: put(B, j, "rotation", P([20, 0, 0], [45, 0, 0], [45, 0, 0], [60, 0, 0], [55, 0, 0], [30, 0, 0], [24, 0, 0]))
    for m in R.get("mandibles", []):
        s_ = 1 if "left" in m else -1
        put(B, m, "rotation", P([0, 10 * s_, 0], [0, 30 * s_, 0], [0, 30 * s_, 0], [0, 40 * s_, 0], [0, 35 * s_, 0], [0, 10 * s_, 0], [0, 6 * s_, 0]))
    for up, lo, sd in R["arms"]:
        if R.get("wings"):
            put(B, up, "rotation", P([0, 0, 20 * sd], [0, 0, 50 * sd], [0, 0, 50 * sd], [0, 0, 70 * sd], [0, 0, 60 * sd], [0, 0, 10 * sd], [0, 0, 0]))
        else:
            put(B, up, "rotation", P([-50, 0, -20 * sd], [-70, 0, -10 * sd], [-70, 0, -12 * sd], [20, 0, -30 * sd], [15, 0, -26 * sd], [10, 0, -10 * sd], [8, 0, -6 * sd]))
    for i, t in enumerate(R["tail"]): put(B, t, "rotation", P([0, 4, 0], [0, -12, 0], [0, -14, 0], [10, 18, 0], [8, 14, 0], [0, 4, 0], [0, 2, 0]))
    return {"animation_length": T, "bones": B}


def to_json(a, have):
    out = {"animation_length": a["animation_length"], "bones": {}}
    if a.get("loop"): out["loop"] = True
    for b, chans in a["bones"].items():
        if b in have:
            out["bones"][b] = {k: kf(v) for k, v in chans.items()}
    return out


def ground(name, geo, anim_json, low_from, low_to):
    """Add a root lift so the toppled body lies on the ground instead of half inside it."""
    length = float(anim_json["animation_length"])
    root = anim_json["bones"].setdefault("root", {})
    keys = {}
    for t in np.linspace(0, length, 19):
        pts = _body_points(geo["bones"], _bone_matrices(geo["bones"], _pose_at(anim_json, t)))
        low = float(np.percentile(pts[:, 1], 3))
        lying = low_from <= t <= low_to
        lift = -low if lying else max(0.0, -low)
        keys[f"{t:.4g}" if t else "0.0"] = {"vector": [0.0, float(lift), 0.0], "easing": "linear"}
    root["position"] = keys


def add_reactions(name):
    R = ROLES[name]
    geo = json.load(open(f"{ASSETS}/geo/entity/{name}.geo.json"))["minecraft:geometry"][0]
    have = {b["name"] for b in geo["bones"]}
    path = f"{ASSETS}/animations/entity/{name}.animation.json"
    an = json.load(open(path))
    A = an["animations"]
    A[f"animation.{name}.flinch"] = to_json(flinch(R), have)
    A[f"animation.{name}.stagger"] = to_json(stagger(R), have)
    kd = to_json(knockdown(R), have)
    ground(name, geo, kd, 0.55, 2.5)
    A[f"animation.{name}.knockdown"] = kd
    A[f"animation.{name}.held"] = to_json(held(R), have)
    A[f"animation.{name}.grapple"] = to_json(grapple(name, R), have)
    A[f"animation.{name}.seize"] = to_json(seize(name, R), have)
    A[f"animation.{name}.seize_rip"] = to_json(seize_rip(name, R), have)
    A[f"animation.{name}.charge"] = to_json(charge(name, R), have)
    A[f"animation.{name}.finished"] = to_json(finished(name, R), have)
    A[f"animation.{name}.quake"] = to_json(quake(name, R), have)
    A[f"animation.{name}.frenzy"] = to_json(frenzy(name, R), have)
    A[f"animation.{name}.caught"] = to_json(caught(name, R), have)
    json.dump(an, open(path, "w"))


if __name__ == "__main__":
    for n in ROLES:
        add_reactions(n)
        print("reactions:", n)
