"""v0.12 sounds: a voice of its own for every kaiju, the new weapons, hydraulics, collapsing buildings and the new kaiju
attacks. Same toolkit as gen_sounds.py (synthesised, no samples)."""
import numpy as np
from gen_sounds import (SR, band, osc, curve, env, partials, formants, crackle, reverb, sat, finish, noise, voice)


def _t(n):
    return np.arange(n) / SR


def am(n, rng, lo, hi, depth):
    """Random amplitude wobble (bubbling, flutter)."""
    return 1 - depth + depth * np.abs(band(rng.normal(size=n), lo, hi)) / 0.12


def clicks(n, rate_curve, rng, f=2500, decay=0.0015):
    """A train of chitin clicks whose rate follows rate_curve (Hz)."""
    out = np.zeros(n)
    ph = np.cumsum(rate_curve) / SR
    idx = np.nonzero(np.diff(np.floor(ph)) > 0)[0]
    L = int(decay * 8 * SR)
    t = np.arange(L) / SR
    for i in idx:
        k = np.sin(2 * np.pi * (f * (0.8 + 0.4 * rng.random())) * t) * np.exp(-t / decay)
        e = min(n, i + L)
        out[i:e] += k[:e - i] * (0.5 + rng.random() * 0.5)
    return out


# ================================================================ kaiju voices
# kind: roar (long), snarl (short attack cue), pain (hurt)
def v_gravemaw(kind, rng):
    n = int(SR * {"roar": 4.4, "snarl": 1.3, "pain": 1.7}[kind])
    if kind == "roar":
        a, b = 55 + rng.random() * 15, 90 + rng.random() * 20
        f0 = curve(n, [(0, a), (0.16, b * 1.15), (0.55, b), (0.85, a * 0.9), (1, a * 0.7)])
        x = voice(n, f0, rng, [0.2, 0.9, 1.0, 0.95, 0.6, 0.2], rough=0.5, breath=0.7)
        x *= curve(n, [(0, 0), (0.08, 1), (0.7, 0.9), (1, 0)])
        x = sat(x * 1.2 + band(rng.normal(size=n), 20, 80) * curve(n, [(0, 0), (0.1, 1), (1, 0)]) * 0.7, 2.3)
        return finish(reverb(x, 3.4, 0.34, rng))
    if kind == "snarl":
        f0 = curve(n, [(0, 80), (0.25, 135 + rng.random() * 25), (1, 90)])
        x = voice(n, f0, rng, [0.3, 1.0, 0.7, 0.2], rough=0.6, breath=0.8, bright=1.1)
        return finish(reverb(sat(x * curve(n, [(0, 0), (0.06, 1), (0.6, 0.7), (1, 0)]), 2.4), 1.8, 0.25, rng))
    f0 = curve(n, [(0, 130), (0.15, 230 + rng.random() * 30), (0.6, 170), (1, 100)])
    x = voice(n, f0, rng, [0.6, 1.0, 0.8, 0.3], rough=0.6, breath=1.0, bright=1.4, jitter=0.1, sub=0.3)
    return finish(reverb(sat(x * curve(n, [(0, 0), (0.05, 1), (0.5, 0.7), (1, 0)]), 2.6), 2.2, 0.3, rng))


def v_cragback(kind, rng):
    """Rock-hided: a very low, rough bellow with grinding stone and gravel under it."""
    n = int(SR * {"roar": 4.8, "snarl": 1.4, "pain": 1.9}[kind])
    t = _t(n)
    if kind == "roar":
        f0 = curve(n, [(0, 34), (0.2, 62), (0.6, 56), (1, 30)])
        open_ = [0.1, 0.7, 0.9, 0.8, 0.4, 0.1]
    elif kind == "snarl":
        f0 = curve(n, [(0, 40), (0.3, 75), (1, 45)])
        open_ = [0.2, 0.8, 0.5, 0.1]
    else:
        f0 = curve(n, [(0, 70), (0.15, 120), (0.7, 80), (1, 50)])
        open_ = [0.5, 1.0, 0.6, 0.2]
    x = voice(n, f0, rng, open_, rough=0.95, breath=0.5, bright=0.55, jitter=0.12, sub=0.9)
    grind = band(rng.normal(size=n), 60, 700) * am(n, rng, 8, 30, 0.8) * 0.6
    gravel = crackle(n, 900, rng, 700, 5000, 0.003, curve(n, [(0, 0.2), (0.2, 1), (1, 0.2)])) * 1.4
    shape = curve(n, [(0, 0), (0.08, 1), (0.75, 0.85), (1, 0)])
    x = sat((x + grind) * shape * 1.3, 2.6) + gravel * 0.2 * shape
    return finish(reverb(x, 3.2 if kind == "roar" else 2.0, 0.32, rng))


