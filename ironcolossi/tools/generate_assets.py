#!/usr/bin/env python3
"""Generates every model, animation, texture and collision shape for Iron Colossi.

Run from the project root:  python3 tools/generate_assets.py   (needs numpy + pillow)

  gen_core.py    block-tile painter, face patterns, texture atlas builder
  gen_models.py  detailed block-style cube models for the mechs (all original designs)
  gen_real.py    realistic kaiju pipeline: sculpting toolkit, per-texel 3D skin shader, GeckoLib-accurate preview
  gen_kaiju_real.py  sculpted kaiju (all original designs)
  gen_anims.py   GeckoLib animations
"""
import os
import numpy as np
from PIL import Image

from gen_core import ASSETS, build, hexc
from gen_models import bastion_warden, ironroot_goliath, skylance, emberclad
from gen_anims import mech_anims, gravemaw_anims, cragback_anims, skyreaver_anims
from gen_anims4 import voltspine_anims
from gen_anims2 import tidewrath_anims, magmaroth_anims, broodmother_anims, parasite_anims
from gen_real import build_real
import gen_kaiju_real as real
import gen_carcass
import gen_mech_real
import gen_cockpit
import gen_airlift
import gen_sounds
import gen_anims3

DESC = {"visible_bounds_width": 90, "visible_bounds_height": 95, "visible_bounds_offset": [0, 40, 0]}


def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).save(path)


def metal(base, seed):
    r = np.random.default_rng(seed)
    img = np.zeros((16, 16, 4), np.float32)
    img[:, :, :3] = hexc(base) * (1 + r.normal(0, 0.04, (16, 16, 1)))
    img[:, :, 3] = 255
    img[0, :, :3] *= 1.2; img[:, 0, :3] *= 1.15; img[15, :, :3] *= 0.65; img[:, 15, :3] *= 0.7
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img[y, x, :3] *= 0.5; img[y - 1, x - 1, :3] = np.minimum(img[y - 1, x - 1, :3] * 1.4, 255)
    return img


