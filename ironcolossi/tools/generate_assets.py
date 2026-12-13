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
                if pat is None and w <= 24 and h <= 24:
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


# =============================================================================== MECH DESIGNS (all original)
def bastion_warden():
    L = [bone("root", None, [0, 0, 0]),
         bone("hips", "root", [0, 38, 0], [
             C([-8, 34, -5], [16, 6, 10], "dark"), C([-5, 31, -7], [10, 8, 3], "plate", north="trim"),
             C([-11, 32, -6], [3, 7, 12], "plate"), C([8, 32, -6], [3, 7, 12], "plate")]),
         bone("torso", "hips", [0, 40, 0], [
             C([-6, 40, -4], [12, 7, 8], "vent"), C([-5, 41, -6], [10, 5, 2], "panel"),
             C([-11, 48, -7], [22, 14, 14], "plate", east="trim", west="trim"),
             C([-12, 46, -8], [24, 2, 16], "hazard"),
             C([-4, 50, -9], [7, 8, 2], "dark", north="reactor_bars"),
             C([-9, 49, 7], [6, 12, 4], "dark", south="thruster"), C([3, 49, 7], [6, 12, 4], "dark", south="thruster"),
             C([-7, 62, -5], [14, 2, 10], "dark"), C([-9, 58, 4], [18, 7, 4], "panel")]),
         bone("head", "torso", [0, 63, -1], [
             C([-4, 63, -5], [8, 8, 9], "plate", north="visor"), C([-1, 71, -4], [2, 3, 8], "accent"),
             C([-5, 63, -6], [1, 5, 6], "panel"), C([4, 63, -6], [1, 5, 6], "panel"),
             C([3, 68, 2], [1, 6, 1], "dark"), C([-4, 68, 2], [1, 6, 1], "dark")])]
    L += mirrored([
        bone("left_shoulder", "torso", [13, 60, 0], [C([11, 54, -7], [10, 1, 14], "hazard"), C([11, 55, -7], [10, 9, 14], "plate", north="trim")]),
        bone("left_pod", "left_shoulder", [16, 64, 4], [C([12, 64, -4], [8, 5, 9], "panel", north="pods", up="pods")]),
        bone("left_arm", "left_shoulder", [15, 57, 0], [C([13, 46, -3], [6, 11, 6], "vent"), C([12, 42, -4], [8, 4, 8], "dark")]),
        bone("left_forearm", "left_arm", [16, 44, 0], [
            C([11, 30, -5], [10, 13, 10], "plate", north="trim", east="trim", west="trim"),
            C([13, 27, -3], [6, 3, 6], "dark"), C([12, 21, -4], [8, 6, 8], "panel"), C([12, 24, -5], [8, 3, 1], "hazard")]),
        bone("left_leg", "root", [6, 36, 0], [C([3, 22, -4], [7, 14, 8], "vent"), C([2, 26, -5], [9, 9, 10], "plate")]),
        bone("left_shin", "left_leg", [6, 22, 0], [
            C([2, 18, -7], [9, 6, 4], "accent"), C([3, 5, -4], [7, 17, 8], "plate"), C([4, 8, 4], [5, 12, 2], "dark")]),
        bone("left_foot", "left_shin", [6, 4, 0], [
            C([1, 0, -9], [11, 5, 15], "plate"), C([2, 0, -12], [9, 3, 3], "dark"), C([3, 0, 6], [7, 3, 3], "dark")])])
    L.append(bone("left_blade", "left_forearm", [16, 30, 0], [C([21, 8, -1], [1, 26, 3], "blade")]))
    L.append(bone("right_cannon", "right_forearm", [-16, 36, 0], [
        C([-23, 31, -12], [6, 8, 16], "panel", north="muzzle"), C([-22, 39, -9], [4, 1, 10], "glow")]))
    pal = {"plate": "#c4ad7c", "plate2": "#a8915f", "dark": "#3a3f46", "accent": "#e2702a", "steel": "#9aa0a6",
           "glow": "#5dffcf", "glow2": "#ffb347", "blade": "#d9e4ea", "moss": "#5b7d3a"}
    return L, pal


