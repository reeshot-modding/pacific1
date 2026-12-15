"""Every sound in the mod, synthesised from scratch with numpy (no samples, no recordings). Needs ffmpeg with libvorbis.

Building blocks: band-limited noise, pitch-swept oscillators, inharmonic metal partials, time-varying formant filters
(an overlap-add STFT, so a roar's "vowel" can open and close), soft saturation and a noise-tail reverb. Each sound
gets a few seeded variants so repeated footsteps or impacts don't sound identical.
"""
import json, os, subprocess, tempfile, wave
import numpy as np
from gen_core import ASSETS

SR = 32000


# ---------------------------------------------------------------- primitives
def T(sec):
    return np.arange(int(SR * sec)) / SR


def band(x, lo=None, hi=None, order=4):
    """Zero-phase FFT band filter (padded, so one-shots don't wrap)."""
    n = len(x)
    N = 1 << int(np.ceil(np.log2(n * 2)))
    X = np.fft.rfft(x, N)
    f = np.fft.rfftfreq(N, 1 / SR)
    m = np.ones_like(f)
    if lo: m *= 1 / (1 + (lo / np.maximum(f, 1e-3)) ** order)
    if hi: m *= 1 / (1 + (f / hi) ** order)
    return np.fft.irfft(X * m, N)[:n]


def band_loop(x, lo=None, hi=None, order=4):
    """Circular band filter: keeps a loop seamless."""
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    m = np.ones_like(f)
    if lo: m *= 1 / (1 + (lo / np.maximum(f, 1e-3)) ** order)
    if hi: m *= 1 / (1 + (f / hi) ** order)
    return np.fft.irfft(X * m, len(x))


def osc(freq, kind="sine", phase0=0.0):
    """Oscillator following a per-sample frequency array."""
    ph = 2 * np.pi * np.cumsum(freq) / SR + phase0
    if kind == "sine":
        return np.sin(ph)
    if kind == "saw":          # band-limited-ish saw from a few harmonics
        out = np.zeros_like(ph)
        for k in range(1, 14):
            out += np.sin(ph * k) / k * (1 if k * np.max(freq) < SR / 2.2 else 0)
        return out * 0.6
    if kind == "square":
        out = np.zeros_like(ph)
        for k in range(1, 12, 2):
            out += np.sin(ph * k) / k
        return out * 0.9
    raise ValueError(kind)


def curve(n, pts):
    """Piecewise-linear control curve over n samples; pts = [(t_frac, value), ...]."""
    xs = [p[0] for p in pts]; ys = [p[1] for p in pts]
    return np.interp(np.linspace(0, 1, n), xs, ys)


def env(n, attack, decay, hold=0.0, curve_pow=1.0):
    """Attack (s) then exponential decay with time constant `decay` (s) after an optional hold."""
    t = np.arange(n) / SR
    a = np.clip(t / max(attack, 1e-4), 0, 1)
    d = np.where(t < attack + hold, 1.0, np.exp(-(t - attack - hold) / max(decay, 1e-4)))
    return (a * d) ** curve_pow


def partials(n, freqs, decays, amps, rng, detune=0.0):
    """Inharmonic struck-metal partials (optionally doubled with a slight detune for beating)."""
    t = np.arange(n) / SR
    out = np.zeros(n)
    for f, d, a in zip(freqs, decays, amps):
        ph = rng.random() * 6.28
        out += a * np.sin(2 * np.pi * f * t + ph) * np.exp(-t / d)
        if detune:
            out += a * 0.6 * np.sin(2 * np.pi * (f + detune * (0.5 + rng.random())) * t + ph * 1.7) * np.exp(-t / d)
    return out


def formants(x, centres, widths, gains, frame=2048, hop=512):
    """Time-varying formant filter. centres/widths/gains: lists of per-frame-time callables f(t_frac) -> Hz / Hz / gain."""
    n = len(x)
    win = np.hanning(frame)
    pad = np.concatenate([np.zeros(frame), x, np.zeros(frame)])
    out = np.zeros_like(pad)
    norm = np.zeros_like(pad)
    f = np.fft.rfftfreq(frame, 1 / SR)
    for start in range(0, len(pad) - frame, hop):
        tf = np.clip((start - frame / 2) / max(n, 1), 0, 1)
        seg = pad[start:start + frame] * win
        G = np.zeros_like(f)
        for c, w, g in zip(centres, widths, gains):
            G += g(tf) * np.exp(-0.5 * ((f - c(tf)) / w(tf)) ** 2)
        out[start:start + frame] += np.fft.irfft(np.fft.rfft(seg) * G, frame) * win
        norm[start:start + frame] += win ** 2
    return (out / np.maximum(norm, 1e-6))[frame:frame + n]