def block_textures():
    d = f"{ASSETS}/textures/block"
    save(metal("#2f3338", 1), f"{d}/hull_plating.png")
    side = metal("#3a3f46", 2)
    for y in (5, 6, 9, 10):
        side[y, 3:13, :3] *= 0.6
    save(side, f"{d}/console_side.png")
    top = metal("#4a5058", 3)
    top[6:10, 4:12, :3] = hexc("#1b1e22")
    save(top, f"{d}/console_top.png")

    def screen(seed):
        img = metal("#3a3f46", seed)
        img[2:12, 2:14, :3] = hexc("#0b1a1a")
        return img

    seat = metal("#3a3f46", 4)
    seat[2:9, 4:12, :3] = hexc("#7a2a1a")
    seat[9:12, 3:13, :3] = hexc("#5a1f14")
    for x in (2, 13):
        seat[6:14, x, :3] = hexc("#22262b")
    seat[7, 2, :3] = hexc("#5dffcf"); seat[7, 13, :3] = hexc("#ffb347")
    seat[13:15, 5:11, :3] = hexc("#5dffcf")
    save(seat, f"{d}/pilot_seat_front.png")

    hatch = metal("#3a3f46", 5)
    yy, xx = np.mgrid[0:16, 0:16]
    r = np.hypot(xx - 7.5, yy - 7.5)
    hatch[(r > 5.2) & (r < 6.6), :3] = hexc("#e2702a")
    hatch[r < 5.2, :3] = hexc("#2b2f35")
    hatch[(r > 2.0) & (r < 3.0), :3] = hexc("#9aa0a6")
    hatch[7:9, 3:13, :3] = hexc("#9aa0a6"); hatch[3:13, 7:9, :3] = hexc("#9aa0a6")
    save(hatch, f"{d}/mech_hatch_front.png")

    lo = screen(6)
    for i, (x, y) in enumerate(((3, 3), (7, 3), (11, 3), (3, 7), (7, 7), (11, 7))):
        lo[y:y + 2, x:x + 2, :3] = hexc("#5dffcf") if i % 2 == 0 else hexc("#e2702a")
    lo[10, 3:13, :3] = hexc("#5dffcf")
    save(lo, f"{d}/loadout_console_front.png")

    pa = screen(7)
    for i, c in enumerate(("#c4ad7c", "#c43a3a", "#3a6ac4", "#4ea03a", "#2a2d45", "#d6b440")):
        x = 3 + (i % 3) * 4; y = 3 + (i // 3) * 4
        pa[y:y + 3, x:x + 3, :3] = hexc(c)
    save(pa, f"{d}/paint_console_front.png")

    st = screen(8)
    for i, h in enumerate((7, 4, 8, 5, 6)):
        st[11 - h:11, 3 + i * 2, :3] = hexc("#5dffcf")
    st[3, 3:13, :3] = hexc("#ff4a3a")
    save(st, f"{d}/status_console_front.png")


def core_item(name, pal):
    a = np.zeros((16, 16, 4), np.float32)
    plate, dark, glow = hexc(pal["plate"]), hexc(pal["dark"]), hexc(pal["glow"])
    a[2:14, 3:13, :3] = dark; a[2:14, 3:13, 3] = 255
    for y in range(4, 12):
        for x in range(5, 11):
            dd = abs(x - 7.5) + abs(y - 7.5) * 0.7
            a[y, x, :3] = np.minimum(glow * (1.35 - dd * 0.18), 255)
    for y in (1, 14):
        a[y, 2:14, :3] = plate; a[y, 2:14, 3] = 255
    for y in range(2, 14, 3):
        a[y, 3, :3] = plate; a[y, 12, :3] = plate
    save(a, f"{ASSETS}/textures/item/{name}_core.png")


def other_items():
    b = np.zeros((16, 16, 4), np.float32)
    for y in range(1, 15):
        w = int(3 - abs(y - 7) * 0.35) + 1
        for x in range(8 - w, 8 + w):
            s = 1.0 - 0.04 * y + (0.15 if x < 8 else -0.05)
            b[y, x] = (200 * s, 255 * min(1, s), 58 * s, 255)
    b[6:8, 7] = (250, 255, 200, 255)
    b[10, 3:13] = (163, 158, 138, 255); b[11, 3:13] = (110, 104, 90, 255)
    save(b, f"{ASSETS}/textures/item/abyssal_lure.png")
    k = np.zeros((16, 16, 4), np.float32)                 # hangar kit: blueprint roll + wrench
    k[4:13, 2:14] = (52, 96, 170, 255)
    for x in range(3, 13, 2):
        k[6, x] = (210, 230, 255, 255); k[10, x] = (210, 230, 255, 255)
    k[5:12, 5] = (210, 230, 255, 255); k[5:12, 10] = (210, 230, 255, 255)
    k[4:13, 1] = (220, 210, 180, 255); k[4:13, 14] = (220, 210, 180, 255)
    for i in range(6):
        k[13 - i, 9 + i // 2] = (170, 175, 180, 255)
    save(k, f"{ASSETS}/textures/item/hangar_kit.png")


def drop_items():
    d = f"{ASSETS}/textures/item"
    yy, xx = np.mgrid[0:16, 0:16]
    c = np.zeros((16, 16, 4), np.float32)                 # kaiju crystal: faceted shard
    shape = (abs(xx - 7.5) * 1.6 + abs(yy - 8) * 0.55) < 7
    c[shape] = (61, 255, 224, 255)
    c[shape & (xx < 8)] = (150, 255, 240, 255)
    c[shape & (yy > 11)] = (30, 170, 150, 255)
    save(c, f"{d}/kaiju_crystal.png")
    h = np.zeros((16, 16, 4), np.float32)                 # kaiju hide: scaled leathery patch
    m = ((xx - 7.5) ** 2 / 50 + (yy - 7.5) ** 2 / 36) < 1
    h[m] = (47, 74, 70, 255)
    h[m & ((xx + (yy // 3) * 2) % 4 == 0)] = (30, 48, 46, 255)
    h[m & (yy % 3 == 0)] = (60, 92, 86, 255)
    save(h, f"{d}/kaiju_hide.png")
    hr = np.zeros((16, 16, 4), np.float32)                # kaiju heart: glowing organ
    m = ((xx - 7.5) ** 2 + (yy - 8.5) ** 2 * 1.2) < 34
    hr[m] = (122, 38, 60, 255)
    core = ((xx - 7.5) ** 2 + (yy - 8.5) ** 2) < 9
    hr[core] = (200, 255, 58, 255)
    hr[2:5, 6:10] = (90, 30, 44, 255)
    save(hr, f"{d}/kaiju_heart.png")
    a = metal("#8f9aa6", 9)                               # titan alloy ingot
    a[:4, :, 3] = 0; a[13:, :, 3] = 0; a[:, :1, 3] = 0; a[:, 15:, 3] = 0
    a[5, 2:14, :3] = hexc("#d8e2ec"); a[11, 2:14, :3] = hexc("#5a636c")
    save(a, f"{d}/titan_alloy.png")
    r = np.zeros((16, 16, 4), np.float32)                 # reactor core
    rr = np.hypot(xx - 7.5, yy - 7.5)
    r[rr < 7] = (58, 63, 70, 255)
    r[rr < 5] = (93, 255, 207, 255)
    r[rr < 2.5] = (235, 255, 250, 255)
    r[(rr > 5.5) & (rr < 6.5) & ((xx + yy) % 3 == 0)] = (226, 112, 42, 255)
    save(r, f"{d}/reactor_core.png")
    st = metal("#3a3f46", 10)                             # repair station front
    st[3:13, 3:13, :3] = hexc("#1b1e22")
    st[7:9, 4:12, :3] = hexc("#5dffcf"); st[4:12, 7:9, :3] = hexc("#5dffcf")
    save(st, f"{ASSETS}/textures/block/repair_station_front.png")
    top = metal("#e2702a", 11)
    top[5:11, 5:11, :3] = hexc("#5dffcf")
    save(top, f"{ASSETS}/textures/block/repair_station_top.png")


def carcass_items():
    """Items carved from kaiju carcasses: raw and seared meat, bone, and the cleaver."""
    d = f"{ASSETS}/textures/item"
    yy, xx = np.mgrid[0:16, 0:16]
    rng = np.random.default_rng(42)
    def meat(cooked):
        m = np.zeros((16, 16, 4), np.float32)
        body = ((xx - 7.0) ** 2 / 36 + (yy - 8.5) ** 2 / 20) < 1
        base = np.array([150, 62, 34] if cooked else [176, 46, 52], np.float32)
        m[body, :3] = base * (0.85 + 0.3 * rng.random((16, 16)))[body][:, None]
        m[body, 3] = 255
        stripe = body & (((xx + yy * 2) % 5) == 0)
        m[stripe, :3] = (110, 40, 22) if cooked else (220, 120, 120)
        rind = body & ~(((xx - 7.0) ** 2 / 25 + (yy - 8.5) ** 2 / 12.5) < 1)
        m[rind, :3] = (88, 40, 24) if cooked else (60, 92, 86)          # leftover hide on the edge
        bone = ((xx - 12.5) ** 2 + (yy - 5) ** 2) < 3.2
        m[bone] = (232, 222, 198, 255)
        m[((xx - 13.5) ** 2 + (yy - 4) ** 2) < 1.2] = (250, 244, 228, 255)
        return m
    save(meat(False), f"{d}/kaiju_meat.png")
    save(meat(True), f"{d}/cooked_kaiju_meat.png")
    b = np.zeros((16, 16, 4), np.float32)                  # a heavy knuckled bone, drawn on the diagonal
    t = (xx + yy) / 2.0
    shaft = (np.abs(xx - yy) < 2.2) & (t > 3) & (t < 13)
    b[shaft] = (226, 214, 190, 255)
    for cx, cy in ((3, 3), (12, 12)):
        for ox, oy in ((-1.6, 1.2), (1.2, -1.6)):
            b[((xx - cx - ox) ** 2 + (yy - cy - oy) ** 2) < 3.4] = (236, 226, 204, 255)
    edge = (b[..., 3] > 0) & ((np.roll(b[..., 3], -1, 0) == 0) | (np.roll(b[..., 3], -1, 1) == 0))
    b[edge, :3] = (160, 146, 120)
    b[shaft & (np.abs(xx - yy) < 0.6), :3] = (246, 240, 224)
    save(b, f"{d}/kaiju_bone.png")
    c = np.zeros((16, 16, 4), np.float32)                  # cleaver: broad iron blade on a bone handle
    blade = (yy >= 1) & (yy <= 8) & (xx >= 5) & (xx <= 14) & (xx - 5 >= (yy - 1) * 0.3)
    c[blade] = (186, 192, 198, 255)
    c[blade & (yy == 8)] = (230, 236, 240, 255)               # sharpened edge
    c[blade & (yy <= 2)] = (132, 138, 146, 255)
    c[(yy >= 2) & (yy <= 3) & (xx >= 11) & (xx <= 12)] = (60, 64, 70, 255)   # hanging hole
    handle = (np.abs((15 - xx) - (yy - 9) * 0.0 - 11) < 1.2) & (yy >= 8) & (yy <= 15)
    handle = (np.abs(xx - (6 - (yy - 8) * 0.55)) < 1.3) & (yy >= 8) & (yy <= 15)
    c[handle] = (226, 214, 190, 255)
    c[handle & (yy % 2 == 0)] = (190, 176, 150, 255)
    save(c, f"{d}/carcass_cleaver.png")


def airlift_items():
    """Airlift Beacon icon and the steel cable texture."""
    d = f"{ASSETS}/textures"
    yy, xx = np.mgrid[0:16, 0:16]
    b = np.zeros((16, 16, 4), np.float32)
    body = (xx >= 4) & (xx <= 11) & (yy >= 5) & (yy <= 15)
    b[body] = (58, 66, 76, 255)
    b[body & ((xx == 4) | (xx == 11) | (yy == 15))] = (32, 36, 42, 255)
    b[(xx >= 5) & (xx <= 10) & (yy >= 6) & (yy <= 8)] = (120, 220, 255, 255)        # screen
    b[(xx >= 6) & (xx <= 9) & (yy == 7)] = (200, 245, 255, 255)
    b[(xx >= 5) & (xx <= 10) & (yy >= 11) & (yy <= 12) & (((xx + yy) // 2) % 2 == 0)] = (232, 137, 43, 255)   # hazard band
    b[(xx >= 5) & (xx <= 10) & (yy >= 11) & (yy <= 12) & (((xx + yy) // 2) % 2 == 1)] = (32, 36, 42, 255)
    b[(yy == 13) & ((xx == 6) | (xx == 9))] = (150, 156, 164, 255)                 # buttons
    b[(xx == 10) & (yy >= 0) & (yy <= 4)] = (170, 176, 182, 255)                    # antenna
    b[(xx >= 9) & (xx <= 11) & (yy == 0)] = (255, 74, 61, 255)                      # red beacon light
    b[(xx == 10) & (yy == 0)] = (255, 170, 160, 255)
    save(b, f"{d}/item/airlift_beacon.png")
    c = np.zeros((16, 16, 4), np.float32)                                            # twisted steel wire rope
    strand = ((xx + yy * 2) % 8) < 4
    c[...] = (96, 102, 110, 255)
    c[strand] = (150, 156, 164, 255)
    c[((xx + yy * 2) % 8) == 0] = (60, 64, 70, 255)
    save(c, f"{d}/entity/airlift_cable.png")


MECHS = {"bastion_warden": bastion_warden, "ironroot_goliath": ironroot_goliath, "skylance": skylance, "emberclad": emberclad}
# Kaiju use the realistic sculpt + solid-texture pipeline (gen_real.py / gen_kaiju_real.py); mechs keep block style.
KAIJU = {"gravemaw": (real.gravemaw, gravemaw_anims), "cragback": (real.cragback, cragback_anims),
         "skyreaver": (real.skyreaver, skyreaver_anims), "tidewrath": (real.tidewrath, tidewrath_anims),
         "magmaroth": (real.magmaroth, magmaroth_anims), "broodmother": (real.broodmother, broodmother_anims),
         "parasite": (real.parasite, parasite_anims), "voltspine": (real.voltspine, voltspine_anims)}

# How much there is to harvest from each corpse (a diamond sword hit takes about 7, a mech punch 40-80).
CARCASS_MASS = {"gravemaw": 600, "cragback": 800, "skyreaver": 450, "tidewrath": 550, "magmaroth": 700, "broodmother": 500, "voltspine": 520}

if __name__ == "__main__":
    for name in MECHS:                                  # detailed hard-surface mechs (gen_mech_real.py)
        bones, pal = gen_mech_real.build_mech(name)
        mech_anims(name, {b["name"] for b in bones})
        core_item(name, dict(pal, plate=pal["paint"]))
    import gen_mech_parts; gen_mech_parts.build()       # v0.10 modular custom mech (all parts in one model)
    for name, (fn, anims) in KAIJU.items():
        sculpt, pal = fn()
        corpse = name in CARCASS_MASS
        bones = build_real(name, sculpt, pal, stages=gen_carcass.stage_textures if corpse else None)
        anims({b["name"] for b in bones})
        if corpse:
            gen_carcass.finish(name, CARCASS_MASS[name])
        if name in gen_anims3.ROLES:                    # v0.9: flinch / stagger / knockdown / held / grapple
            gen_anims3.add_reactions(name)
    block_textures()
    other_items()
    drop_items()
    carcass_items()
    airlift_items()
    lift_bones, lift_pal = gen_airlift.airlift()
    build("airlift", lift_bones, lift_pal, {"visible_bounds_width": 80, "visible_bounds_height": 24, "visible_bounds_offset": [0, 0, 0]})
    gen_airlift.airlift_anims({b["name"] for b in lift_bones})
    gen_sounds.generate()
    import gen_music; gen_music.generate()              # v0.10 battle music (adds to sounds.json)
    import gen_icons; gen_icons.generate()              # v0.10 item sprites
    gen_cockpit.build_cockpit()         # the head cockpit drawn around the pilot in first person
    gen_cockpit.hud_textures()
    gen_cockpit.projectile_textures()
    print("assets generated")
