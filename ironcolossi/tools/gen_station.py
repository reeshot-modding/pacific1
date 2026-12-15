"""v0.11 Mech Assembly Station: crisp 32x32 pixel-art block textures for a sculpted console model, and the GUI sheet
(panel, holo bay, buttons, part icons) drawn at native resolution so nothing is blurred."""
import json
import math
import numpy as np
from PIL import Image
from gen_core import ASSETS

RNG = np.random.default_rng(1107)


def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


class Canvas:
    def __init__(self, w, h, fill=None):
        self.a = np.zeros((h, w, 4), float)
        if fill is not None:
            self.a[..., :3] = hexc(fill)
            self.a[..., 3] = 255

    def rect(self, x0, y0, x1, y1, col, alpha=255):
        """inclusive-exclusive pixel rect, alpha-blended"""
        c = hexc(col) if isinstance(col, str) else np.array(col, float)
        sl = self.a[y0:y1, x0:x1]
        t = alpha / 255
        sl[..., :3] = sl[..., :3] * (1 - t) + c * t
        sl[..., 3] = np.maximum(sl[..., 3], alpha)

    def px(self, x, y, col, alpha=255):
        self.rect(x, y, x + 1, y + 1, col, alpha)

    def bevel(self, x0, y0, x1, y1, face, light, dark, inset=False):
        self.rect(x0, y0, x1, y1, face)
        a, b = (dark, light) if inset else (light, dark)
        self.rect(x0, y0, x1, y0 + 1, a)
        self.rect(x0, y0, x0 + 1, y1, a)
        self.rect(x0, y1 - 1, x1, y1, b)
        self.rect(x1 - 1, y0, x1, y1, b)

    def noise(self, x0, y0, x1, y1, amt=10):
        n = RNG.normal(0, amt, (y1 - y0, x1 - x0, 1))
        self.a[y0:y1, x0:x1, :3] = np.clip(self.a[y0:y1, x0:x1, :3] + n, 0, 255)

    def hazard(self, x0, y0, x1, y1, period=4):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.px(x, y, "#f2c230" if ((x + y) // (period // 2)) % 2 == 0 else "#1c1c1c")

    def rivet(self, x, y):
        self.px(x, y, "#c3ccd4")
        self.px(x + 1, y + 1, "#2a3038")

    def line(self, x0, y0, x1, y1, col, alpha=255):
        n = max(abs(x1 - x0), abs(y1 - y0)) + 1
        for i in range(n):
            t = i / max(1, n - 1)
            self.px(round(x0 + (x1 - x0) * t), round(y0 + (y1 - y0) * t), col, alpha)

    def img(self):
        return Image.fromarray(np.clip(self.a, 0, 255).astype(np.uint8), "RGBA")


METAL, METAL_L, METAL_D = "#4a535e", "#6e7a87", "#262c33"


def plate(c, x0, y0, x1, y1):
    c.bevel(x0, y0, x1, y1, METAL, METAL_L, METAL_D)
    c.noise(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 5)


# ------------------------------------------------------------------ block textures (32x32)

def tex_screen():
    """Tower front: monitor with a wireframe mech, part callouts and a status line."""
    c = Canvas(32, 32, METAL)
    plate(c, 0, 0, 32, 32)
    c.bevel(2, 2, 30, 26, "#0a1414", "#14262a", "#5a6773", inset=True)
    for y in range(3, 25, 2):
        c.rect(3, y, 29, y + 1, "#0f1d1c")
    g = "#6ff5d2"
    # head, torso, arms, legs
    c.rect(14, 5, 18, 8, g, 230); c.rect(15, 6, 17, 7, "#0a1414")
    c.px(15, 6, "#ffffff")
    c.rect(12, 9, 20, 15, g, 110); c.rect(12, 9, 20, 10, g); c.rect(12, 14, 20, 15, g)
    c.rect(12, 9, 13, 15, g); c.rect(19, 9, 20, 15, g)
    c.rect(15, 11, 17, 13, "#ffb347")
    c.rect(9, 9, 12, 11, g); c.rect(20, 9, 23, 11, g)
    c.line(9, 11, 8, 16, g); c.line(22, 11, 23, 16, g)
    c.rect(7, 16, 10, 18, g); c.rect(22, 16, 25, 18, g)
    c.rect(13, 15, 19, 16, g)
    c.line(14, 16, 13, 21, g); c.line(17, 16, 18, 21, g)
    c.rect(11, 21, 15, 22, g); c.rect(17, 21, 21, 22, g)
    # callout ticks
    c.line(19, 6, 24, 4, "#7ab8ff", 200); c.rect(24, 4, 28, 5, "#7ab8ff", 200)
    c.line(9, 13, 5, 13, "#7ab8ff", 200); c.rect(4, 12, 5, 15, "#7ab8ff", 200)
    c.rect(4, 23, 10, 24, "#5dffcf"); c.rect(11, 23, 14, 24, "#ffb347"); c.rect(20, 23, 28, 24, "#2e4a46")
    # bezel buttons
    for k, col in enumerate(("#ff5a4a", "#ffb347", "#5dffcf")):
        c.rect(4 + k * 4, 28, 6 + k * 4, 30, col); c.px(4 + k * 4, 28, "#ffffff", 140)
    c.rect(18, 28, 29, 30, "#1b2025"); c.rect(18, 28, 22, 30, "#3d8f7d")
    for x, y in ((1, 1), (29, 1)):
        c.rivet(x, y)
    return c.img()


def tex_desk():
    """Sloped control desk: keyboard, joysticks, sliders and two small readouts."""
    c = Canvas(32, 32, METAL)
    plate(c, 0, 0, 32, 32)
    c.bevel(2, 2, 30, 14, "#30363e", "#1b1f24", "#5f6a76", inset=True)
    for r in range(3):                                         # keyboard
        for k in range(8 - (r == 2) * 2):
            x = 3 + k * 3 + r
            c.rect(x, 3 + r * 4, x + 2, 6 + r * 4, "#8d97a2"); c.rect(x, 5 + r * 4, x + 2, 6 + r * 4, "#5c6570")
    c.rect(8, 12, 22, 13, "#8d97a2")
    for j, x in enumerate((5, 24)):                            # joysticks
        c.bevel(x - 2, 17, x + 3, 22, "#20252b", "#3a424c", "#101316")
        c.rect(x, 15, x + 1, 19, "#141414"); c.rect(x - 1, 14, x + 2, 16, "#e2702a" if j == 0 else "#5dffcf")
    for k in range(3):                                         # sliders
        x = 11 + k * 4
        c.rect(x, 17, x + 1, 25, "#141414"); c.rect(x - 1, 19 + k * 2, x + 2, 21 + k * 2, "#c3ccd4")
    c.bevel(3, 25, 10, 30, "#06100f", "#0e1c1b", "#5a6773", inset=True)
    c.rect(4, 27, 9, 28, "#5dffcf")
    c.bevel(22, 25, 29, 30, "#100606", "#1c0e0e", "#5a6773", inset=True)
    c.rect(23, 26, 24, 29, "#ff6a4a"); c.rect(25, 27, 26, 29, "#ffb347"); c.rect(27, 26, 28, 29, "#5dffcf")
    return c.img()


def tex_cabinet():
    """Cabinet front: tool doors, hazard kick plate and status LEDs."""
    c = Canvas(32, 32, METAL)
    plate(c, 0, 0, 32, 32)
    for x0 in (2, 17):
        c.bevel(x0, 3, x0 + 13, 23, "#3d454f", "#5e6975", "#20252b")
        c.noise(x0 + 1, 4, x0 + 12, 22, 4)
        for y in range(6, 20, 3):
            c.rect(x0 + 3, y, x0 + 10, y + 1, "#22282e")
        c.rect(x0 + (10 if x0 == 2 else 2), 12, x0 + (11 if x0 == 2 else 3), 15, "#c3ccd4")
    for k, col in enumerate(("#5dffcf", "#5dffcf", "#ffb347")):
        c.px(13 + k * 3, 1, col); c.px(13 + k * 3, 2, col, 120)
    c.hazard(1, 25, 31, 30)
    c.rect(1, 24, 31, 25, "#1c1c1c"); c.rect(1, 30, 31, 31, "#1c1c1c")
    return c.img()


def tex_side():
    """Side panels: louvres, a pipe run and a parts stencil."""
    c = Canvas(32, 32, METAL)
    plate(c, 0, 0, 32, 32)
    c.rect(0, 15, 32, 16, METAL_D); c.rect(0, 16, 32, 17, METAL_L)
    c.bevel(3, 3, 17, 13, "#2c333b", "#1a1e23", "#59646f", inset=True)
    for y in range(4, 12, 2):
        c.rect(4, y, 16, y + 1, "#4d5762")
    for y in range(20, 30, 1):                                 # pipes
        pass
    c.rect(20, 2, 23, 30, "#8a5a2e"); c.rect(20, 2, 21, 30, "#c7854a"); c.rect(22, 2, 23, 30, "#5a3a1e")
    c.rect(25, 2, 27, 30, "#55606c"); c.rect(25, 2, 26, 30, "#8794a2")
    for y in (6, 18, 27):
        c.rect(19, y, 28, y + 2, "#2a3038"); c.px(19, y, "#8794a2")
    for k, col in enumerate(("#d6bf8a", "#7d8f5a", "#efece6", "#b43a2a")):  # four part swatches
        c.bevel(3 + k * 4, 20, 6 + k * 4, 23, col, "#ffffff", "#20252b")
    c.rect(3, 25, 18, 26, "#f2c230"); c.rect(3, 27, 12, 28, "#9aa6b4")
    for x, y in ((1, 1), (29, 1), (1, 29), (29, 29)):
        c.rivet(x, y)
    return c.img()


def tex_top():
    c = Canvas(32, 32, METAL)
    plate(c, 0, 0, 32, 32)
    c.bevel(3, 3, 29, 29, "#3a424b", "#262c33", "#5f6a76", inset=True)
    for y in range(5, 28, 3):
        for x in range(5, 28, 3):
            c.rect(x, y, x + 2, y + 2, "#1a1f24"); c.px(x, y, "#2d343c")
    c.rect(14, 14, 18, 18, "#14262a"); c.rect(15, 15, 17, 17, "#5dffcf")
    for x, y in ((1, 1), (29, 1), (1, 29), (29, 29)):
        c.rivet(x, y)
    return c.img()


def model_json():
    """Console: low cabinet in front, sloped control desk, a tall back tower with the screen, and a holo emitter."""
    T = lambda t, uv=(0, 0, 16, 16): {"texture": f"#{t}", "uv": list(uv)}
    def box(f, t, faces, rot=None):
        e = {"from": f, "to": t, "faces": faces}
        if rot: e["rotation"] = rot
        return e
    els = [
        # cabinet (front = north)
        box([0, 0, 0], [16, 8, 16], {"north": T("cabinet"), "south": T("side"), "east": T("side", (0, 8, 16, 16)),
                                      "west": T("side", (0, 8, 16, 16)), "down": T("top"), "up": T("top")}),
        # sloped desk
        box([0.5, 7, 1], [15.5, 9, 11], {"up": T("desk"), "north": T("side", (0, 0, 15, 2)), "east": T("side", (0, 0, 10, 2)),
                                          "west": T("side", (0, 0, 10, 2))},
            {"angle": 22.5, "axis": "x", "origin": [8, 8, 11]}),
        # back tower with the screen on its front
        box([0, 8, 10], [16, 16, 16], {"north": T("screen", (0, 0, 16, 16)), "south": T("side", (0, 0, 16, 8)), "east": T("side", (0, 0, 6, 8)),
                                        "west": T("side", (0, 0, 6, 8)), "up": T("top", (0, 0, 16, 6))}),
        # hood over the screen
        box([0, 15, 8.5], [16, 16, 10], {"north": T("side", (0, 0, 16, 1)), "down": T("side", (0, 0, 16, 1.5)), "up": T("top", (0, 0, 16, 1.5)),
                                          "east": T("side", (0, 0, 1.5, 1)), "west": T("side", (0, 0, 1.5, 1))}),
        # antenna/emitter on top
        box([12, 16, 12], [14, 19, 14], {"north": T("side", (4, 4, 6, 7)), "south": T("side", (4, 4, 6, 7)), "east": T("side", (4, 4, 6, 7)),
                                          "west": T("side", (4, 4, 6, 7)), "up": T("top", (7, 7, 9, 9))}),
    ]
    return {"parent": "minecraft:block/block", "ambientocclusion": False,
            "textures": {"particle": "ironcolossi:block/mech_station_side", "cabinet": "ironcolossi:block/mech_station_front",
                         "side": "ironcolossi:block/mech_station_side", "top": "ironcolossi:block/mech_station_top",
                         "desk": "ironcolossi:block/mech_station_desk", "screen": "ironcolossi:block/mech_station_screen"},
            "elements": els}


# ------------------------------------------------------------------ GUI sheet (512x256)

W, H = 380, 250
PANEL = "#1a2026"


def gui():
    c = Canvas(512, 256)
    # outer frame
    c.bevel(0, 0, W, H, "#2b333c", "#6a7784", "#0c0f12")
    c.noise(1, 1, W - 1, H - 1, 4)
    c.bevel(3, 3, W - 3, H - 3, PANEL, "#0d1013", "#39424c", inset=True)
    for x, y in ((1, 1), (W - 3, 1), (1, H - 3), (W - 3, H - 3)):
        c.rivet(x, y)
    # header
    c.rect(4, 4, W - 4, 18, "#11171b")
    c.rect(4, 18, W - 4, 19, "#5dffcf", 140)
    c.hazard(W - 64, 6, W - 8, 16)
    for k in range(3):
        c.rect(W - 80 + k * 5, 9, W - 77 + k * 5, 13, "#5dffcf" if k < 2 else "#ffb347")
    # preview bay
    x0, y0, x1, y1 = 6, 22, 172, 244
    c.bevel(x0, y0, x1, y1, "#070c0d", "#050708", "#3a4650", inset=True)
    for y in range(y0 + 1, y1 - 1):                                 # vignette + faint grid
        t = (y - y0) / (y1 - y0)
        c.rect(x0 + 1, y, x1 - 1, y + 1, "#0b1a19", int(60 + 70 * t))
    for x in range(x0 + 8, x1, 12):
        c.rect(x, y0 + 2, x + 1, y1 - 2, "#5dffcf", 10)
    for y in range(y0 + 8, y1, 12):
        c.rect(x0 + 2, y, x1 - 2, y + 1, "#5dffcf", 10)
    cx, cy = (x0 + x1) // 2, y1 - 26                                # holo pad: perspective rings
    for r, a in ((70, 60), (54, 90), (38, 120), (22, 160)):
        for k in range(720):
            th = k / 720 * 2 * math.pi
            px_, py_ = cx + r * math.cos(th), cy + r * 0.28 * math.sin(th)
            if x0 + 2 <= px_ < x1 - 2:
                c.px(int(px_), int(py_), "#5dffcf", a)
    for k in range(16):
        th = k / 16 * 2 * math.pi
        c.line(cx + int(22 * math.cos(th)), cy + int(6 * math.sin(th)), cx + int(70 * math.cos(th)), cy + int(19.6 * math.sin(th)), "#5dffcf", 35)
    for (bx, by, sx, sy) in ((x0 + 3, y0 + 3, 1, 1), (x1 - 4, y0 + 3, -1, 1), (x0 + 3, y1 - 4, 1, -1), (x1 - 4, y1 - 4, -1, -1)):
        for i in range(8):
            c.px(bx + sx * i, by, "#5dffcf", 200); c.px(bx, by + sy * i, "#5dffcf", 200)
    # right column: a recessed bay; the part rows / paint swatches are drawn over it by the game (two tabs)
    c.bevel(178, 22, 374, 160, "#141a1f", "#0b0e11", "#323b44", inset=True)
    for yy in range(24, 158, 3):
        c.rect(180, yy, 372, yy + 1, "#171e24")
    # name recess
    c.bevel(178, 161, 374, 178, "#0c1012", "#07090a", "#3e4a54", inset=True)
    # stats block
    c.bevel(178, 181, 374, 221, "#141a1f", "#0b0e11", "#323b44", inset=True)
    for i in range(6):
        sx, sy = 180 + (i % 2) * 98, 184 + (i // 2) * 12
        c.bevel(sx + 33, sy + 2, sx + 75, sy + 8, "#05080a", "#030405", "#3a4650", inset=True)
        for k in range(1, 4):
            c.rect(sx + 33 + k * 10, sy + 3, sx + 34 + k * 10, sy + 7, "#1b2a2a")
    # cost strip
    c.bevel(178, 224, 300, 244, "#141a1f", "#0b0e11", "#323b44", inset=True)
    # bottom-left hazard under bay label
    c.hazard(8, 246, 60, 248, 2)

    # ---- sprites to the right of / below the panel
    def arrow(ox, oy, left, hover):
        c.bevel(ox, oy, ox + 12, oy + 18, "#3d8f7d" if hover else "#2a333c", "#8ff5dd" if hover else "#5b6773", "#10161a")
        col = "#ffffff" if hover else "#9fe8d6"
        for k in range(4):
            xx = ox + (4 + k if left else 7 - k)
            c.rect(xx, oy + 9 - k, xx + 1, oy + 10 + k, col)
    arrow(384, 100, True, False); arrow(396, 100, True, True); arrow(408, 100, False, False); arrow(420, 100, False, True)
    icons(c, 384, 120)
    # assemble button: normal / hover / disabled (120x20)
    for k, (face, hi, lo, stripe) in enumerate((("#2f7a68", "#7ff0d0", "#123028", "#5dffcf"),
                                                 ("#3fa088", "#b8fff0", "#1a4a3c", "#ffffff"),
                                                 ("#2c3137", "#4a525a", "#15181b", "#5a6168"))):
        oy = k * 20
        c.bevel(384, oy, 504, oy + 20, face, hi, lo)
        c.rect(386, oy + 2, 388, oy + 18, stripe); c.rect(500, oy + 2, 502, oy + 18, stripe)
        if k < 2:
            for x in range(390, 498, 6):
                c.rect(x, oy + 17, x + 3, oy + 18, stripe, 70)
    # preset tab: normal / hover (46x14)
    for k, (face, hi, lo) in enumerate((("#262e36", "#4c5864", "#101418"), ("#33424a", "#7fd8c4", "#14201e"))):
        c.bevel(384, 60 + k * 14, 430, 74 + k * 14, face, hi, lo)
    return c.img()


def icons(c, ox, oy):
    """16x16 slot icons: head, torso, arms, legs."""
    G, D, A = "#9fe8d6", "#3d8f7d", "#ffb347"
    # head: helmet with visor
    x = ox
    c.rect(x + 4, oy + 3, x + 12, oy + 13, D); c.rect(x + 5, oy + 2, x + 11, oy + 3, D)
    c.rect(x + 5, oy + 4, x + 11, oy + 12, G); c.rect(x + 5, oy + 7, x + 11, oy + 9, "#0a1414")
    c.rect(x + 6, oy + 7, x + 10, oy + 8, A); c.rect(x + 7, oy + 13, x + 9, oy + 15, D)
    # torso: chest plate with core
    x = ox + 16
    c.rect(x + 2, oy + 3, x + 14, oy + 6, D); c.rect(x + 3, oy + 6, x + 13, oy + 12, G)
    c.rect(x + 5, oy + 12, x + 11, oy + 14, D); c.rect(x + 7, oy + 7, x + 9, oy + 10, A)
    c.rect(x + 3, oy + 4, x + 13, oy + 5, G)
    # arms: upper arm, forearm and fist
    x = ox + 32
    c.rect(x + 2, oy + 2, x + 7, oy + 6, D); c.rect(x + 4, oy + 6, x + 8, oy + 9, G)
    c.rect(x + 6, oy + 8, x + 11, oy + 12, G); c.rect(x + 9, oy + 10, x + 14, oy + 15, D)
    c.rect(x + 10, oy + 11, x + 13, oy + 14, G); c.px(x + 7, oy + 9, A)
    # back module: a thruster pack
    x = ox + 64
    c.rect(x + 3, oy + 2, x + 13, oy + 11, D); c.rect(x + 4, oy + 3, x + 12, oy + 10, G)
    c.rect(x + 4, oy + 11, x + 7, oy + 14, D); c.rect(x + 9, oy + 11, x + 12, oy + 14, D)
    c.rect(x + 5, oy + 14, x + 6, oy + 16, A); c.rect(x + 10, oy + 14, x + 11, oy + 16, A)
    c.rect(x + 1, oy + 4, x + 3, oy + 8, D); c.rect(x + 13, oy + 4, x + 15, oy + 8, D)
    # paint: a spray can
    x = ox + 80
    c.rect(x + 5, oy + 4, x + 11, oy + 15, G); c.rect(x + 5, oy + 7, x + 11, oy + 10, A)
    c.rect(x + 6, oy + 2, x + 10, oy + 4, D); c.rect(x + 7, oy + 1, x + 9, oy + 2, "#ffffff")
    c.px(x + 12, oy + 1, G, 160); c.px(x + 13, oy + 3, G, 120); c.px(x + 12, oy + 4, G, 90)
    # legs
    x = ox + 48
    c.rect(x + 4, oy + 2, x + 12, oy + 4, D)
    for lx in (4, 9):
        c.rect(x + lx, oy + 4, x + lx + 3, oy + 9, G); c.rect(x + lx, oy + 9, x + lx + 3, oy + 13, D)
        c.rect(x + lx - 1, oy + 13, x + lx + 4, oy + 15, G)
    c.px(x + 5, oy + 7, A); c.px(x + 10, oy + 7, A)


def generate():
    d = f"{ASSETS}/textures/block"
    tex_screen().save(f"{d}/mech_station_screen.png")
    tex_desk().save(f"{d}/mech_station_desk.png")
    tex_cabinet().save(f"{d}/mech_station_front.png")
    tex_side().save(f"{d}/mech_station_side.png")
    tex_top().save(f"{d}/mech_station_top.png")
    json.dump(model_json(), open(f"{ASSETS}/models/block/mech_station.json", "w"), indent=1)
    gui().save(f"{ASSETS}/textures/gui/station.png")


if __name__ == "__main__":
    generate()
    import os
    ims = [Image.open(f"{ASSETS}/textures/block/mech_station_{n}.png") for n in ("screen", "desk", "front", "side", "top")]
    out = Image.new("RGBA", (5 * 264, 256), (40, 40, 40, 255))
    for i, im in enumerate(ims): out.paste(im.resize((256, 256), Image.NEAREST), (i * 264, 0))
    out.save("/tmp/station_tex.png")
    g = Image.open(f"{ASSETS}/textures/gui/station.png")
    bg = Image.new("RGBA", g.size, (60, 60, 60, 255)); bg.alpha_composite(g)
    bg.resize((1024, 512), Image.NEAREST).save("/tmp/station_gui.png")
