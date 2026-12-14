"""v0.10 item sprites: every item icon redrawn at 32x32. Shapes are drawn 8x oversize with gradient fills, rim light and
glows, filtered down, then given a crisp alpha edge and a dark 1px outline so they read cleanly in the inventory."""
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from gen_core import ASSETS

S = 256          # drawing size
OUT = 32


def hexc(h):
    h = h.lstrip("#"); return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


class Icon:
    def __init__(self):
        self.img = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    def _grad(self, c1, c2, angle):
        a = math.radians(angle)
        yy, xx = np.mgrid[0:S, 0:S] / S - 0.5
        t = np.clip((xx * math.cos(a) + yy * math.sin(a)) + 0.5, 0, 1)[..., None]
        g = np.array(hexc(c1), float) * (1 - t) + np.array(hexc(c2), float) * t
        return g

    def fill(self, draw_fn, c1, c2=None, angle=60, alpha=255, rim=None, inner_shadow=0.35):
        """draw_fn(ImageDraw) paints the mask in white. Gradient from c1 (lit side) to c2; optional rim light."""
        m = Image.new("L", (S, S), 0)
        draw_fn(ImageDraw.Draw(m))
        mask = np.array(m, float) / 255
        col = self._grad(c1, c2 or c1, angle)
        if inner_shadow:                                           # darken toward the shape's edges a little
            er = np.array(m.filter(ImageFilter.GaussianBlur(S / 40)), float) / 255
            col *= (1 - inner_shadow) + inner_shadow * er[..., None]
        if rim:                                                    # bright rim on the upper-left edge
            sh = np.roll(np.roll(mask, 5, 0), 5, 1)
            edge = np.clip(mask - sh, 0, 1)
            col = col * (1 - edge[..., None]) + np.array(hexc(rim), float) * edge[..., None]
        layer = np.zeros((S, S, 4))
        layer[..., :3] = col
        layer[..., 3] = mask * alpha
        self.img = Image.alpha_composite(self.img, Image.fromarray(np.clip(layer, 0, 255).astype(np.uint8)))

    def glow(self, draw_fn, color, radius=18, strength=1.0):
        m = Image.new("L", (S, S), 0)
        draw_fn(ImageDraw.Draw(m))
        b = np.array(m.filter(ImageFilter.GaussianBlur(radius)), float) / 255 * strength
        layer = np.zeros((S, S, 4))
        layer[..., :3] = hexc(color)
        layer[..., 3] = np.clip(b, 0, 1) * 100          # soft: tints neighbouring edges, never becomes a solid pixel
        self.img = Image.alpha_composite(self.img, Image.fromarray(layer.astype(np.uint8)))

    def lines(self, fn):
        d = ImageDraw.Draw(self.img)
        fn(d)

    def save(self, path, outline=(18, 16, 22)):
        small = self.img.resize((OUT, OUT), Image.LANCZOS)
        a = np.array(small).astype(float)
        hard = a[..., 3] > 110
        a[..., 3] = np.where(hard, 255, 0)
        # glow-only pixels (soft, coloured) stay as semi-transparent light where alpha was low but not zero
        # 1px outline around the solid shape
        out = np.zeros_like(a)
        out[..., :3] = a[..., :3]; out[..., 3] = a[..., 3]
        sol = hard
        ring = np.zeros_like(sol)
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ring |= np.roll(np.roll(sol, dy, 0), dx, 1)
        ring &= ~sol
        out[ring, :3] = outline; out[ring, 3] = 255
        Image.fromarray(out.astype(np.uint8)).save(path)


def poly(pts):
    return lambda d: d.polygon([(x * S / 32, y * S / 32) for x, y in pts], fill=255)


def ell(x0, y0, x1, y1):
    return lambda d: d.ellipse([x0 * S / 32, y0 * S / 32, x1 * S / 32, y1 * S / 32], fill=255)


def rect(x0, y0, x1, y1, r=0):
    return lambda d: d.rounded_rectangle([x0 * S / 32, y0 * S / 32, x1 * S / 32, y1 * S / 32], radius=r * S / 32, fill=255)


def P(v): return v * S / 32