def crackle(n, rate, rng, lo=800, hi=5000, decay=0.004, env_=None):
    """Sparse random clicks (debris, embers, gravel)."""
    out = np.zeros(n)
    k = int(rate * n / SR)
    idx = rng.integers(0, n, k)
    amp = rng.random(k) ** 2
    if env_ is not None:
        amp *= env_[idx]
    out[idx] = amp * rng.choice([-1, 1], k)
    L = int(decay * 6 * SR)
    kern = np.exp(-np.arange(L) / (decay * SR)) * rng.normal(size=L)
    out = np.convolve(out, kern)[:n]
    return band(out, lo, hi)


def reverb(x, t60=1.5, mix=0.25, rng=None, damp=4000, pre=0.012):
    rng = rng or np.random.default_rng(1)
    x = x.copy()
    f = min(len(x) // 4, int(0.08 * SR))                 # never cut a ringing source off dead (that clicks)
    x[-f:] *= np.linspace(1, 0, f) ** 2
    L = int(t60 * SR)
    t = np.arange(L) / SR
    ir = rng.normal(size=L) * np.exp(-6.9 * t / t60)
    ir = band(ir, 80, damp)
    ir[: int(pre * SR)] = 0
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    n = len(x) + L
    N = 1 << int(np.ceil(np.log2(n)))
    wet = np.fft.irfft(np.fft.rfft(x, N) * np.fft.rfft(ir, N), N)[:n]
    dry = np.concatenate([x, np.zeros(L)])
    return dry * (1 - mix) + wet * mix * 2.2


def sat(x, drive=1.5):
    return np.tanh(x * drive) / np.tanh(drive)


def finish(x, peak=0.92, fade_ms=30, trim=True):
    x = x - np.mean(x)
    if trim:                                     # drop a silent tail
        a = np.abs(x)
        thr = np.max(a) * 0.003
        last = np.nonzero(a > thr)[0]
        if len(last):
            x = x[: min(len(x), last[-1] + int(0.05 * SR))]
    f = int(fade_ms / 1000 * SR)
    if f and len(x) > 2 * f:
        x[-f:] *= np.linspace(1, 0, f) ** 2
    x[: int(0.002 * SR)] *= np.linspace(0, 1, int(0.002 * SR))
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def noise(n, rng):
    return rng.normal(size=n)


# ---------------------------------------------------------------- mech
def mech_step(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 2.0)
    t = np.arange(n) / SR
    f = 44 * np.exp(-t * 1.6) + 30
    thump = osc(f) * env(n, 0.004, 0.22) * 1.2 + osc(f * 0.5) * env(n, 0.006, 0.3) * 0.5
    crunch = band(noise(n, rng), 60, 900) * env(n, 0.002, 0.07) * 0.9
    gravel = crackle(n, 900, rng, 900, 4500, 0.003, env(n, 0.01, 0.35)) * 1.6
    metal = partials(n, [143 * (1 + 0.04 * rng.normal()), 251, 397, 611, 843, 1270],
                     [0.9, 0.6, 0.45, 0.3, 0.22, 0.15], [0.25, 0.22, 0.18, 0.12, 0.08, 0.05], rng, detune=1.5)
    hiss_env = curve(n, [(0, 0), (0.08, 0), (0.15, 1), (0.45, 0.2), (1, 0)])
    hiss = band(noise(n, rng), 2500, 7000) * hiss_env * 0.12
    x = sat(thump + crunch, 1.4) + gravel * 0.35 + metal * 0.5 + hiss
    return finish(reverb(x, 1.3, 0.22, rng))


def mech_servo(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 0.75)
    f0 = 150 + rng.random() * 60
    f = curve(n, [(0, f0), (0.35, f0 * 1.9), (0.7, f0 * 1.7), (1, f0 * 1.1)])
    body = osc(f, "saw") * 0.5 + osc(f * 4.02, "sine") * 0.18 + osc(f * 7.5) * 0.06
    gear = osc(f * 0.5 + 3 * np.sin(np.arange(n) / SR * 2 * np.pi * 41), "square") * 0.08
    hiss = band(noise(n, rng), 3000, 8000) * 0.05
    e = curve(n, [(0, 0), (0.06, 1), (0.75, 0.8), (1, 0)])
    x = band((body + gear + hiss) * e, 120, 4500)
    return finish(reverb(x, 0.8, 0.15, rng), 0.8)


def mech_swing(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 0.8)
    nz = noise(n, rng)
    c = lambda tf: 250 + 1100 * np.sin(np.pi * min(1, tf * 1.3)) ** 2
    x = formants(nz, [c], [lambda tf: 260 + 300 * tf], [lambda tf: 1.0])
    e = curve(n, [(0, 0), (0.35, 1), (0.6, 0.6), (1, 0)])
    push = osc(np.full(n, 58)) * curve(n, [(0, 0), (0.35, 1), (0.6, 0)]) * 0.6
    return finish(x * e + push, 0.85)


def mech_impact(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 2.4)
    t = np.arange(n) / SR
    boom = osc(55 * np.exp(-t * 2) + 32) * env(n, 0.003, 0.35) * 1.3
    low = band(noise(n, rng), 30, 260) * env(n, 0.003, 0.25) * 1.4
    crack = band(noise(n, rng), 2000, 9000) * env(n, 0.0005, 0.012) * 1.2
    fr = 300 + rng.random(9) * 1700
    crunch = partials(n, fr, 0.05 + rng.random(9) * 0.18, 0.3 + rng.random(9) * 0.4, rng) * 0.6
    grind = band(noise(n, rng), 500, 2600) * env(n, 0.002, 0.18) * 0.7
    debris = crackle(n, 500, rng, 700, 5000, 0.004, env(n, 0.05, 0.6)) * 1.2
    x = sat(boom + low + crack + sat(crunch + grind, 2.2) * 0.8, 1.6) + debris * 0.35
    return finish(reverb(x, 2.2, 0.32, rng))


def mech_block(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 2.6)
    base = 170 + rng.random() * 40
    fr = base * np.array([1, 2.57, 4.06, 6.49, 9.16, 13.0])
    clang = partials(n, fr, [1.9, 1.3, 0.9, 0.6, 0.4, 0.25], [0.5, 0.42, 0.33, 0.22, 0.14, 0.08], rng, detune=2.2)
    hit = band(noise(n, rng), 1500, 8000) * env(n, 0.0005, 0.02) * 0.8
    thump = osc(np.full(n, 62.0)) * env(n, 0.003, 0.15) * 0.8
    x = clang + hit + thump
    return finish(reverb(x, 2.0, 0.3, rng))


def mech_parry(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 3.0)
    t = np.arange(n) / SR
    base = 330
    clang = partials(n, base * np.array([1, 2.57, 4.06, 6.49, 9.16]), [2.4, 1.6, 1.1, 0.7, 0.4], [0.5, 0.4, 0.3, 0.2, 0.12], rng, detune=3)
    shim = osc(1800 * np.exp(t * 0.35) + 40 * np.sin(2 * np.pi * 7 * t)) * env(n, 0.02, 0.6) * 0.25
    whoosh = band(noise(n, rng), 1200, 6000) * curve(n, [(0, 0), (0.02, 1), (0.25, 0)]) * 0.3
    x = clang + shim + whoosh + band(noise(n, rng), 3000, 9000) * env(n, 0.0005, 0.01)
    return finish(reverb(x, 2.8, 0.38, rng))


def mech_armor_break(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 2.8)
    t = np.arange(n) / SR
    mi = curve(n, [(0, 6), (0.3, 14), (1, 2)])
    screech = np.sin(2 * np.pi * 560 * t + mi * np.sin(2 * np.pi * (31 + rng.random() * 10) * t)) * curve(n, [(0, 0), (0.03, 1), (0.35, 0.4), (0.7, 0)]) * 0.35
    tear = band(noise(n, rng), 600, 4000) * crackle(n, 3000, rng, 200, 9000, 0.002) * 6 * env(n, 0.01, 0.4)
    boom = osc(48 * np.exp(-t * 2) + 30) * env(n, 0.003, 0.4)
    debris = crackle(n, 700, rng, 800, 6000, 0.004, env(n, 0.1, 0.8)) * 1.4
    x = sat(screech + tear * 0.5 + boom, 1.8) + debris * 0.4
    return finish(reverb(x, 2.2, 0.3, rng))


def mech_boost_start(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.8)
    t = np.arange(n) / SR
    nz = noise(n, rng)
    cut = curve(n, [(0, 300), (0.12, 3500), (0.5, 1800), (1, 900)])
    roar = formants(nz, [lambda tf: 200 + 600 * min(1, tf * 4)], [lambda tf: 700 + 1600 * min(1, tf * 6)], [lambda tf: 1.0])
    roar *= curve(n, [(0, 0), (0.04, 1), (0.5, 0.7), (1, 0)])
    whump = osc(70 * np.exp(-t * 3) + 40) * env(n, 0.005, 0.2)
    pop = band(nz, 1000, 6000) * env(n, 0.0005, 0.02)
    x = sat(roar * 1.2 + whump + pop * 0.6, 1.5)
    return finish(reverb(x, 1.6, 0.25, rng))


def mech_boost_loop(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 3.0)
    t = np.arange(n) / SR
    roar = band_loop(rng.normal(size=n), 150, 1900)
    rumble = band_loop(rng.normal(size=n), 30, 120) * 2.2
    flutter = 1 + 0.18 * np.sin(2 * np.pi * 11 * t) + 0.1 * np.sin(2 * np.pi * 17 * t)     # whole cycles per loop
    hiss = band_loop(rng.normal(size=n), 3000, 9000) * 0.25
    x = sat((roar * flutter + rumble + hiss) * 0.5, 1.3)
    x -= x.mean()
    return x / np.max(np.abs(x)) * 0.8


def mech_dodge(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.1)
    t = np.arange(n) / SR
    burst = band(noise(n, rng), 500, 6000) * env(n, 0.006, 0.22)
    whoosh = formants(noise(n, rng), [lambda tf: 1500 - 1100 * tf], [lambda tf: 500], [lambda tf: 1.0]) * curve(n, [(0, 0), (0.1, 1), (1, 0)])
    thump = osc(60 * np.exp(-t * 4) + 40) * env(n, 0.003, 0.12) * 0.9
    x = sat(burst * 0.9 + whoosh * 0.8 + thump, 1.4)
    return finish(reverb(x, 1.2, 0.2, rng))


def mech_grab(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.5)
    servo = np.concatenate([mech_servo(seed + 3)[: int(SR * 0.4)] * 0.6, np.zeros(n)])[:n]
    clunk_at = int(SR * 0.28)
    clunk = np.zeros(n)
    c = partials(n - clunk_at, [180, 410, 760, 1240], [0.25, 0.15, 0.1, 0.06], [0.6, 0.4, 0.25, 0.15], rng)
    c += osc(np.full(n - clunk_at, 55.0)) * env(n - clunk_at, 0.002, 0.12)
    clunk[clunk_at:] = c
    hiss = band(noise(n, rng), 2500, 8000) * curve(n, [(0, 0), (0.35, 0), (0.45, 1), (1, 0)]) * 0.25
    return finish(reverb(servo + clunk + hiss, 1.4, 0.25, rng))


def mech_throw(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.7)
    groan = osc(curve(n, [(0, 80), (0.4, 140), (1, 90)]), "saw") * curve(n, [(0, 0), (0.1, 0.6), (0.45, 1), (0.7, 0)]) * 0.4
    groan = band(groan, 60, 1200)
    whoosh = formants(noise(n, rng), [lambda tf: 200 + 900 * np.sin(np.pi * tf) ** 2], [lambda tf: 350], [lambda tf: 1.0])
    whoosh *= curve(n, [(0, 0), (0.45, 1), (0.8, 0.2), (1, 0)])
    return finish(reverb(groan + whoosh * 1.2, 1.5, 0.25, rng))


def mech_power_up(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 3.0)
    t = np.arange(n) / SR
    f = curve(n, [(0, 55), (0.7, 220), (1, 230)])
    hum = (osc(f) + osc(f * 2) * 0.5 + osc(f * 3) * 0.25) * curve(n, [(0, 0), (0.2, 0.6), (0.75, 1), (1, 0)]) * 0.5
    clicks = np.zeros(n)
    for k, at in enumerate((0.15, 0.4, 0.62, 0.8)):
        i = int(at * n)
        L = int(0.05 * SR)
        clicks[i:i + L] += band(noise(L, rng), 1500, 7000) * np.exp(-np.arange(L) / (0.004 * SR))
    chime = np.zeros(n)
    i = int(0.78 * n)
    chime[i:] = partials(n - i, [880, 1320, 1760], [0.6, 0.5, 0.4], [0.2, 0.15, 0.1], rng)
    return finish(reverb(hum + clicks + chime, 1.4, 0.2, rng))


def mech_hurt(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.8)
    t = np.arange(n) / SR
    clang = partials(n, 200 * np.array([1, 2.3, 3.9, 5.8]) * (1 + 0.1 * rng.random()), [0.5, 0.35, 0.25, 0.15], [0.5, 0.35, 0.25, 0.15], rng)
    crunch = band(noise(n, rng), 400, 3000) * env(n, 0.002, 0.08)
    creak = np.sin(2 * np.pi * 90 * t + 8 * np.sin(2 * np.pi * 6 * t)) * curve(n, [(0, 0), (0.15, 0), (0.3, 0.5), (0.8, 0)]) * 0.3
    creak = band(creak, 80, 1500)
    return finish(reverb(sat(clang + crunch + creak, 1.5), 1.6, 0.28, rng))


def mech_alarm(seed):
    n = int(SR * 1.25)
    t = np.arange(n) / SR
    x = np.zeros(n)
    for k in range(3):
        a = int((0.05 + k * 0.38) * SR); L = int(0.28 * SR)
        f = np.where(np.arange(L) < L / 2, 880.0, 660.0)
        b = osc(f, "square") * np.minimum(1, np.minimum(np.arange(L), L - np.arange(L)) / (0.01 * SR))
        x[a:a + L] += b[: max(0, min(L, n - a))]
    return finish(reverb(band(x, 300, 3500), 0.6, 0.12), 0.75)


def city_siren(seed):
    """Civil-defence siren: two rising/falling wails with a slight detuned second rotor, heard across the city."""
    n = int(SR * 9.0)
    t = np.arange(n) / SR
    cyc = 4.5
    ph = (t % cyc) / cyc
    env_f = np.where(ph < 0.55, np.sin(ph / 0.55 * np.pi / 2), np.cos((ph - 0.55) / 0.45 * np.pi / 2))
    f = 260 + 420 * env_f
    x = osc(f, "saw") * 0.5 + osc(f * 1.5, "square") * 0.18 + osc(f * 1.007, "saw") * 0.3
    amp = 0.25 + 0.75 * env_f
    x = x * amp * np.minimum(1, t / 0.4) * np.minimum(1, (t[-1] - t) / 0.6)
    return finish(reverb(band(x, 200, 3000), 0.9, 0.35), 0.8)


# ---------------------------------------------------------------- weapons
def plasma_charge(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.0)
    t = np.arange(n) / SR
    f = 280 * np.exp(t * 2.0)
    whine = osc(f) * 0.4 + osc(f * 2.01) * 0.15
    crack = crackle(n, 400, rng, 2000, 9000, 0.002, curve(n, [(0, 0), (1, 1)])) * 1.2
    hum = osc(np.full(n, 110.0), "saw") * 0.15
    e = curve(n, [(0, 0), (0.85, 1), (1, 0.6)])
    return finish(reverb((whine + crack * 0.3 + band(hum, 80, 900)) * e, 0.9, 0.2, rng), 0.8)


def plasma_fire(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 2.0)
    t = np.arange(n) / SR
    f = 2400 * np.exp(-t * 22) + 160
    zap = osc(f, "saw") * env(n, 0.002, 0.18) * 0.8
    boom = osc(62 * np.exp(-t * 2.5) + 30) * env(n, 0.004, 0.3) * 1.2
    burst = band(noise(n, rng), 200, 5000) * env(n, 0.001, 0.08)
    sizzle = band(noise(n, rng), 4000, 11000) * env(n, 0.01, 0.4) * 0.3
    x = sat(zap + boom + burst + sizzle, 1.6)
    return finish(reverb(x, 2.2, 0.3, rng))


def missile_launch(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.5)
    t = np.arange(n) / SR
    pop = osc(90 * np.exp(-t * 6) + 50) * env(n, 0.002, 0.06) + band(noise(n, rng), 500, 4000) * env(n, 0.001, 0.03)
    hiss = formants(noise(n, rng), [lambda tf: 3200 - 1400 * tf], [lambda tf: 1400], [lambda tf: 1.0])
    hiss *= curve(n, [(0, 0), (0.03, 1), (0.4, 0.6), (1, 0)])
    return finish(reverb(pop * 0.9 + hiss, 1.2, 0.2, rng))


def explosion(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 3.4)
    t = np.arange(n) / SR
    sub = osc(48 * np.exp(-t * 1.5) + 26) * env(n, 0.004, 0.6) * 1.4
    nz = noise(n, rng)
    body = formants(nz, [lambda tf: 60 + 500 * np.exp(-tf * 6)], [lambda tf: 300 + 1500 * np.exp(-tf * 5)], [lambda tf: 1.0])
    body *= env(n, 0.003, 0.9)
    crack = band(nz, 1500, 10000) * env(n, 0.0005, 0.02) * 1.2
    tail = crackle(n, 300, rng, 400, 4000, 0.006, env(n, 0.2, 1.2)) * 1.4
    x = sat(sub + body * 2.0 + crack, 2.0) + tail * 0.35
    return finish(reverb(x, 2.8, 0.35, rng))


def flamethrower(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.8)
    t = np.arange(n) / SR
    roar = band(noise(n, rng), 150, 2600)
    flutter = 1 + 0.35 * band(noise(n, rng), 8, 35) / 0.2
    crack = crackle(n, 250, rng, 1500, 7000, 0.003) * 1.5
    e = curve(n, [(0, 0), (0.08, 1), (0.75, 0.85), (1, 0)])
    return finish(reverb(sat(roar * np.clip(flutter, 0.3, 2) + crack * 0.4, 1.3) * e, 1.0, 0.2, rng), 0.85)


def beam_fire(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 0.9)
    t = np.arange(n) / SR
    f = 110 + 25 * np.sin(2 * np.pi * 30 * t)
    buzz = osc(f, "saw") + osc(f * 3.01, "saw") * 0.4
    sizzle = band(noise(n, rng), 3500, 11000) * 0.4
    x = band(buzz, 80, 6000) * env(n, 0.004, 0.2) + sizzle * env(n, 0.002, 0.12)
    return finish(reverb(sat(x, 1.8), 0.9, 0.2, rng), 0.8)


def blade_swing(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.0)
    t = np.arange(n) / SR
    hum = (osc(np.full(n, 120.0), "saw") + osc(np.full(n, 241.0), "saw") * 0.5) * (1 + 0.3 * np.sin(2 * np.pi * 9 * t))
    swept = formants(hum, [lambda tf: 400 + 1800 * np.sin(np.pi * tf) ** 2], [lambda tf: 500], [lambda tf: 1.0])
    whoosh = formants(noise(n, rng), [lambda tf: 300 + 1500 * np.sin(np.pi * tf) ** 2], [lambda tf: 400], [lambda tf: 0.8])
    e = curve(n, [(0, 0), (0.4, 1), (1, 0)])
    return finish(reverb((swept * 0.7 + whoosh) * e, 1.0, 0.2, rng), 0.85)


def flak_fire(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.1)
    t = np.arange(n) / SR
    crack = band(noise(n, rng), 1500, 10000) * env(n, 0.0003, 0.006) * 1.5
    boom = osc(80 * np.exp(-t * 8) + 50) * env(n, 0.002, 0.1) + band(noise(n, rng), 80, 1200) * env(n, 0.002, 0.07)
    return finish(reverb(sat(crack + boom, 1.6), 1.2, 0.3, rng))


# ---------------------------------------------------------------- kaiju voices
def voice(n, f0curve, rng, open_curve, rough=0.35, breath=0.5, bright=1.0, jitter=0.06, sub=0.5):
    """Growling animal voice: a jittery, period-doubled sawtooth through moving formants, plus breath noise."""
    jit = 1 + jitter * band(rng.normal(size=n), 2, 25) / 0.15
    f0 = f0curve * np.clip(jit, 0.7, 1.3)
    src = osc(f0, "saw") + sub * osc(f0 * 0.5, "saw") * (0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(f0 * 0.25) / SR))
    src *= 1 + rough * band(rng.normal(size=n), 20, 90) / 0.2
    nz = band(rng.normal(size=n), 200, 6000) * breath
    tot = src + nz * (0.5 + 0.5 * np.abs(src))
    oc = lambda tf: float(np.interp(tf, np.linspace(0, 1, len(open_curve)), open_curve))
    out = formants(tot,
                   [lambda tf: 380 + 360 * oc(tf), lambda tf: 900 + 500 * oc(tf), lambda tf: (2200 + 600 * oc(tf)) * bright],
                   [lambda tf: 140 + 90 * oc(tf), lambda tf: 220, lambda tf: 400],
                   [lambda tf: 1.0, lambda tf: 0.6 + 0.3 * oc(tf), lambda tf: 0.25 * bright])
    low = band(rng.normal(size=n), 25, 140) * 0.8
    return out + low * np.abs(src).mean()


