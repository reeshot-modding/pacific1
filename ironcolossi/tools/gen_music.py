"""v0.10 battle music, composed and synthesised in code (no samples).

music_battle: D minor, 120 BPM, 32 bars (64 s), seamless loop. Taiko-style drums and an ostinato of low strings
build into a brass theme over Dm - Bb - F - C / Dm - Bb - Gm - A, with a choir pad and sub bass underneath.
music_enraged: the same material at 140 BPM, double-time drums, harsher brass stabs and a rising choir; plays while
a nearby kaiju is enraged. Both are stereo and loop without a gap (reverb tails wrap around to the start)."""
import numpy as np
from gen_core import ASSETS
from gen_sounds import write_ogg, band_loop

SR = 32000
rng = np.random.default_rng(42)


def mtof(m): return 440.0 * 2 ** ((m - 69) / 12)


class Track:
    def __init__(self, bpm, bars):
        self.beat = 60.0 / bpm
        self.n = int(SR * self.beat * 4 * bars)
        self.L = np.zeros(self.n); self.R = np.zeros(self.n)

    def at(self, bar, beat): return int(SR * self.beat * (bar * 4 + beat))

    def add(self, sig, start, pan=0.0, gain=1.0):
        """Mix with wrap-around so the loop point is seamless."""
        idx = (start + np.arange(len(sig))) % self.n
        l = np.cos((pan + 1) * np.pi / 4) * gain; r = np.sin((pan + 1) * np.pi / 4) * gain
        np.add.at(self.L, idx, sig * l); np.add.at(self.R, idx, sig * r)


def env(n, a, d, s=0.0, r=0.05):
    t = np.arange(n) / SR
    e = np.minimum(1, t / max(a, 1e-4))
    e = np.where(t > a, s + (1 - s) * np.exp(-(t - a) / max(d, 1e-4)), e)
    rel = int(r * SR)
    if n > rel: e[-rel:] *= np.linspace(1, 0, rel)
    return e


def saw(f, n, detune=(0.0,), phase=True):
    t = np.arange(n) / SR
    out = np.zeros(n)
    for dt in detune:
        ph = (t * f * (1 + dt) + (rng.random() if phase else 0)) % 1
        out += 2 * ph - 1
    return out / len(detune)


def lp(x, cut):                                         # one-pole-ish low-pass via FFT (fine for short notes)
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(X / np.sqrt(1 + (f / cut) ** 4), len(x))


def bp(x, lo, hi):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    m = 1 / np.sqrt(1 + (lo / np.maximum(f, 1)) ** 4) / np.sqrt(1 + (f / hi) ** 4)
    return np.fft.irfft(X * m, len(x))


# ---------------------------------------------------------------- instruments
def taiko(n=int(SR * 1.2), pitch=1.0):
    t = np.arange(n) / SR
    f = (95 * np.exp(-t * 9) + 52) * pitch
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 5)
    skin = bp(rng.normal(size=n), 80, 900) * np.exp(-t * 30) * 0.6
    return np.tanh((body + skin) * 1.8)


def snare(n=int(SR * 0.5)):
    t = np.arange(n) / SR
    return (bp(rng.normal(size=n), 900, 7000) * np.exp(-t * 18) * 0.7 + np.sin(2 * np.pi * 190 * t) * np.exp(-t * 25) * 0.6)


def hat(n=int(SR * 0.12)):
    t = np.arange(n) / SR
    return bp(rng.normal(size=n), 6000, 12000) * np.exp(-t * 60) * 0.35


def low_string(m, dur):                                 # spiccato low strings
    n = int(SR * dur)
    x = saw(mtof(m), n, (-0.004, 0.0, 0.005))
    return lp(x, 900) * env(n, 0.008, dur * 0.5, 0.2, 0.03)


def brass(m, dur, bright=1.0):
    n = int(SR * dur)
    f = mtof(m)
    x = saw(f, n, (-0.006, -0.002, 0.003, 0.007))
    t = np.arange(n) / SR
    swell = np.minimum(1, t / 0.12)
    cut = 500 + 2600 * bright * swell * (0.85 + 0.15 * np.sin(2 * np.pi * 5 * t))
    # time-varying cut approximated in 4 blocks
    out = np.zeros(n); k = 4
    for i in range(k):
        a, b = i * n // k, (i + 1) * n // k
        seg = lp(x, float(np.mean(cut[a:b])))
        out[a:b] = seg[a:b]
    return out * env(n, 0.06, dur, 0.85, 0.12)


def choir(m, dur, vowel=0.0):
    n = int(SR * dur)
    x = saw(mtof(m), n, (-0.008, -0.003, 0.0, 0.004, 0.009))
    t = np.arange(n) / SR
    x *= 1 + 0.04 * np.sin(2 * np.pi * 5.2 * t)
    y = bp(x, 500 + 300 * vowel, 900 + 300 * vowel) + 0.6 * bp(x, 1000 + 400 * vowel, 1400 + 400 * vowel) + 0.25 * bp(x, 2400, 3000)
    return y * env(n, 0.5, dur, 0.9, 0.5)


def sub(m, dur):
    n = int(SR * dur)
    t = np.arange(n) / SR
    return np.sin(2 * np.pi * mtof(m) * t) * env(n, 0.02, dur, 0.9, 0.1)


def swell(dur):
    n = int(SR * dur)
    return bp(rng.normal(size=n), 3000, 12000) * np.linspace(0, 1, n) ** 3 * 0.5


