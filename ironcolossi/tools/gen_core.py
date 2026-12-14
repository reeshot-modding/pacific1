#!/usr/bin/env python3
"""Generates GeckoLib models, animations, block-style textures and collision shapes for Iron Colossi.

Run from the project root:  python3 tools/generate_assets.py   (needs numpy + pillow)

Look: every model pixel is drawn as one 16x16 "block tile", so the titans read as if they were
built out of Minecraft-style blocks (plates, bricks, vents, glowing lamps, scaled hide...).
All tile art is original and generated procedurally here.

Coordinates are Blockbench/Bedrock style: Y up, the model's front faces -Z (north), the entity's
RIGHT side is -X. 1 unit = 1 model pixel, and the renderer scales by 17.5 (1 px ~ 1.09 blocks).
"""
import json, math, os
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/ironcolossi")
T = 16  # texels per model pixel = one block tile


# =============================================================================== model helpers
def C(origin, size, mat, **faces):
    """A cube. mat = material for plain faces; faces = per-face pattern overrides."""
    return {"origin": list(origin), "size": list(size), "mat": mat, "faces": faces}

def bone(name, parent, pivot, cubes=()):
    return {"name": name, "parent": parent, "pivot": list(pivot), "cubes": list(cubes)}

def mirror_cube(c):
    o, s = c["origin"], c["size"]
    return {"origin": [-(o[0] + s[0]), o[1], o[2]], "size": list(s), "mat": c["mat"], "faces": dict(c["faces"])}

def lr(n):
    return n.replace("left", "right") if n and "left" in n else n

def mirrored(bones):
    """Return the given left-side bones plus their right-side mirror copies."""
    out = list(bones)
    for b in bones:
        out.append({"name": lr(b["name"]), "parent": lr(b["parent"]),
                    "pivot": [-b["pivot"][0], b["pivot"][1], b["pivot"][2]],
                    "cubes": [mirror_cube(c) for c in b["cubes"]]})
    return out

def face_dims(size):
    sx, sy, sz = size
    return {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}


# =============================================================================== block tiles
rng = np.random.default_rng(1234)

def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], np.float32)

def noise(amp):
    return rng.normal(0, amp, (T, T, 1)).astype(np.float32)

def frame(t, light=1.16, dark=0.68):
    t[0, :] *= light; t[:, 0] *= light
    t[-1, :] *= dark; t[:, -1] *= dark
    return t

