"""Animations for the v0.4 kaiju."""
import math
from gen_anims import anim, save, cyc, leg_cycle, merge, Z


def wave(Tm, bones, amp, phase_step, axis=1, base=None):
    """Travelling sine wave along a chain of bones (slithering / tail swishing)."""
    out = {}
    n = 8
    for i, b in enumerate(bones):
        frames = []
        for k in range(n + 1):
            t = Tm * k / n
            v = [0, 0, 0] if base is None else list(base[i])
            v[axis] += amp * math.sin(2 * math.pi * (k / n) - i * phase_step)
            frames.append((t, v))
        out[b] = {"rotation": frames}
    return out


def tidewrath_anims(have):
    tail = ["tail1", "tail2", "tail3", "tail4", "tail5", "tail_fin"]
    rise = ["rise1", "rise2", "rise3"]
    A = {}
    A["idle"] = anim(4.0, True, merge(wave(4.0, tail, 6, 0.7), wave(4.0, rise, 2.5, 0.8, axis=2), {
        "head": {"rotation": cyc(4, [Z, [4, 6, 0], Z, [4, -6, 0]])},
        "jaw": {"rotation": cyc(4, [[3, 0, 0], [9, 0, 0]])},
        "hood": {"scale": cyc(4, [[1, 1, 1], [1.06, 1.04, 1]])}}), have)
    A["walk"] = anim(2.0, True, merge(wave(2.0, tail, 22, 0.9), wave(2.0, rise, 6, 0.6, axis=2),
                                      {"body0": {"rotation": cyc(2, [[0, 8, 0], [0, -8, 0]])}}), have)
    A["run"] = anim(1.0, True, merge(wave(1.0, tail, 30, 1.0), {
        "rise1": {"rotation": cyc(1, [[30, 6, 0], [30, -6, 0]])}, "rise2": {"rotation": cyc(1, [[20, -4, 0], [20, 4, 0]])},
        "rise3": {"rotation": cyc(1, [[15, 0, 0], [15, 0, 0]])}, "head": {"rotation": cyc(1, [[-20, 0, 0], [-18, 0, 0]])},
        "body0": {"rotation": cyc(1, [[0, 12, 0], [0, -12, 0]])}}), have)
    A["strike"] = anim(1.2, False, {
        "rise1": {"rotation": [(0, Z), (0.4, [-15, 0, 0]), (0.6, [35, 0, 0]), (0.85, [30, 0, 0]), (1.2, Z)]},
        "rise2": {"rotation": [(0, Z), (0.4, [-12, 0, 0]), (0.6, [25, 0, 0]), (1.2, Z)]},
        "rise3": {"rotation": [(0, Z), (0.4, [-8, 0, 0]), (0.6, [15, 0, 0]), (1.2, Z)]},
        "jaw": {"rotation": [(0, Z), (0.4, [55, 0, 0]), (0.58, [55, 0, 0]), (0.65, Z), (1.2, Z)]},
        "hood": {"scale": [(0, [1, 1, 1]), (0.4, [1.2, 1.15, 1]), (1.2, [1, 1, 1])]}}, have)
    A["geyser"] = anim(2.0, False, {
        "hood": {"scale": [(0, [1, 1, 1]), (0.5, [1.3, 1.25, 1]), (1.6, [1.3, 1.25, 1]), (2.0, [1, 1, 1])]},
        "rise1": {"rotation": [(0, Z), (0.5, [-12, 0, 0]), (0.8, [20, 0, 0]), (1.6, [15, 0, 0]), (2.0, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-25, 0, 0]), (0.8, [20, 0, 0]), (2.0, Z)]},
        "jaw": {"rotation": [(0, Z), (0.5, [45, 0, 0]), (1.6, [40, 0, 0]), (2.0, Z)]}}, have)
    A["coil"] = anim(1.8, False, merge({
        "body0": {"rotation": [(0, Z), (0.4, [0, -40, 0]), (1.0, [0, 60, 0]), (1.8, Z)]},
        "rise1": {"rotation": [(0, Z), (0.4, [0, 10, 0]), (1.0, [0, -20, 0]), (1.8, Z)]}},
        {b: {"rotation": [(0, Z), (0.4, [0, 25 + 5 * i, 0]), (1.0, [0, -40 - 6 * i, 0]), (1.8, Z)]} for i, b in enumerate(tail)}), have)
    A["pulse"] = anim(2.2, False, {
        "hood": {"scale": [(0, [1, 1, 1])] + [(0.4 + 0.2 * i, [1.35 if i % 2 == 0 else 1.15, 1.3 if i % 2 == 0 else 1.1, 1]) for i in range(8)] + [(2.2, [1, 1, 1])]},
        "head": {"rotation": [(0, Z), (0.4, [10, 0, 0]), (1.8, [10, 0, 0]), (2.2, Z)]},
        "jaw": {"rotation": [(0, Z), (0.4, [40, 0, 0]), (1.8, [40, 0, 0]), (2.2, Z)]}}, have)
    A["roar"] = anim(2.4, False, {
        "rise1": {"rotation": [(0, Z), (0.5, [-15, 0, 0]), (1.8, [-12, 0, 0]), (2.4, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-35, 0, 0]), (1.1, [-32, 5, 0]), (1.3, [-32, -5, 0]), (1.8, [-30, 0, 0]), (2.4, Z)]},
        "jaw": {"rotation": [(0, Z), (0.6, [60, 0, 0]), (1.8, [55, 0, 0]), (2.4, Z)]},
        "hood": {"scale": [(0, [1, 1, 1]), (0.5, [1.3, 1.25, 1]), (1.8, [1.3, 1.25, 1]), (2.4, [1, 1, 1])]}}, have)
    A["emerge"] = anim(4.0, False, merge(wave(1.0, tail, 15, 1.0), {
        "root": {"position": [(0, [0, -80, 0]), (2.8, [0, -3, 0]), (3.2, Z), (4.0, Z)]},
        "head": {"rotation": [(0, [-30, 0, 0]), (3.0, [-30, 0, 0]), (4.0, Z)]},
        "jaw": {"rotation": [(0, Z), (2.8, [20, 0, 0]), (3.2, [55, 0, 0]), (4.0, Z)]}}), have)
    A["death"] = anim(3.0, "hold", {
        "rise1": {"rotation": [(0, Z), (0.8, [-20, 0, 0]), (2.2, [80, 0, 10]), (3.0, [82, 0, 10])]},
        "rise2": {"rotation": [(0, Z), (2.2, [10, 0, 0]), (3.0, [10, 0, 0])]},
        "head": {"rotation": [(0, Z), (0.8, [-30, 0, 0]), (2.2, [20, 0, 20]), (3.0, [20, 0, 20])]},
        "jaw": {"rotation": [(0, Z), (0.8, [50, 0, 0]), (3.0, [35, 0, 0])]},
        "hood": {"scale": [(0, [1, 1, 1]), (2.2, [0.7, 0.6, 1]), (3.0, [0.7, 0.6, 1])]}}, have)
    save("tidewrath", A)


