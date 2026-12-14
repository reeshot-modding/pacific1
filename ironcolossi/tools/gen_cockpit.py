"""The head cockpit (original design), the pilot HUD graphics and the projectile glow textures.

Cockpit: 1 model pixel = 1 block (rendered at scale 16), the pilot's eye at the origin, looking toward -Z.
A wide open window in front; below it a sloped dashboard full of screens and switches with two control sticks;
angled side consoles; an overhead panel; floor grating; a hatch behind the seat.
"""
import math, os
import numpy as np
from PIL import Image, ImageDraw

from gen_core import ASSETS
from gen_real import Sculpt, build_real, value_noise, fbm
import gen_mech_real as gm
from gen_mech_real import bevel, cyl, lamp


def cockpit():
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("cockpit", "root", [0, 0, 0])
    B = "cockpit"
    W, FL, CE, FR, BK = 3.3, -2.3, 2.0, -2.4, 3.4          # half-width, floor, ceiling, front, back
    # shell: floor, ceiling, side and back walls
    s.box(B, [0, FL - 0.1, 0.5], [2 * W + 0.4, 0.2, BK - FR], "vent")
    s.box(B, [0, CE + 0.1, 0.5], [2 * W + 0.4, 0.2, BK - FR], "paint2")
    for sx in (-1, 1):
        s.box(B, [sx * (W + 0.1), (FL + CE) / 2, 0.5], [0.2, CE - FL, BK - FR], "paint2")
        for z in (-1.4, 0.4, 2.2):                                                 # wall ribs
            s.box(B, [sx * (W - 0.05), (FL + CE) / 2, z], [0.25, CE - FL, 0.3], "dark")
    s.box(B, [0, (FL + CE) / 2, BK + 0.1], [2 * W + 0.4, CE - FL, 0.2], "paint2")
    s.box(B, [0, -0.3, BK - 0.05], [1.8, 3.2, 0.15], "hazard")                     # hatch behind the seat
    s.box(B, [0, -0.3, BK - 0.12], [1.5, 2.9, 0.12], "dark")
    # front: a wide window framed by struts (the window itself is open)
    s.box(B, [0, CE - 0.25, FR], [2 * W, 0.5, 0.4], "paint")                        # top frame
    s.box(B, [0, CE - 0.1, FR + 0.6], [2 * W, 0.25, 1.2], "dark")
    for sx in (-1, 1):
        bevel(s, B, [sx * (W - 0.35), 0.1, FR], [0.7, CE - FL, 0.45], "paint", b=0.1)   # side pillars
        s.box(B, [sx * (W - 0.9), 1.0, FR - 0.05], [0.35, 1.6, 0.25], "paint2", rot=[0, 0, sx * 28])
    s.box(B, [0, 1.75, FR - 0.02], [2 * W - 1.2, 0.12, 0.15], "lamp")               # light strip over the window
    # dashboard: sloped desk with screens, switches and two control sticks
    s.box(B, [0, -1.25, FR + 0.55], [2 * W - 0.6, 0.9, 1.1], "paint", rot=[-28, 0, 0])
    s.box(B, [0, -1.85, FR + 0.9], [2 * W - 0.6, 0.9, 1.4], "dark")
    for i, x in enumerate((-1.9, -0.65, 0.65, 1.9)):
        s.box(B, [x, -1.02, FR + 0.42], [1.05, 0.55, 0.05], "screen", rot=[-28, 0, 0], pivot=[0, -1.25, FR + 0.55])
    for i in range(10):
        x = -2.4 + i * 0.53
        lamp(s, B, [x, -1.55, FR + 0.98], 0.08, "lamp" if i % 3 else "lamp2")
    s.box(B, [0, -0.72, FR + 0.12], [1.6, 0.45, 0.05], "screen", rot=[-8, 0, 0])   # main display above the desk
    for sx in (-1, 1):                                                             # control sticks
        cyl(s, B, [sx * 0.9, -1.45, -0.7], [sx * 0.95, -0.85, -0.78], 0.05, "dark")
        s.box(B, [sx * 0.95, -0.8, -0.8], [0.14, 0.2, 0.14], "rubber")
        lamp(s, B, [sx * 0.95, -0.68, -0.8], 0.05, "lamp2")
        s.box(B, [sx * 1.0, -1.5, -0.6], [0.5, 0.12, 0.5], "metal")
    # side consoles angled toward the pilot
    for sx in (-1, 1):
        s.box(B, [sx * 2.55, -0.95, -0.4], [1.0, 1.5, 2.6], "paint", rot=[0, sx * 18, 0])
        s.box(B, [sx * 2.05, -0.45, -0.6], [0.05, 0.6, 1.0], "screen", rot=[0, sx * 18, sx * -12], pivot=[sx * 2.55, -0.95, -0.4])
        s.box(B, [sx * 2.05, -0.45, 0.6], [0.05, 0.5, 0.8], "screen", rot=[0, sx * 18, sx * -12], pivot=[sx * 2.55, -0.95, -0.4])
        for k in range(4):
            lamp(s, B, [sx * 2.1, -1.2, -1.2 + k * 0.4], 0.07, "lamp")
        cyl(s, B, [sx * (W - 0.3), CE - 0.3, FR + 0.3], [sx * (W - 0.3), FL + 0.2, FR + 0.3], 0.08, "pipe")
    # overhead panel with switch banks
    s.box(B, [0, CE - 0.25, -0.6], [2.4, 0.3, 1.4], "paint", rot=[12, 0, 0])
    for i in range(6):
        lamp(s, B, [-1.0 + i * 0.4, CE - 0.45, -0.9], 0.07, "lamp" if i % 2 else "lamp2")
    s.box(B, [0, CE - 0.42, -0.25], [1.2, 0.04, 0.45], "screen", rot=[12, 0, 0], pivot=[0, CE - 0.25, -0.6])
    # seat (behind and below the eye; mostly seen when looking around)
    bevel(s, B, [0, -1.7, 1.0], [1.3, 0.35, 1.2], "rubber", b=0.06)
    bevel(s, B, [0, -0.6, 1.75], [1.3, 2.0, 0.35], "rubber", rot=[-10, 0, 0], b=0.06)
    s.box(B, [0, -2.0, 1.0], [0.5, 0.5, 0.5], "metal")
    pal = {"paint": "#59646e", "paint2": "#3a424a", "accent": "#e2702a", "dark": "#1d2227", "metal": "#8c939a",
           "glow": "#5dffcf", "glow2": "#ffb347", "rubber": "#1a1c1f", "moss": "#555555"}
    return s, pal