# ------------------------------------------------------------------------------------------ icons
def core(frame, frame2, glowc, accent):
    """Mech core: a capped power cell with a glowing chamber."""
    ic = Icon()
    ic.glow(ell(7, 6, 25, 26), glowc, 22, 0.9)
    ic.fill(rect(9, 8, 23, 25, 2), "#1c2228", "#0c0f12", 90)
    ic.fill(rect(10.5, 9.5, 21.5, 23.5, 2), glowc, "#ffffff", 250, inner_shadow=0.6)
    ic.fill(rect(13.5, 10, 18.5, 23, 1.5), "#ffffff", glowc, 0, alpha=150, inner_shadow=0)
    for y0 in (4, 23):                                              # caps
        ic.fill(poly([(8, y0 + 1), (10, y0), (22, y0), (24, y0 + 1), (24, y0 + 4), (22, y0 + 5), (10, y0 + 5), (8, y0 + 4)]),
                frame, frame2, 70, rim="#f4efe4")
        ic.fill(rect(11, y0 + 1.6, 21, y0 + 2.8), accent, accent, inner_shadow=0)
    for x in (8.5, 22.5):                                            # side struts
        ic.fill(rect(x - 1.2, 8.5, x + 1.2, 24), frame2, frame, 0, rim="#ffffff")
    return ic


def titan_alloy():
    ic = Icon()
    ic.fill(poly([(3, 22), (9, 13), (27, 13), (29, 22)]), "#d8e4f0", "#7f93a8", 100, rim="#ffffff")
    ic.fill(poly([(3, 22), (29, 22), (29, 26), (3, 26)]), "#6e8196", "#3c4a5a", 90)
    ic.fill(poly([(9, 13), (27, 13), (24, 9), (12, 9)]), "#eef4fa", "#a9bbcc", 90, rim="#ffffff")
    ic.lines(lambda d: [d.line([P(11 + k * 4), P(15), P(9 + k * 4), P(20)], fill=(255, 255, 255, 110), width=int(P(0.6))) for k in range(4)])
    return ic


def reactor_core():
    ic = Icon()
    ic.glow(ell(4, 4, 28, 28), "#ff9b3c", 28, 1.0)
    ic.fill(ell(9, 9, 23, 23), "#fff3c4", "#ff7a1a", 45, inner_shadow=0.5)
    ic.lines(lambda d: d.ellipse([P(5), P(5), P(27), P(27)], outline=(160, 168, 178, 255), width=int(P(2.2))))
    ic.lines(lambda d: d.arc([P(5), P(11), P(27), P(21)], 0, 360, fill=(120, 128, 140, 255), width=int(P(1.6))))
    ic.lines(lambda d: d.arc([P(11), P(5), P(21), P(27)], 0, 360, fill=(200, 206, 214, 255), width=int(P(1.6))))
    ic.fill(ell(12, 11, 16, 15), "#ffffff", "#ffffff", alpha=200, inner_shadow=0)
    return ic


def kaiju_crystal():
    ic = Icon()
    ic.glow(ell(4, 4, 28, 30), "#5dffe0", 24, 0.8)
    for pts, c1, c2 in (([(6, 27), (8, 14), (12, 9), (14, 27)], "#9dfff0", "#1aa596"),
                        ([(19, 27), (21, 12), (25, 8), (27, 27)], "#9dfff0", "#1aa596"),
                        ([(11, 28), (13, 9), (16, 3), (19, 9), (21, 28)], "#e8fffb", "#22c2b0")):
        ic.fill(poly(pts), c1, c2, 20, rim="#ffffff")
    ic.lines(lambda d: d.line([P(16), P(4), P(16), P(27)], fill=(255, 255, 255, 120), width=int(P(0.6))))
    ic.fill(poly([(5, 27), (27, 27), (25, 30), (7, 30)]), "#4a4450", "#25212a", 90)
    return ic


def kaiju_heart():
    ic = Icon()
    ic.glow(ell(5, 5, 27, 28), "#a6ff4d", 20, 0.6)
    ic.fill(lambda d: (d.ellipse([P(5), P(8), P(18), P(22)], fill=255), d.ellipse([P(13), P(7), P(27), P(22)], fill=255),
                       d.polygon([(P(6), P(18)), (P(26), P(18)), (P(16), P(29))], fill=255)), "#c23a4a", "#4a0f1c", 70, rim="#ff8a90")
    ic.fill(rect(13, 2, 17, 9, 1.5), "#9a2a3a", "#5a1622", 0)
    ic.fill(rect(18, 3, 21, 9, 1.2), "#7a2030", "#4a1220", 0)
    ic.lines(lambda d: [d.line(seg, fill=(170, 255, 90, 230), width=int(P(0.9))) for seg in (
        [P(10), P(12), P(13), P(17), P(12), P(22)], [P(20), P(11), P(18), P(16), P(20), P(21)], [P(15), P(10), P(16), P(25)])])
    return ic