def v_skyreaver(kind, rng):
    """Raptor-like: a piercing, warbling screech with wind rushing through it."""
    n = int(SR * {"roar": 3.4, "snarl": 0.9, "pain": 1.3}[kind])
    t = _t(n)
    if kind == "roar":
        base = curve(n, [(0, 260), (0.12, 620), (0.5, 540), (0.8, 680), (1, 300)])
    elif kind == "snarl":
        base = curve(n, [(0, 420), (0.2, 900), (1, 500)])
    else:
        base = curve(n, [(0, 500), (0.1, 1100), (0.6, 700), (1, 380)])
    vib = 1 + 0.06 * np.sin(2 * np.pi * curve(n, [(0, 9), (1, 14)]).cumsum() / SR)
    f0 = base * vib
    src = osc(f0, "saw") * 0.7 + osc(f0 * 2.01, "sine") * 0.3 + band(rng.normal(size=n), 1500, 7000) * 0.35
    src *= am(n, rng, 25, 70, 0.45)
    x = formants(src, [lambda tf: 1200 + 600 * tf, lambda tf: 2800, lambda tf: 4200],
                 [lambda tf: 300, lambda tf: 500, lambda tf: 700], [lambda tf: 1.0, lambda tf: 0.8, lambda tf: 0.4])
    wind = band(rng.normal(size=n), 300, 2500) * curve(n, [(0, 0), (0.3, 0.5), (1, 0)]) * 0.4
    shape = curve(n, [(0, 0), (0.04, 1), (0.7, 0.8), (1, 0)])
    return finish(reverb(sat(x * shape * 1.4, 2.0) + wind, 2.6 if kind == "roar" else 1.6, 0.3, rng))


def v_tidewrath(kind, rng):
    """Deep-sea: a long whale-like moan that bends upward, wet and bubbling, heard as if through water."""
    n = int(SR * {"roar": 5.0, "snarl": 1.4, "pain": 1.8}[kind])
    if kind == "roar":
        f0 = curve(n, [(0, 70), (0.3, 150), (0.55, 120), (0.8, 175), (1, 90)])
        open_ = [0.3, 0.8, 0.6, 0.9, 0.3]
    elif kind == "snarl":
        f0 = curve(n, [(0, 90), (0.3, 160), (1, 100)])
        open_ = [0.4, 0.9, 0.3]
    else:
        f0 = curve(n, [(0, 160), (0.15, 280), (1, 120)])
        open_ = [0.6, 1.0, 0.4]
    x = voice(n, f0, rng, open_, rough=0.25, breath=0.4, bright=0.6, jitter=0.03, sub=0.6)
    x *= am(n, rng, 12, 35, 0.5)                                     # bubbling
    bubbles = crackle(n, 120, rng, 200, 1500, 0.012, curve(n, [(0, 0.3), (0.5, 1), (1, 0.4)])) * 2.0
    x = band(x, None, 2200) * curve(n, [(0, 0), (0.12, 1), (0.8, 0.9), (1, 0)])
    return finish(reverb(sat(x * 1.3, 1.8) + bubbles * 0.3, 4.0 if kind == "roar" else 2.5, 0.4, rng))