def kaiju_roar(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 4.2)
    a, b = 60 + rng.random() * 20, 95 + rng.random() * 30
    f0 = curve(n, [(0, a), (0.18, b * 1.15), (0.55, b), (0.85, a * 0.9), (1, a * 0.7)])
    x = voice(n, f0, rng, [0.2, 0.9, 1.0, 0.95, 0.6, 0.2], rough=0.45, breath=0.7)
    x *= curve(n, [(0, 0), (0.08, 1), (0.7, 0.9), (1, 0)])
    rumble = band(rng.normal(size=n), 20, 90) * curve(n, [(0, 0), (0.1, 1), (1, 0)]) * 0.6
    return finish(reverb(sat(x * 1.2 + rumble, 2.2), 3.2, 0.32, rng))


def kaiju_growl(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 2.6)
    t = np.arange(n) / SR
    f0 = curve(n, [(0, 48), (0.5, 58), (1, 44)])
    x = voice(n, f0, rng, [0.05, 0.15, 0.1, 0.05], rough=0.7, breath=0.4, bright=0.6)
    stutter = 0.6 + 0.4 * np.abs(np.sin(2 * np.pi * (7 + rng.random() * 3) * t))
    x *= stutter * curve(n, [(0, 0), (0.15, 1), (0.8, 0.8), (1, 0)])
    return finish(reverb(sat(x, 2.0), 2.4, 0.3, rng), 0.85)