def magmaroth_anims(have):
    A = {}
    A["idle"] = anim(3.6, True, {
        "torso": {"rotation": cyc(3.6, [Z, [-2, 0, 0]])}, "head": {"rotation": cyc(3.6, [Z, [3, 4, 0], Z, [3, -4, 0]])},
        "jaw": {"rotation": cyc(3.6, [[2, 0, 0], [6, 0, 0]])},
        "vent": {"scale": cyc(3.6, [[1, 1, 1], [1.04, 1.06, 1.04]])},
        "left_arm": {"rotation": cyc(3.6, [[-4, 0, -3], [-2, 0, -5]])}, "right_arm": {"rotation": cyc(3.6, [[-4, 0, 3], [-2, 0, 5]])},
        "tail": {"rotation": cyc(3.6, [[0, 6, 0], [0, -6, 0]])}}, have)

    def gait(Tm, swing, lean):
        l1, s1, f1 = leg_cycle(Tm, 0, swing, 40)
        l2, s2, f2 = leg_cycle(Tm, Tm / 2, swing, 40)
        return {"left_leg": {"rotation": l1}, "left_shin": {"rotation": s1}, "left_foot": {"rotation": f1},
                "right_leg": {"rotation": l2}, "right_shin": {"rotation": s2}, "right_foot": {"rotation": f2},
                "hips": {"position": cyc(Tm, [[0, -2, 0], [0, 0.8, 0], [0, -2, 0], [0, 0.8, 0]]), "rotation": cyc(Tm, [[0, 5, 3], Z, [0, -5, -3], Z])},
                "torso": {"rotation": cyc(Tm, [[lean, -6, -2], [lean - 2, 0, 0], [lean, 6, 2], [lean - 2, 0, 0]])},
                "left_arm": {"rotation": cyc(Tm, [[swing * 0.6, 0, -4], [0, 0, -4], [-swing * 0.6, 0, -4], [0, 0, -4]])},
                "right_arm": {"rotation": cyc(Tm, [[-swing * 0.6, 0, 4], [0, 0, 4], [swing * 0.6, 0, 4], [0, 0, 4]])},
                "tail": {"rotation": cyc(Tm, [[0, -8, 0], Z, [0, 8, 0], Z])}}
    A["walk"] = anim(2.4, True, gait(2.4, 22, 3), have)
    A["run"] = anim(1.2, True, gait(1.2, 34, 18), have)
    A["punch"] = anim(1.2, False, {
        "right_arm": {"rotation": [(0, Z), (0.35, [30, 0, 15]), (0.55, [-95, 0, 0]), (0.8, [-90, 0, 0]), (1.2, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.35, [-60, 0, 0]), (0.55, Z), (1.2, Z)]},
        "torso": {"rotation": [(0, Z), (0.35, [0, 20, 0]), (0.55, [8, -18, 0]), (1.2, Z)]}}, have)
    A["smash"] = anim(1.8, False, {
        "left_arm": {"rotation": [(0, Z), (0.6, [-170, 0, -10]), (0.85, [-40, 0, 0]), (1.3, [-35, 0, 0]), (1.8, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-170, 0, 10]), (0.85, [-40, 0, 0]), (1.3, [-35, 0, 0]), (1.8, Z)]},
        "torso": {"rotation": [(0, Z), (0.6, [-15, 0, 0]), (0.85, [30, 0, 0]), (1.3, [26, 0, 0]), (1.8, Z)]},
        "hips": {"position": [(0, Z), (0.6, [0, 2, 0]), (0.85, [0, -5, 0]), (1.8, Z)]},
        "jaw": {"rotation": [(0, Z), (0.6, [30, 0, 0]), (0.9, [10, 0, 0]), (1.8, Z)]}}, have)
    A["breath"] = anim(2.6, False, {
        "head": {"rotation": [(0, Z), (0.4, [-15, 0, 0]), (0.6, [12, 0, 0]), (2.2, [10, 0, 0]), (2.6, Z)]},
        "jaw": {"rotation": [(0, Z), (0.5, [10, 0, 0]), (0.7, [50, 0, 0]), (2.2, [48, 0, 0]), (2.6, Z)]},
        "torso": {"rotation": [(0, Z), (0.4, [-8, 0, 0]), (0.7, [8, 0, 0]), (2.2, [6, 0, 0]), (2.6, Z)]}}, have)
    A["eruption"] = anim(2.4, False, {
        "torso": {"rotation": [(0, Z), (0.6, [25, 0, 0]), (1.8, [22, 0, 0]), (2.4, Z)]},
        "vent": {"scale": [(0, [1, 1, 1]), (0.6, [0.9, 0.85, 0.9])] + [(0.8 + 0.2 * i, [1.2 if i % 2 == 0 else 1.05, 1.3 if i % 2 == 0 else 1.1, 1.2 if i % 2 == 0 else 1.05]) for i in range(5)] + [(2.4, [1, 1, 1])]},
        "left_arm": {"rotation": [(0, Z), (0.6, [-20, 0, -30]), (1.8, [-20, 0, -30]), (2.4, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-20, 0, 30]), (1.8, [-20, 0, 30]), (2.4, Z)]},
        "head": {"rotation": [(0, Z), (0.6, [-20, 0, 0]), (1.8, [-20, 0, 0]), (2.4, Z)]}}, have)
    A["wave"] = anim(2.0, False, {
        "left_arm": {"rotation": [(0, Z), (0.6, [-120, 0, -20]), (0.9, [-60, 0, 0]), (1.4, [-55, 0, 0]), (2.0, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-120, 0, 20]), (0.9, [-60, 0, 0]), (1.4, [-55, 0, 0]), (2.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.6, [-10, 0, 0]), (0.9, [35, 0, 0]), (1.4, [32, 0, 0]), (2.0, Z)]},
        "hips": {"position": [(0, Z), (0.9, [0, -6, 0]), (1.4, [0, -6, 0]), (2.0, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.9, [-30, 0, -10]), (1.4, [-30, 0, -10]), (2.0, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.9, [-30, 0, 10]), (1.4, [-30, 0, 10]), (2.0, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.9, [45, 0, 0]), (1.4, [45, 0, 0]), (2.0, Z)]},
        "right_shin": {"rotation": [(0, Z), (0.9, [45, 0, 0]), (1.4, [45, 0, 0]), (2.0, Z)]}}, have)
    A["roar"] = anim(2.5, False, {
        "torso": {"rotation": [(0, Z), (0.5, [-18, 0, 0]), (1.8, [-15, 0, 0]), (2.5, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-30, 0, 0]), (1.1, [-28, 4, 0]), (1.3, [-28, -4, 0]), (1.8, [-25, 0, 0]), (2.5, Z)]},
        "jaw": {"rotation": [(0, Z), (0.6, [55, 0, 0]), (1.8, [52, 0, 0]), (2.5, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.6, [-50, 0, -50]), (1.8, [-50, 0, -50]), (2.5, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-50, 0, 50]), (1.8, [-50, 0, 50]), (2.5, Z)]},
        "vent": {"scale": [(0, [1, 1, 1]), (0.6, [1.15, 1.25, 1.15]), (1.8, [1.15, 1.25, 1.15]), (2.5, [1, 1, 1])]}}, have)
    A["emerge"] = anim(4.0, False, {
        "root": {"position": [(0, [0, -88, 0]), (2.8, [0, -4, 0]), (3.2, Z), (4.0, Z)]},
        "torso": {"rotation": [(0, [25, 0, 0]), (2.8, [-12, 0, 0]), (4.0, Z)]},
        "left_arm": {"rotation": [(0, [-160, 0, -10]), (2.6, [-110, 0, -20]), (3.3, [-30, 0, -40]), (4.0, Z)]},
        "right_arm": {"rotation": [(0, [-160, 0, 10]), (2.6, [-110, 0, 20]), (3.3, [-30, 0, 40]), (4.0, Z)]},
        "jaw": {"rotation": [(0, Z), (3.0, [50, 0, 0]), (4.0, Z)]}}, have)
    A["death"] = anim(3.0, "hold", {
        "root": {"rotation": [(0, Z), (1.0, [-8, 0, 0]), (2.2, [85, 0, 0]), (2.5, [80, 0, 0]), (3.0, [85, 0, 0])]},
        "left_arm": {"rotation": [(0, Z), (2.2, [-120, 0, -20]), (3.0, [-120, 0, -20])]},
        "right_arm": {"rotation": [(0, Z), (2.2, [-110, 0, 30]), (3.0, [-110, 0, 30])]},
        "jaw": {"rotation": [(0, Z), (0.8, [50, 0, 0]), (3.0, [30, 0, 0])]},
        "vent": {"scale": [(0, [1, 1, 1]), (2.5, [0.9, 0.6, 0.9]), (3.0, [0.9, 0.6, 0.9])]}}, have)
    save("magmaroth", A)