def v_magmaroth(kind, rng):
    """Volcanic: an enormous sub-bass bellow over hissing steam and crackling embers."""
    n = int(SR * {"roar": 5.0, "snarl": 1.5, "pain": 2.0}[kind])
    t = _t(n)
    if kind == "roar":
        f0 = curve(n, [(0, 28), (0.2, 52), (0.6, 46), (1, 24)])
    elif kind == "snarl":
        f0 = curve(n, [(0, 32), (0.3, 60), (1, 36)])
    else:
        f0 = curve(n, [(0, 60), (0.2, 110), (1, 45)])
    x = voice(n, f0, rng, [0.2, 0.9, 1.0, 0.6, 0.2], rough=0.7, breath=0.6, bright=0.5, jitter=0.08, sub=1.0)
    sub = osc(f0 * 0.5) * 0.8
    steam = band(rng.normal(size=n), 2500, 9000) * curve(n, [(0, 0), (0.15, 0.6), (0.6, 1.0), (1, 0)]) * 0.35
    embers = crackle(n, 400, rng, 1500, 7000, 0.002, curve(n, [(0, 0.3), (0.4, 1), (1, 0.5)])) * 1.4
    shape = curve(n, [(0, 0), (0.1, 1), (0.75, 0.85), (1, 0)])
    x = sat((x + sub) * shape * 1.4, 2.4) + (steam * 0.35 + embers * 0.12) * shape
    return finish(reverb(x, 3.6 if kind == "roar" else 2.2, 0.35, rng))


def v_broodmother(kind, rng):
    """Insectoid: rapid mandible chittering, a rasping stridulation and a hissing shriek."""
    n = int(SR * {"roar": 3.8, "snarl": 1.1, "pain": 1.4}[kind])
    t = _t(n)
    rate = curve(n, [(0, 18), (0.3, 55), (0.7, 70), (1, 25)]) if kind == "roar" else curve(n, [(0, 30), (0.4, 80), (1, 30)])
    chit = clicks(n, rate, rng, f=2600) + clicks(n, rate * 0.5, rng, f=1400, decay=0.003) * 0.7
    rasp_f = curve(n, [(0, 180), (0.4, 320), (1, 200)]) * (2.0 if kind == "pain" else 1.0)
    rasp = osc(rasp_f, "square") * (np.sin(2 * np.pi * 45 * t) > 0) * 0.35
    hiss = band(rng.normal(size=n), 2000, 8000) * curve(n, [(0, 0), (0.2, 0.8), (0.8, 1.0), (1, 0)]) * 0.6
    shriek = voice(n, rasp_f * 1.6, rng, [0.6, 1.0, 0.7], rough=0.8, breath=1.2, bright=1.8, jitter=0.15, sub=0.1) * 0.5
    shape = curve(n, [(0, 0), (0.05, 1), (0.8, 0.85), (1, 0)])
    x = (chit * 1.2 + rasp + hiss + shriek) * shape
    return finish(reverb(sat(x, 1.8), 2.4 if kind == "roar" else 1.4, 0.28, rng))


def v_voltspine(kind, rng):
    """Storm lizard: a hissing, rattling roar with an electric buzz riding on it and arcs snapping around it."""
    n = int(SR * {"roar": 4.2, "snarl": 1.2, "pain": 1.6}[kind])
    t = _t(n)
    if kind == "roar":
        f0 = curve(n, [(0, 90), (0.2, 170), (0.6, 150), (1, 80)])
        open_ = [0.3, 0.9, 1.0, 0.7, 0.2]
    elif kind == "snarl":
        f0 = curve(n, [(0, 120), (0.3, 210), (1, 130)])
        open_ = [0.4, 1.0, 0.3]
    else:
        f0 = curve(n, [(0, 200), (0.15, 340), (1, 150)])
        open_ = [0.6, 1.0, 0.4]
    x = voice(n, f0, rng, open_, rough=0.5, breath=1.1, bright=1.4, jitter=0.07, sub=0.4)
    hum = osc(np.full(n, 58.0) + 6 * np.sin(2 * np.pi * 0.7 * t), "square") * 0.3
    buzz = x * (0.75 + 0.25 * np.sign(np.sin(2 * np.pi * 116 * t)))            # mains-like buzz gating the voice
    rattle = band(rng.normal(size=n), 2500, 9000) * am(n, rng, 30, 80, 0.9) * 0.4
    arcs = crackle(n, 260, rng, 2500, 11000, 0.0008, curve(n, [(0, 0.3), (0.3, 1), (1, 0.4)])) * 2.4
    shape = curve(n, [(0, 0), (0.06, 1), (0.75, 0.85), (1, 0)])
    return finish(reverb(sat((buzz + hum) * shape * 1.3, 2.2) + (rattle + arcs * 0.4) * shape, 2.8 if kind == "roar" else 1.6, 0.3, rng))