def kaiju_snarl(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.2)
    f0 = curve(n, [(0, 90), (0.25, 150 + rng.random() * 30), (1, 100)])
    x = voice(n, f0, rng, [0.3, 1.0, 0.7, 0.2], rough=0.55, breath=0.8, bright=1.2)
    x *= curve(n, [(0, 0), (0.06, 1), (0.6, 0.7), (1, 0)])
    return finish(reverb(sat(x, 2.4), 1.8, 0.25, rng))


def kaiju_pain(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.8)
    f0 = curve(n, [(0, 150), (0.15, 260 + rng.random() * 40), (0.6, 190), (1, 110)])
    x = voice(n, f0, rng, [0.6, 1.0, 0.8, 0.3], rough=0.6, breath=1.0, bright=1.5, jitter=0.1, sub=0.3)
    x *= curve(n, [(0, 0), (0.05, 1), (0.5, 0.7), (1, 0)])
    return finish(reverb(sat(x, 2.6), 2.2, 0.3, rng))


def kaiju_step(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.8)
    t = np.arange(n) / SR
    thump = osc(38 * np.exp(-t * 1.4) + 24) * env(n, 0.006, 0.3) * 1.4
    thud = band(noise(n, rng), 30, 400) * env(n, 0.004, 0.12)
    gravel = crackle(n, 700, rng, 600, 4000, 0.004, env(n, 0.02, 0.4)) * 1.2
    flesh = band(noise(n, rng), 150, 900) * env(n, 0.003, 0.05) * 0.4
    return finish(reverb(sat(thump + thud + flesh, 1.5) + gravel * 0.3, 1.6, 0.25, rng))