def ironroot_goliath():
    L = [bone("root", None, [0, 0, 0]),
         bone("hips", "root", [0, 30, 0], [C([-11, 26, -7], [22, 8, 14], "dark"), C([-8, 24, -8], [16, 6, 2], "plate", north="trim")]),
         bone("torso", "hips", [0, 34, 0], [
             C([-12, 34, -8], [24, 10, 16], "vent"),
             C([-17, 44, -11], [34, 20, 22], "moss", north="grille", south="grille"),
             C([-18, 42, -12], [36, 2, 24], "hazard"),
             C([-10, 64, -7], [20, 3, 14], "dark"),
             C([-14, 50, 11], [8, 12, 4], "dark", south="thruster"), C([6, 50, 11], [8, 12, 4], "dark", south="thruster")]),
         bone("head", "torso", [0, 66, -4], [
             C([-6, 64, -10], [12, 7, 10], "moss", north="visor_wide"), C([-7, 71, -9], [14, 2, 9], "plate2"),
             C([-1, 73, -5], [2, 3, 2], "accent")])]
    L += mirrored([
        bone("left_shoulder", "torso", [19, 60, 0], [C([17, 54, -10], [12, 12, 20], "moss", north="trim", up="plate2")]),
        bone("left_pod", "left_shoulder", [23, 66, 0], [C([19, 66, -8], [8, 6, 14], "dark", north="twin_muzzle")]),
        bone("left_arm", "left_shoulder", [22, 56, 0], [C([19, 40, -5], [9, 16, 10], "vent"), C([18, 36, -6], [11, 5, 12], "dark")]),
        bone("left_forearm", "left_arm", [23, 38, 0], [
            C([17, 20, -8], [13, 17, 16], "moss", north="trim", east="trim", west="trim"),
            C([17, 12, -8], [13, 8, 16], "plate2", north="grille")]),
        bone("left_leg", "root", [8, 28, 0], [C([3, 16, -6], [11, 13, 12], "moss")]),
        bone("left_shin", "left_leg", [8, 16, 0], [C([3, 5, -7], [11, 12, 14], "plate2"), C([2, 12, -9], [13, 5, 2], "accent")]),
        bone("left_foot", "left_shin", [8, 5, 0], [C([1, 0, -11], [15, 5, 20], "moss")])])
    pal = {"plate": "#7d8873", "plate2": "#5d6a55", "dark": "#2c3128", "accent": "#c79a3a", "steel": "#8c9488",
           "glow": "#b6ff4a", "glow2": "#ffcc55", "blade": "#d9e4ea", "moss": "#4e7a2c"}
    return L, pal


def skylance():
    L = [bone("root", None, [0, 0, 0]),
         bone("hips", "root", [0, 40, 0], [
             C([-6, 37, -4], [12, 5, 8], "dark"),
             C([-9, 33, -5], [3, 8, 10], "plate", east="trim"), C([6, 33, -5], [3, 8, 10], "plate", west="trim")]),
         bone("torso", "hips", [0, 42, 0], [
             C([-4, 42, -3], [8, 8, 6], "vent"),
             C([-9, 50, -6], [18, 6, 12], "plate", north="diamond"),
             C([-11, 56, -6], [22, 6, 12], "plate", north="trim"),
             C([-6, 62, -4], [12, 2, 8], "dark")]),
         bone("head", "torso", [0, 62, -1], [
             C([-3, 62, -4], [6, 7, 7], "plate", north="visor_slit"),
             C([-1, 69, -5], [2, 6, 9], "accent"),
             C([2, 66, -1], [1, 8, 1], "dark"), C([-3, 66, -1], [1, 8, 1], "dark")])]
    L += mirrored([
        bone("left_wing", "torso", [6, 58, 6], [
            C([5, 44, 6], [3, 22, 2], "plate", south="thruster"), C([9, 48, 7], [2, 18, 2], "accent"),
            C([12, 52, 8], [2, 12, 2], "plate2")]),
        bone("left_shoulder", "torso", [11, 58, 0], [C([9, 54, -5], [7, 7, 10], "plate", up="accent"), C([11, 61, -2], [3, 4, 3], "accent")]),
        bone("left_pod", "torso", [6, 62, 7], [C([2, 60, 5], [5, 5, 5], "dark", up="pods", north="pods")]),
        bone("left_arm", "left_shoulder", [12, 56, 0], [C([11, 44, -2], [4, 12, 4], "vent")]),
        bone("left_forearm", "left_arm", [13, 44, 0], [
            C([10, 30, -3], [6, 14, 6], "plate", east="trim", west="trim"), C([11, 26, -2], [4, 4, 4], "dark")]),
        bone("left_blade", "left_forearm", [13, 30, 0], [C([16, 6, -1], [1, 28, 2], "blade")]),
        bone("left_leg", "root", [4, 38, 0], [C([2, 22, -3], [5, 16, 6], "vent"), C([1, 28, -4], [7, 8, 8], "plate")]),
        bone("left_shin", "left_leg", [4, 22, 0], [C([1, 4, -3], [7, 18, 6], "plate"), C([2, 18, -5], [5, 4, 2], "accent")]),
        bone("left_foot", "left_shin", [4, 4, 0], [C([0, 0, -7], [9, 4, 11], "plate2"), C([2, 0, 4], [5, 2, 3], "dark")])])
    pal = {"plate": "#e6e3dc", "plate2": "#c9c5bd", "dark": "#2b2d3a", "accent": "#8a5cff", "steel": "#a7a9bf",
           "glow": "#d08bff", "glow2": "#9fd8ff", "blade": "#f2f0ff", "moss": "#7a7a7a"}
    return L, pal