VOICES = {"voltspine": v_voltspine, "gravemaw": v_gravemaw, "cragback": v_cragback, "skyreaver": v_skyreaver, "tidewrath": v_tidewrath,
          "magmaroth": v_magmaroth, "broodmother": v_broodmother}


def voice_fn(kaiju, kind):
    return lambda seed: VOICES[kaiju](kind, np.random.default_rng(seed))


# ================================================================ weapons
def railgun_charge(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.1)
    f = curve(n, [(0, 180), (1, 3200)]) ** 1.0
    whine = osc(f) * 0.6 + osc(f * 1.5) * 0.2
    whine *= curve(n, [(0, 0), (0.2, 0.6), (1, 1)])
    zap = crackle(n, 300, rng, 2000, 9000, 0.001, curve(n, [(0, 0.1), (1, 1)])) * 1.5
    hum = osc(np.full(n, 60.0), "saw") * 0.25 * curve(n, [(0, 0), (1, 1)])
    return finish(reverb(whine + zap + hum, 0.8, 0.2, rng), 0.8)


def railgun_fire(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 3.0)
    t = _t(n)
    crack = band(rng.normal(size=n), 800, 12000) * env(n, 0.0005, 0.03) * 2.0
    boom = osc(70 * np.exp(-t * 4) + 30) * env(n, 0.002, 0.4) * 1.5
    ping = partials(n, [1830, 2710, 4120, 5300], [0.5, 0.4, 0.3, 0.2], [0.5, 0.35, 0.25, 0.15], rng, 3)
    zing = osc(curve(n, [(0, 5200), (0.3, 1800), (1, 900)])) * env(n, 0.001, 0.25) * 0.4
    return finish(reverb(sat(crack + boom, 2.0) + ping * 0.4 + zing, 3.0, 0.3, rng))


def rotary_spin(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 0.9)
    f = curve(n, [(0, 30), (1, 140)])
    motor = osc(f, "saw") * 0.6 + osc(f * 4, "sine") * 0.25
    motor *= 1 + 0.3 * np.sin(2 * np.pi * np.cumsum(f * 6) / SR)
    clatter = crackle(n, 200, rng, 1500, 6000, 0.002, curve(n, [(0, 0.2), (1, 1)]))
    return finish(reverb(band(motor, 40, 5000) * curve(n, [(0, 0), (0.15, 1), (1, 1)]) + clatter * 0.5, 0.5, 0.15, rng), 0.7)


def rotary_fire(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 0.35)
    t = _t(n)
    shot = band(rng.normal(size=n), 150, 6000) * env(n, 0.0005, 0.02) * 1.6
    body = osc(110 * np.exp(-t * 20) + 60) * env(n, 0.001, 0.05)
    casing = partials(n, [3300, 5100], [0.06, 0.05], [0.2, 0.15], rng)
    return finish(reverb(sat(shot + body, 2.2) + casing, 0.6, 0.18, rng), 0.85)


def pile_driver(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 2.6)
    t = _t(n)
    hiss = band(rng.normal(size=n), 1500, 8000) * curve(n, [(0, 0.8), (0.04, 0.2), (0.4, 0.5), (1, 0)]) * 0.5
    bang = band(rng.normal(size=n), 60, 5000) * env(n, 0.0005, 0.05) * 2.2
    thump = osc(55 * np.exp(-t * 3) + 28) * env(n, 0.002, 0.5) * 1.6
    ring = partials(n, [233, 412, 667, 1013, 1550], [1.4, 1.0, 0.8, 0.5, 0.3], [0.8, 0.6, 0.45, 0.3, 0.2], rng, 2)
    clank = partials(n, [880, 1320], [0.15, 0.1], [0.4, 0.3], rng)
    clank = np.roll(clank, int(0.35 * SR)) * (t > 0.35)
    return finish(reverb(sat(bang + thump, 2.2) + ring * 0.5 + hiss + clank * 0.5, 2.6, 0.3, rng))


