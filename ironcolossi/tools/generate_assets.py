#!/usr/bin/env python3
"""Generates GeckoLib models, animations and pixel-art textures for Iron Colossi.

Run from the project root:  python3 tools/generate_assets.py
Edit the cube lists / palettes below and re-run to restyle the titans.
Coordinates are Bedrock/Blockbench style: Y up, front of the model faces -Z (north),
the entity's RIGHT side is -X.  1 unit = 1 model pixel; the renderer scales by 17.5.
"""
import json, math, os, random
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/ironcolossi")
R = 4  # texels per model pixel -> textures are 4x denser than vanilla mobs

# ----------------------------------------------------------------- helpers
def C(origin, size, mat, **faces):
    return {"origin": origin, "size": size, "mat": mat, "faces": faces}

def mirror(c):
    o, s = c["origin"], c["size"]
    m = dict(c)
    m["origin"] = [-(o[0] + s[0]), o[1], o[2]]
    return m

def bone(name, parent, pivot, cubes):
    return {"name": name, "parent": parent, "pivot": pivot, "cubes": cubes}

def mirror_bone(b, rename):
    return {"name": rename(b["name"]), "parent": rename(b["parent"]) if b["parent"] else None,
            "pivot": [-b["pivot"][0], b["pivot"][1], b["pivot"][2]],
            "cubes": [mirror(c) for c in b["cubes"]]}

def lr(n):
    return n.replace("left", "right") if "left" in n else n

# ----------------------------------------------------------------- packing
def face_dims(size):
    sx, sy, sz = size
    return {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy),
            "up": (sx, sz), "down": (sx, sz)}

def pack(bones, tex_w):
    """Shelf-pack every face of every cube. Returns texture height (power of two)."""
    faces = []
    for b in bones:
        for c in b["cubes"]:
            for f, (w, h) in face_dims(c["size"]).items():
                faces.append((max(1, int(math.ceil(w))), max(1, int(math.ceil(h))), c, f))
    faces.sort(key=lambda t: -t[1])
    x = y = shelf = 0
    for w, h, c, f in faces:
        if x + w > tex_w:
            x, y, shelf = 0, y + shelf + 1, 0
        c.setdefault("uv", {})[f] = (x, y, w, h)
        x += w + 1
        shelf = max(shelf, h)
    th = 64
    while th < y + shelf + 1:
        th *= 2
    return th

# ----------------------------------------------------------------- painting
rng = np.random.default_rng(7)

def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)