def broodmother_anims(have):
    A = {}
    legs = [f"{s}_leg{i}" for s in ("left", "right") for i in range(3)]

    def legwalk(Tm, amp, lift):
        out = {}
        for s in ("left", "right"):
            sg = 1 if s == "left" else -1
            for i in range(3):
                ph = (i + (0 if s == "left" else 1)) % 2 * 0.5
                out[f"{s}_leg{i}"] = {"rotation": [(Tm * k / 4, [0, sg * amp * math.cos(2 * math.pi * (k / 4 + ph)), 0]) for k in range(5)]}
                out[f"{s}_leg{i}_tip"] = {"rotation": [(Tm * k / 4, [0, 0, sg * lift * max(0, math.sin(2 * math.pi * (k / 4 + ph)))]) for k in range(5)]}
        return out
    A["idle"] = anim(3.0, True, merge({
        "abdomen": {"scale": cyc(3, [[1, 1, 1], [1.04, 1.05, 1.04]]), "rotation": cyc(3, [Z, [2, 0, 0]])},
        "body": {"position": cyc(3, [Z, [0, -0.6, 0]])},
        "left_mandible": {"rotation": cyc(3, [[0, 0, 0], [0, -12, 0]])}, "right_mandible": {"rotation": cyc(3, [[0, 0, 0], [0, 12, 0]])},
        "left_pincer": {"rotation": cyc(3, [[-5, 0, 0], [-10, 4, 0]])}, "right_pincer": {"rotation": cyc(3, [[-5, 0, 0], [-10, -4, 0]])}},
        legwalk(3.0, 2, 3)), have)
    A["walk"] = anim(1.6, True, merge(legwalk(1.6, 14, 12), {"body": {"position": cyc(1.6, [[0, -0.8, 0], [0, 0.6, 0]])},
                                                              "abdomen": {"rotation": cyc(1.6, [[0, 4, 0], [0, -4, 0]])}}), have)
    A["run"] = anim(0.8, True, merge(legwalk(0.8, 20, 16), {"body": {"rotation": cyc(0.8, [[6, 0, 0], [8, 0, 0]])},
                                                             "abdomen": {"rotation": cyc(0.8, [[-6, 6, 0], [-6, -6, 0]])}}), have)
    A["pincer"] = anim(1.2, False, {
        "left_pincer": {"rotation": [(0, Z), (0.4, [-40, -20, 0]), (0.6, [25, 15, 0]), (1.2, Z)]},
        "right_pincer": {"rotation": [(0, Z), (0.45, [-40, 20, 0]), (0.65, [25, -15, 0]), (1.2, Z)]},
        "left_pincer_claw": {"rotation": [(0, Z), (0.4, [0, -20, 0]), (0.6, [0, 10, 0]), (1.2, Z)]},
        "right_pincer_claw": {"rotation": [(0, Z), (0.45, [0, 20, 0]), (0.65, [0, -10, 0]), (1.2, Z)]},
        "body": {"rotation": [(0, Z), (0.4, [-8, 0, 0]), (0.6, [10, 0, 0]), (1.2, Z)]}}, have)
    A["brood"] = anim(2.0, False, {
        "abdomen": {"scale": [(0, [1, 1, 1]), (0.6, [1.15, 1.2, 1.15]), (0.8, [0.95, 0.9, 0.95]), (1.2, [1.12, 1.15, 1.12]), (1.4, [0.95, 0.9, 0.95]), (2.0, [1, 1, 1])],
                    "rotation": [(0, Z), (0.6, [-15, 0, 0]), (1.4, [-12, 0, 0]), (2.0, Z)]},
        "body": {"position": [(0, Z), (0.6, [0, -3, 0]), (1.4, [0, -3, 0]), (2.0, Z)]}}, have)
    A["web"] = anim(1.4, False, {
        "head": {"rotation": [(0, Z), (0.4, [-20, 0, 0]), (0.7, [10, 0, 0]), (1.4, Z)]},
        "left_mandible": {"rotation": [(0, Z), (0.5, [0, -25, 0]), (0.8, [0, 5, 0]), (1.4, Z)]},
        "right_mandible": {"rotation": [(0, Z), (0.5, [0, 25, 0]), (0.8, [0, -5, 0]), (1.4, Z)]},
        "abdomen": {"rotation": [(0, Z), (0.4, [20, 0, 0]), (0.7, [-10, 0, 0]), (1.4, Z)]}}, have)
    A["leap"] = anim(2.4, False, merge({
        "body": {"position": [(0, Z), (0.4, [0, -6, 0]), (0.6, [0, 2, 0]), (2.0, Z), (2.2, [0, -4, 0]), (2.4, Z)],
                 "rotation": [(0, Z), (0.4, [10, 0, 0]), (0.6, [-20, 0, 0]), (1.6, [10, 0, 0]), (2.4, Z)]}},
        {f"{s}_leg{i}_tip": {"rotation": [(0, Z), (0.4, [0, 0, (20 if s == 'left' else -20)]), (0.6, [0, 0, (-25 if s == 'left' else 25)]),
                                         (2.0, [0, 0, (-10 if s == 'left' else 10)]), (2.4, Z)]} for s in ("left", "right") for i in range(3)}), have)
    A["roar"] = anim(2.2, False, {
        "body": {"rotation": [(0, Z), (0.5, [-20, 0, 0]), (1.6, [-18, 0, 0]), (2.2, Z)]},
        "left_pincer": {"rotation": [(0, Z), (0.5, [-60, -30, 0]), (1.6, [-60, -30, 0]), (2.2, Z)]},
        "right_pincer": {"rotation": [(0, Z), (0.5, [-60, 30, 0]), (1.6, [-60, 30, 0]), (2.2, Z)]},
        "left_mandible": {"rotation": [(0, Z), (0.5, [0, -30, 0]), (0.7, [0, 0, 0]), (0.9, [0, -30, 0]), (1.1, Z), (1.3, [0, -30, 0]), (2.2, Z)]},
        "right_mandible": {"rotation": [(0, Z), (0.5, [0, 30, 0]), (0.7, [0, 0, 0]), (0.9, [0, 30, 0]), (1.1, Z), (1.3, [0, 30, 0]), (2.2, Z)]}}, have)
    A["emerge"] = anim(4.0, False, merge(legwalk(1.0, 10, 20), {"root": {"position": [(0, [0, -70, 0]), (3.0, [0, -2, 0]), (3.4, Z), (4.0, Z)]}}), have)
    A["death"] = anim(3.0, "hold", merge({
        "body": {"position": [(0, Z), (2.0, [0, -30, 0]), (3.0, [0, -30, 0])], "rotation": [(0, Z), (2.0, [0, 0, 15]), (3.0, [0, 0, 15])]}},
        {f"{s}_leg{i}_tip": {"rotation": [(0, Z), (2.0, [0, 0, (50 if s == 'left' else -50)]), (3.0, [0, 0, (55 if s == 'left' else -55)])]} for s in ("left", "right") for i in range(3)},
        {f"{s}_leg{i}": {"rotation": [(0, Z), (2.0, [0, 0, (-20 if s == 'left' else 20)]), (3.0, [0, 0, (-20 if s == 'left' else 20)])]} for s in ("left", "right") for i in range(3)}), have)
    save("broodmother", A)