def emp_charge(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 0.9)
    t = _t(n)
    f = curve(n, [(0, 70), (1, 420)])
    throb = osc(f, "square") * (0.5 + 0.5 * np.sin(2 * np.pi * curve(n, [(0, 6), (1, 24)]).cumsum() / SR))
    buzz = band(rng.normal(size=n), 2000, 6000) * curve(n, [(0, 0), (1, 0.6)])
    return finish(reverb(band(throb, 40, 4000) * curve(n, [(0, 0), (0.2, 0.7), (1, 1)]) + buzz, 0.7, 0.2, rng), 0.8)


def emp_blast(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 3.2)
    t = _t(n)
    thump = osc(45 * np.exp(-t * 2) + 25) * env(n, 0.002, 0.6) * 1.5
    sweep = osc(curve(n, [(0, 2400), (0.4, 300), (1, 80)]), "saw") * env(n, 0.002, 0.8) * 0.5
    buzz = osc(np.full(n, 120.0), "square") * env(n, 0.01, 1.0) * 0.25 * (1 + np.sin(2 * np.pi * 37 * t)) / 2
    zaps = crackle(n, 500, rng, 1500, 9000, 0.001, env(n, 0.01, 1.2)) * 2.0
    return finish(reverb(sat(thump + sweep + buzz, 1.8) + zaps * 0.5, 3.0, 0.35, rng))


# ================================================================ mech / world
def mech_hydraulic(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.2)
    t = _t(n)
    hiss = band(rng.normal(size=n), 1200, 9000) * curve(n, [(0, 0), (0.03, 1), (0.4, 0.4), (1, 0)]) * 0.7
    clunk = band(rng.normal(size=n), 80, 1200) * env(n, 0.001, 0.04) * 1.4
    servo = osc(curve(n, [(0, 300), (0.5, 520), (1, 260)]), "saw") * curve(n, [(0, 0), (0.1, 0.25), (0.7, 0.2), (1, 0)])
    return finish(reverb(clunk + hiss + band(servo, 200, 4000), 0.9, 0.2, rng), 0.7)


def building_collapse(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 6.0)
    t = _t(n)
    shape = curve(n, [(0, 0), (0.04, 1), (0.5, 0.8), (1, 0)])
    rumble = band(rng.normal(size=n), 20, 220) * shape * 1.6
    groan = partials(n, [61, 97, 143], [2.5, 2.0, 1.5], [0.4, 0.3, 0.2], rng, 1.5) * curve(n, [(0, 1), (0.3, 0.5), (1, 0)])
    rubble = crackle(n, 1500, rng, 300, 5000, 0.006, shape) * 2.0
    glass = crackle(n, 900, rng, 3000, 11000, 0.0015, curve(n, [(0, 0), (0.05, 1), (0.4, 0.3), (1, 0)])) * 1.4
    boom = osc(40 * np.exp(-t * 0.8) + 22) * env(n, 0.01, 0.9) * 1.2
    return finish(reverb(sat(rumble + boom + groan, 1.6) + rubble * 0.6 + glass * 0.4, 3.5, 0.35, rng))


def kaiju_charge(seed):
    """The run-up: a rolling thunder of footfalls."""
    rng = np.random.default_rng(seed)
    n = int(SR * 3.0)
    t = _t(n)
    out = np.zeros(n)
    beat = 0.0
    k = 0
    while beat < 2.8:
        i = int(beat * SR)
        L = n - i
        tt = np.arange(L) / SR
        hit = osc(36 * np.exp(-tt * 2) + 24)[:L] * np.exp(-tt / 0.18) + band(rng.normal(size=L), 40, 600) * np.exp(-tt / 0.06) * 0.6
        out[i:] += hit * (0.6 + 0.4 * min(1, beat / 1.2))
        beat += max(0.22, 0.5 - k * 0.04)
        k += 1
    gravel = crackle(n, 800, rng, 600, 5000, 0.004, curve(n, [(0, 0.2), (1, 1)]))
    return finish(reverb(sat(out, 1.6) + gravel * 0.3, 2.2, 0.3, rng))