def kaiju_hide():
    ic = Icon()
    ic.fill(poly([(4, 8), (24, 5), (29, 12), (27, 26), (9, 28), (3, 20)]), "#3e6e6a", "#152c2c", 60, rim="#8ad6c8")
    def scales(d):
        for row in range(5):
            for col in range(6):
                x = 6 + col * 4 + (row % 2) * 2; y = 9 + row * 4
                d.arc([P(x), P(y), P(x + 4), P(y + 4)], 200, 340, fill=(140, 220, 205, 170), width=int(P(0.8)))
    ic.lines(scales)
    ic.fill(poly([(24, 5), (29, 12), (25, 11)]), "#58908a", "#2a4c4a", 0)
    return ic


def meat(raw):
    ic = Icon()
    c1, c2, rim = ("#d24a66", "#6a1430", "#ff9ab0") if raw else ("#a8572a", "#4a2010", "#e09060")
    ic.fill(lambda d: d.ellipse([P(3), P(8), P(25), P(27)], fill=255), c1, c2, 70, rim=rim)
    if raw:
        ic.lines(lambda d: [d.arc([P(6 + k * 4), P(11 + k * 2), P(16 + k * 4), P(20 + k * 2)], 20, 160, fill=(255, 205, 215, 190), width=int(P(0.9))) for k in range(3)])
    else:
        ic.lines(lambda d: [d.line([P(7 + k * 5), P(12), P(4 + k * 5), P(24)], fill=(40, 16, 6, 230), width=int(P(1.6))) for k in range(4)])
    ic.fill(rect(21, 6, 25, 12, 1), "#f4ecd8", "#bfae90", 0, rim="#ffffff")                 # bone end
    ic.fill(ell(22, 3, 27, 8), "#fff8e8", "#cbbca0", 30, rim="#ffffff")
    ic.fill(ell(25, 5, 30, 10), "#fff8e8", "#cbbca0", 30)
    return ic


def kaiju_bone():
    ic = Icon()
    ic.fill(lambda d: d.line([P(7), P(25), P(13), P(16), P(19), P(11), P(25), P(7)], fill=255, width=int(P(4.2)), joint="curve"),
            "#fbf3e0", "#bba98a", 45, rim="#ffffff")
    for x, y in ((4, 23), (7, 27), (23, 4), (27, 8)):
        ic.fill(ell(x - 3, y - 3, x + 3, y + 3), "#fff8e8", "#c4b496", 45, rim="#ffffff")
    return ic


def cleaver():
    ic = Icon()
    ic.fill(poly([(6, 4), (26, 4), (27, 18), (8, 20), (4, 12)]), "#eef3f6", "#7d8a94", 110, rim="#ffffff")
    ic.fill(poly([(6, 4), (26, 4), (26, 6), (7, 6)]), "#ffffff", "#c8d2da", 0)
    ic.fill(ell(20, 7, 24, 11), "#2a2f36", "#2a2f36", inner_shadow=0)
    ic.fill(poly([(12, 19), (16, 18.5), (11, 30), (7, 30)]), "#5a3a24", "#2e1c10", 60)
    for k in range(3):
        ic.fill(rect(8.6 + k * 1.5 - k * 0.2, 21 + k * 3, 14.4 - k * 1.5, 22.2 + k * 3), "#c9a56a", "#8a6a3a", 0, inner_shadow=0)
    return ic


def airlift_beacon():
    ic = Icon()
    ic.fill(rect(9, 9, 23, 29, 2.5), "#3a414a", "#151a20", 70, rim="#8b96a3")
    ic.glow(rect(11, 12, 21, 20, 1), "#5dffcf", 8, 0.8)
    ic.fill(rect(11, 12, 21, 20, 1), "#8dffe2", "#1a8f78", 60, inner_shadow=0.5)
    ic.lines(lambda d: d.line([P(12), P(17), P(15), P(15), P(17), P(17), P(20), P(13)], fill=(230, 255, 248, 255), width=int(P(0.8))))
    for k in range(3):
        ic.fill(rect(11.5 + k * 3.5, 23, 13.5 + k * 3.5, 25.5, 0.5), ["#ff6a4a", "#ffb347", "#5dffcf"][k], "#333333", 90, inner_shadow=0.2)
    ic.fill(rect(18.5, 1, 20, 10), "#9aa4ae", "#5d6670", 0)
    ic.glow(ell(17.5, 0, 21, 3.5), "#ff4a3a", 6, 1.0)
    ic.fill(ell(17.8, 0.3, 20.7, 3.2), "#ffb0a0", "#ff3a2a", 45, inner_shadow=0)
    return ic


