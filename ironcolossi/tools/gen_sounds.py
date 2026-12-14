"""Synthesised sounds (no samples): the airlift rotor loop. Needs ffmpeg with libvorbis."""
import os, subprocess, tempfile, wave
import numpy as np
from gen_core import ASSETS

SR = 22050


def _filter(x, lo=None, hi=None):
    """Circular FFT band filter, so the loop stays seamless."""
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    m = np.ones_like(f)
    if lo: m *= 1 / (1 + (lo / np.maximum(f, 1e-3)) ** 4)
    if hi: m *= 1 / (1 + (f / hi) ** 4)
    return np.fft.irfft(X * m, len(x))


def rotor_loop(seconds=4.0, seed=7):
    n = int(SR * seconds)
    rng = np.random.default_rng(seed)
    t = np.arange(n) / SR
    out = np.zeros(n)
    # four lifters, slightly different blade-pass rates (whole number of beats per loop) -> rolling "whop" pattern
    for k, rate in enumerate((9.25, 9.5, 9.75, 10.0)):
        period = SR / rate
        slap = _filter(rng.normal(size=n), lo=120, hi=1800)
        env = np.zeros(n)
        for j in range(int(round(rate * seconds))):
            start = int(j * period + rng.normal() * 40) % n
            idx = (start + np.arange(int(0.09 * SR))) % n
            env[idx] += np.exp(-np.arange(len(idx)) / (0.018 * SR)) * (0.8 + 0.4 * rng.random())
        thump = np.sin(2 * np.pi * 55 * t) * env * 0.9
        out += (slap * env * 0.55 + thump) * (1.0 - 0.12 * k)
    rumble = _filter(rng.normal(size=n), hi=180) * 2.2
    whine = (np.sin(2 * np.pi * 1180 * t + 0.4 * np.sin(2 * np.pi * 0.5 * t)) * 0.03
             + np.sin(2 * np.pi * 2360 * t) * 0.012)
    hiss = _filter(rng.normal(size=n), lo=2500, hi=7000) * 0.05
    out = out + rumble + whine + hiss
    out /= np.max(np.abs(out)) / 0.7
    return out


def write_ogg(samples, path):
    pcm = (np.clip(samples, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        wav = tmp.name
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
    os.makedirs(os.path.dirname(path), exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", "-ac", "1", path], check=True)
    os.remove(wav)


def generate():
    write_ogg(rotor_loop(), f"{ASSETS}/sounds/airlift_rotor.ogg")
    import json
    p = f"{ASSETS}/sounds.json"
    data = json.load(open(p)) if os.path.exists(p) else {}
    data["airlift_rotor"] = {"subtitle": "subtitles.ironcolossi.airlift_rotor",
                             "sounds": [{"name": "ironcolossi:airlift_rotor", "attenuation_distance": 220}]}
    json.dump(data, open(p, "w"), indent=2)


if __name__ == "__main__":
    generate()