def reverb_loop(L, R, t60=2.2, mix=0.22):
    """Circular reverb (the tail wraps to the start, so the loop stays seamless)."""
    n = len(L)
    Lr = int(t60 * SR)
    t = np.arange(Lr) / SR
    out = []
    for ch, seed in ((L, 1), (R, 2)):
        ir = np.random.default_rng(seed).normal(size=Lr) * np.exp(-6.9 * t / t60)
        ir = lp(ir, 5000); ir[: int(0.02 * SR)] = 0
        ir /= np.sqrt(np.sum(ir ** 2))
        irp = np.zeros(n); irp[:Lr] = ir
        wet = np.fft.irfft(np.fft.rfft(ch) * np.fft.rfft(irp), n)
        out.append(ch * (1 - mix) + wet * mix * 2.0)
    return out


# ---------------------------------------------------------------- composition
PROG = [(38, "m"), (34, "M"), (41, "M"), (36, "M"), (38, "m"), (34, "M"), (43, "m"), (45, "M")]   # roots (D2...)
OST = [0, 0, 12, 0, 0, 0, 10, 0, 0, 0, 12, 0, 7, 0, 10, 12]
THEME = [[(69, 2), (74, 2)], [(77, 3), (74, 1)], [(72, 2), (69, 2)], [(67, 4)],
         [(69, 2), (74, 2)], [(77, 2), (79, 2)], [(81, 2), (79, 2)], [(76, 4)]]


def chord(root, q):
    third = 3 if q == "m" else 4
    return [root + 24, root + 24 + third, root + 31]


def compose(bpm, bars, enraged):
    tr = Track(bpm, bars)
    b = tr.beat
    for bar in range(bars):
        root, q = PROG[bar % 8]
        sec = (bar // 8) % 4                       # 0 intro, 1 +bass/pad, 2 +theme, 3 full
        if enraged: sec = max(sec, 2)
        # drums
        hits = [0, 1.5, 2, 3, 3.5] if not enraged else [0, 0.5, 1, 1.5, 2, 2.5, 3, 3.25, 3.5, 3.75]
        for k, h in enumerate(hits):
            tr.add(taiko(pitch=1.0 if k % 3 else 0.8), tr.at(bar, h), pan=(-0.3 if k % 2 else 0.3), gain=0.9 if h in (0, 2) else 0.6)
        if sec >= 1:
            for h in (1, 3): tr.add(snare(), tr.at(bar, h), pan=0.1, gain=0.45 + 0.2 * enraged)
        if sec >= 2 or enraged:
            for h in np.arange(0, 4, 0.5 if not enraged else 0.25): tr.add(hat(), tr.at(bar, h), pan=0.5, gain=0.5)
        # ostinato (16ths)
        for i, o in enumerate(OST):
            tr.add(low_string(root + 12 + o, b / 4 * 0.9), tr.at(bar, i / 4), pan=-0.35, gain=0.35)
        if sec >= 1:
            tr.add(sub(root, b * 4), tr.at(bar, 0), gain=0.55)
            for j, m in enumerate(chord(root, q)):
                tr.add(choir(m + 12, b * 4.2, vowel=0.3 * enraged), tr.at(bar, 0), pan=(-0.5 + 0.5 * j), gain=0.16)
        if sec >= 2:
            beat = 0
            for m, d in THEME[bar % 8]:
                m2 = m + (12 if enraged and bar % 16 >= 8 else 0)
                tr.add(brass(m2, b * d * 0.98, 1.2 if enraged else 0.9), tr.at(bar, beat), pan=0.2, gain=0.30)
                tr.add(brass(m2 - (4 if q == "M" else 3), b * d * 0.98, 0.8), tr.at(bar, beat), pan=-0.2, gain=0.18)
                beat += d
        if enraged and bar % 2 == 1:                # harsh stabs on the off-beats
            for h in (1.5, 3.5):
                for m in chord(root, q): tr.add(brass(m + 12, b * 0.35, 1.6), tr.at(bar, h), gain=0.12)
        if bar % 8 == 7:
            tr.add(swell(b * 4), tr.at(bar, 0), gain=0.5)
    L, R = reverb_loop(tr.L, tr.R, 2.6 if not enraged else 1.8)
    peak = max(np.max(np.abs(L)), np.max(np.abs(R)))
    L, R = np.tanh(L / peak * 1.3) * 0.85, np.tanh(R / peak * 1.3) * 0.85
    return L, R


def write_stereo(L, R, path):
    import os, subprocess, tempfile, wave
    pcm = (np.clip(np.stack([L, R], 1), -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp: wav = tmp.name
    with wave.open(wav, "wb") as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "3", path], check=True)
    os.remove(wav)


def generate():
    import json
    for name, bpm, bars, enr in (("music_battle", 120, 32, False), ("music_enraged", 140, 32, True)):
        L, R = compose(bpm, bars, enr)
        write_stereo(L, R, f"{ASSETS}/sounds/{name}.ogg")
    p = f"{ASSETS}/sounds.json"
    d = json.load(open(p))
    for name in ("music_battle", "music_enraged"):
        d[name] = {"subtitle": "subtitles.ironcolossi.music_battle", "sounds": [{"name": f"ironcolossi:{name}", "stream": True}]}
    json.dump(d, open(p, "w"), indent=2)


if __name__ == "__main__":
    generate()