def abyssal_lure():
    ic = Icon()
    ic.glow(ell(12, 1, 30, 19), "#7dff7a", 20, 1.0)
    ic.lines(lambda d: d.line([P(6), P(30), P(9), P(20), P(14), P(13), P(19), P(10)], fill=(40, 30, 50, 255), width=int(P(2.6)), joint="curve"))
    ic.fill(ell(15, 3, 27, 15), "#eaffd0", "#3fcf4a", 45, rim="#ffffff", inner_shadow=0.5)
    ic.fill(ell(18, 5, 22, 9), "#ffffff", "#ffffff", alpha=220, inner_shadow=0)
    for a in (200, 240, 280):
        r = math.radians(a)
        ic.lines(lambda d, r=r: d.line([P(21 + 6 * math.cos(r)), P(9 + 6 * math.sin(r)), P(21 + 10 * math.cos(r)), P(9 + 10 * math.sin(r))],
                                       fill=(60, 40, 70, 255), width=int(P(1.0))))
    return ic


def hangar_kit():
    ic = Icon()
    ic.fill(poly([(4, 10), (26, 7), (28, 25), (6, 28)]), "#2f6fd0", "#173a7a", 80, rim="#a9c8ff")
    def grid(d):
        for k in range(1, 6):
            d.line([P(4 + k * 4.2), P(10 - k * 0.6), P(6 + k * 4.2), P(28 - k * 0.6)], fill=(200, 225, 255, 90), width=int(P(0.4)))
            d.line([P(4.4 + k * 0.4), P(10 + k * 3.4), P(26.4 + k * 0.3), P(7 + k * 3.4)], fill=(200, 225, 255, 90), width=int(P(0.4)))
        d.rectangle([P(10), P(13), P(21), P(22)], outline=(255, 255, 255, 230), width=int(P(0.8)))
        d.line([P(15.5), P(13), P(15.5), P(22)], fill=(255, 255, 255, 230), width=int(P(0.8)))
    ic.lines(grid)
    ic.fill(rect(2, 24, 30, 30, 3), "#c9a24a", "#7a5a1c", 90, rim="#ffe9a8")
    ic.fill(rect(13, 25.5, 19, 28.5, 1), "#3a3020", "#1a1408", 0)
    return ic


def pilot_contract():
    ic = Icon()
    ic.fill(poly([(6, 3), (24, 3), (27, 6), (27, 29), (6, 29)]), "#f6efdc", "#cdbf9c", 100, rim="#ffffff", inner_shadow=0.2)
    ic.fill(poly([(24, 3), (27, 6), (24, 6)]), "#bdae88", "#a89a76", 0)
    ic.lines(lambda d: [d.line([P(9), P(8 + k * 3), P(23 - (k % 2) * 4), P(8 + k * 3)], fill=(90, 80, 70, 210), width=int(P(0.7))) for k in range(5)])
    # helmet emblem
    ic.fill(lambda d: (d.rounded_rectangle([P(9), P(21), P(15), P(27)], radius=P(1.4), fill=255)), "#4a5a6a", "#22303c", 90)
    ic.fill(rect(10, 23, 14, 24.2), "#5dffcf", "#5dffcf", inner_shadow=0)
    ic.glow(ell(17, 19, 27, 29), "#ff4a3a", 6, 0.5)
    ic.fill(ell(18, 20, 26, 28), "#e2463c", "#8a1a16", 45, rim="#ff9a8a")
    ic.fill(ell(20.5, 22.5, 23.5, 25.5), "#b02a22", "#6a120e", 45, inner_shadow=0)
    return ic


CORES = {
    "bastion_warden_core": ("#d6bf8a", "#8f7a50", "#5dffcf", "#e2702a"),
    "ironroot_goliath_core": ("#7d8f5a", "#46522f", "#b7ff4a", "#d6a640"),
    "skylance_core": ("#efece6", "#a8a4b8", "#d08bff", "#8a5cff"),
    "emberclad_core": ("#b43a2a", "#5a1610", "#ffb347", "#1a1a1a"),
    "custom_core": ("#9aa6b4", "#4c5664", "#9fe8ff", "#f2c230"),
}