def kaiju_quake(seed):
    """Ground pound: a giant sub boom that rolls outward, with the ground cracking open."""
    rng = np.random.default_rng(seed)
    n = int(SR * 5.0)
    t = _t(n)
    boom = osc(32 * np.exp(-t * 0.6) + 18) * env(n, 0.01, 1.4) * 1.8
    body = band(rng.normal(size=n), 20, 260) * env(n, 0.005, 1.0) * 1.5
    crack = crackle(n, 700, rng, 400, 6000, 0.006, env(n, 0.1, 1.5)) * 2.0
    roll = band(rng.normal(size=n), 30, 120) * curve(n, [(0, 0), (0.1, 1), (1, 0)]) * 0.8
    return finish(reverb(sat(boom + body + roll, 2.0) + crack * 0.2, 4.0, 0.38, rng))


def arc_crackle(seed):
    """Voltspine's lightning: a tearing electrical rip with sharp snaps and a thunder tail."""
    rng = np.random.default_rng(seed)
    n = int(SR * 2.6)
    t = _t(n)
    rip = band(rng.normal(size=n), 1500, 12000) * am(n, rng, 40, 200, 0.9) * curve(n, [(0, 0), (0.02, 1), (0.5, 0.7), (1, 0)])
    snaps = crackle(n, 600, rng, 2000, 12000, 0.0006, curve(n, [(0, 1), (0.6, 0.5), (1, 0)])) * 3.0
    thunder = band(rng.normal(size=n), 30, 300) * curve(n, [(0, 0), (0.1, 1), (1, 0)]) * 0.9
    return finish(reverb(sat(rip * 0.6 + thunder, 1.8) + snaps * 0.5, 2.5, 0.3, rng))


def finisher_crunch(seed):
    """Finisher: a wet, metallic crunch as the fist goes through, then a long ringing groan."""
    rng = np.random.default_rng(seed)
    n = int(SR * 3.2)
    t = _t(n)
    crunch = crackle(n, 3000, rng, 200, 4000, 0.004, env(n, 0.002, 0.25)) * 2.2
    squelch = band(rng.normal(size=n), 120, 900) * env(n, 0.005, 0.18) * 1.4
    thump = osc(50 * np.exp(-t * 3) + 26) * env(n, 0.002, 0.45) * 1.6
    groan = partials(n, [97, 151, 233, 389], [1.6, 1.2, 0.9, 0.6], [0.5, 0.4, 0.3, 0.2], rng, 1.2)
    return finish(reverb(sat(crunch + squelch + thump, 2.0) + groan * 0.4, 3.0, 0.32, rng))


def cine_braam(seed):
    """The trailer hit: a massive low brass-like blast with a sub drop and a metallic tail."""
    rng = np.random.default_rng(seed)
    n = int(SR * 4.5)
    t = _t(n)
    f = 43.65
    shape = curve(n, [(0, 0), (0.015, 1), (0.25, 0.75), (1, 0)])
    brass = np.zeros(n)
    for k, a in ((1, 1.0), (2, 0.7), (3, 0.55), (4, 0.4), (5, 0.3), (6, 0.22), (8, 0.15)):
        brass += osc(f * k * (1 + 0.002 * rng.standard_normal()) + 0.4 * np.sin(2 * np.pi * 5 * t * k / 8), "saw") * a
    brass = band(brass, 30, 2400) * shape
    octave = band(osc(f * 2, "saw") + osc(f * 3.01, "saw") * 0.6, 60, 1600) * shape * 0.5
    sub = osc(f * np.exp(-t * 0.25)) * env(n, 0.005, 2.2) * 1.3
    hit = band(rng.normal(size=n), 40, 3000) * env(n, 0.001, 0.12) * 0.8
    metal = partials(n, [311, 467, 733, 1103], [1.2, 1.0, 0.8, 0.6], [0.3, 0.25, 0.2, 0.15], rng, 1.8) * 0.25
    return finish(reverb(sat(brass + octave + sub + hit, 2.4) + metal, 4.0, 0.35, rng))


def cine_whoosh(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.0)
    t = _t(n)
    shape = curve(n, [(0, 0), (0.45, 1), (0.55, 0.9), (1, 0)])
    sweep = np.zeros(n)
    x = rng.normal(size=n)
    lo = band(x, 200, 900); mid = band(x, 900, 3000); hi = band(x, 3000, 9000)
    pos = curve(n, [(0, 0), (0.5, 1), (1, 0)])
    sweep = lo * (1 - pos) + mid * 0.8 + hi * pos * 0.9
    return finish(reverb(sweep * shape, 1.2, 0.25, rng), 0.7)