def emberclad():
    L = [bone("root", None, [0, 0, 0]),
         bone("hips", "root", [0, 36, 0], [C([-9, 32, -6], [18, 7, 12], "dark"), C([-6, 30, -7], [12, 6, 2], "brick", north="trim")]),
         bone("torso", "hips", [0, 39, 0], [
             C([-8, 39, -5], [16, 8, 10], "magma"),
             C([-13, 47, -9], [26, 16, 18], "brick", north="furnace"),
             C([-14, 45, -10], [28, 2, 20], "accent"),
             C([-10, 58, 5], [4, 16, 4], "brick", up="glowtop"), C([6, 58, 5], [4, 16, 4], "brick", up="glowtop"),
             C([-7, 63, -6], [14, 1, 10], "dark")]),
         bone("head", "torso", [0, 63, -3], [
             C([-5, 63, -9], [10, 8, 9], "brick", north="visor_eyes"),
             C([-6, 68, -6], [1, 5, 4], "accent"), C([5, 68, -6], [1, 5, 4], "accent")])]
    left = [
        bone("left_shoulder", "torso", [15, 58, 0], [C([13, 52, -8], [10, 10, 16], "brick", north="trim", up="magma")]),
        bone("left_arm", "left_shoulder", [17, 55, 0], [C([14, 40, -4], [7, 13, 8], "vent"), C([13, 37, -5], [9, 4, 10], "dark")]),
        bone("left_forearm", "left_arm", [17, 40, 0], [
            C([13, 26, -6], [9, 14, 12], "brick", east="trim", west="trim"), C([13, 19, -5], [9, 7, 10], "accent")]),
        bone("left_leg", "root", [6, 34, 0], [C([3, 20, -5], [9, 14, 10], "brick")]),
        bone("left_shin", "left_leg", [7, 20, 0], [C([3, 5, -6], [9, 15, 12], "brick", north="trim"), C([4, 8, 6], [7, 9, 2], "magma")]),
        bone("left_foot", "left_shin", [7, 5, 0], [C([1, 0, -10], [13, 5, 17], "dark")])]
    L += mirrored(left)
    L.append(bone("right_cannon", "right_forearm", [-17, 33, 0], [
        C([-21, 28, -15], [7, 7, 9], "dark", north="flame_muzzle"), C([-25, 30, -3], [3, 10, 6], "accent")]))
    pal = {"plate": "#6b2121", "plate2": "#4f1818", "dark": "#1d1414", "accent": "#3b3b3f", "steel": "#6d6d72",
           "glow": "#ff8a1e", "glow2": "#ffcf4a", "blade": "#d9e4ea", "moss": "#5b7d3a"}
    return L, pal


def gravemaw():
    L = [bone("root", None, [0, 0, 0]),
         bone("hips", "root", [0, 32, 6], [C([-10, 26, 0], [20, 12, 14], "hide")]),
         bone("torso", "hips", [0, 36, 2], [
             C([-11, 34, -8], [22, 14, 16], "hide", north="belly_bands", down="belly_bands"),
             C([-14, 46, -14], [28, 15, 22], "scale", north="belly_bands"),
             C([-12, 61, -11], [24, 6, 18], "bone"), C([-8, 66, -7], [16, 4, 12], "hide"),
             C([-17, 58, -13], [7, 8, 14], "bone"), C([10, 58, -13], [7, 8, 14], "bone"),
             C([-1, 70, -6], [2, 7, 3], "crystal"), C([-1, 70, -1], [2, 9, 3], "crystal"), C([-1, 69, 4], [2, 7, 3], "crystal"),
             C([-6, 67, -3], [2, 6, 2], "crystal"), C([4, 67, -3], [2, 6, 2], "crystal")]),
         bone("neck", "torso", [0, 58, -12], [C([-7, 52, -23], [14, 12, 12], "scale", down="belly_bands")]),
         bone("head", "neck", [0, 60, -21], [
             C([-8, 56, -38], [16, 11, 18], "hide", north="face", down="mouth"),
             C([-9, 64, -36], [18, 4, 14], "bone"),
             C([-10, 67, -28], [3, 9, 3], "claw"), C([7, 67, -28], [3, 9, 3], "claw"),
             C([-1, 68, -34], [2, 6, 2], "crystal"), C([-1, 68, -30], [2, 8, 2], "crystal"),
             C([-7, 54, -38], [14, 2, 1], "teeth"), C([-7, 54, -37], [1, 2, 12], "teeth"), C([6, 54, -37], [1, 2, 12], "teeth")]),
         bone("jaw", "head", [0, 56, -23], [
             C([-7, 50, -37], [14, 5, 15], "hide", up="mouth", down="belly_bands"),
             C([-6, 55, -36], [12, 2, 1], "teeth"), C([-6, 55, -35], [1, 2, 11], "teeth"), C([5, 55, -35], [1, 2, 11], "teeth")])]
    L += mirrored([
        bone("left_arm", "torso", [15, 58, -6], [C([12, 40, -12], [10, 19, 12], "scale")]),
        bone("left_forearm", "left_arm", [17, 41, -6], [C([12, 22, -12], [10, 19, 12], "hide"), C([22, 24, -11], [2, 14, 10], "bone")]),
        bone("left_hand", "left_forearm", [17, 22, -6], [
            C([11, 16, -14], [12, 6, 14], "hide"),
            C([11, 6, -16], [2, 10, 2], "claw"), C([16, 6, -16], [2, 10, 2], "claw"), C([21, 6, -16], [2, 10, 2], "claw"),
            C([11, 10, -3], [2, 8, 2], "claw")]),
        bone("left_leg", "root", [9, 30, 6], [C([5, 18, -2], [11, 16, 16], "scale")]),
        bone("left_shin", "left_leg", [10, 18, 6], [C([6, 6, 6], [9, 14, 9], "hide"), C([9, 10, 15], [3, 6, 3], "claw")]),
        bone("left_foot", "left_shin", [10, 6, 8], [
            C([4, 0, -10], [13, 6, 22], "hide"),
            C([4, 0, -14], [3, 3, 4], "claw"), C([9, 0, -14], [3, 3, 4], "claw"), C([14, 0, -14], [3, 3, 4], "claw")])])
    L += [bone("tail", "hips", [0, 32, 14], [C([-7, 25, 12], [14, 12, 18], "scale"),
                                              C([-1, 37, 14], [2, 5, 3], "crystal"), C([-1, 37, 22], [2, 4, 3], "crystal")]),
          bone("tail2", "tail", [0, 30, 30], [C([-5, 26, 30], [10, 9, 18], "hide"), C([-1, 35, 34], [2, 4, 3], "crystal")]),
          bone("tail3", "tail2", [0, 29, 48], [C([-4, 27, 48], [8, 6, 18], "scale")]),
          bone("tail_tip", "tail3", [0, 30, 66], [C([-2, 28, 66], [4, 4, 12], "hide"), C([-1, 27, 72], [2, 6, 8], "crystal")])]
    pal = {"hide": "#26302f", "scale": "#2f4a46", "bone": "#b3ad98", "glow": "#c8ff3a", "belly": "#66705a",
           "flesh": "#7a2634", "teeth": "#e4dcc2", "eye": "#ffef5a", "dark": "#0e1414"}
    return L, pal


