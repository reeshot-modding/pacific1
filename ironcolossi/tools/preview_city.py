"""Approximate preview of the generated city: a Python port of CityPiece's column generator (same layout rules,
Python RNG instead of Minecraft's, so the lot mix differs from any one seed), rendered as an isometric voxel image."""
import math
import random
import sys
import numpy as np
from PIL import Image

S, RING, BLOCK, AVE, WALK = 272, 12, 56, 40, 4
BS = [RING, RING + BLOCK + AVE, RING + 2 * (BLOCK + AVE)]
HMAX = 150

C = {  # material colours
    "road": (92, 96, 100), "road2": (80, 84, 88), "white": (230, 232, 232), "yellow": (240, 196, 40), "walk": (168, 168, 164),
    "curb": (128, 132, 132), "grass": (96, 150, 64), "leaf": (60, 120, 50), "bleaf": (110, 150, 70), "log": (100, 80, 50),
    "water": (60, 110, 200), "quartz": (236, 230, 222), "stonebr": (122, 122, 122), "copper": (82, 162, 134), "copper2": (98, 148, 120),
    "pole": (70, 70, 74), "lamp": (240, 250, 220), "black": (24, 24, 28),
}
CARS = [(160, 40, 36), (230, 230, 230), (24, 24, 28), (50, 60, 160), (150, 150, 150), (230, 190, 40), (80, 110, 40), (220, 110, 20)]
STYLE = {
    "GLASS": dict(wall=(120, 180, 215), corner=(200, 200, 205), window=(120, 180, 215), band=(150, 155, 160), roof=(150, 155, 160)),
    "OFFICE": dict(wall=(226, 226, 222), corner=(110, 112, 116), window=(130, 180, 210), band=(110, 112, 116), roof=(110, 112, 116)),
    "BRICK": dict(wall=(150, 72, 56), corner=(122, 122, 122), window=(190, 220, 230), band=(160, 160, 156), roof=(122, 122, 122)),
    "BRUTAL": dict(wall=(150, 150, 146), corner=(132, 136, 134), window=(30, 30, 34), band=(100, 102, 104), roof=(132, 136, 134)),
    "DECO": dict(wall=(222, 210, 160), corner=(214, 200, 150), window=(30, 30, 34), band=(246, 208, 60), roof=(222, 210, 160)),
    "SHOPS": dict(wall=(210, 180, 160), corner=(122, 122, 122), window=(190, 220, 230), band=(70, 50, 34), roof=(122, 122, 122)),
}
AWN = [(170, 40, 40), (70, 120, 40), (50, 60, 160), (220, 110, 20), (120, 50, 160)]

V = np.zeros((S, HMAX + 40, S, 3), np.uint8)
F = np.zeros((S, HMAX + 40, S), bool)


def put(x, y, z, col):
    if 0 <= y < V.shape[1]:
        V[x, y, z] = col
        F[x, y, z] = True


def block_of(v):
    for k in range(3):
        if BS[k] <= v < BS[k] + BLOCK: return k
    return -1


def ave_off(v):
    for k in range(2):
        s = BS[k] + BLOCK
        if s <= v < s + AVE: return v - s
    return -1


def plans(r):
    out = {}
    for bi in range(3):
        for bj in range(3):
            L = []; out[(bi, bj)] = L
            if bi == 1 and bj == 1: continue
            down = bi == 1 or bj == 1
            lo, hi = WALK, BLOCK - 1 - WALK; mid = (lo + hi) // 2
            kind = r.randrange(3 if down else 4)
            def pick():
                s = ["GLASS", "OFFICE", "DECO", "BRUTAL", "BRICK"] if down else ["BRICK", "BRICK", "SHOPS", "SHOPS", "OFFICE", "BRUTAL"]
                return r.choice(s)
            if kind == 0:
                st = (r.choice(["GLASS", "DECO"]) if down else r.choice(["OFFICE", "BRUTAL"]))
                L.append(bld(r, st, lo + 1, lo + 1, hi - 1, hi - 1, down))
            elif kind == 1:
                ax = r.random() < 0.5
                for h in range(2):
                    a0, a1 = (lo + 1, mid - 1) if h == 0 else (mid + 2, hi - 1)
                    L.append(bld(r, pick(), a0, lo + 1, a1, hi - 1, down) if ax else bld(r, pick(), lo + 1, a0, hi - 1, a1, down))
            else:
                for a in range(2):
                    for b in range(2):
                        L.append(bld(r, pick(), lo + 1 if a == 0 else mid + 2, lo + 1 if b == 0 else mid + 2,
                                     mid - 1 if a == 0 else hi - 1, mid - 1 if b == 0 else hi - 1, down))
    return out