def station_textures():
    """Mech Assembly Station block: a drafting console with a parts screen."""
    d = f"{ASSETS}/textures/block"
    def tile(draw):
        ic = Icon(); draw(ic)
        a = np.array(ic.img.resize((32, 32), Image.LANCZOS)); a[..., 3] = 255
        return Image.fromarray(a)
    side = tile(lambda ic: (ic.fill(rect(0, 0, 32, 32), "#56606c", "#2c333c", 70, inner_shadow=0.1),
                            ic.fill(rect(2, 2, 30, 30, 1), "#47505b", "#2a3038", 70, rim="#7d8894", inner_shadow=0.15),
                            ic.fill(rect(2, 24, 30, 28), "#f2c230", "#a07a10", 0, inner_shadow=0),
                            ic.lines(lambda dd: [dd.line([P(2 + k * 4), P(24), P(4 + k * 4), P(28)], fill=(30, 30, 30, 255), width=int(P(1.4))) for k in range(8)])))
    side.save(f"{d}/mech_station_side.png")
    top = tile(lambda ic: (ic.fill(rect(0, 0, 32, 32), "#5c6672", "#343b44", 45, inner_shadow=0.1),
                           ic.fill(rect(3, 3, 29, 29, 1.5), "#1e3a5a", "#0e1c2c", 45, rim="#4a7ab0"),
                           ic.lines(lambda dd: ([dd.line([P(3), P(3 + k * 2.6), P(29), P(3 + k * 2.6)], fill=(90, 150, 220, 90), width=1) for k in range(11)]
                                                + [dd.line([P(3 + k * 2.6), P(3), P(3 + k * 2.6), P(29)], fill=(90, 150, 220, 90), width=1) for k in range(11)]))))
    top.save(f"{d}/mech_station_top.png")
    def front_draw(ic):
        ic.fill(rect(0, 0, 32, 32), "#56606c", "#2c333c", 70, inner_shadow=0.1)
        ic.fill(rect(3, 3, 29, 21, 1), "#0c1a18", "#061010", 70, rim="#3a6a62")
        ic.glow(rect(5, 5, 27, 19), "#5dffcf", 6, 0.5)
        def mech(dd):                       # a little mech schematic on the screen
            c = (120, 255, 220, 255); w = int(P(0.9))
            dd.rectangle([P(13), P(6), P(19), P(9)], outline=c, width=w)
            dd.rectangle([P(11), P(9.5), P(21), P(14)], outline=c, width=w)
            dd.line([P(11), P(10), P(8), P(15)], fill=c, width=w); dd.line([P(21), P(10), P(24), P(15)], fill=c, width=w)
            dd.line([P(14), P(14), P(13), P(19)], fill=c, width=w); dd.line([P(18), P(14), P(19), P(19)], fill=c, width=w)
        ic.lines(mech)
        for k, col in enumerate(("#ff6a4a", "#ffb347", "#5dffcf", "#7ab8ff")):
            ic.fill(rect(4 + k * 6.5, 24, 8.5 + k * 6.5, 28, 1), col, "#222222", 90, inner_shadow=0.3)
    tile(front_draw).save(f"{d}/mech_station_front.png")


def generate():
    d = f"{ASSETS}/textures/item"
    for name, args in CORES.items(): core(*args).save(f"{d}/{name}.png")
    for name, fn in (("titan_alloy", titan_alloy), ("reactor_core", reactor_core), ("kaiju_crystal", kaiju_crystal),
                     ("kaiju_heart", kaiju_heart), ("kaiju_hide", kaiju_hide), ("kaiju_meat", lambda: meat(True)),
                     ("cooked_kaiju_meat", lambda: meat(False)), ("kaiju_bone", kaiju_bone), ("carcass_cleaver", cleaver),
                     ("airlift_beacon", airlift_beacon), ("abyssal_lure", abyssal_lure), ("hangar_kit", hangar_kit),
                     ("pilot_contract", pilot_contract)):
        fn().save(f"{d}/{name}.png")
    import gen_station
    gen_station.generate()       # v0.11: crisp pixel-art station + GUI sheet


if __name__ == "__main__":
    generate()