# =============================================================================== animations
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

Z = [0, 0, 0]

def leg_cycle(Tm, phase, swing, lift):
    keys = [(0.0, [-swing, 0, 0], [8, 0, 0]), (Tm / 4, [0, 0, 0], [5, 0, 0]),
            (Tm / 2, [swing, 0, 0], [12, 0, 0]), (3 * Tm / 4, [-5, 0, 0], [lift, 0, 0])]
    ks = sorted(((t + phase) % Tm, a, b) for t, a, b in keys)
    if ks[0][0] > 0: ks.insert(0, (0.0, ks[-1][1], ks[-1][2]))
    ks.append((Tm, ks[0][1], ks[0][2]))
    return ([(t, a) for t, a, b in ks], [(t, b) for t, a, b in ks], [(t, [-a[0] - b[0], 0, 0]) for t, a, b in ks])

def mech_anims(name, weapons, have):
    A = {}
    A["idle"] = anim(4.0, True, {
        "torso": {"rotation": cyc(4, [Z, [1.5, 0, 0.5], Z, [1.0, 0, -0.5]])},
        "hips": {"position": cyc(4, [Z, [0, -0.3, 0]])},
        "left_arm": {"rotation": cyc(4, [[0, 0, -2], [3, 0, -4]])}, "right_arm": {"rotation": cyc(4, [[0, 0, 2], [3, 0, 4]])},
        "left_pod": {"rotation": cyc(4, [Z, [-3, 0, 0]])}, "right_pod": {"rotation": cyc(4, [[-3, 0, 0], Z])},
        "left_wing": {"rotation": cyc(4, [Z, [0, -4, 0]])}, "right_wing": {"rotation": cyc(4, [Z, [0, 4, 0]])}}, have)
    Tm = 2.4
    l1, s1, f1 = leg_cycle(Tm, 0, 26, 55)
    l2, s2, f2 = leg_cycle(Tm, Tm / 2, 26, 55)
    A["walk"] = anim(Tm, True, {
        "left_leg": {"rotation": l1}, "left_shin": {"rotation": s1}, "left_foot": {"rotation": f1},
        "right_leg": {"rotation": l2}, "right_shin": {"rotation": s2}, "right_foot": {"rotation": f2},
        "hips": {"position": cyc(Tm, [[0, -1.2, 0], [0, 0.6, 0], [0, -1.2, 0], [0, 0.6, 0]]),
                 "rotation": cyc(Tm, [[0, 4, 2], Z, [0, -4, -2], Z])},
        "torso": {"rotation": cyc(Tm, [[3, -5, -1], [2, 0, 0], [3, 5, 1], [2, 0, 0]])},
        "left_arm": {"rotation": cyc(Tm, [[18, 0, -3], [0, 0, -3], [-18, 0, -3], [0, 0, -3]])},
        "right_arm": {"rotation": cyc(Tm, [[-18, 0, 3], [0, 0, 3], [18, 0, 3], [0, 0, 3]])},
        "left_forearm": {"rotation": cyc(Tm, [[-10, 0, 0], [-20, 0, 0]])},
        "right_forearm": {"rotation": cyc(Tm, [[-20, 0, 0], [-10, 0, 0]])}}, have)
    A["death"] = anim(3.0, "hold", {
        "root": {"position": [(0, Z), (1.2, [0, -6, 0]), (2.2, [0, -16, 0]), (3.0, [0, -16, 0])]},
        "left_leg": {"rotation": [(0, Z), (2.2, [-80, 0, -5]), (3.0, [-80, 0, -5])]},
        "left_shin": {"rotation": [(0, Z), (2.2, [100, 0, 0]), (3.0, [100, 0, 0])]},
        "right_leg": {"rotation": [(0, Z), (2.2, [-80, 0, 5]), (3.0, [-80, 0, 5])]},
        "right_shin": {"rotation": [(0, Z), (2.2, [100, 0, 0]), (3.0, [100, 0, 0])]},
        "torso": {"rotation": [(0, Z), (1.0, [-8, 0, 3]), (2.4, [30, 0, -4]), (3.0, [32, 0, -4])]},
        "head": {"rotation": [(0, Z), (2.4, [35, 10, 0]), (3.0, [38, 10, 0])]},
        "left_arm": {"rotation": [(0, Z), (2.4, [10, 0, -6]), (3.0, [12, 0, -6])]},
        "right_arm": {"rotation": [(0, Z), (2.4, [10, 0, 6]), (3.0, [12, 0, 6])]}}, have)
    W = {}
    W["punch"] = lambda: anim(1.0, False, {
        "left_arm": {"rotation": [(0, Z), (0.3, [25, 0, -12]), (0.45, [-95, 0, 0]), (0.7, [-90, 0, 0]), (1.0, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.3, [-70, 0, 0]), (0.45, Z), (1.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [0, -18, 0]), (0.45, [6, 16, 0]), (0.7, [4, 12, 0]), (1.0, Z)]},
        "hips": {"position": [(0, Z), (0.45, [0, -1.5, 0]), (1.0, Z)]}}, have)
    W["cannon"] = lambda: anim(1.25, False, {
        "right_arm": {"rotation": [(0, Z), (0.3, [-88, 0, 0]), (0.7, [-90, 0, 0]), (0.78, [-74, 0, 0]), (1.0, [-86, 0, 0]), (1.25, Z)]},
        "right_cannon": {"position": [(0, Z), (0.7, Z), (0.78, [0, 0, 3]), (1.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [0, 12, 0]), (0.78, [-4, 14, 0]), (1.25, Z)]}}, have)
    W["blade"] = lambda: anim(1.5, False, {
        "left_blade": {"scale": [(0, [1, 0.05, 1]), (0.25, [1, 1, 1]), (1.2, [1, 1, 1]), (1.5, [1, 0.05, 1])]},
        "left_arm": {"rotation": [(0, Z), (0.35, [-90, 70, 0]), (0.6, [-90, -55, 0]), (0.9, [-80, -60, 0]), (1.5, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.35, [-25, 0, 0]), (0.6, Z), (1.5, Z)]},
        "torso": {"rotation": [(0, Z), (0.35, [0, 22, 0]), (0.6, [6, -28, 0]), (0.9, [4, -25, 0]), (1.5, Z)]},
        "hips": {"rotation": [(0, Z), (0.35, [0, 8, 0]), (0.6, [0, -10, 0]), (1.5, Z)]}}, have)
    W["missiles"] = lambda: anim(2.0, False, {
        "left_pod": {"rotation": [(0, Z), (0.35, [40, 0, 0]), (1.7, [40, 0, 0]), (2.0, Z)]},
        "right_pod": {"rotation": [(0, Z), (0.35, [40, 0, 0]), (1.7, [40, 0, 0]), (2.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.35, [-5, 0, 0]), (0.6, [-3, 0, 0]), (0.8, [-5, 0, 0]), (1.0, [-3, 0, 0]),
                               (1.2, [-5, 0, 0]), (1.4, [-3, 0, 0]), (1.7, [-4, 0, 0]), (2.0, Z)]}}, have)
    W["stomp"] = lambda: anim(1.5, False, {
        "left_leg": {"rotation": [(0, Z), (0.5, [-65, 0, 0]), (0.75, Z), (1.5, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.5, [75, 0, 0]), (0.75, Z), (1.5, Z)]},
        "left_foot": {"rotation": [(0, Z), (0.5, [-10, 0, 0]), (0.75, Z), (1.5, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.5, [5, 0, 0]), (0.75, [-10, 0, 0]), (1.5, Z)]},
        "right_shin": {"rotation": [(0, Z), (0.5, [10, 0, 0]), (0.75, [25, 0, 0]), (1.5, Z)]},
        "hips": {"position": [(0, Z), (0.5, [0, 2, 0]), (0.75, [0, -3, 0]), (1.5, Z)]},
        "torso": {"rotation": [(0, Z), (0.5, [-6, 0, 0]), (0.75, [12, 0, 0]), (1.5, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.5, [0, 0, -30]), (0.75, [-20, 0, -10]), (1.5, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.5, [0, 0, 30]), (0.75, [-20, 0, 10]), (1.5, Z)]}}, have)
    W["slam"] = lambda: anim(1.6, False, {
        "left_arm": {"rotation": [(0, Z), (0.5, [-165, 0, -8]), (0.75, [-40, 0, 0]), (1.1, [-35, 0, 0]), (1.6, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.5, [-165, 0, 8]), (0.75, [-40, 0, 0]), (1.1, [-35, 0, 0]), (1.6, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.5, [-25, 0, 0]), (0.75, Z), (1.6, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.5, [-25, 0, 0]), (0.75, Z), (1.6, Z)]},
        "torso": {"rotation": [(0, Z), (0.5, [-12, 0, 0]), (0.75, [28, 0, 0]), (1.1, [25, 0, 0]), (1.6, Z)]},
        "hips": {"position": [(0, Z), (0.5, [0, 1.5, 0]), (0.75, [0, -4, 0]), (1.6, Z)]}}, have)
    W["flak"] = lambda: anim(2.0, False, {
        "left_pod": {"rotation": [(0, Z)] + [(0.3 + i * 0.1, [-9 if i % 2 == 0 else -2, 0, 0]) for i in range(14)] + [(2.0, Z)]},
        "right_pod": {"rotation": [(0, Z)] + [(0.3 + i * 0.1, [-2 if i % 2 == 0 else -9, 0, 0]) for i in range(14)] + [(2.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [-3, 0, 0]), (1.7, [-3, 0, 0]), (2.0, Z)]}}, have)
    W["fortify"] = lambda: anim(1.5, False, {
        "left_arm": {"rotation": [(0, Z), (0.35, [-80, -40, 0]), (1.2, [-80, -40, 0]), (1.5, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.35, [-80, 40, 0]), (1.2, [-80, 40, 0]), (1.5, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.35, [-60, 0, 0]), (1.2, [-60, 0, 0]), (1.5, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.35, [-60, 0, 0]), (1.2, [-60, 0, 0]), (1.5, Z)]},
        "torso": {"rotation": [(0, Z), (0.35, [10, 0, 0]), (1.2, [10, 0, 0]), (1.5, Z)]},
        "hips": {"position": [(0, Z), (0.35, [0, -2, 0]), (1.2, [0, -2, 0]), (1.5, Z)]}}, have)
    W["dual"] = lambda: anim(1.4, False, {
        "left_blade": {"scale": [(0, [1, 0.05, 1]), (0.2, [1, 1, 1]), (1.1, [1, 1, 1]), (1.4, [1, 0.05, 1])]},
        "right_blade": {"scale": [(0, [1, 0.05, 1]), (0.2, [1, 1, 1]), (1.1, [1, 1, 1]), (1.4, [1, 0.05, 1])]},
        "left_arm": {"rotation": [(0, Z), (0.35, [-90, 70, 0]), (0.55, [-90, -45, 0]), (0.85, [-85, -50, 0]), (1.4, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.35, [-90, -70, 0]), (0.55, [-90, 45, 0]), (0.85, [-85, 50, 0]), (1.4, Z)]},
        "torso": {"rotation": [(0, Z), (0.35, [-6, 0, 0]), (0.55, [10, 0, 0]), (1.4, Z)]},
        "hips": {"position": [(0, Z), (0.55, [0, -2, 0]), (1.4, Z)]}}, have)
    W["dash"] = lambda: anim(1.0, False, {
        "torso": {"rotation": [(0, Z), (0.15, [30, 0, 0]), (0.7, [28, 0, 0]), (1.0, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.15, [45, 0, -12]), (0.7, [45, 0, -12]), (1.0, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.15, [45, 0, 12]), (0.7, [45, 0, 12]), (1.0, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.15, [-40, 0, 0]), (0.7, [-40, 0, 0]), (1.0, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.15, [30, 0, 0]), (0.7, [30, 0, 0]), (1.0, Z)]},
        "left_wing": {"rotation": [(0, Z), (0.15, [0, -25, 0]), (0.7, [0, -25, 0]), (1.0, Z)]},
        "right_wing": {"rotation": [(0, Z), (0.15, [0, 25, 0]), (0.7, [0, 25, 0]), (1.0, Z)]}}, have)
    W["beam"] = lambda: anim(1.6, False, {
        "right_arm": {"rotation": [(0, Z), (0.25, [-90, 0, 0])] + [(0.3 + i * 0.15, [-84 if i % 2 == 0 else -90, 0, 0]) for i in range(7)] + [(1.6, Z)]},
        "torso": {"rotation": [(0, Z), (0.25, [0, 14, 0]), (1.35, [0, 14, 0]), (1.6, Z)]}}, have)
    W["leap"] = lambda: anim(3.0, False, {
        "hips": {"position": [(0, Z), (0.3, [0, -5, 0]), (0.45, [0, 1, 0]), (2.6, [0, 0, 0]), (2.75, [0, -4, 0]), (3.0, Z)]},
        "left_leg": {"rotation": [(0, Z), (0.3, [-40, 0, 0]), (0.45, [10, 0, 0]), (1.2, [-50, 0, 0]), (2.6, [-20, 0, 0]), (3.0, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.3, [-40, 0, 0]), (0.45, [10, 0, 0]), (1.2, [-30, 0, 0]), (2.6, [-20, 0, 0]), (3.0, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.3, [70, 0, 0]), (0.45, Z), (1.2, [80, 0, 0]), (2.6, [30, 0, 0]), (3.0, Z)]},
        "right_shin": {"rotation": [(0, Z), (0.3, [70, 0, 0]), (0.45, Z), (1.2, [60, 0, 0]), (2.6, [30, 0, 0]), (3.0, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.45, [-150, 0, -15]), (1.2, [-60, 0, -40]), (3.0, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.45, [-150, 0, 15]), (1.2, [-60, 0, 40]), (3.0, Z)]},
        "left_wing": {"rotation": [(0, Z), (0.45, [0, -35, 0]), (2.6, [0, -35, 0]), (3.0, Z)]},
        "right_wing": {"rotation": [(0, Z), (0.45, [0, 35, 0]), (2.6, [0, 35, 0]), (3.0, Z)]}}, have)
    W["flame"] = lambda: anim(2.5, False, {
        "right_arm": {"rotation": [(0, Z), (0.3, [-88, 0, 0]), (0.8, [-90, 6, 0]), (1.3, [-86, -6, 0]), (1.8, [-90, 5, 0]), (2.2, [-88, 0, 0]), (2.5, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [-3, 10, 0]), (2.2, [-3, 10, 0]), (2.5, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.3, [-20, 0, -15]), (2.2, [-20, 0, -15]), (2.5, Z)]}}, have)
    W["mortar"] = lambda: anim(1.6, False, {
        "right_arm": {"rotation": [(0, Z), (0.45, [-140, 0, 0]), (0.8, [-128, 0, 0]), (1.0, [-140, 0, 0]), (1.2, [-128, 0, 0]), (1.6, Z)]},
        "torso": {"rotation": [(0, Z), (0.45, [-8, 10, 0]), (1.2, [-6, 10, 0]), (1.6, Z)]},
        "hips": {"position": [(0, Z), (0.45, [0, -1.5, 0]), (1.6, Z)]}}, have)
    W["burst"] = lambda: anim(1.8, False, {
        "left_arm": {"rotation": [(0, Z), (0.6, [-30, 0, 20]), (0.8, [-10, 0, -80]), (1.4, [-10, 0, -75]), (1.8, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-30, 0, -20]), (0.8, [-10, 0, 80]), (1.4, [-10, 0, 75]), (1.8, Z)]},
        "torso": {"rotation": [(0, Z), (0.6, [15, 0, 0]), (0.8, [-15, 0, 0]), (1.4, [-12, 0, 0]), (1.8, Z)]},
        "hips": {"position": [(0, Z), (0.6, [0, -3, 0]), (0.8, [0, 2, 0]), (1.8, Z)]}}, have)
    for w in weapons:
        A[w] = W[w]()
    data = {"format_version": "1.8.0", "animations": {f"animation.{name}.{k}": v for k, v in A.items()}}
    os.makedirs(f"{ASSETS}/animations/entity", exist_ok=True)
    with open(f"{ASSETS}/animations/entity/{name}.animation.json", "w") as fh:
        json.dump(data, fh)