def shade_cockpit(mat, P, N, U, V, FW, FH, CI, pal, ao):
    if mat != "screen":   # the cockpit is ~6x smaller than a mech, so scale the panel/wear layout to match
        return gm.shade_mech(mat, P * 6, N, U, V, FW * 6, FH * 6, CI, pal, ao)
    # holographic displays: a few layouts chosen per screen (bar graphs, a radar sweep, scrolling data)
    n = len(P)
    lx, ly = U * FW, V * FH
    col = np.tile(np.array([8, 26, 24], np.float32), (n, 1))
    lay = (CI % 3)
    glow = np.ones(n, bool)
    cyan = np.array([93, 255, 207], np.float32)
    amber = np.array([255, 179, 71], np.float32)
    grid = ((lx * 10) % 1 < 0.08) | ((ly * 10) % 1 < 0.08)
    col[grid] = cyan * 0.25
    bars = (lay == 0) & (ly > 0.15 * FH) & ((lx * 6) % 1 < 0.6) & ((FH - ly) / FH < 0.25 + 0.7 * value_noise(np.stack([np.floor(lx * 6), CI * 1.0, CI * 0.0], 1), 401))
    col[bars] = cyan
    r = np.hypot(lx / FW - 0.5, (ly / FH - 0.5) * FH / FW)
    ring = (lay == 1) & ((np.abs(r - 0.4) < 0.02) | (np.abs(r - 0.25) < 0.015) | (np.abs(lx / FW - 0.5) < 0.01) | (np.abs(ly / FH - 0.5) < 0.02))
    col[ring] = cyan * 0.8
    blip = (lay == 1) & (value_noise(np.stack([lx * 8, ly * 8, CI * 1.0], 1), 403) > 0.93) & (r < 0.4)
    col[blip] = amber
    text = (lay == 2) & ((ly * 7) % 1 < 0.45) & (value_noise(np.stack([np.floor(lx * 14), np.floor(ly * 7), CI * 1.0], 1), 405) > 0.35)
    col[text] = np.where(((ly * 7) // 1 % 4 == 0)[text][:, None], amber, cyan * 0.9)
    frame = (lx < 0.04) | (ly < 0.04) | (lx > FW - 0.04) | (ly > FH - 0.04)
    col[frame] = cyan * 0.6
    return np.clip(col, 0, 255), glow


def build_cockpit():
    s, pal = cockpit()
    build_real("cockpit", s, pal, shader=shade_cockpit, max_texels=1_000_000, max_w=1024, min_density=24)


# ============================================================================== HUD graphics
def hud_textures():
    d = f"{ASSETS}/textures/gui"
    os.makedirs(d, exist_ok=True)
    # radar: range rings, cross hairs and bearing ticks (white; tinted in game)
    R = 128
    im = Image.new("RGBA", (R, R), (0, 0, 0, 0))
    dr = ImageDraw.Draw(im)
    dr.ellipse([1, 1, R - 2, R - 2], fill=(255, 255, 255, 28), outline=(255, 255, 255, 200), width=2)
    for rr in (42, 21):
        dr.ellipse([R / 2 - rr, R / 2 - rr, R / 2 + rr, R / 2 + rr], outline=(255, 255, 255, 90), width=1)
    dr.line([R / 2, 4, R / 2, R - 4], fill=(255, 255, 255, 60)); dr.line([4, R / 2, R - 4, R / 2], fill=(255, 255, 255, 60))
    for a in range(0, 360, 15):
        ra = math.radians(a); r0 = 58 if a % 45 else 52
        dr.line([R / 2 + math.sin(ra) * r0, R / 2 - math.cos(ra) * r0, R / 2 + math.sin(ra) * 62, R / 2 - math.cos(ra) * 62],
                fill=(255, 255, 255, 170), width=1)
    im.save(f"{d}/hud_radar.png")
    # reticle: broken ring with inner ticks
    S = 64
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    dr = ImageDraw.Draw(im)
    for a0 in (20, 110, 200, 290):
        dr.arc([8, 8, S - 9, S - 9], a0, a0 + 50, fill=(255, 255, 255, 230), width=2)
    for a in (0, 90, 180, 270):
        ra = math.radians(a)
        dr.line([S / 2 + math.cos(ra) * 12, S / 2 + math.sin(ra) * 12, S / 2 + math.cos(ra) * 19, S / 2 + math.sin(ra) * 19],
                fill=(255, 255, 255, 255), width=2)
    im.save(f"{d}/hud_reticle.png")
    # weapon icons, one 32x32 cell per WeaponType (same order as the enum)
    icons = Image.new("RGBA", (32 * 16, 32), (0, 0, 0, 0))
    W_ = (255, 255, 255, 255)
    def cell(i):
        c = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); return c, ImageDraw.Draw(c)
    draws = []
    def fist(d):
        d.rounded_rectangle([7, 9, 25, 25], 4, fill=W_); [d.line([x, 9, x, 15], fill=(0, 0, 0, 0), width=1) for x in (12, 16, 20)]; d.rectangle([4, 14, 8, 21], fill=W_)
    def plasma(d):
        d.ellipse([16, 10, 28, 22], fill=W_); d.polygon([(2, 14), (18, 12), (18, 20), (2, 18)], fill=(255, 255, 255, 150))
    def blade(d):
        d.polygon([(6, 27), (24, 5), (28, 4), (27, 8), (9, 28)], fill=W_); d.line([4, 22, 11, 29], fill=W_, width=3)
    def missiles(d):
        for k in range(3):
            o = k * 7; d.polygon([(3 + o, 22 - o), (15 + o, 10 - o), (18 + o, 13 - o), (6 + o, 25 - o)], fill=W_)
    def stomp(d):
        d.rectangle([11, 4, 21, 18], fill=W_); d.rectangle([8, 17, 24, 21], fill=W_)
        for r in (6, 11): d.arc([16 - r * 2, 22 - r // 2, 16 + r * 2, 22 + r // 2 + 4], 0, 180, fill=W_, width=2)
    def slam(d):
        d.rounded_rectangle([5, 4, 14, 14], 2, fill=W_); d.rounded_rectangle([18, 4, 27, 14], 2, fill=W_)
        d.line([16, 18, 12, 28], fill=W_, width=2); d.line([16, 18, 22, 27], fill=W_, width=2); d.line([4, 20, 28, 20], fill=W_, width=2)
    def flak(d):
        for a in range(0, 360, 45):
            ra = math.radians(a); d.line([16, 16, 16 + math.cos(ra) * 13, 16 + math.sin(ra) * 13], fill=W_, width=2)
        d.ellipse([11, 11, 21, 21], fill=W_)
    def shield(d):
        d.polygon([(16, 3), (27, 8), (25, 20), (16, 29), (7, 20), (5, 8)], fill=W_); d.polygon([(16, 8), (22, 11), (21, 18), (16, 23)], fill=(0, 0, 0, 0))
    def twin(d):
        d.polygon([(5, 26), (22, 5), (26, 5), (8, 28)], fill=W_); d.polygon([(27, 26), (10, 5), (6, 5), (24, 28)], fill=W_)
    def beam(d):
        for y in (9, 16, 23): d.rectangle([3, y - 1, 29, y + 1], fill=W_)
        d.rectangle([24, 6, 29, 26], fill=W_)
    def dash(d):
        d.polygon([(12, 6), (28, 16), (12, 26)], fill=W_); [d.line([2, y, 10, y], fill=W_, width=2) for y in (10, 16, 22)]
    def leap(d):
        d.polygon([(16, 2), (27, 15), (20, 15), (20, 28), (12, 28), (12, 15), (5, 15)], fill=W_)
    def flame(d):
        d.polygon([(16, 2), (24, 14), (25, 22), (20, 29), (12, 29), (7, 22), (9, 13), (13, 17)], fill=W_)
        d.polygon([(16, 14), (20, 21), (16, 27), (12, 21)], fill=(0, 0, 0, 0))
    def mortar(d):
        d.arc([2, 8, 30, 44], 200, 340, fill=W_, width=2); d.ellipse([22, 8, 30, 16], fill=W_); d.rectangle([2, 24, 9, 29], fill=W_)
    def inferno(d):
        d.ellipse([10, 10, 22, 22], fill=W_)
        for a in range(0, 360, 30):
            ra = math.radians(a); d.polygon([(16 + math.cos(ra) * 9, 16 + math.sin(ra) * 9), (16 + math.cos(ra + 0.25) * 15, 16 + math.sin(ra + 0.25) * 15),
                                             (16 + math.cos(ra - 0.1) * 13, 16 + math.sin(ra - 0.1) * 13)], fill=W_)
    for i, fn in enumerate((fist, plasma, blade, missiles, stomp, slam, flak, shield, twin, beam, dash, leap, flame, mortar, inferno)):
        c, dr = cell(i); fn(dr); icons.paste(c, (i * 32, 0), c)
    icons.save(f"{d}/hud_weapons.png")


def projectile_textures():
    """Soft glow sprites for projectiles and trails (white; tinted in game) and a missile body texture."""
    d = f"{ASSETS}/textures/entity"
    S = 64
    yy, xx = np.mgrid[0:S, 0:S] / (S - 1) * 2 - 1
    r = np.hypot(xx, yy)
    a = np.clip(1 - r, 0, 1) ** 1.6
    core = np.clip(1 - r * 2.2, 0, 1)
    img = np.zeros((S, S, 4), np.uint8)
    img[..., :3] = 255
    img[..., 3] = (np.clip(a * 0.85 + core, 0, 1) * 255).astype(np.uint8)
    Image.fromarray(img).save(f"{d}/fx_glow.png")
    # streak: long soft bar (u along length)
    st = np.zeros((S, S, 4), np.uint8); st[..., :3] = 255
    across = np.abs(yy)
    along = np.clip(1 - np.abs(xx) ** 3, 0, 1)
    st[..., 3] = (np.clip((1 - across) ** 2.2 * along + np.clip(1 - across * 4, 0, 1) * along, 0, 1) * 255).astype(np.uint8)
    Image.fromarray(st).save(f"{d}/fx_streak.png")
    # missile: painted body with a warhead band and fins (16x16 tiles; renderer samples regions)
    m = np.zeros((16, 16, 4), np.uint8)
    m[..., :3] = (190, 196, 200); m[..., 3] = 255
    m[:, :3, :3] = (230, 120, 40)               # warhead band
    m[:, 13:, :3] = (60, 64, 70)                # tail
    m[7:9, :, :3] = np.minimum(m[7:9, :, :3].astype(int) + 30, 255).astype(np.uint8)
    Image.fromarray(m).save(f"{d}/fx_missile.png")


if __name__ == "__main__":
    build_cockpit()
    hud_textures()
    projectile_textures()