def parasite_anims(have):
    A = {}
    legs = {f"{s}_leg{i}": {"rotation": cyc(0.4, [[0, (25 if (i + (s == 'right')) % 2 else -25), 0], [0, (-25 if (i + (s == 'right')) % 2 else 25), 0]])}
            for s in ("left", "right") for i in range(3)}
    A["idle"] = anim(2.0, True, {"body": {"position": cyc(2, [Z, [0, -0.3, 0]])}, "head": {"rotation": cyc(2, [Z, [0, 10, 0], Z, [0, -10, 0]])}}, have)
    A["walk"] = anim(0.4, True, merge(legs, {"body": {"position": cyc(0.4, [Z, [0, 0.3, 0]])}}), have)
    A["bite"] = anim(0.5, False, {"head": {"rotation": [(0, Z), (0.2, [-30, 0, 0]), (0.3, [25, 0, 0]), (0.5, Z)]},
                                   "body": {"position": [(0, Z), (0.2, [0, 0, 1]), (0.3, [0, 0, -2]), (0.5, Z)]}}, have)
    A["death"] = anim(1.0, "hold", {"body": {"rotation": [(0, Z), (1.0, [0, 0, 180])], "position": [(0, Z), (1.0, [0, 6, 0])]}}, have)
    save("parasite", A)