def beast_anims(have):
    A = {}
    A["idle"] = anim(3.0, True, {
        "torso": {"rotation": cyc(3, [Z, [-2.5, 0, 0]])},
        "neck": {"rotation": cyc(3, [Z, [3, 3, 0], Z, [3, -3, 0]])},
        "jaw": {"rotation": cyc(3, [[2, 0, 0], [7, 0, 0]])},
        "left_arm": {"rotation": cyc(3, [[-8, 0, -4], [-4, 0, -6]])}, "right_arm": {"rotation": cyc(3, [[-8, 0, 4], [-4, 0, 6]])},
        "tail": {"rotation": cyc(3, [[6, 8, 0], [8, -8, 0]])}, "tail2": {"rotation": cyc(3, [[4, 6, 0], [4, -6, 0]])},
        "tail3": {"rotation": cyc(3, [[3, 10, 0], [3, -10, 0]])}, "tail_tip": {"rotation": cyc(3, [[0, 12, 0], [0, -12, 0]])}}, have)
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
    A["charge"] = anim(1.0, True, gait(1.0, 22, 40), have)
    A["claw"] = anim(1.2, False, {
        "right_arm": {"rotation": [(0, Z), (0.4, [-140, -10, 20]), (0.6, [-35, 15, 0]), (0.85, [-20, 10, 0]), (1.2, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.4, [-40, 0, 0]), (0.6, [-5, 0, 0]), (1.2, Z)]},
        "torso": {"rotation": [(0, Z), (0.4, [-14, 15, 0]), (0.6, [20, -12, 0]), (1.2, Z)]},
        "neck": {"rotation": [(0, Z), (0.4, [-10, 0, 0]), (0.6, [10, 0, 0]), (1.2, Z)]},
        "jaw": {"rotation": [(0, Z), (0.4, [25, 0, 0]), (0.7, [10, 0, 0]), (1.2, Z)]}}, have)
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
    A["roar"] = anim(2.5, False, {
        "torso": {"rotation": [(0, Z), (0.5, [-18, 0, 0]), (1.0, [-16, 2, 0]), (1.1, [-16, -2, 0]), (1.2, [-16, 2, 0]),
                               (1.3, [-16, -2, 0]), (1.8, [-15, 0, 0]), (2.5, Z)]},
        "neck": {"rotation": [(0, Z), (0.5, [-32, 0, 0]), (1.8, [-28, 0, 0]), (2.5, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-18, 0, 0]), (1.8, [-15, 0, 0]), (2.5, Z)]},
        "jaw": {"rotation": [(0, Z), (0.6, [55, 0, 0]), (1.8, [52, 0, 0]), (2.2, [5, 0, 0]), (2.5, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.6, [-40, 0, -45]), (1.8, [-40, 0, -45]), (2.5, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-40, 0, 45]), (1.8, [-40, 0, 45]), (2.5, Z)]},
        "tail": {"rotation": [(0, Z), (0.6, [20, 0, 0]), (1.8, [20, 0, 0]), (2.5, Z)]}}, have)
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
    data = {"format_version": "1.8.0", "animations": {f"animation.gravemaw.{k}": v for k, v in A.items()}}
    with open(f"{ASSETS}/animations/entity/gravemaw.animation.json", "w") as fh:
        json.dump(data, fh)