def cine_riser(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.4)
    t = _t(n)
    f = curve(n, [(0, 120), (1, 900)])
    tone = osc(f, "saw") * 0.4 + osc(f * 1.5, "saw") * 0.25
    noise_ = band(rng.normal(size=n), 1500, 9000) * curve(n, [(0, 0), (1, 1)]) * 0.5
    shape = curve(n, [(0, 0), (0.9, 1), (1, 0)])
    return finish(reverb(band(tone, 80, 6000) * shape + noise_ * shape, 1.6, 0.3, rng), 0.75)


def mech_boot(seed):
    """Climbing in: relays clunk, the reactor spins up through a rising hum, screens chirp on."""
    rng = np.random.default_rng(seed)
    n = int(SR * 3.2)
    t = _t(n)
    relays = np.zeros(n)
    for k, at in enumerate((0.05, 0.25, 0.4, 0.9, 1.5)):
        i = int(at * SR); L = n - i; tt = np.arange(L) / SR
        relays[i:] += band(rng.normal(size=L), 300, 4000) * np.exp(-tt / 0.02) * (1.2 - k * 0.1)
    f = curve(n, [(0, 30), (0.5, 90), (1, 120)])
    hum = (osc(f, "saw") * 0.5 + osc(f * 2.0, "sine") * 0.3 + osc(f * 3.0, "sine") * 0.15) * curve(n, [(0, 0), (0.2, 0.3), (0.6, 1), (1, 0.6)])
    whine = osc(curve(n, [(0, 400), (0.7, 2600), (1, 2400)])) * curve(n, [(0, 0), (0.3, 0.12), (0.8, 0.2), (1, 0)])
    chirps = np.zeros(n)
    for at, fr in ((1.9, 1800), (2.05, 2400), (2.2, 3000)):
        i = int(at * SR); L = int(0.07 * SR)
        chirps[i:i + L] += np.sin(2 * np.pi * fr * np.arange(L) / SR) * np.hanning(L) * 0.35
    return finish(reverb(band(hum, 25, 3000) + whine + relays * 0.6 + chirps, 1.4, 0.22, rng), 0.85)


SOUNDS2 = {
    "cine_braam": (cine_braam, 2, 400, "Cinematic hit"),
    "cine_whoosh": (cine_whoosh, 3, 64, "Whoosh"),
    "cine_riser": (cine_riser, 1, 64, "Rising tension"),
    "mech_boot": (mech_boot, 1, 32, "Mech systems boot up"),
    "arc_crackle": (arc_crackle, 2, 128, "Lightning crackles"),
    "finisher_crunch": (finisher_crunch, 1, 96, "Bone-crushing finisher"),
    "railgun_charge": (railgun_charge, 1, 40, "Railgun charges"),
    "railgun_fire": (railgun_fire, 2, 96, "Railgun fires"),
    "rotary_spin": (rotary_spin, 1, 40, "Rotary cannon spins up"),
    "rotary_fire": (rotary_fire, 3, 64, "Rotary cannon fires"),
    "pile_driver": (pile_driver, 2, 64, "Pile driver slams"),
    "emp_charge": (emp_charge, 1, 40, "EMP charges"),
    "emp_blast": (emp_blast, 1, 96, "EMP discharges"),
    "mech_hydraulic": (mech_hydraulic, 3, 32, "Hydraulics hiss"),
    "building_collapse": (building_collapse, 2, 160, "Building collapses"),
    "kaiju_charge": (kaiju_charge, 1, 96, "Kaiju charges"),
    "kaiju_quake": (kaiju_quake, 2, 160, "Ground shakes"),
}
_SUBS = {"roar": "roars", "snarl": "snarls", "pain": "shrieks in pain"}
for _k in VOICES:
    for _kind, _var in (("roar", 2), ("snarl", 3), ("pain", 2)):
        SOUNDS2[f"{_k}_{_kind}"] = (voice_fn(_k, _kind), _var, 96 if _kind == "roar" else 56,
                                     f"{_k.capitalize()} {_SUBS[_kind]}")