def kaiju_death(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 5.5)
    t = np.arange(n) / SR
    f0 = curve(n, [(0, 110), (0.15, 125), (0.6, 70), (1, 34)])
    x = voice(n, f0, rng, [0.7, 1.0, 0.8, 0.5, 0.2, 0.05], rough=0.6, breath=0.8, jitter=0.09)
    gurgle = 1 - 0.4 * (0.5 + 0.5 * np.sin(2 * np.pi * curve(n, [(0, 4), (1, 11)]).cumsum() / SR))
    x *= gurgle * curve(n, [(0, 0), (0.06, 1), (0.6, 0.8), (1, 0)])
    return finish(reverb(sat(x, 2.0), 3.5, 0.35, rng))


def kaiju_slam(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 3.4)
    t = np.arange(n) / SR
    thump = osc(36 * np.exp(-t * 1.0) + 22) * env(n, 0.008, 0.7) * 1.5
    body = band(noise(n, rng), 25, 350) * env(n, 0.005, 0.5) * 1.4
    crash = band(noise(n, rng), 300, 4000) * env(n, 0.002, 0.25) * 0.7
    debris = crackle(n, 600, rng, 500, 5000, 0.005, env(n, 0.1, 1.2)) * 1.5
    return finish(reverb(sat(thump + body + crash, 2.0) + debris * 0.4, 3.0, 0.35, rng))