# =============================================================================== items
def core_item(name, pal):
    a = np.zeros((16, 16, 4), np.uint8)
    plate, dark, glow = hexc(pal["plate"]), hexc(pal["dark"]), hexc(pal["glow"])
    for y in range(2, 14):
        for x in range(3, 13):
            a[y, x, :3] = dark; a[y, x, 3] = 255
    for y in range(4, 12):
        for x in range(5, 11):
            d = abs(x - 7.5) + abs(y - 7.5) * 0.7
            a[y, x, :3] = np.minimum(glow * (1.35 - d * 0.18), 255); a[y, x, 3] = 255
    for x in range(2, 14):
        for y in (1, 14):
            a[y, x, :3] = plate; a[y, x, 3] = 255
    for y in range(2, 14, 3):
        a[y, 3, :3] = plate; a[y, 12, :3] = plate
    os.makedirs(f"{ASSETS}/textures/item", exist_ok=True)
    Image.fromarray(a).save(f"{ASSETS}/textures/item/{name}_core.png")

def lure_item():
    b = np.zeros((16, 16, 4), np.uint8)
    for y in range(1, 15):
        w = int(3 - abs(y - 7) * 0.35) + 1
        for x in range(8 - w, 8 + w):
            s = 1.0 - 0.04 * y + (0.15 if x < 8 else -0.05)
            b[y, x] = (int(200 * s), int(255 * min(1, s)), int(58 * s), 255)
    b[6:8, 7] = (250, 255, 200, 255)
    for x in range(3, 13):
        b[10, x] = (163, 158, 138, 255); b[11, x] = (110, 104, 90, 255)
    Image.fromarray(b).save(f"{ASSETS}/textures/item/abyssal_lure.png")


MECHS = {
    "bastion_warden": (bastion_warden, ["punch", "cannon", "blade", "missiles", "stomp"]),
    "ironroot_goliath": (ironroot_goliath, ["punch", "slam", "flak", "stomp", "fortify"]),
    "skylance": (skylance, ["dual", "beam", "dash", "missiles", "leap"]),
    "emberclad": (emberclad, ["punch", "flame", "mortar", "burst", "stomp"]),
}

if __name__ == "__main__":
    for name, (fn, weapons) in MECHS.items():
        bones, pal = fn()
        build(name, bones, pal, {"visible_bounds_width": 70, "visible_bounds_height": 85, "visible_bounds_offset": [0, 40, 0]})
        mech_anims(name, weapons, {b["name"] for b in bones})
        core_item(name, pal)
    bones, pal = gravemaw()
    build("gravemaw", bones, pal, {"visible_bounds_width": 90, "visible_bounds_height": 90, "visible_bounds_offset": [0, 40, 0]})
    beast_anims({b["name"] for b in bones})
    lure_item()
    print("assets generated")