def tile(kind, pal):
    """One 16x16 block tile -> (rgb float array, glow bool array)."""
    g = np.zeros((T, T), bool)
    yy, xx = np.mgrid[0:T, 0:T]
    if kind == "plate" or kind == "plate2" or kind == "moss":
        base = pal["plate"] if kind != "plate2" else pal["plate2"]
        t = np.ones((T, T, 3), np.float32) * base * (1 + noise(0.035))
        t[1:3, 1:-1] *= 1.06
        for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
            t[y, x] = base * 0.55; t[y - 1, x - 1] = np.minimum(base * 1.35, 255)
        r = rng.random()
        if r < 0.25:  # scratch
            x, y = rng.integers(3, 12), rng.integers(4, 10)
            for k in range(rng.integers(3, 6)):
                if x + k < T - 1 and y + k // 2 < T - 1: t[y + k // 2, x + k] = np.minimum(base * 1.3, 255)
        elif r < 0.4:  # dent
            x, y = rng.integers(4, 10), rng.integers(4, 10)
            t[y:y + 3, x:x + 3] *= 0.86
        if kind == "moss":
            m = pal["moss"]
            for _ in range(rng.integers(2, 5)):
                cx, cy, rr = rng.integers(0, T), rng.integers(0, T), rng.integers(2, 5)
                blob = (xx - cx) ** 2 + (yy - cy) ** 2 < rr * rr + rng.random((T, T)) * 6
                t[blob] = m * (0.85 + 0.3 * rng.random((blob.sum(), 1)))
        return frame(t), g
    if kind == "panel":
        t, g = tile("plate", pal)
        t[7] = pal["plate"] * 0.6; t[8] = np.minimum(pal["plate"] * 1.2, 255)
        t[4:6, 6:10] = pal["dark"]
        return t, g
    if kind == "brick":
        base = pal["plate"]
        t = np.ones((T, T, 3), np.float32) * base * (1 + noise(0.06))
        mort = pal["dark"]
        t[7:9] = mort
        t[0, :] = mort * 1.1
        for y0, off in ((0, 0), (8, 4)):
            for x in range(off, T + 8, 8):
                if 0 <= x < T: t[y0:y0 + 8, x] = mort
        t[1] *= 1.15; t[9] *= 1.15
        return t, g
    if kind == "dark":
        t = np.ones((T, T, 3), np.float32) * pal["dark"] * (1 + noise(0.05))
        return frame(t, 1.3, 0.6), g
    if kind == "vent":
        t = np.ones((T, T, 3), np.float32) * pal["dark"] * (1 + noise(0.03))
        for y in (3, 7, 11):
            t[y:y + 2, 2:-2] *= 0.4; t[y + 2, 2:-2] = np.minimum(t[y + 2, 2:-2] * 1.6, 255)
        return frame(t, 1.4, 0.6), g
    if kind == "grate":
        t = np.ones((T, T, 3), np.float32) * pal["dark"] * 0.6
        for x in (2, 6, 10, 14):
            t[:, x] = pal["steel"]; t[:, x - 1] = pal["steel"] * 0.6
        t[2] = pal["steel"]; t[13] = pal["steel"]
        return t, g
    if kind == "furnace":
        t = np.ones((T, T, 3), np.float32) * pal["glow"] * (0.8 + 0.4 * rng.random((T, T, 1)))
        hot = rng.random((T, T)) < 0.3
        t[hot] = [255, 240, 170]
        g[:, :] = True
        for x in (3, 8, 13):
            t[:, x] = pal["dark"]; g[:, x] = False
        t[0] = t[-1] = pal["dark"]; g[0] = g[-1] = False
        return t, g
    if kind in ("glow", "glow2"):
        col = pal[kind]
        d = np.maximum(abs(xx - 7.5), abs(yy - 7.5)) / 8
        t = (col * (1.3 - 0.5 * d[:, :, None])).astype(np.float32)
        t[::4] *= 0.9
        t[0, :] = t[-1, :] = t[:, 0] = t[:, -1] = pal["dark"]
        g[1:-1, 1:-1] = True
        return np.minimum(t, 255), g
    if kind == "glass":
        col = pal["glow"]
        t = np.ones((T, T, 3), np.float32) * col * 0.75
        t *= (1.1 - 0.25 * (yy / T))[:, :, None]
        for k in range(T):  # highlight streaks
            for o in (3, 9):
                x = k - o
                if 0 <= x < T and k < T: t[k, x] = np.minimum(col * 1.25, 255)
        t[0, :] = t[-1, :] = pal["dark"]
        g[1:-1, :] = True
        return t, g
    if kind == "hazard":
        t = np.where((((xx + yy) // 4) % 2 == 0)[:, :, None], pal["accent"], pal["dark"]).astype(np.float32)
        t *= 1 + noise(0.04)
        return frame(t), g
    if kind == "accent":
        t = np.ones((T, T, 3), np.float32) * pal["accent"] * (1 + noise(0.04))
        t[7:9, 2:-2] *= 0.8
        return frame(t), g
    if kind == "blade":
        t = np.ones((T, T, 3), np.float32) * pal["blade"]
        t *= np.linspace(1.15, 0.8, T)[None, :, None]
        t[:, :2] = pal["glow"]; g[:, :2] = True
        return t, g
    if kind == "tube":
        t = np.ones((T, T, 3), np.float32) * pal["dark"]
        r = np.hypot(xx - 7.5, yy - 7.5)
        t[r < 6] = pal["dark"] * 0.4
        t[r < 3.5] = [210, 60, 40]
        g[r < 3.5] = True
        return frame(t, 1.3, 0.6), g
    if kind == "magma":
        t = np.ones((T, T, 3), np.float32) * pal["dark"] * (1 + noise(0.12))
        for _ in range(3):
            x, y = rng.integers(0, T), rng.integers(0, T)
            for _ in range(10):
                if 0 <= x < T and 0 <= y < T:
                    t[y, x] = pal["glow"] * (1.1 + 0.2 * rng.random()); g[y, x] = True
                x += rng.integers(-1, 2); y += rng.integers(-1, 2)
        return t, g
    # ---------------- monster tiles
    if kind == "hide":
        t = np.ones((T, T, 3), np.float32) * pal["hide"] * (1 + noise(0.08))
        for y in (4, 11):  # strata
            t[y + rng.integers(-1, 2), :] *= 0.65
        speck = rng.random((T, T)) < 0.06
        t[speck] *= 1.35
        if rng.random() < 0.15:  # glowing vein
            x, y = rng.integers(0, T), 0
            while y < T and 0 <= x < T:
                t[y, x] = pal["glow"]; g[y, x] = True
                y += 1; x += rng.integers(-1, 2)
        return frame(t, 1.1, 0.75), g
    if kind == "scale":
        t = np.ones((T, T, 3), np.float32) * pal["scale"]
        for (ox, oy) in ((0, 0), (8, 0), (4, 8), (-4, 8), (12, 8)):
            d = np.hypot(xx - (ox + 4), (yy - oy) * 1.2) / 6
            m = (yy >= oy) & (yy < oy + 8) & (d < 1)
            t[m] = (pal["scale"] * (1.25 - 0.5 * d[:, :, None]))[m]
            edge = m & (d > 0.8)
            t[edge] *= 0.6
        t *= 1 + noise(0.04)
        return t, g
    if kind == "bone":
        t = np.ones((T, T, 3), np.float32) * pal["bone"] * (1 + noise(0.05))
        t[:, 4] *= 0.75; t[:, 11] *= 0.75
        t[6:8, :] *= 0.85
        return frame(t, 1.12, 0.7), g
    if kind == "crystal":
        facet = ((xx * 2 + yy) // 5) % 3
        t = (pal["glow"] * (0.7 + 0.2 * facet[:, :, None]) * np.linspace(1.25, 0.75, T)[:, None, None]).astype(np.float32)
        g[:, :] = True
        return np.minimum(t, 255), g
    if kind in ("belly", "belly2"):
        base = pal["belly"] * (1.0 if kind == "belly" else 0.85)
        t = np.ones((T, T, 3), np.float32) * base * (1 + noise(0.05))
        t[0] *= 0.6; t[1] *= 1.15; t[8] *= 0.8
        return t, g
    if kind == "flesh":
        t = np.ones((T, T, 3), np.float32) * pal["flesh"] * (1 + noise(0.1))
        spots = rng.random((T, T)) < 0.08
        t[spots] *= 0.6
        return t, g
    if kind == "teeth":
        t = np.ones((T, T, 3), np.float32) * pal["teeth"]
        t *= np.linspace(1.1, 0.8, T)[:, None, None]
        for x in (0, 5, 10, 15):
            t[:, x] *= 0.65
        return t, g
    if kind == "eye":
        t = np.ones((T, T, 3), np.float32) * pal["eye"]
        t[:, 7:9] = [40, 20, 10]
        t[0] = t[-1] = pal["hide"]
        g[1:-1, :] = True; g[:, 7:9] = False
        return t, g
    if kind == "claw":
        t = np.ones((T, T, 3), np.float32) * pal["teeth"] * np.linspace(1.05, 0.55, T)[:, None, None]
        t[:, 5] *= 1.2
        return t, g
    # ---------------- extra detail tiles
    if kind == "steel":
        base = pal.get("steel", hexc("#9aa0a6"))
        t = np.ones((T, T, 3), np.float32) * base * (1 + noise(0.03))
        t *= (1.08 - 0.12 * (xx / T))[:, :, None]          # brushed gradient
        for y in range(2, T, 4): t[y] *= 0.93
        return frame(t, 1.25, 0.7), g
    if kind == "pipe":
        base = pal.get("steel", hexc("#9aa0a6"))
        prof = 0.6 + 0.6 * np.sin(np.linspace(0, math.pi, T))
        t = np.ones((T, T, 3), np.float32) * base * prof[None, :, None]
        t[::5] *= 0.7                                         # clamp rings
        return t, g
    if kind == "lamp":
        t = np.ones((T, T, 3), np.float32) * pal["dark"]
        r = np.hypot(xx - 7.5, yy - 7.5)
        t[r < 5.5] = pal["glow"] * 0.8
        t[r < 3.5] = np.minimum(pal["glow"] * 1.3, 255)
        g[r < 5.5] = True
        return frame(t, 1.3, 0.6), g
    if kind == "lamp2":                                   # second light colour (glow2), e.g. red beacons
        t = np.ones((T, T, 3), np.float32) * pal["dark"]
        r = np.hypot(xx - 7.5, yy - 7.5)
        c2 = pal.get("glow2", pal["glow"])
        t[r < 5.5] = c2 * 0.8
        t[r < 3.5] = np.minimum(c2 * 1.3, 255)
        g[r < 5.5] = True
        return frame(t, 1.3, 0.6), g
    if kind == "panel_lit":
        t, g = tile("plate", pal)
        t[3:6, 3:6] = pal["dark"]
        t[4, 4] = pal["glow"]; g[4, 4] = True
        t[10:13, 4:12] = pal["dark"]
        for x in range(5, 11, 2): t[11, x] = pal["glow"] * 0.8; g[11, x] = True
        return t, g
    if kind == "rock":
        base = pal.get("rock", hexc("#6b6258"))
        t = np.ones((T, T, 3), np.float32) * base * (1 + noise(0.1))
        for _ in range(2):
            x, y = rng.integers(0, T), rng.integers(0, T)
            for _ in range(8):
                if 0 <= x < T and 0 <= y < T: t[y, x] *= 0.55
                x += rng.integers(-1, 2); y += rng.integers(0, 2)
        speck = rng.random((T, T)) < 0.05
        t[speck] *= 1.3
        return frame(t, 1.12, 0.72), g
    if kind == "shell":
        base = pal.get("shell", hexc("#5a5046"))
        t = np.ones((T, T, 3), np.float32) * base * (1 + noise(0.06))
        for y in (3, 8, 13):
            t[y] *= 0.6; t[min(T - 1, y + 1)] *= 1.15
        if rng.random() < 0.2:
            cx, cy = rng.integers(3, 13), rng.integers(3, 13)
            t[cy, cx] = pal["glow"]; g[cy, cx] = True
        return frame(t, 1.15, 0.7), g
    if kind == "membrane":
        base = pal.get("membrane", hexc("#3b2a4f"))
        t = np.ones((T, T, 3), np.float32) * base * (1 + noise(0.05))
        t *= (0.9 + 0.2 * np.sin(yy / 2.5))[:, :, None]
        if rng.random() < 0.35:                               # glowing vein
            x = rng.integers(0, T)
            for y in range(T):
                if 0 <= x < T:
                    t[y, x] = pal["glow"]; g[y, x] = True
                x += rng.integers(-1, 2)
        return t, g
    raise ValueError(kind)


# =============================================================================== face patterns
def pattern(name, w, h, base):
    """Returns an h x w grid of tile kinds for special faces."""
    g = [[base] * w for _ in range(h)]
    def put(x, y, k):
        if 0 <= x < w and 0 <= y < h: g[y][x] = k
    if name == "trim":
        y = h // 2
        for x in range(w):
            put(x, y - 1, "accent"); put(x, y, "hazard" if h > 5 else "accent")
    elif name == "visor":
        y0 = max(1, int(h * 0.35)); y1 = max(y0 + 1, int(h * 0.6))
        for y in range(y0, y1):
            for x in range(1, w - 1): put(x, y, "glass")
        for x in range(w): put(x, y0 - 1, "dark")
    elif name == "visor_slit":
        cy = h // 2
        for x in range(1, w - 1): put(x, cy, "glass")
        for y in range(1, h - 1): put(w // 2, y, "glass"); put((w - 1) // 2, y, "glass")
    elif name == "visor_eyes":
        cy = h // 3
        for x in (1, 2, w - 3, w - 2):
            put(x, cy, "glass"); put(x, cy + 1, "glass")
        for x in range(w): put(x, cy - 1, "dark")
        for x in range(2, w - 2): put(x, h - 2, "vent")
    elif name == "visor_wide":
        y = int(h * 0.45)
        for x in range(w): put(x, y, "glass")
        for x in range(w): put(x, y - 1, "dark"); put(x, y + 1, "dark")
    elif name == "reactor_bars":
        for y in range(h):
            for x in range(w): put(x, y, "dark")
        for x in (1, 3, 5):
            for y in range(1, h - 1): put(x if w > 5 else x // 2, y, "glow")
    elif name == "diamond":
        cx, cy, r = (w - 1) / 2, (h - 1) / 2, min(w, h) / 2 - 0.5
        for y in range(h):
            for x in range(w):
                d = abs(x - cx) + abs(y - cy)
                if d <= r - 1.5: put(x, y, "glow")
                elif d <= r: put(x, y, "dark")
    elif name == "furnace":
        for y in range(1, h - 1):
            for x in range(1, w - 1): put(x, y, "grate" if (y == 1 or y == h - 2 or x == 1 or x == w - 2) else "furnace")
    elif name == "muzzle":
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = min(w, h) / 2
        for y in range(h):
            for x in range(w):
                d = math.hypot(x - cx, y - cy)
                if d < r * 0.55: put(x, y, "glow")
                elif d < r * 0.95: put(x, y, "dark")
    elif name == "flame_muzzle":
        for y in range(h):
            for x in range(w): put(x, y, "dark")
        for y in range(1, h - 1):
            for x in range(1, w - 1): put(x, y, "furnace")
    elif name == "twin_muzzle":
        for x in range(w):
            for y in range(h): put(x, y, "dark")
        for cx in (w // 4, w - 1 - w // 4):
            put(cx, h // 2, "glow"); put(cx, h // 2 - 1, "glow")
    elif name == "thruster":
        for y in range(h):
            for x in range(w): put(x, y, "dark")
        for y in range(1, h - 1, 3):
            for x in range(1, w - 1): put(x, y, "glow2")
    elif name == "pods":
        for y in range(h):
            for x in range(w): put(x, y, "tube" if (x % 2 == 0 and y % 2 == 0) else "dark")
    elif name == "grille":
        for y in range(h):
            for x in range(w): put(x, y, "vent")
        for x in range(w): put(x, 0, base); put(x, h - 1, base)
    elif name == "glowtop":
        for y in range(h):
            for x in range(w): put(x, y, "magma")
    elif name == "face":
        for x in (1, 2, w - 3, w - 2): put(x, 2, "eye")
        for x in range(w): put(x, 1, "bone")
        put(w // 2 - 1, h - 2, "dark"); put(w // 2 + 1 if w % 2 else w // 2, h - 2, "dark")
    elif name == "belly_bands":
        for y in range(h):
            for x in range(w): put(x, y, "belly" if y % 2 == 0 else "belly2")
    elif name == "eggs":
        for y in range(h):
            for x in range(w):
                put(x, y, "lamp" if (x + 2 * y) % 4 == 0 and 0 < y < h - 1 else base)
    elif name == "many_eyes":
        for x in range(1, w - 1, 2):
            put(x, 2, "eye")
        for x in range(2, w - 2, 3):
            put(x, 3, "eye")
        put(w // 2 - 1, h - 2, "dark"); put(w // 2, h - 2, "dark")
    elif name == "magma_cracks":
        for y in range(h):
            for x in range(w):
                put(x, y, "magma" if (x * 7 + y * 3) % 5 == 0 else base)
    elif name == "mouth":
        for y in range(h):
            for x in range(w): put(x, y, "flesh")
    else:  # a plain material name used as a face override
        g = [[name] * w for _ in range(h)]
    return g


# =============================================================================== atlas build
def build(name, bones, pal_hex, desc, tex_w=256):
    pal = {k: hexc(v) for k, v in pal_hex.items()}
    # Plain faces share one "swatch" per material (block tiles repeat anyway); special faces get unique space.
    plain, special = {}, []
    for b in bones:
        for c in b["cubes"]:
            for f, (w, h) in face_dims(c["size"]).items():
                w, h = int(w), int(h)
                pat = c["faces"].get(f)
                if pat is None and w <= 64 and h <= 64:
                    plain.setdefault(c["mat"], []).append((c, f, w, h))
                else:
                    special.append((c, f, w, h, pat))
    regions = []  # (w, h, key)
    for mat, lst in plain.items():
        regions.append((max(l[2] for l in lst), max(l[3] for l in lst), ("swatch", mat)))
    for i, s in enumerate(special):
        regions.append((s[2], s[3], ("special", i)))
    regions.sort(key=lambda r: -r[1])
    pos, x, y, shelf = {}, 0, 0, 0
    for w, h, key in regions:
        if x + w > tex_w:
            x, y, shelf = 0, y + shelf, 0
        pos[key] = (x, y)
        x += w; shelf = max(shelf, h)
    th = 16
    while th < y + shelf: th *= 2
    rgb = np.zeros((th * T, tex_w * T, 3), np.float32)
    glow = np.zeros((th * T, tex_w * T), bool)

    def paint_grid(px, py, grid):
        for gy, row in enumerate(grid):
            for gx, kind in enumerate(row):
                t, gm = tile(kind, pal)
                Y, X = (py + gy) * T, (px + gx) * T
                rgb[Y:Y + T, X:X + T] = t
                glow[Y:Y + T, X:X + T] = gm

    for w, h, key in regions:
        px, py = pos[key]
        if key[0] == "swatch":
            paint_grid(px, py, [[key[1]] * w for _ in range(h)])
        else:
            c, f, fw, fh, pat = special[key[1]]
            grid = pattern(pat, fw, fh, c["mat"]) if pat else [[c["mat"]] * fw for _ in range(fh)]
            paint_grid(px, py, grid)
            c.setdefault("uv", {})[f] = (px, py, fw, fh)
    for mat, lst in plain.items():
        sx, sy = pos[("swatch", mat)]
        sw = max(l[2] for l in lst); sh = max(l[3] for l in lst)
        for c, f, w, h in lst:
            ox = int(rng.integers(0, sw - w + 1)); oy = int(rng.integers(0, sh - h + 1))
            c.setdefault("uv", {})[f] = (sx + ox, sy + oy, w, h)

    out_bones = []
    for b in bones:
        jb = {"name": b["name"], "pivot": b["pivot"]}
        if b["parent"]: jb["parent"] = b["parent"]
        if b["cubes"]:
            jb["cubes"] = [{"origin": c["origin"], "size": c["size"],
                            "uv": {f: {"uv": [u[0], u[1]], "uv_size": [u[2], u[3]]} for f, u in c["uv"].items()}}
                           for c in b["cubes"]]
        out_bones.append(jb)
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + name, "texture_width": tex_w, "texture_height": th, **desc},
        "bones": out_bones}]}
    for d in ("geo/entity", "textures/entity", "collision"):
        os.makedirs(f"{ASSETS}/{d}", exist_ok=True)
    with open(f"{ASSETS}/geo/entity/{name}.geo.json", "w") as fh:
        json.dump(geo, fh)
    rgb8 = rgb.clip(0, 255).astype(np.uint8)
    Image.fromarray(np.dstack([rgb8, np.full(glow.shape, 255, np.uint8)])).save(f"{ASSETS}/textures/entity/{name}.png")
    gl = np.dstack([rgb8, (glow * 255).astype(np.uint8)]); gl[~glow] = 0
    Image.fromarray(gl).save(f"{ASSETS}/textures/entity/{name}_glowmask.png")
    # solid collision boxes for players (rest pose, big cubes only, no blades)
    boxes = [c["origin"] + c["size"] for b in bones if "blade" not in b["name"] for c in b["cubes"]
             if c["size"][0] * c["size"][1] * c["size"][2] >= 60]
    with open(f"{ASSETS}/collision/{name}.json", "w") as fh:
        json.dump({"boxes": boxes}, fh)
    preview(bones, rgb8, name)
    print(f"{name}: texture {tex_w * T}x{th * T}, {len(boxes)} collision boxes")


def preview(bones, rgb, name, scale=3):
    cubes = [c for b in bones for c in b["cubes"]]
    xs = [v for c in cubes for v in (c["origin"][0], c["origin"][0] + c["size"][0])]
    zs = [v for c in cubes for v in (c["origin"][2], c["origin"][2] + c["size"][2])]
    maxy = max(c["origin"][1] + c["size"][1] for c in cubes)
    minx, maxx, minz, maxz = min(xs), max(xs), min(zs), max(zs)
    W1, W2, H = int((maxx - minx) * T), int((maxz - minz) * T), int((maxy + 1) * T)
    canvas = Image.new("RGB", (W1 + W2 + 3 * T, H + T), (148, 182, 214))
    tex = Image.fromarray(rgb)
    for c in sorted(cubes, key=lambda c: -c["origin"][2]):
        x, y, w, h = c["uv"]["north"]
        canvas.paste(tex.crop((x * T, y * T, (x + w) * T, (y + h) * T)),
                     (int((c["origin"][0] - minx) * T) + T // 2, int((maxy - c["origin"][1] - c["size"][1]) * T) + T // 2))
    for c in sorted(cubes, key=lambda c: c["origin"][0]):
        x, y, w, h = c["uv"]["east"]
        canvas.paste(tex.crop((x * T, y * T, (x + w) * T, (y + h) * T)),
                     (W1 + 2 * T + int((c["origin"][2] - minz) * T), int((maxy - c["origin"][1] - c["size"][1]) * T) + T // 2))
    canvas = canvas.resize((canvas.width * scale // T, canvas.height * scale // T), Image.LANCZOS)
    os.makedirs(os.path.join(ROOT, "preview"), exist_ok=True)
    canvas.save(os.path.join(ROOT, "preview", name + ".png"))