# ---------------------------------------------------------------- cockpit cues
def ui_warning(seed):
    n = int(SR * 0.45)
    x = np.zeros(n)
    for k, (at, f) in enumerate(((0.0, 1180.0), (0.16, 1580.0))):
        a = int(at * SR); L = int(0.12 * SR)
        b = (osc(np.full(L, f)) + 0.3 * osc(np.full(L, f * 2))) * np.minimum(1, np.minimum(np.arange(L), L - np.arange(L)) / (0.008 * SR))
        x[a:a + L] += b
    return finish(reverb(x, 0.5, 0.15), 0.6)


def ui_perfect(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 1.6)
    t = np.arange(n) / SR
    rise = formants(rng.normal(size=n), [lambda tf: 500 + 5000 * min(1, tf * 6) ** 2], [lambda tf: 700], [lambda tf: 1.0])
    rise *= curve(n, [(0, 0), (0.14, 1), (0.2, 0)])
    chime = np.zeros(n)
    i = int(0.15 * SR)
    chime[i:] = partials(n - i, [1318.5, 1975.5, 2637.0, 3951.0], [0.9, 0.7, 0.5, 0.3], [0.4, 0.3, 0.22, 0.1], rng, detune=2)
    return finish(reverb(rise * 0.6 + chime, 1.6, 0.35, rng), 0.7)