def bld(r, st, x0, z0, x1, z1, down):
    size = min(x1 - x0, z1 - z0)
    h = {"SHOPS": 9 + r.randrange(2) * 4, "BRICK": 17 + r.randrange(5) * 4, "BRUTAL": 29 + r.randrange(6) * 4,
         "OFFICE": 33 + r.randrange(8) * 4, "GLASS": 49 + r.randrange(10) * 4 + (24 if size > 30 else 0),
         "DECO": 45 + r.randrange(9) * 4 + (20 if size > 30 else 0)}[st]
    if down and st not in ("SHOPS", "BRICK"): h += 12
    h = min(h, 130)
    tiers = {"GLASS": [h * 2 // 3 // 4 * 4 + 1], "DECO": [h // 2 // 4 * 4 + 1, h * 3 // 4 // 4 * 4 + 1, h * 7 // 8 // 4 * 4 + 1],
             "OFFICE": [h * 3 // 4 // 4 * 4 + 1] if size > 30 else []}.get(st, [])
    return dict(st=st, x0=x0, z0=z0, x1=x1, z1=z1, h=h, tiers=tiers, hash=r.getrandbits(32))


def gen(seed):
    r = random.Random(seed)
    P = plans(r)
    for x in range(S):
        for z in range(S):
            put(x, 0, z, C["walk"])
            edge = min(x, z, S - 1 - x, S - 1 - z)
            if edge < 3: put(x, 0, z, C["grass"]); continue
            bi, bj = block_of(x), block_of(z)
            if bi < 0 or bj < 0: road(x, z, bi, bj); continue
            bx, bz = x - BS[bi], z - BS[bj]
            o = min(bx, bz, BLOCK - 1 - bx, BLOCK - 1 - bz)
            if o < WALK: walk(x, z, bx, bz, o); continue
            if bi == 1 and bj == 1: plaza(x, z, bx, bz); continue
            for b in P[(bi, bj)]:
                if b["x0"] <= bx <= b["x1"] and b["z0"] <= bz <= b["z1"]:
                    building(b, x, z, bx - b["x0"], bz - b["z0"]); break
            else:
                put(x, 0, z, C["grass"])


def road(x, z, bi, bj):
    put(x, 0, z, C["road"] if (x * 7 + z * 13) % 11 else C["road2"])
    ringx, ringz = x < RING or x >= S - RING, z < RING or z >= S - RING
    if ringx or ringz: return
    if bi < 0 and bj < 0:
        ax, az = ave_off(x), ave_off(z)
        nx, nz = ax < 6 or ax >= AVE - 6, az < 6 or az >= AVE - 6
        if nx and not nz and 1 < ax < AVE - 2 and (z // 2) % 2 == 0: put(x, 0, z, C["white"])
        if nz and not nx and 1 < az < AVE - 2 and (x // 2) % 2 == 0: put(x, 0, z, C["white"])
        return
    alongz = bi < 0
    acr = ave_off(x) if alongz else ave_off(z); al = z if alongz else x
    if acr in (19, 20): put(x, 0, z, C["yellow"])
    elif acr in (10, 29) and (al // 4) % 2 == 0: put(x, 0, z, C["white"])
    for li, ls in enumerate((2, 13, 23, 34)):
        c = acr - ls
        if not 0 <= c <= 2: continue
        slot, u = al // 9, al % 9
        if u > 4: continue
        rr = random.Random(slot * 977 + li * 31 + (x // AVE if alongz else z // AVE)).random()
        if rr > (0.42 if li in (0, 3) else 0.12): continue
        col = CARS[int(rr * 1000) % 8]
        put(x, 1, z, C["black"] if u in (0, 4) and c != 1 else col)
        if u in (0, 4): continue
        put(x, 2, z, col if (c == 1 and u == 2) else (170, 190, 200))
        put(x, 3, z, col)


def walk(x, z, bx, bz, o):
    put(x, 1, z, C["curb"] if o == 0 else C["walk"])
    corner = (bx < WALK or bx >= BLOCK - WALK) and (bz < WALK or bz >= BLOCK - WALK)
    if corner:
        cx = bx if bx < WALK else BLOCK - 1 - bx; cz = bz if bz < WALK else BLOCK - 1 - bz
        if cx == 1 and cz == 1:
            for y in range(2, 9): put(x, y, z, C["pole"])
            for y, c in ((9, C["black"]), (10, (200, 40, 30)), (11, (230, 190, 40)), (12, (90, 200, 60)), (13, C["black"])): put(x, y, z, c)
        return
    xe = min(bx, BLOCK - 1 - bx) == o
    t = bz if xe else bx
    if t < 7 or t > BLOCK - 8: return
    ph = t % 16
    if ph == 4 and o == 1:
        for y in range(2, 11): put(x, y, z, C["pole"])
        put(x, 11, z, C["pole"])
    elif ph == 4 and o == 0:
        put(x, 11, z, C["pole"]); put(x, 10, z, C["lamp"])
    elif 11 <= ph <= 13 and 1 <= o <= 3:
        if ph == 12 and o == 2:
            for y in range(2, 6): put(x, y, z, C["log"])
            put(x, 6, z, C["leaf"]); put(x, 7, z, C["leaf"])
        else:
            for y in range(5, 8): put(x, y, z, C["leaf"])


def plaza(x, z, bx, bz):
    cx = cz = BLOCK // 2
    dx, dz = bx - cx + 0.5, bz - cz + 0.5
    r = math.hypot(dx, dz)
    path = abs(dx) < 3 or abs(dz) < 3 or abs(abs(dx) - abs(dz)) < 2
    if r < 12:
        if r >= 11: put(x, 1, z, C["quartz"]); put(x, 2, z, C["quartz"])
        elif r >= 3.5: put(x, 0, z, C["water"]); put(x, 1, z, C["water"])
        else:
            for y in range(5): put(x, y, z, C["stonebr"])
        statue(x, z, bx - cx, bz - cz)
        return
    if path:
        put(x, 0, z, C["stonebr"]); return
    put(x, 0, z, C["grass"])
    qx, qz = (bx - 4) % 12, (bz - 4) % 12
    if r > 15 and 4 <= qx <= 8 and 4 <= qz <= 8:
        if qx == 6 and qz == 6:
            for y in range(1, 7): put(x, y, z, (220, 220, 210))
            for y in range(6, 10): put(x, y, z, C["bleaf"])
        else:
            dd = abs(qx - 6) + abs(qz - 6)
            for y in range(5 + (dd > 2), 9 - (dd > 2)): put(x, y, z, C["bleaf"])


STATUE = [(-3, 0, -2, -1, 1, 2, 2), (1, 0, -2, 3, 1, 2, 2), (-3, 2, -1, -1, 8, 1, 0), (1, 2, -1, 3, 8, 1, 0), (-3, 4, -2, -1, 5, -2, 1),
          (1, 4, -2, 3, 5, -2, 1), (-3, 9, -1, -1, 13, 1, 1), (1, 9, -1, 3, 13, 1, 1), (-3, 14, -2, 3, 16, 2, 2), (-4, 17, -2, 4, 22, 2, 0),
          (-2, 18, -3, 2, 21, -3, 1), (-1, 19, -4, 1, 20, -4, 3), (-5, 22, -2, 5, 24, 2, 1), (-8, 21, -2, -5, 25, 2, 2), (5, 21, -2, 8, 25, 2, 2),
          (-7, 15, -2, -5, 20, 0, 0), (5, 15, -2, 7, 20, 0, 0), (-6, 13, -5, -4, 15, -1, 1), (4, 13, -5, 6, 15, -1, 1), (-3, 13, -6, 3, 14, -5, 2),
          (-1, 25, -1, 1, 28, 1, 0), (-2, 26, -2, 2, 27, -2, 1), (-1, 27, -3, 1, 27, -3, 3), (0, 29, 0, 0, 31, 0, 2), (-4, 11, -7, 4, 12, -7, 2),
          (-1, -3, -7, 1, 10, -7, 4), (0, 13, -7, 0, 15, -7, 2)]


def statue(x, z, rx, rz):
    for b in STATUE:
        if b[0] <= rx <= b[3] and b[2] <= rz <= b[5]:
            col = {0: C["copper"], 1: (90, 172, 144), 2: C["copper2"], 3: C["lamp"], 4: (170, 120, 90)}[b[6]]
            for y in range(b[1], b[4] + 1): put(x, 5 + y, z, col)


def building(b, x, z, u, v):
    m = STYLE[b["st"]]
    w, d = b["x1"] - b["x0"] + 1, b["z1"] - b["z0"] + 1
    for y in range(1, b["h"] + 2):
        ti = 0
        while ti < len(b["tiers"]) and y > b["tiers"][ti]: ti += 1
        ins = ti * 3
        top = b["tiers"][ti] if ti < len(b["tiers"]) else b["h"]
        cu, cv, cw, cd = u - ins, v - ins, w - 2 * ins, d - 2 * ins
        if cu < 0 or cv < 0 or cu >= cw or cv >= cd:
            bl = ti - 1
            if bl >= 0 and y == b["tiers"][bl] + 1:
                pu, pv, pw, pd = u - bl * 3, v - bl * 3, w - bl * 6, d - bl * 6
                if 0 <= pu < pw and 0 <= pv < pd and (pu in (0, pw - 1) or pv in (0, pd - 1)): put(x, y, z, m["corner"])
            continue
        ex, ez = cu in (0, cw - 1), cv in (0, cd - 1)
        fy = y % 4
        if y == top + 1:
            if ex or ez: put(x, y, z, m["corner"])
            elif ti == len(b["tiers"]): roof(b, x, y, z, cu, cv, cw, cd)
            continue
        if y > top: continue
        if y == top: put(x, y, z, m["band"] if ex or ez else m["roof"]); continue
        if not (ex or ez): continue
        if ex and ez: put(x, y, z, m["corner"]); continue
        al = cv if ex else cu
        st = b["st"]
        lit = ((x * 31 + y * 17 + z * 7) % 5 == 0)
        win = tuple(min(255, int(c * 1.0 + 60)) for c in (220, 200, 120)) if lit else m["window"]
        if st == "GLASS": col = m["band"] if fy == 0 else m["corner"] if al % 6 == 0 else win if lit and fy == 2 else m["window"]
        elif st == "OFFICE": col = m["wall"] if fy in (0, 1) else m["band"] if al % 3 == 0 else win
        elif st == "BRICK": col = m["band"] if fy == 0 else win if fy in (2, 3) and 1 <= al % 4 <= 2 else m["wall"]
        elif st == "BRUTAL": col = m["band"] if fy == 0 else win if al % 3 == 1 and fy != 1 else m["wall"]
        elif st == "DECO": col = (m["band"] if y % 8 < 4 else m["corner"]) if al % 5 == 0 else m["wall"] if fy == 0 else win
        else:
            if y <= 3: col = m["corner"] if al % 6 == 0 else (m["band"] if y == 3 else (170, 200, 210))
            elif y == 4: col = AWN[b["hash"] % 5]
            else: col = m["band"] if fy == 0 else win if fy in (2, 3) and al % 3 == 1 else m["wall"]
        put(x, y, z, col)


def roof(b, x, y, z, cu, cv, cw, cd):
    mu, mv = cw // 2, cd // 2
    st = b["st"]
    if st == "GLASS":
        if cw >= 18 and b["hash"] & 1 == 0:
            du, dv = abs(cu - mu), abs(cv - mv)
            if du <= 6 and dv <= 6:
                c = C["yellow"] if (du == 6 or dv == 6) else (C["white"] if (du == 3 and dv <= 3) or (dv == 0 and du <= 3) else (90, 90, 94))
                put(x, y - 1, z, c)
        elif cu == mu and cv == mv:
            for k in range(20): put(x, y + k, z, (180, 180, 186))
    elif st == "DECO":
        du, dv = abs(cu - mu), abs(cv - mv); dd = max(du, dv); rise = max(0, 6 - dd)
        for k in range(rise): put(x, y + k, z, C["yellow"] if k == rise - 1 and dd % 2 == 0 else STYLE["DECO"]["wall"])
        if du == 0 and dv == 0:
            for k in range(rise, rise + 14): put(x, y + k, z, (240, 232, 210))
    elif st == "BRICK":
        h = b["hash"]; wu = (h >> 4) % max(1, cw - 6) + 1; wv = (h >> 12) % max(1, cd - 6) + 1
        if wu <= cu < wu + 4 and wv <= cv < wv + 4 and not ((cu in (wu, wu + 3)) and (cv in (wv, wv + 3))):
            for k in range(3, 9): put(x, y + k, z, (100, 76, 50))


def render(path, yaw=0.62, scale=3):
    xs, ys, zs = np.nonzero(F)
    cols = V[xs, ys, zs].astype(float)
    # face shading by exposure: top brighter, sides by direction
    shade = np.where(np.concatenate([F[:, 1:, :], np.zeros((S, 1, S), bool)], 1)[xs, ys, zs], 0.78, 1.0)
    cols *= shade[:, None]
    ca, sa = math.cos(yaw), math.sin(yaw)
    rx = xs * ca - zs * sa
    rz = xs * sa + zs * ca
    sx = (rx * 1.0) * scale
    sy = (rz * 0.5 - ys * 1.0) * scale
    depth = rz + ys * 0.001
    sx -= sx.min() - 10; sy -= sy.min() - 10
    Wd, Hd = int(sx.max() + 20 + scale), int(sy.max() + 20 + scale * 2)
    img = np.zeros((Hd, Wd, 3), np.uint8); img[:] = (150, 190, 225)
    zb = np.full((Hd, Wd), -1e9)
    P_x, P_y, P_d, P_c = [], [], [], []
    for oy in range(int(scale * 1.5)):
        for ox in range(scale):
            P_x.append((sx + ox).astype(np.int32)); P_y.append((sy + oy).astype(np.int32)); P_d.append(depth)
            P_c.append(cols * (0.82 if oy >= scale else 1.0))
    px = np.concatenate(P_x); py = np.concatenate(P_y); dp = np.concatenate(P_d); cc = np.concatenate(P_c)
    order = np.argsort(dp, kind="stable")
    img[py[order], px[order]] = cc[order].astype(np.uint8)
    Image.fromarray(img).save(path)


if __name__ == "__main__":
    seed = int(sys.argv[1]) if len(sys.argv) > 1 else 7
    gen(seed)
    render("/tmp/city_iso.png")
    # top-down map
    top = np.zeros((S, S, 3), np.uint8)
    hm = np.zeros((S, S))
    for y in range(V.shape[1]):
        m = F[:, y, :]
        top[m] = V[:, y, :][m]; hm[m] = y
    shade = 0.75 + 0.25 * np.clip(hm / 120, 0, 1)
    Image.fromarray((top * shade[..., None]).astype(np.uint8).transpose(1, 0, 2)).resize((S * 3, S * 3), Image.NEAREST).save("/tmp/city_top.png")
    print("ok")