def mottle(h, w, color, amp=10, blot=0.10):
    base = np.ones((h, w, 3), np.float32) * color
    small = rng.normal(0, 1, (max(1, h // 6 + 1), max(1, w // 6 + 1), 1)).astype(np.float32)
    big = np.array(Image.fromarray(((small[:, :, 0] + 3) * 40).clip(0, 255).astype(np.uint8))
                   .resize((w, h), Image.BILINEAR), np.float32)[:, :, None] / 40 - 3
    base *= 1 + big * blot
    base += rng.normal(0, amp, (h, w, 1))
    return base

def bevel(a, light=1.18, dark=0.62):
    a[0, :] *= light; a[:, 0] *= light * 0.97
    a[-1, :] *= dark; a[:, -1] *= dark * 1.05
    return a

def grime(a, face, k=0.22):
    if face in ("up", "down"):
        return a
    h = a.shape[0]
    a *= (1 - k * np.linspace(0, 1, h) ** 2)[:, None, None]
    return a

def panels(a, color, step):
    h, w, _ = a.shape
    dark, lite = color * 0.5, color * 1.22
    for x in range(step, w - 2, step):
        a[:, x] = dark; a[:, x + 1] = np.minimum(lite, 255)
    for y in range(step, h - 2, step):
        a[y, :] = dark; a[y + 1, :] = np.minimum(lite, 255)
    # rivets at panel corners
    for y in range(3, h - 3, step):
        for x in range(3, w - 3, step):
            for dx, dy in ((0, 0), (step - 6, 0), (0, step - 6), (step - 6, step - 6)):
                px, py = x + dx, y + dy
                if 1 < px < w - 2 and 1 < py < h - 2:
                    a[py:py + 2, px:px + 2] = color * 0.45
                    a[py, px] = np.minimum(color * 1.5, 255)
    return a

def scratches(a, n, col):
    h, w, _ = a.shape
    for _ in range(n):
        x, y = rng.integers(0, w), rng.integers(0, h)
        dx, dy = rng.choice([-1, 1]), rng.choice([-1, 0, 1])
        for _ in range(rng.integers(3, 9)):
            if 0 <= x < w and 0 <= y < h:
                a[y, x] = col
            x += dx; y += dy if rng.random() < 0.6 else 0
    return a

def chips(a, n, col):
    h, w, _ = a.shape
    for _ in range(n):
        x = rng.choice([rng.integers(0, 3), w - 1 - rng.integers(0, 3), rng.integers(0, w)])
        y = rng.choice([rng.integers(0, 3), h - 1 - rng.integers(0, 3), rng.integers(0, h)])
        r = rng.integers(1, 3)
        a[max(0, y - r):y + r, max(0, x - r):x + r] = col
    return a

class Painter:
    def __init__(self, pal):
        self.pal = {k: hexc(v) for k, v in pal.items()}

    def paint(self, mat, face, h, w, cube):
        """returns (rgb HxWx3, glow HxW bool)"""
        g = np.zeros((h, w), bool)
        fn = getattr(self, "m_" + mat)
        out = fn(face, h, w, g)
        return np.clip(out, 0, 255), g

# --------------------------------------------- mech palette & materials
class MechPainter(Painter):
    def __init__(self):
        super().__init__({"armor": "#b59f72", "armor2": "#8c7a55", "frame": "#3b4047", "dark": "#24272c",
                          "accent": "#e2702a", "steel": "#9aa0a6", "glow": "#5dffcf", "glow2": "#ffb347",
                          "blade": "#d9e4ea"})

    def armor_base(self, face, h, w, col, step=None):
        p = self.pal
        a = mottle(h, w, col, 7, 0.08)
        a = panels(a, col, step or max(16, min(40, (min(h, w) // 2) // 4 * 4 + 8)))
        a = scratches(a, (h * w) // 180, np.minimum(col * 1.35, 255))
        a = chips(a, (h * w) // 260, p["steel"])
        a = grime(a, face)
        if face == "up":
            a *= 1.06
        return bevel(a)

    def m_armor(self, face, h, w, g):
        return self.armor_base(face, h, w, self.pal["armor"])

    def m_armor_trim(self, face, h, w, g):
        a = self.armor_base(face, h, w, self.pal["armor"])
        if face in ("up", "down"):
            return a
        band = max(2, h // 7)
        y0 = h // 2 - band
        a[y0:y0 + band] = mottle(band, w, self.pal["accent"], 6) * 1.0
        a[y0 + band:y0 + band + max(1, band // 2)] = self.pal["frame"]
        # chevrons on the trim
        for x in range(0, w, band * 2):
            for k in range(band):
                xx = x + k
                if xx < w:
                    a[y0 + k, xx] *= 0.7
        return bevel(a)

    def m_frame(self, face, h, w, g):
        p = self.pal
        a = mottle(h, w, p["frame"], 5, 0.05)
        # horizontal vents / hydraulic ribs
        for y in range(3, h - 2, 5):
            a[y] *= 0.55
            a[y + 1] = np.minimum(a[y + 1] * 1.25, 255)
        # pistons on side faces
        if face in ("east", "west", "north", "south") and w >= 12:
            cx = w // 2
            a[:, cx - 2:cx + 2] = p["steel"] * np.linspace(1.15, 0.7, 4)[None, :, None]
            a[:, cx - 3] *= 0.5
        a = chips(a, (h * w) // 400, p["steel"] * 0.8)
        return bevel(grime(a, face, 0.15), 1.25, 0.55)

    def m_frame_dark(self, face, h, w, g):
        p = self.pal
        a = mottle(h, w, p["dark"], 4, 0.05)
        for y in range(2, h - 1, 4):
            for x in range(2, w - 1, 4):
                a[y, x] = p["steel"] * 0.7
        return bevel(a, 1.4, 0.6)

    def m_hazard(self, face, h, w, g):
        p = self.pal
        yy, xx = np.mgrid[0:h, 0:w]
        stripe = ((xx + yy) // 6) % 2 == 0
        a = np.where(stripe[:, :, None], p["accent"], p["dark"]).astype(np.float32)
        a += rng.normal(0, 8, (h, w, 1))
        a = chips(a, (h * w) // 120, p["steel"] * 0.8)
        return bevel(a)

    def glow_block(self, h, w, g, col, core=1.0):
        yy, xx = np.mgrid[0:h, 0:w]
        d = np.maximum(abs(xx - (w - 1) / 2) / max(1, w / 2), abs(yy - (h - 1) / 2) / max(1, h / 2))
        a = col * (1.25 - 0.55 * d[:, :, None]) * core
        a[::3] *= 0.85  # scanlines
        g[:, :] = True
        return a

    def m_glow_reactor(self, face, h, w, g):
        p = self.pal
        if face != "north":
            return self.m_frame(face, h, w, g)
        a = mottle(h, w, p["dark"], 3)
        yy, xx = np.mgrid[0:h, 0:w]
        r = np.hypot(xx - (w - 1) / 2, yy - (h - 1) / 2) / (min(h, w) / 2)
        ang = np.arctan2(yy - h / 2, xx - w / 2)
        core = r < 0.92
        ring = (r > 0.55) & (r < 0.92) & (np.sin(ang * 8) > -0.3)
        col = p["glow"] * (1.35 - 0.7 * r)[:, :, None]
        a = np.where(core[:, :, None] & (ring | (r < 0.4))[:, :, None], col, a)
        g |= core & (ring | (r < 0.4))
        a[r < 0.18] = [235, 255, 250]
        return a

    def m_visor_face(self, face, h, w, g):
        a = self.armor_base(face, h, w, self.pal["armor"], step=999)
        y0, y1 = int(h * 0.38), int(h * 0.58)
        x0, x1 = int(w * 0.1), int(w * 0.9)
        a[y0 - 2:y1 + 2, x0 - 2:x1 + 2] = self.pal["dark"]
        sub = g[y0:y1, x0:x1]
        a[y0:y1, x0:x1] = self.glow_block(y1 - y0, x1 - x0, sub, self.pal["glow"])
        g[y0:y1, x0:x1] = sub
        # brow ridge / mouth grille
        a[y0 - 4:y0 - 2, x0:x1] *= 1.25
        for x in range(x0 + 2, x1 - 2, 3):
            a[int(h * 0.72):int(h * 0.9), x] = self.pal["dark"]
        return a

    def m_thruster(self, face, h, w, g):
        p = self.pal
        if face != "south":
            return self.m_frame(face, h, w, g)
        a = mottle(h, w, p["dark"], 4)
        yy, xx = np.mgrid[0:h, 0:w]
        for cy in (h * 0.28, h * 0.72):
            r = np.hypot(xx - (w - 1) / 2, yy - cy) / (w * 0.42)
            ring = (r > 0.75) & (r < 1.0)
            a[ring] = p["steel"] * 0.8
            inner = r < 0.75
            a[inner] = (p["glow2"] * (1.3 - 0.6 * r[:, :, None]))[inner]
            g |= inner
        return a

    def m_cannon(self, face, h, w, g):
        p = self.pal
        if face == "north":
            a = mottle(h, w, p["dark"], 3)
            yy, xx = np.mgrid[0:h, 0:w]
            r = np.hypot(xx - (w - 1) / 2, yy - (h - 1) / 2) / (min(h, w) / 2)
            a[(r > 0.62) & (r < 0.95)] = p["steel"]
            inner = r < 0.62
            a[inner] = (p["glow"] * (1.4 - 0.8 * r[:, :, None]))[inner]
            g |= inner
            return a
        a = self.armor_base(face, h, w, p["armor2"], step=20)
        if face in ("east", "west", "up"):  # glowing coils along the barrel
            for x in range(6, w - 4, 10):
                a[:, x:x + 3] = p["glow"] * 0.95
                g[:, x:x + 3] = True
        return a

    def m_glow_plasma(self, face, h, w, g):
        return self.glow_block(h, w, g, self.pal["glow"])

    def m_pod(self, face, h, w, g):
        p = self.pal
        if face not in ("north", "up"):
            return self.armor_base(face, h, w, p["armor2"])
        a = mottle(h, w, p["frame"], 4)
        n_x, n_y = 3, 2
        for i in range(n_x):
            for j in range(n_y):
                cx = (i + 0.5) * w / n_x
                cy = (j + 0.5) * h / n_y
                rr = min(w / n_x, h / n_y) * 0.36
                yy, xx = np.mgrid[0:h, 0:w]
                r = np.hypot(xx - cx, yy - cy)
                a[r < rr] = p["dark"]
                a[r < rr * 0.55] = [220, 60, 40]
                g |= r < rr * 0.45
        return bevel(a)

    def m_blade(self, face, h, w, g):
        p = self.pal
        a = mottle(h, w, p["blade"], 6, 0.03)
        a *= np.linspace(1.15, 0.85, w)[None, :, None]
        if face in ("east", "west"):
            a[:, :2] = p["glow"]
            g[:, :2] = True
        return a


# --------------------------------------------- monster palette & materials
class BeastPainter(Painter):
    def __init__(self):
        super().__init__({"skin": "#22383a", "skin2": "#2f4a46", "belly": "#5e6b55", "bone": "#a39e8a",
                          "claw": "#d8cfb4", "dark": "#0e1414", "glow": "#c8ff3a", "gum": "#6b2430",
                          "eye": "#ffef5a"})

    def scales(self, h, w, col, size=6):
        a = mottle(h, w, col, 5, 0.12)
        yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
        row = (yy // size).astype(int)
        xo = xx + (row % 2) * size / 2
        cx = (xo // size) * size + size / 2
        cy = row * size + size * 0.2
        d = np.hypot(xo - cx, (yy - cy) * 1.1) / size
        shade = 1.18 - 0.6 * np.clip(d, 0, 1)
        cell = ((xo // size).astype(int) * 7 + row * 13) % 5
        a *= shade[:, :, None] * (0.92 + 0.04 * cell[:, :, None])
        edge = (d > 0.62) & (d < 0.74)
        a[edge] *= 0.55
        return a

    def veins(self, a, g, n):
        h, w, _ = a.shape
        for _ in range(n):
            x, y = rng.integers(0, w), rng.integers(0, h)
            for _ in range(rng.integers(10, 30)):
                if 0 <= x < w and 0 <= y < h:
                    a[y, x] = self.pal["glow"] * 0.9
                    g[y, x] = True
                x += rng.integers(-1, 2); y += rng.choice([-1, 1, 1])
        return a

    def m_skin(self, face, h, w, g):
        p = self.pal
        a = self.scales(h, w, p["skin"])
        if face == "down":
            return self.m_belly(face, h, w, g)
        a = grime(a, face, 0.18)
        a = self.veins(a, g, max(1, (h * w) // 1400))
        return bevel(a, 1.1, 0.7)

    def m_belly(self, face, h, w, g):
        p = self.pal
        a = mottle(h, w, p["belly"], 5, 0.1)
        for y in range(0, h, 7):  # banded plates
            a[y:y + 1] *= 0.55
            a[y + 1:y + 3] *= 1.12
        a[:, :2] *= 0.7; a[:, -2:] *= 0.7
        return a

    def m_bone(self, face, h, w, g):
        p = self.pal
        a = mottle(h, w, p["bone"], 7, 0.12)
        a = scratches(a, (h * w) // 90, p["bone"] * 0.55)  # cracks
        yy, xx = np.mgrid[0:h, 0:w]
        for _ in range((h * w) // 300):  # pits
            cx, cy = rng.integers(0, w), rng.integers(0, h)
            a[np.hypot(xx - cx, yy - cy) < 1.5] *= 0.6
        return bevel(grime(a, face, 0.3), 1.15, 0.6)

    def m_claw(self, face, h, w, g):
        p = self.pal
        a = mottle(h, w, p["claw"], 5, 0.05)
        t = np.linspace(0, 1, h)[:, None, None]
        a = a * (1 - t) + p["dark"] * t * 1.4 if face not in ("up", "down") else a
        a[:, w // 3:w // 3 + 1] = np.minimum(a[:, w // 3:w // 3 + 1] * 1.3, 255)
        return a

    def m_teeth(self, face, h, w, g):
        p = self.pal
        a = np.ones((h, w, 3), np.float32) * p["gum"]
        for x in range(0, w, 5):
            for y in range(h):
                half = int(2 - y * 2 / max(1, h))
                a[y, max(0, x + 2 - half - 1):x + 2 + half + 1] = p["claw"] * (1.05 - 0.25 * y / h)
        return a

    def m_crystal(self, face, h, w, g):
        p = self.pal
        yy, xx = np.mgrid[0:h, 0:w]
        facet = ((xx * 2 + yy) // 5) % 3
        a = p["glow"] * (0.75 + 0.18 * facet[:, :, None]).astype(np.float32)
        a *= np.linspace(1.25, 0.7, h)[:, None, None]
        g[:, :] = True
        return np.minimum(a, 255)

    def m_face(self, face, h, w, g):
        p = self.pal
        a = self.scales(h, w, p["skin"], 5)
        a = bevel(a, 1.1, 0.7)
        # glowing eyes: angled slits near the top corners
        ey = int(h * 0.22)
        for side in (0, 1):
            for k in range(int(w * 0.24)):
                x = int(w * 0.08) + k if side == 0 else w - 1 - int(w * 0.08) - k
                yy = ey + k // 4
                for t in range(3):
                    if yy + t < h:
                        a[yy + t, x] = p["eye"] if t == 1 else p["glow"] * 0.8
                        g[yy + t, x] = True
            # brow shadow
        a[max(0, ey - 3):ey, :] *= 0.5
        # nostrils
        ny = int(h * 0.75)
        for cx in (int(w * 0.4), int(w * 0.6)):
            a[ny:ny + 3, cx - 1:cx + 2] = p["dark"]
        return a

    def m_mouth(self, face, h, w, g):
        p = self.pal
        a = mottle(h, w, p["gum"], 10, 0.15)
        a[h // 2 - 1:h // 2 + 1] *= 0.5  # tongue groove
        a = self.veins(a, g, 2)
        return a


# ----------------------------------------------------------------- build model
def build(name, bones, painter, tex_w, extra_desc):
    th = pack(bones, tex_w)
    rgb = np.zeros((th * R, tex_w * R, 3), np.float32)
    glow = np.zeros((th * R, tex_w * R), bool)
    out_bones = []
    for b in bones:
        jb = {"name": b["name"], "pivot": b["pivot"]}
        if b["parent"]:
            jb["parent"] = b["parent"]
        if b["cubes"]:
            jb["cubes"] = []
        for c in b["cubes"]:
            uvj = {}
            for f, (x, y, w, h) in c["uv"].items():
                mat = c["faces"].get(f, c["mat"])
                img, gm = painter.paint(mat, f, h * R, w * R, c)
                rgb[y * R:(y + h) * R, x * R:(x + w) * R] = img
                glow[y * R:(y + h) * R, x * R:(x + w) * R] = gm
                uvj[f] = {"uv": [x, y], "uv_size": [w, h]}
            jb["cubes"].append({"origin": c["origin"], "size": c["size"], "uv": uvj})
        out_bones.append(jb)
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + name, "texture_width": tex_w, "texture_height": th,
                        **extra_desc}, "bones": out_bones}]}
    os.makedirs(f"{ASSETS}/geo/entity", exist_ok=True)
    os.makedirs(f"{ASSETS}/textures/entity", exist_ok=True)
    with open(f"{ASSETS}/geo/entity/{name}.geo.json", "w") as fh:
        json.dump(geo, fh, indent=1)
    rgb8 = rgb.clip(0, 255).astype(np.uint8)
    alpha = np.full(glow.shape, 255, np.uint8)
    Image.fromarray(np.dstack([rgb8, alpha])).save(f"{ASSETS}/textures/entity/{name}.png")
    gl = np.dstack([rgb8, (glow * 255).astype(np.uint8)])
    gl[~glow] = 0
    Image.fromarray(gl).save(f"{ASSETS}/textures/entity/{name}_glowmask.png")
    return bones, rgb8, glow


# ----------------------------------------------------------------- MECH: Bastion Warden
def mech_bones():
    L = []
    L.append(bone("root", None, [0, 0, 0], []))
    L.append(bone("hips", "root", [0, 38, 0], [
        C([-8, 34, -5], [16, 6, 10], "frame"),
        C([-5, 31, -7], [10, 8, 3], "armor_trim"),
        C([-11, 32, -6], [3, 7, 12], "armor"), C([8, 32, -6], [3, 7, 12], "armor")]))
    L.append(bone("torso", "hips", [0, 40, 0], [
        C([-6, 40, -4], [12, 7, 8], "frame"),
        C([-5, 41, -6], [10, 5, 2], "armor"),
        C([-11, 48, -7], [22, 14, 14], "armor_trim"),
        C([-12, 46, -8], [24, 2, 16], "hazard"),
        C([-3, 51, -9], [6, 6, 2], "glow_reactor"),
        C([-9, 49, 7], [6, 12, 4], "thruster"), C([3, 49, 7], [6, 12, 4], "thruster"),
        C([-7, 62, -5], [14, 2, 10], "frame"),
        C([-9, 58, 4], [18, 7, 4], "armor")]))
    L.append(bone("head", "torso", [0, 63, -1], [
        C([-4, 63, -5], [8, 8, 9], "armor", north="visor_face"),
        C([-1, 71, -4], [2, 3, 8], "armor_trim"),
        C([-5, 63, -6], [1, 5, 6], "armor"), C([4, 63, -6], [1, 5, 6], "armor"),
        C([3, 68, 2], [1, 6, 1], "frame_dark"), C([-4, 68, 2], [1, 6, 1], "frame_dark")]))
    left = [
        bone("left_shoulder", "torso", [13, 60, 0], [
            C([11, 54, -7], [10, 1, 14], "hazard"),
            C([11, 55, -7], [10, 9, 14], "armor")]),
        bone("left_pod", "left_shoulder", [16, 64, 4], [
            C([12, 64, -4], [8, 5, 9], "pod")]),
        bone("left_arm", "left_shoulder", [15, 57, 0], [
            C([13, 46, -3], [6, 11, 6], "frame"),
            C([12, 42, -4], [8, 4, 8], "frame_dark")]),
        bone("left_forearm", "left_arm", [16, 44, 0], [
            C([11, 30, -5], [10, 13, 10], "armor_trim"),
            C([13, 27, -3], [6, 3, 6], "frame"),
            C([12, 21, -4], [8, 6, 8], "frame_dark"),
            C([12, 24, -5], [8, 3, 1], "hazard")]),
        bone("left_leg", "root", [6, 36, 0], [
            C([3, 22, -4], [7, 14, 8], "frame"),
            C([2, 26, -5], [9, 9, 10], "armor")]),
        bone("left_shin", "left_leg", [6, 22, 0], [
            C([2, 18, -7], [9, 6, 4], "armor_trim"),
            C([3, 5, -4], [7, 17, 8], "armor"),
            C([4, 8, 4], [5, 12, 2], "frame_dark")]),
        bone("left_foot", "left_shin", [6, 4, 0], [
            C([1, 0, -9], [11, 5, 15], "armor"),
            C([2, 0, -12], [9, 3, 3], "frame_dark"),
            C([3, 0, 6], [7, 3, 3], "frame_dark")]),
    ]
    L += left
    blade = bone("left_blade", "left_forearm", [16, 30, 0], [C([21, 8, -1], [1, 26, 3], "blade")])
    L.append(blade)
    for b in left:
        L.append(mirror_bone(b, lr))
    # the right forearm carries the plasma cannon instead of a blade
    L.append(bone("right_cannon", "right_forearm", [-16, 36, 0], [
        C([-23, 31, -12], [6, 8, 16], "cannon"),
        C([-22, 39, -9], [4, 1, 10], "glow_plasma")]))
    return L

def mech():
    return build("bastion_warden", mech_bones(), MechPainter(), 256,
                 {"visible_bounds_width": 60, "visible_bounds_height": 80, "visible_bounds_offset": [0, 38, 0]})


# ----------------------------------------------------------------- MONSTER: Gravemaw
def beast_bones():
    L = []
    L.append(bone("root", None, [0, 0, 0], []))
    L.append(bone("hips", "root", [0, 32, 6], [C([-10, 26, 0], [20, 12, 14], "skin")]))
    L.append(bone("torso", "hips", [0, 36, 2], [
        C([-11, 34, -8], [22, 14, 16], "skin", north="belly"),
        C([-14, 46, -14], [28, 15, 22], "skin", north="belly"),
        C([-12, 61, -11], [24, 6, 18], "bone"),
        C([-8, 66, -7], [16, 4, 12], "skin"),
        C([-17, 58, -13], [7, 8, 14], "bone"), C([10, 58, -13], [7, 8, 14], "bone"),
        C([-1, 70, -6], [2, 7, 3], "crystal"), C([-1, 70, -1], [2, 9, 3], "crystal"),
        C([-1, 69, 4], [2, 7, 3], "crystal"),
        C([-6, 67, -3], [2, 6, 2], "crystal"), C([4, 67, -3], [2, 6, 2], "crystal")]))
    L.append(bone("neck", "torso", [0, 58, -12], [C([-7, 52, -23], [14, 12, 12], "skin", down="belly")]))
    L.append(bone("head", "neck", [0, 60, -21], [
        C([-8, 56, -38], [16, 11, 18], "skin", north="face", down="mouth"),
        C([-9, 64, -36], [18, 4, 14], "bone"),
        C([-10, 67, -28], [3, 9, 3], "claw"), C([7, 67, -28], [3, 9, 3], "claw"),
        C([-1, 68, -34], [2, 6, 2], "crystal"), C([-1, 68, -30], [2, 8, 2], "crystal"),
        C([-7, 54, -38], [14, 2, 1], "teeth"),
        C([-7, 54, -37], [1, 2, 12], "teeth"), C([6, 54, -37], [1, 2, 12], "teeth")]))
    L.append(bone("jaw", "head", [0, 56, -23], [
        C([-7, 50, -37], [14, 5, 15], "skin", up="mouth", down="belly"),
        C([-6, 55, -36], [12, 2, 1], "teeth"),
        C([-6, 55, -35], [1, 2, 11], "teeth"), C([5, 55, -35], [1, 2, 11], "teeth")]))
    left = [
        bone("left_arm", "torso", [15, 58, -6], [C([12, 40, -12], [10, 19, 12], "skin")]),
        bone("left_forearm", "left_arm", [17, 41, -6], [
            C([12, 22, -12], [10, 19, 12], "skin"),
            C([22, 24, -11], [2, 14, 10], "bone")]),
        bone("left_hand", "left_forearm", [17, 22, -6], [
            C([11, 16, -14], [12, 6, 14], "skin"),
            C([11, 6, -16], [2, 10, 2], "claw"), C([16, 6, -16], [2, 10, 2], "claw"),
            C([21, 6, -16], [2, 10, 2], "claw"), C([11, 10, -3], [2, 8, 2], "claw")]),
        bone("left_leg", "root", [9, 30, 6], [C([5, 18, -2], [11, 16, 16], "skin")]),
        bone("left_shin", "left_leg", [10, 18, 6], [
            C([6, 6, 6], [9, 14, 9], "skin"),
            C([9, 10, 15], [3, 6, 3], "claw")]),
        bone("left_foot", "left_shin", [10, 6, 8], [
            C([4, 0, -10], [13, 6, 22], "skin"),
            C([4, 0, -14], [3, 3, 4], "claw"), C([9, 0, -14], [3, 3, 4], "claw"),
            C([14, 0, -14], [3, 3, 4], "claw")]),
    ]
    L += left
    for b in left:
        L.append(mirror_bone(b, lr))
    L.append(bone("tail", "hips", [0, 32, 14], [
        C([-7, 25, 12], [14, 12, 18], "skin"),
        C([-1, 37, 14], [2, 5, 3], "crystal"), C([-1, 37, 22], [2, 4, 3], "crystal")]))
    L.append(bone("tail2", "tail", [0, 30, 30], [
        C([-5, 26, 30], [10, 9, 18], "skin"), C([-1, 35, 34], [2, 4, 3], "crystal")]))
    L.append(bone("tail3", "tail2", [0, 29, 48], [C([-4, 27, 48], [8, 6, 18], "skin")]))
    L.append(bone("tail_tip", "tail3", [0, 30, 66], [
        C([-2, 28, 66], [4, 4, 12], "skin"), C([-1, 27, 72], [2, 6, 8], "crystal")]))
    return L

def beast():
    return build("gravemaw", beast_bones(), BeastPainter(), 512,
                 {"visible_bounds_width": 80, "visible_bounds_height": 90, "visible_bounds_offset": [0, 40, 0]})


# ----------------------------------------------------------------- animations
def kf(frames, ease="easeInOutSine"):
    out = {}
    for t, v in frames:
        out[f"{t:.4f}".rstrip("0").rstrip(".") if t else "0.0"] = {"vector": v, "easing": ease}
    return out

def anim(length, loop, bones):
    a = {"animation_length": length, "bones": {}}
    if loop is True:
        a["loop"] = True
    elif loop == "hold":
        a["loop"] = "hold_on_last_frame"
    for b, ch in bones.items():
        a["bones"][b] = {k: kf(v) for k, v in ch.items()}
    return a

def cyc(T, vals):
    """evenly spaced loop keys"""
    n = len(vals)
    return [(T * i / n, v) for i, v in enumerate(vals)] + [(T, vals[0])]

def write_anims(name, anims):
    os.makedirs(f"{ASSETS}/animations/entity", exist_ok=True)
    data = {"format_version": "1.8.0", "animations": {f"animation.{name}.{k}": v for k, v in anims.items()}}
    with open(f"{ASSETS}/animations/entity/{name}.animation.json", "w") as fh:
        json.dump(data, fh, indent=1)

def mech_anims():
    Z = [0, 0, 0]
    A = {}
    A["idle"] = anim(4.0, True, {
        "torso": {"rotation": cyc(4, [[0, 0, 0], [1.5, 0, 0.5], [0, 0, 0], [1.0, 0, -0.5]])},
        "hips": {"position": cyc(4, [[0, 0, 0], [0, -0.3, 0]])},
        "left_arm": {"rotation": cyc(4, [[0, 0, -2], [3, 0, -4]])},
        "right_arm": {"rotation": cyc(4, [[0, 0, 2], [3, 0, 4]])},
        "left_pod": {"rotation": cyc(4, [Z, [-3, 0, 0]])},
        "right_pod": {"rotation": cyc(4, [[-3, 0, 0], Z])}})
    T = 2.4
    def leg(phase):
        k = lambda t: (t + phase) % T
        keys = [(0.0, [-28, 0, 0], [8, 0, 0], [20, 0, 0]), (0.6, [0, 0, 0], [5, 0, 0], [-5, 0, 0]),
                (1.2, [26, 0, 0], [12, 0, 0], [-38, 0, 0]), (1.8, [-5, 0, 0], [55, 0, 0], [-30, 0, 0])]
        out = {"leg": [], "shin": [], "foot": []}
        for t, l, s, f in keys:
            tt = k(t)
            out["leg"].append((tt, l)); out["shin"].append((tt, s)); out["foot"].append((tt, f))
        for kk in out:
            out[kk].sort()
            first = out[kk][0]
            if first[0] > 0:
                last = out[kk][-1]
                out[kk].insert(0, (0.0, last[1]))
            out[kk].append((T, out[kk][0][1] if out[kk][0][0] == 0 else out[kk][0][1]))
        return out
    lw, rw = leg(0.0), leg(1.2)
    A["walk"] = anim(T, True, {
        "left_leg": {"rotation": lw["leg"]}, "left_shin": {"rotation": lw["shin"]}, "left_foot": {"rotation": lw["foot"]},
        "right_leg": {"rotation": rw["leg"]}, "right_shin": {"rotation": rw["shin"]}, "right_foot": {"rotation": rw["foot"]},
        "hips": {"position": cyc(T, [[0, -1.2, 0], [0, 0.6, 0], [0, -1.2, 0], [0, 0.6, 0]]),
                 "rotation": cyc(T, [[0, 4, 2], [0, 0, 0], [0, -4, -2], [0, 0, 0]])},
        "torso": {"rotation": cyc(T, [[3, -5, -1], [2, 0, 0], [3, 5, 1], [2, 0, 0]])},
        "left_arm": {"rotation": cyc(T, [[18, 0, -3], [0, 0, -3], [-18, 0, -3], [0, 0, -3]])},
        "right_arm": {"rotation": cyc(T, [[-18, 0, 3], [0, 0, 3], [18, 0, 3], [0, 0, 3]])},
        "left_forearm": {"rotation": cyc(T, [[-10, 0, 0], [-20, 0, 0]])},
        "right_forearm": {"rotation": cyc(T, [[-20, 0, 0], [-10, 0, 0]])}})
    A["punch"] = anim(1.0, False, {
        "left_arm": {"rotation": [(0, Z), (0.3, [25, 0, -12]), (0.45, [-95, 0, 0]), (0.7, [-90, 0, 0]), (1.0, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.3, [-70, 0, 0]), (0.45, [0, 0, 0]), (1.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [0, -18, 0]), (0.45, [6, 16, 0]), (0.7, [4, 12, 0]), (1.0, Z)]},
        "hips": {"position": [(0, Z), (0.45, [0, -1.5, 0]), (1.0, Z)]}})
    A["cannon"] = anim(1.25, False, {
        "right_arm": {"rotation": [(0, Z), (0.3, [-88, 0, 0]), (0.7, [-90, 0, 0]), (0.78, [-74, 0, 0]), (1.0, [-86, 0, 0]), (1.25, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.3, [0, 0, 0]), (1.25, Z)]},
        "right_cannon": {"position": [(0, Z), (0.7, Z), (0.78, [0, 0, 3]), (1.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [0, 12, 0]), (0.78, [-4, 14, 0]), (1.25, Z)]}})
    A["blade"] = anim(1.5, False, {
        "left_blade": {"scale": [(0, [1, 0.05, 1]), (0.25, [1, 1, 1]), (1.2, [1, 1, 1]), (1.5, [1, 0.05, 1])]},
        "left_arm": {"rotation": [(0, Z), (0.35, [-90, 70, 0]), (0.6, [-90, -55, 0]), (0.9, [-80, -60, 0]), (1.5, Z)]},
        "left_forearm": {"rotation": [(0, Z), (0.35, [-25, 0, 0]), (0.6, [0, 0, 0]), (1.5, Z)]},
        "torso": {"rotation": [(0, Z), (0.35, [0, 22, 0]), (0.6, [6, -28, 0]), (0.9, [4, -25, 0]), (1.5, Z)]},
        "hips": {"rotation": [(0, Z), (0.35, [0, 8, 0]), (0.6, [0, -10, 0]), (1.5, Z)]}})
    A["missiles"] = anim(2.0, False, {
        "left_pod": {"rotation": [(0, Z), (0.35, [40, 0, 0]), (1.7, [40, 0, 0]), (2.0, Z)]},
        "right_pod": {"rotation": [(0, Z), (0.35, [40, 0, 0]), (1.7, [40, 0, 0]), (2.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.35, [-5, 0, 0]), (0.6, [-3, 0, 0]), (0.8, [-5, 0, 0]), (1.0, [-3, 0, 0]),
                               (1.2, [-5, 0, 0]), (1.4, [-3, 0, 0]), (1.7, [-4, 0, 0]), (2.0, Z)]}})
    A["stomp"] = anim(1.5, False, {
        "left_leg": {"rotation": [(0, Z), (0.5, [-65, 0, 0]), (0.75, [0, 0, 0]), (1.5, Z)]},
        "left_shin": {"rotation": [(0, Z), (0.5, [75, 0, 0]), (0.75, [0, 0, 0]), (1.5, Z)]},
        "left_foot": {"rotation": [(0, Z), (0.5, [-10, 0, 0]), (0.75, [0, 0, 0]), (1.5, Z)]},
        "right_leg": {"rotation": [(0, Z), (0.5, [5, 0, 0]), (0.75, [-10, 0, 0]), (1.5, Z)]},
        "right_shin": {"rotation": [(0, Z), (0.5, [10, 0, 0]), (0.75, [25, 0, 0]), (1.5, Z)]},
        "hips": {"position": [(0, Z), (0.5, [0, 2, 0]), (0.75, [0, -3, 0]), (1.5, Z)]},
        "torso": {"rotation": [(0, Z), (0.5, [-6, 0, 0]), (0.75, [12, 0, 0]), (1.5, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.5, [0, 0, -30]), (0.75, [-20, 0, -10]), (1.5, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.5, [0, 0, 30]), (0.75, [-20, 0, 10]), (1.5, Z)]}})
    A["death"] = anim(3.0, "hold", {
        "root": {"position": [(0, Z), (1.2, [0, -6, 0]), (2.2, [0, -16, 0]), (3.0, [0, -16, 0])]},
        "left_leg": {"rotation": [(0, Z), (2.2, [-80, 0, -5]), (3.0, [-80, 0, -5])]},
        "left_shin": {"rotation": [(0, Z), (2.2, [100, 0, 0]), (3.0, [100, 0, 0])]},
        "right_leg": {"rotation": [(0, Z), (2.2, [-80, 0, 5]), (3.0, [-80, 0, 5])]},
        "right_shin": {"rotation": [(0, Z), (2.2, [100, 0, 0]), (3.0, [100, 0, 0])]},
        "torso": {"rotation": [(0, Z), (1.0, [-8, 0, 3]), (2.4, [30, 0, -4]), (3.0, [32, 0, -4])]},
        "head": {"rotation": [(0, Z), (2.4, [35, 10, 0]), (3.0, [38, 10, 0])]},
        "left_arm": {"rotation": [(0, Z), (2.4, [10, 0, -6]), (3.0, [12, 0, -6])]},
        "right_arm": {"rotation": [(0, Z), (2.4, [10, 0, 6]), (3.0, [12, 0, 6])]}})
    write_anims("bastion_warden", A)

def beast_anims():
    Z = [0, 0, 0]
    A = {}
    A["idle"] = anim(3.0, True, {
        "torso": {"rotation": cyc(3, [[0, 0, 0], [-2.5, 0, 0]])},
        "neck": {"rotation": cyc(3, [[0, 0, 0], [3, 3, 0], [0, 0, 0], [3, -3, 0]])},
        "jaw": {"rotation": cyc(3, [[2, 0, 0], [7, 0, 0]])},
        "left_arm": {"rotation": cyc(3, [[-8, 0, -4], [-4, 0, -6]])},
        "right_arm": {"rotation": cyc(3, [[-8, 0, 4], [-4, 0, 6]])},
        "tail": {"rotation": cyc(3, [[6, 8, 0], [8, -8, 0]])},
        "tail2": {"rotation": cyc(3, [[4, 6, 0], [4, -6, 0]])},
        "tail3": {"rotation": cyc(3, [[3, 10, 0], [3, -10, 0]])},
        "tail_tip": {"rotation": cyc(3, [[0, 12, 0], [0, -12, 0]])}})
    def gait(T, lean, swing):
        def legk(p):
            ks = [(0, [-swing, 0, 0], [10, 0, 0]), (T / 4, [0, 0, 0], [5, 0, 0]),
                  (T / 2, [swing, 0, 0], [20, 0, 0]), (3 * T / 4, [0, 0, 0], [45, 0, 0])]
            ks = [((t + p) % T, a, b) for t, a, b in ks]
            ks.sort()
            if ks[0][0] > 0:
                ks.insert(0, (0.0, ks[-1][1], ks[-1][2]))
            ks.append((T, ks[0][1], ks[0][2]))
            return [(t, a) for t, a, b in ks], [(t, b) for t, a, b in ks], [(t, [-a[0] - b[0], 0, 0]) for t, a, b in ks]
        l1, s1, f1 = legk(0)
        l2, s2, f2 = legk(T / 2)
        return {
            "left_leg": {"rotation": l1}, "left_shin": {"rotation": s1}, "left_foot": {"rotation": f1},
            "right_leg": {"rotation": l2}, "right_shin": {"rotation": s2}, "right_foot": {"rotation": f2},
            "hips": {"position": cyc(T, [[0, -1.5, 0], [0, 0.8, 0], [0, -1.5, 0], [0, 0.8, 0]]),
                     "rotation": cyc(T, [[0, 5, 2], [0, 0, 0], [0, -5, -2], [0, 0, 0]])},
            "torso": {"rotation": cyc(T, [[lean, -6, -2], [lean - 2, 0, 0], [lean, 6, 2], [lean - 2, 0, 0]])},
            "neck": {"rotation": cyc(T, [[-lean * 0.5, 4, 0], [-lean * 0.5 + 4, 0, 0], [-lean * 0.5, -4, 0], [-lean * 0.5 + 4, 0, 0]])},
            "left_arm": {"rotation": cyc(T, [[swing * 0.6 - 10, 0, -4], [-10, 0, -4], [-swing * 0.6 - 10, 0, -4], [-10, 0, -4]])},
            "right_arm": {"rotation": cyc(T, [[-swing * 0.6 - 10, 0, 4], [-10, 0, 4], [swing * 0.6 - 10, 0, 4], [-10, 0, 4]])},
            "tail": {"rotation": cyc(T, [[8, -10, 0], [10, 0, 0], [8, 10, 0], [10, 0, 0]])},
            "tail2": {"rotation": cyc(T, [[2, -12, 0], [4, 0, 0], [2, 12, 0], [4, 0, 0]])},
            "tail3": {"rotation": cyc(T, [[0, -14, 0], [2, 0, 0], [0, 14, 0], [2, 0, 0]])},
            "jaw": {"rotation": cyc(T, [[4, 0, 0], [8, 0, 0]])}}
    A["walk"] = anim(2.0, True, gait(2.0, 4, 26))
    A["charge"] = anim(1.0, True, gait(1.0, 22, 40))
    A["claw"] = anim(1.2, False, {
        "right_arm": {"rotation": [(0, Z), (0.4, [-140, -10, 20]), (0.6, [-35, 15, 0]), (0.85, [-20, 10, 0]), (1.2, Z)]},
        "right_forearm": {"rotation": [(0, Z), (0.4, [-40, 0, 0]), (0.6, [-5, 0, 0]), (1.2, Z)]},
        "torso": {"rotation": [(0, Z), (0.4, [-14, 15, 0]), (0.6, [20, -12, 0]), (1.2, Z)]},
        "neck": {"rotation": [(0, Z), (0.4, [-10, 0, 0]), (0.6, [10, 0, 0]), (1.2, Z)]},
        "jaw": {"rotation": [(0, Z), (0.4, [25, 0, 0]), (0.7, [10, 0, 0]), (1.2, Z)]}})
    A["bite"] = anim(1.0, False, {
        "neck": {"rotation": [(0, Z), (0.3, [-25, 0, 0]), (0.5, [32, 0, 0]), (0.7, [28, 0, 0]), (1.0, Z)]},
        "head": {"rotation": [(0, Z), (0.3, [-15, 0, 0]), (0.5, [10, 0, 0]), (1.0, Z)]},
        "jaw": {"rotation": [(0, Z), (0.3, [50, 0, 0]), (0.48, [55, 0, 0]), (0.55, [0, 0, 0]), (1.0, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [-8, 0, 0]), (0.5, [18, 0, 0]), (1.0, Z)]}})
    A["tail"] = anim(1.6, False, {
        "root": {"rotation": [(0, Z), (0.3, [0, -30, 0]), (1.0, [0, 330, 0]), (1.3, [0, 360, 0]), (1.6, [0, 360, 0])]},
        "tail": {"rotation": [(0, Z), (0.3, [0, 20, 0]), (0.7, [10, -25, 0]), (1.3, [0, 0, 0])]},
        "tail2": {"rotation": [(0, Z), (0.3, [0, 15, 0]), (0.7, [0, -30, 0]), (1.3, Z)]},
        "tail3": {"rotation": [(0, Z), (0.3, [0, 15, 0]), (0.7, [0, -35, 0]), (1.3, Z)]},
        "torso": {"rotation": [(0, Z), (0.3, [6, 0, 0]), (0.7, [12, 0, -6]), (1.3, Z)]}})
    A["spit"] = anim(1.4, False, {
        "neck": {"rotation": [(0, Z), (0.4, [-28, 0, 0]), (0.75, [12, 0, 0]), (1.05, [8, 0, 0]), (1.4, Z)]},
        "head": {"rotation": [(0, Z), (0.4, [-10, 0, 0]), (0.75, [5, 0, 0]), (1.4, Z)]},
        "jaw": {"rotation": [(0, Z), (0.55, [10, 0, 0]), (0.75, [45, 0, 0]), (1.05, [40, 0, 0]), (1.4, Z)]},
        "torso": {"rotation": [(0, Z), (0.4, [-10, 0, 0]), (0.75, [8, 0, 0]), (1.4, Z)]}})
    A["roar"] = anim(2.5, False, {
        "torso": {"rotation": [(0, Z), (0.5, [-18, 0, 0]), (1.0, [-16, 2, 0]), (1.1, [-16, -2, 0]), (1.2, [-16, 2, 0]),
                               (1.3, [-16, -2, 0]), (1.8, [-15, 0, 0]), (2.5, Z)]},
        "neck": {"rotation": [(0, Z), (0.5, [-32, 0, 0]), (1.8, [-28, 0, 0]), (2.5, Z)]},
        "head": {"rotation": [(0, Z), (0.5, [-18, 0, 0]), (1.8, [-15, 0, 0]), (2.5, Z)]},
        "jaw": {"rotation": [(0, Z), (0.6, [55, 0, 0]), (1.8, [52, 0, 0]), (2.2, [5, 0, 0]), (2.5, Z)]},
        "left_arm": {"rotation": [(0, Z), (0.6, [-40, 0, -45]), (1.8, [-40, 0, -45]), (2.5, Z)]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-40, 0, 45]), (1.8, [-40, 0, 45]), (2.5, Z)]},
        "tail": {"rotation": [(0, Z), (0.6, [20, 0, 0]), (1.8, [20, 0, 0]), (2.5, Z)]}})
    A["emerge"] = anim(4.0, False, {
        "root": {"position": [(0, [0, -88, 0]), (2.8, [0, -4, 0]), (3.2, [0, 0, 0]), (4.0, Z)]},
        "torso": {"rotation": [(0, [20, 0, 0]), (2.8, [-12, 0, 0]), (3.4, [-18, 0, 0]), (4.0, Z)]},
        "neck": {"rotation": [(0, [20, 0, 0]), (3.0, [-30, 0, 0]), (4.0, Z)]},
        "jaw": {"rotation": [(0, Z), (2.8, [10, 0, 0]), (3.2, [55, 0, 0]), (3.8, [50, 0, 0]), (4.0, Z)]},
        "left_arm": {"rotation": [(0, [-160, 0, -10]), (2.5, [-120, 0, -20]), (3.2, [-30, 0, -40]), (4.0, Z)]},
        "right_arm": {"rotation": [(0, [-160, 0, 10]), (2.5, [-120, 0, 20]), (3.2, [-30, 0, 40]), (4.0, Z)]}})
    A["death"] = anim(3.0, "hold", {
        "root": {"rotation": [(0, Z), (0.6, [-6, 0, -8]), (2.0, [0, 0, 90]), (2.3, [0, 0, 84]), (2.6, [0, 0, 90]), (3.0, [0, 0, 90])],
                 "position": [(0, Z), (2.0, [-6, 6, 0]), (3.0, [-6, 6, 0])]},
        "neck": {"rotation": [(0, Z), (0.6, [-35, 0, 0]), (2.0, [10, 0, -10]), (3.0, [12, 0, -10])]},
        "jaw": {"rotation": [(0, Z), (0.6, [55, 0, 0]), (2.0, [35, 0, 0]), (3.0, [30, 0, 0])]},
        "tail": {"rotation": [(0, Z), (2.0, [-5, 10, 0]), (3.0, [-5, 10, 0])]},
        "left_arm": {"rotation": [(0, Z), (0.6, [-60, 0, -30]), (2.0, [-20, 0, 0]), (3.0, [-20, 0, 0])]},
        "right_arm": {"rotation": [(0, Z), (0.6, [-60, 0, 30]), (2.0, [-50, 0, 0]), (3.0, [-50, 0, 0])]}})
    write_anims("gravemaw", A)


# ----------------------------------------------------------------- items
def item_textures():
    os.makedirs(f"{ASSETS}/textures/item", exist_ok=True)
    # Bastion Warden Core: a glowing reactor cell in a brass/slate cage
    a = np.zeros((16, 16, 4), np.uint8)
    frame, brass, glow, white = (59, 64, 71, 255), (181, 159, 114, 255), (93, 255, 207, 255), (225, 255, 248, 255)
    for y in range(2, 14):
        for x in range(4, 12):
            a[y, x] = frame
    for y in range(3, 13):
        for x in range(5, 11):
            d = abs(x - 7.5) + abs(y - 7.5) * 0.6
            a[y, x] = white if d < 1.2 else glow if d < 3.4 else (40, 160, 130, 255)
    for x in range(3, 13):
        a[1, x] = a[14, x] = brass
        a[2, x] = (140, 120, 85, 255)
    for y in range(2, 14, 3):
        a[y, 4] = a[y, 11] = brass
    Image.fromarray(a).save(f"{ASSETS}/textures/item/bastion_warden_core.png")
    # Abyssal Lure: a jagged glowing crystal shard with a bone ring
    b = np.zeros((16, 16, 4), np.uint8)
    for y in range(1, 15):
        w = int(3 - abs(y - 7) * 0.35) + 1
        for x in range(8 - w, 8 + w):
            shade = 1.0 - 0.04 * y + (0.15 if x < 8 else -0.05)
            b[y, x] = (int(200 * shade), int(255 * min(1, shade)), int(58 * shade), 255)
    b[6:8, 7] = (250, 255, 200, 255)
    for x in range(3, 13):
        b[10, x] = (163, 158, 138, 255); b[11, x] = (110, 104, 90, 255)
    Image.fromarray(b).save(f"{ASSETS}/textures/item/abyssal_lure.png")


# ----------------------------------------------------------------- preview (front + side, flat orthographic)
def preview(bones, rgb, name, scale=3):
    """Front & right-side orthographic renders of the rest pose, for a quick visual check."""
    xs = [c["origin"][0] for b in bones for c in b["cubes"]] + [c["origin"][0] + c["size"][0] for b in bones for c in b["cubes"]]
    ys = [c["origin"][1] + c["size"][1] for b in bones for c in b["cubes"]]
    zs = [c["origin"][2] for b in bones for c in b["cubes"]] + [c["origin"][2] + c["size"][2] for b in bones for c in b["cubes"]]
    minx, maxx, maxy, minz, maxz = min(xs), max(xs), max(ys), min(zs), max(zs)
    W1, W2, H = int((maxx - minx) * R), int((maxz - minz) * R), int((maxy + 2) * R)
    canvas = Image.new("RGB", (W1 + W2 + 40, H + 20), (148, 182, 214))
    tex = Image.fromarray(rgb)
    cubes = [c for b in bones for c in b["cubes"]]
    # front view looks at north faces; entity right (-x) shows on the viewer's left
    for c in sorted(cubes, key=lambda c: -c["origin"][2]):
        x, y, w, h = c["uv"]["north"]
        face = tex.crop((x * R, y * R, (x + w) * R, (y + h) * R))
        px = int((c["origin"][0] - minx) * R)
        py = int((maxy - c["origin"][1] - c["size"][1]) * R) + 10
        canvas.paste(face, (px + 10, py))
    for c in sorted(cubes, key=lambda c: c["origin"][0]):
        x, y, w, h = c["uv"]["east"]
        face = tex.crop((x * R, y * R, (x + w) * R, (y + h) * R))
        px = int((c["origin"][2] - minz) * R)
        py = int((maxy - c["origin"][1] - c["size"][1]) * R) + 10
        canvas.paste(face, (W1 + 30 + px, py))
    canvas = canvas.resize((canvas.width * scale // R, canvas.height * scale // R), Image.NEAREST)
    os.makedirs(os.path.join(ROOT, "preview"), exist_ok=True)
    canvas.save(os.path.join(ROOT, "preview", name + ".png"))


if __name__ == "__main__":
    mb, mrgb, _ = mech()
    bb, brgb, _ = beast()
    mech_anims(); beast_anims(); item_textures()
    preview(mb, mrgb, "bastion_warden"); preview(bb, brgb, "gravemaw")
    print("assets generated")