def ui_lock(seed):
    n = int(SR * 0.28)
    f = curve(n, [(0, 900), (0.5, 1400), (1, 1400)])
    x = osc(f) * curve(n, [(0, 0), (0.05, 1), (0.6, 0.8), (1, 0)])
    return finish(x, 0.55)


def ui_mash(seed):
    rng = np.random.default_rng(seed)
    n = int(SR * 0.2)
    x = band(rng.normal(size=n), 700, 2500) * env(n, 0.001, 0.02) + osc(np.full(n, 190.0)) * env(n, 0.002, 0.04)
    return finish(x, 0.6)


# ---------------------------------------------------------------- output
SOUNDS = {
    # name: (fn, variants, attenuation distance, subtitle)
    "mech_step": (mech_step, 3, 40, "Mech footstep"),
    "mech_servo": (mech_servo, 3, 32, "Servos whine"),
    "mech_swing": (mech_swing, 2, 36, "Mech swings"),
    "mech_impact": (mech_impact, 3, 48, "Heavy impact"),
    "mech_block": (mech_block, 2, 48, "Guard clangs"),
    "mech_parry": (mech_parry, 1, 56, "Parry"),
    "mech_armor_break": (mech_armor_break, 2, 48, "Armour tears off"),
    "mech_boost_start": (mech_boost_start, 1, 40, "Thrusters ignite"),
    "mech_boost_loop": (mech_boost_loop, 1, 32, "Thrusters roar"),
    "mech_dodge": (mech_dodge, 2, 40, "Mech dodges"),
    "mech_grab": (mech_grab, 1, 40, "Mech grabs"),
    "mech_throw": (mech_throw, 1, 44, "Mech throws"),
    "mech_power_up": (mech_power_up, 1, 24, "Mech powers up"),
    "mech_hurt": (mech_hurt, 2, 40, "Mech takes damage"),
    "mech_alarm": (mech_alarm, 1, 16, "Cockpit alarm"),
    "city_siren": (city_siren, 1, 400, "Air-raid siren wails"),
    "plasma_charge": (plasma_charge, 1, 32, "Plasma charges"),
    "plasma_fire": (plasma_fire, 2, 56, "Plasma fires"),
    "missile_launch": (missile_launch, 3, 40, "Missile launches"),
    "explosion": (explosion, 3, 64, "Explosion"),
    "flamethrower": (flamethrower, 1, 40, "Flamethrower roars"),
    "beam_fire": (beam_fire, 2, 40, "Beam fires"),
    "blade_swing": (blade_swing, 2, 36, "Blade hums"),
    "flak_fire": (flak_fire, 2, 48, "Flak fires"),
    "kaiju_roar": (kaiju_roar, 3, 72, "Kaiju roars"),
    "kaiju_growl": (kaiju_growl, 2, 48, "Kaiju growls"),
    "kaiju_snarl": (kaiju_snarl, 3, 48, "Kaiju snarls"),
    "kaiju_pain": (kaiju_pain, 2, 48, "Kaiju shrieks"),
    "kaiju_step": (kaiju_step, 3, 40, "Kaiju footstep"),
    "kaiju_death": (kaiju_death, 1, 72, "Kaiju dies"),
    "kaiju_slam": (kaiju_slam, 2, 64, "Kaiju crashes down"),
    "ui_warning": (ui_warning, 1, 16, "Incoming attack"),
    "ui_perfect": (ui_perfect, 1, 16, "Perfect timing"),
    "ui_lock": (ui_lock, 1, 16, "Target lock"),
    "ui_mash": (ui_mash, 1, 16, "Struggle"),
}


def write_ogg(samples, path, rate=SR):
    pcm = (np.clip(samples, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        wav = tmp.name
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(rate); w.writeframes(pcm.tobytes())
    os.makedirs(os.path.dirname(path), exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", "-ac", "1", path], check=True)
    os.remove(wav)


def rotor_loop(seconds=4.0, seed=7):
    """The airlift rotor loop (v0.7), kept as it was."""
    rate = 22050
    n = int(rate * seconds)
    rng = np.random.default_rng(seed)
    t = np.arange(n) / rate

    def filt(x, lo=None, hi=None):
        X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / rate); m = np.ones_like(f)
        if lo: m *= 1 / (1 + (lo / np.maximum(f, 1e-3)) ** 4)
        if hi: m *= 1 / (1 + (f / hi) ** 4)
        return np.fft.irfft(X * m, len(x))
    out = np.zeros(n)
    for k, rate_ in enumerate((9.25, 9.5, 9.75, 10.0)):
        period = rate / rate_
        slap = filt(rng.normal(size=n), lo=120, hi=1800)
        e = np.zeros(n)
        for j in range(int(round(rate_ * seconds))):
            start = int(j * period + rng.normal() * 40) % n
            idx = (start + np.arange(int(0.09 * rate))) % n
            e[idx] += np.exp(-np.arange(len(idx)) / (0.018 * rate)) * (0.8 + 0.4 * rng.random())
        out += (slap * e * 0.55 + np.sin(2 * np.pi * 55 * t) * e * 0.9) * (1.0 - 0.12 * k)
    out += filt(rng.normal(size=n), hi=180) * 2.2
    out += np.sin(2 * np.pi * 1180 * t + 0.4 * np.sin(2 * np.pi * 0.5 * t)) * 0.03 + np.sin(2 * np.pi * 2360 * t) * 0.012
    out += filt(rng.normal(size=n), lo=2500, hi=7000) * 0.05
    return out / (np.max(np.abs(out)) / 0.7), rate


def generate(only=None):
    import gen_sounds2
    SOUNDS.update(gen_sounds2.SOUNDS2)
    data = {}
    rot, rr = rotor_loop()
    write_ogg(rot, f"{ASSETS}/sounds/airlift_rotor.ogg", rr)
    data["airlift_rotor"] = {"subtitle": "subtitles.ironcolossi.airlift_rotor",
                             "sounds": [{"name": "ironcolossi:airlift_rotor", "attenuation_distance": 220}]}
    lang = {}
    for name, (fn, variants, att, sub) in SOUNDS.items():
        files = []
        for v in range(variants):
            fname = name if variants == 1 else f"{name}{v + 1}"
            if only is None or name in only:
                write_ogg(fn(1000 + 37 * v + sum(map(ord, name)) % 997), f"{ASSETS}/sounds/{fname}.ogg")
            files.append({"name": f"ironcolossi:{fname}", "attenuation_distance": att})
        data[name] = {"subtitle": f"subtitles.ironcolossi.{name}", "sounds": files}
        lang[f"subtitles.ironcolossi.{name}"] = sub
    json.dump(data, open(f"{ASSETS}/sounds.json", "w"), indent=2)
    lp = f"{ASSETS}/lang/en_us.json"
    L = json.load(open(lp))
    L.update(lang)
    json.dump(L, open(lp, "w"), indent=2, ensure_ascii=False)


if __name__ == "__main__":
    import sys
    generate(set(sys.argv[1:]) or None)
