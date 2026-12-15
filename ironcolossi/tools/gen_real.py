"""Realistic kaiju pipeline.

1. Sculpt: organic shapes are approximated with many rotated, tapered boxes (tubes for limbs, necks and tails,
   stacked slabs for rounded bodies, bent cones for horns, claws, teeth and spines).
2. Shade: every texel is painted from its real 3D position on the model ("solid texturing"), so skin, scale and
   vein patterns run continuously across all the boxes instead of being tiled. Ambient occlusion comes from a
   voxelised copy of the model; glowing parts go into the _glowmask texture.
3. Preview: a small software rasteriser that uses GeckoLib's own vertex/UV rules, to check the result.

Conventions verified against GeckoLib 4 (1.20.1) source: GeckoLib mirrors X when loading, negates X and Y
rotations, keeps Z, and rotates cubes as Rz * Ry * Rx about the (mirrored) pivot.
"""
import json, math, os
import numpy as np
from PIL import Image

from gen_core import ASSETS, hexc

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")


# =============================================================================== geometry
def rot_matrix(rot):
    """Internal-space rotation matrix for a JSON rotation [rx, ry, rz] in degrees."""
    tx, ty, tz = math.radians(-rot[0]), math.radians(-rot[1]), math.radians(rot[2])
    cx, sx, cy, sy, cz, sz = math.cos(tx), math.sin(tx), math.cos(ty), math.sin(ty), math.cos(tz), math.sin(tz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def euler_from_internal(M):
    """JSON [rx, ry, rz] for an internal rotation matrix M = Rz(tz) Ry(ty) Rx(tx)."""
    ty = math.asin(max(-1.0, min(1.0, -M[2, 0])))
    tx = math.atan2(M[2, 1], M[2, 2])
    tz = math.atan2(M[1, 0], M[0, 0])
    return [-math.degrees(tx), -math.degrees(ty), math.degrees(tz)]


def orient(d_json, spin=0.0):
    """JSON rotation that points a box's local +Y along d_json, spun `spin` degrees about that axis."""
    d = np.array(d_json, float)
    d /= np.linalg.norm(d)
    rx = -math.degrees(math.asin(max(-1.0, min(1.0, d[2]))))
    rz = math.degrees(math.atan2(d[0], d[1]))
    M = rot_matrix([rx, 0, rz])
    if spin:
        c, s_ = math.cos(math.radians(spin)), math.sin(math.radians(spin))
        M = M @ np.array([[c, 0, s_], [0, 1, 0], [-s_, 0, c]])
    return euler_from_internal(M)


def to_internal(p):
    return np.array([-p[0], p[1], p[2]], dtype=np.float64)


class Sculpt:
    def __init__(self):
        self.bones = []
        self.by_name = {}

    def bone(self, name, parent, pivot):
        b = {"name": name, "parent": parent, "pivot": list(map(float, pivot)), "cubes": []}
        self.bones.append(b)
        self.by_name[name] = b
        return name

    def box(self, bone, center, size, mat, rot=None, pivot=None):
        c = {"origin": [center[0] - size[0] / 2, center[1] - size[1] / 2, center[2] - size[2] / 2],
             "size": [max(0.2, s) for s in size], "mat": mat}
        if rot is not None and any(abs(r) > 1e-4 for r in rot):
            c["rotation"] = [float(r) for r in rot]
            c["pivot"] = list(map(float, pivot if pivot is not None else center))
        self.by_name[bone]["cubes"].append(c)
        return c

    def seg(self, bone, p0, p1, r, mat, overlap=None, flat=1.0, octa=True, spin=0.0, bands=2):
        """Prism from p0 to p1, half-width r (flat squashes the cross-section). octa adds a second box spun 45 degrees
        about the axis, giving an octagonal cross-section that reads round instead of square."""
        p0, p1 = np.array(p0, float), np.array(p1, float)
        d = p1 - p0
        L = float(np.linalg.norm(d))
        if L < 1e-6:
            return
        if overlap is None:
            overlap = min(r * 0.45, L * 0.3)
        if octa and bands == 4:
            # a true octagonal prism: the union of four bands (2r long, one octagon side wide) at 45 degree steps
            side = 2 * r * math.tan(math.radians(22.5))
            for k, sp in enumerate((spin, spin + 45.0, spin + 90.0, spin + 135.0)):
                fl = flat if k % 2 == 0 else (1 + flat) / 2
                c = {"origin": [p0[0] - r, p0[1] - overlap, p0[2] - side / 2 * fl], "size": [2 * r, L + 2 * overlap, max(0.2, side * fl)],
                     "mat": mat, "pivot": [float(p0[0]), float(p0[1]), float(p0[2])], "rotation": orient(d, sp),
                     "axis": (p0.tolist(), p1.tolist()), "dup": k > 0}
                if all(abs(v) < 1e-4 for v in c["rotation"]):
                    del c["rotation"], c["pivot"]
                self.by_name[bone]["cubes"].append(c)
            return
        spins = [spin, spin + 45.0] if octa else [spin]
        for k, sp in enumerate(spins):
            rr = r if k == 0 else r * 0.97
            fl = flat if k == 0 else (1 + flat) / 2 * 0.98
            rw = rr if k == 0 else rr * math.sqrt(fl)
            rd = rr * flat if k == 0 else rr * math.sqrt(fl)
            c = {"origin": [p0[0] - rw, p0[1] - overlap, p0[2] - rd], "size": [2 * rw, L + 2 * overlap, 2 * rd],
                 "mat": mat, "pivot": [float(p0[0]), float(p0[1]), float(p0[2])], "rotation": orient(d, sp),
                 "axis": (p0.tolist(), p1.tolist()), "dup": k > 0}
            if all(abs(v) < 1e-4 for v in c["rotation"]):
                del c["rotation"], c["pivot"]
            self.by_name[bone]["cubes"].append(c)

    def tube(self, bone, pts, radii, mat, sub=1, flat=1.0, octa=True, joints=None):
        """Tapered chain of prisms through the points; radii is one value per point."""
        pts = [np.array(p, float) for p in pts]
        for i in range(len(pts) - 1):
            for k in range(sub):
                a = pts[i] + (pts[i + 1] - pts[i]) * (k / sub)
                b = pts[i] + (pts[i + 1] - pts[i]) * ((k + 1) / sub)
                r = radii[i] + (radii[i + 1] - radii[i]) * ((k + 0.5) / sub)
                self.seg(bone, a, b, r, mat, flat=flat, octa=octa)

    def spike(self, bone, base, direction, length, r, mat, bend=(0, 0, 0), segs=3, tip=0.15):
        """A tapered cone (horn, claw, tooth, spine) that can curve by `bend` over its length."""
        d = np.array(direction, float)
        d /= np.linalg.norm(d)
        bend = np.array(bend, float)
        pts, radii = [np.array(base, float)], [r]
        for i in range(1, segs + 1):
            t = i / segs
            pts.append(np.array(base, float) + d * length * t + bend * t * t)
            radii.append(max(r * tip, r * (1 - t * (1 - tip))))
        if r >= 1.0:
            self.tube(bone, pts, radii, mat, octa=True)
        else:
            for i in range(segs):
                self.seg(bone, pts[i], pts[i + 1], (radii[i] + radii[i + 1]) / 2, mat, octa=False, spin=45.0)

    def blob(self, bone, center, radii, mat, n=5, rot=None, axis=None):
        """Rounded ellipsoid mass: a lathe of octagonal prisms along its longest axis (or `axis`), whose radius
        follows the ellipse profile. `rot` tilts the whole mass ([rx, ry, rz] degrees, JSON convention)."""
        c = np.array(center, float)
        ax = int(np.argmax(radii)) if axis is None else axis
        R = rot_matrix(rot) if rot is not None else np.eye(3)
        e = np.zeros(3); e[ax] = 1.0
        # rotate the axis direction in internal space, convert back to JSON
        dir_int = R @ np.array([-e[0], e[1], e[2]])
        dir_json = np.array([-dir_int[0], dir_int[1], dir_int[2]])
        others = [radii[i] for i in range(3) if i != ax]
        half = radii[ax]
        rw, rd = others[0], others[1]
        flat = rd / rw
        ts = np.linspace(-1, 1, n + 1)
        prof = lambda t: math.sqrt(max(0.0, 1 - t * t))
        start = len(self.by_name[bone]["cubes"])
        for i in range(n):
            t0, t1 = ts[i], ts[i + 1]
            tm = (t0 + t1) / 2
            k = max(0.25, prof(tm) * 1.04) if abs(tm) < 0.999 else 0.25
            p0 = c + dir_json * half * t0 * 0.98
            p1 = c + dir_json * half * t1 * 0.98
            self.seg(bone, p0, p1, rw * k, mat, flat=flat, overlap=min(rw * k * 0.3, half * 0.15))
        for cb in self.by_name[bone]["cubes"][start:]:
            cb.pop("axis", None)
            cb["ell"] = (list(map(float, center)), list(map(float, radii)), list(rot) if rot is not None else [0, 0, 0])

    def mirror(self, names):
        """Copy left-side bones (names containing 'left') to the right side."""
        for name in names:
            b = self.by_name[name]
            nb = {"name": name.replace("left", "right"), "parent": b["parent"].replace("left", "right") if b["parent"] else None,
                  "pivot": [-b["pivot"][0], b["pivot"][1], b["pivot"][2]], "cubes": []}
            for c in b["cubes"]:
                m = {"origin": [-(c["origin"][0] + c["size"][0]), c["origin"][1], c["origin"][2]], "size": list(c["size"]), "mat": c["mat"]}
                if "rotation" in c:
                    m["rotation"] = [c["rotation"][0], -c["rotation"][1], -c["rotation"][2]]
                    m["pivot"] = [-c["pivot"][0], c["pivot"][1], c["pivot"][2]]
                if "axis" in c:
                    a, b = c["axis"]
                    m["axis"] = ([-a[0], a[1], a[2]], [-b[0], b[1], b[2]])
                if "ell" in c:
                    cc, rr, ro = c["ell"]
                    m["ell"] = ([-cc[0], cc[1], cc[2]], rr, [ro[0], -ro[1], -ro[2]])
                nb["cubes"].append(m)
            self.bones.append(nb)
            self.by_name[nb["name"]] = nb


def smooth_normals(c, P, Nf):
    """Normals of the smooth surface a cube approximates (limb axis or ellipsoid), blended with the face normal."""
    if "axis" in c:
        a, b = to_internal(c["axis"][0]), to_internal(c["axis"][1])
        u = b - a
        L = np.linalg.norm(u)
        u /= L
        v = P - a
        t = np.clip(v @ u, 0, L)
        n = v - t[:, None] * u
        ln = np.linalg.norm(n, axis=1, keepdims=True)
        n = np.where(ln > 1e-6, n / np.maximum(ln, 1e-6), Nf)
        # near the ends, tilt toward the axis direction
        endb = np.clip((v @ u - L) / 2.0, 0, 1)[:, None] - np.clip(-(v @ u) / 2.0, 0, 1)[:, None]
        n = n + endb * u
    elif "ell" in c:
        cc, rr, ro = c["ell"]
        R = rot_matrix(ro)
        q = (P - to_internal(cc)) @ R
        n = (q / np.array(rr, float) ** 2) @ R.T
    else:
        return Nf
    n = 0.8 * n / np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-6) + 0.2 * Nf
    return n / np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-6)


def cube_frame(c):
    """Internal-space corner min, max, rotation matrix and pivot for a cube."""
    o, s = c["origin"], c["size"]
    x0 = -(o[0] + s[0])
    mn = np.array([x0, o[1], o[2]])
    mx = mn + np.array(s)
    R = rot_matrix(c["rotation"]) if "rotation" in c else np.eye(3)
    piv = to_internal(c["pivot"]) if "pivot" in c else np.zeros(3)
    return mn, mx, R, piv


def corners(c):
    mn, mx, R, piv = cube_frame(c)
    pts = np.array([[x, y, z] for x in (mn[0], mx[0]) for y in (mn[1], mx[1]) for z in (mn[2], mx[2])])
    return (pts - piv) @ R.T + piv


# face -> (normal, function(uf, vf, mn, mx) -> point), straight from GeckoLib's vertex/UV order
FACES = {
    "west":  (np.array([-1, 0, 0]), lambda u, v, a, b: np.stack([np.full_like(u, a[0]), b[1] - v * (b[1] - a[1]), a[2] + u * (b[2] - a[2])], -1)),
    "east":  (np.array([1, 0, 0]),  lambda u, v, a, b: np.stack([np.full_like(u, b[0]), b[1] - v * (b[1] - a[1]), b[2] - u * (b[2] - a[2])], -1)),
    "north": (np.array([0, 0, -1]), lambda u, v, a, b: np.stack([b[0] - u * (b[0] - a[0]), b[1] - v * (b[1] - a[1]), np.full_like(u, a[2])], -1)),
    "south": (np.array([0, 0, 1]),  lambda u, v, a, b: np.stack([a[0] + u * (b[0] - a[0]), b[1] - v * (b[1] - a[1]), np.full_like(u, b[2])], -1)),
    "up":    (np.array([0, 1, 0]),  lambda u, v, a, b: np.stack([b[0] - u * (b[0] - a[0]), np.full_like(u, b[1]), b[2] - v * (b[2] - a[2])], -1)),
    "down":  (np.array([0, -1, 0]), lambda u, v, a, b: np.stack([b[0] - u * (b[0] - a[0]), np.full_like(u, a[1]), a[2] + v * (b[2] - a[2])], -1)),
}


def face_extent(face, s):
    sx, sy, sz = s
    return {"west": (sz, sy), "east": (sz, sy), "north": (sx, sy), "south": (sx, sy), "up": (sx, sz), "down": (sx, sz)}[face]


# =============================================================================== noise
def _hash(ix, iy, iz, seed=0):
    h = (ix.astype(np.int64) * 374761393 + iy.astype(np.int64) * 668265263 + iz.astype(np.int64) * 2147483647 + seed * 974634) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    h = h ^ (h >> 16)
    return (h & 0xFFFFFF).astype(np.float32) / float(0xFFFFFF)


def value_noise(P, seed=0):
    f = np.floor(P)
    t = P - f
    t = t * t * (3 - 2 * t)
    i = f.astype(np.int64)
    out = 0
    for dx in (0, 1):
        wx = t[:, 0] if dx else 1 - t[:, 0]
        for dy in (0, 1):
            wy = t[:, 1] if dy else 1 - t[:, 1]
            for dz in (0, 1):
                wz = t[:, 2] if dz else 1 - t[:, 2]
                out = out + wx * wy * wz * _hash(i[:, 0] + dx, i[:, 1] + dy, i[:, 2] + dz, seed)
    return out


def fbm(P, octaves=4, seed=0, lac=2.0, gain=0.5):
    amp, tot, norm = 1.0, 0.0, 0.0
    for o in range(octaves):
        tot = tot + amp * value_noise(P * (lac ** o), seed + o * 17)
        norm += amp
        amp *= gain
    return tot / norm


def voronoi(P, seed=0):
    """F1, F2 distances and a per-cell random id for 3D cellular noise."""
    f = np.floor(P).astype(np.int64)
    F1 = np.full(len(P), 9.0, np.float32)
    F2 = np.full(len(P), 9.0, np.float32)
    cid = np.zeros(len(P), np.float32)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                cx, cy, cz = f[:, 0] + dx, f[:, 1] + dy, f[:, 2] + dz
                fx = cx + _hash(cx, cy, cz, seed)
                fy = cy + _hash(cx, cy, cz, seed + 1)
                fz = cz + _hash(cx, cy, cz, seed + 2)
                d = np.sqrt((P[:, 0] - fx) ** 2 + (P[:, 1] - fy) ** 2 + (P[:, 2] - fz) ** 2).astype(np.float32)
                closer = d < F1
                F2 = np.where(closer, F1, np.minimum(F2, d))
                cid = np.where(closer, _hash(cx, cy, cz, seed + 3), cid)
                F1 = np.where(closer, d, F1)
    return F1, F2, cid


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def lerp(a, b, t):
    return a + (b - a) * t[:, None]


# =============================================================================== materials
def shade(mat, P, N, U, V, pal, ao):
    """Returns (rgb float n x 3, glow bool n). P/N in internal model space (model pixels)."""
    n = len(P)
    C = lambda k: hexc(pal[k])
    glow = np.zeros(n, bool)
    up = N[:, 1]
    ventral = smooth(0.35, 0.95, -up) * 0.75
    big = fbm(P / 14.0, 3, 1)
    fine = value_noise(P * 1.7, 5)
    if mat in ("hide", "scale", "skin"):
        top, bot = C("hide"), C("belly")
        col = lerp(np.tile(top, (n, 1)), np.tile(bot, (n, 1)), np.clip(ventral * 0.9 + (big - 0.5) * 0.3, 0, 1))
        stripes = np.sin(P[:, 2] * 0.35 + big * 6.0)
        col *= (1 - 0.12 * smooth(0.55, 0.95, stripes) * (1 - ventral))[:, None]
        cell = 0.7 if mat == "scale" else 0.5
        F1, F2, cid = voronoi(P * cell, 7 if mat == "scale" else 11)
        edge = smooth(0.0, 0.2 if mat == "scale" else 0.12, F2 - F1)
        col *= (0.62 + 0.38 * edge)[:, None]
        col *= (0.93 + 0.14 * cid)[:, None]
        if mat == "scale":
            col += (np.tile(C("scale"), (n, 1)) - col) * 0.45
            col *= (1 + 0.18 * smooth(0.25, 0.0, F1) * (up > -0.2))[:, None]
        col *= (0.88 + 0.24 * big)[:, None] * (0.95 + 0.1 * fine)[:, None]
        # wet sheen on upward-facing skin
        sheen = smooth(0.72, 0.95, value_noise(P * 0.9, 13)) * np.clip(up, 0, 1)
        col += (np.array([235, 245, 240]) - col) * (0.18 * sheen)[:, None]
        if pal.get("veins"):
            vn = fbm(P / 6.0, 3, 21)
            region = fbm(P / 22.0, 2, 23)
            vein = (np.abs(vn - 0.5) < 0.007) & (region > 0.64) & (ventral < 0.4)
            halo = (np.abs(vn - 0.5) < 0.03) & (region > 0.6) & (ventral < 0.4)
            col[halo] = col[halo] * 0.75 + C("glow") * 0.12
            col[vein] = C("glow") * 0.9
            glow |= vein
    elif mat in ("bone", "horn"):
        base = C("bone")
        streak = value_noise(P * np.array([0.3, 2.5, 0.3]), 31)
        col = np.tile(base, (n, 1)) * (0.8 + 0.25 * streak)[:, None] * (0.9 + 0.15 * big)[:, None]
        F1, F2, _ = voronoi(P * 0.6, 33)
        col *= (0.8 + 0.2 * smooth(0.0, 0.05, F2 - F1))[:, None]
        if mat == "horn":
            col = lerp(col, np.tile(C("dark"), (n, 1)), np.clip(big * 0.5, 0, 0.5))
    elif mat in ("claw", "teeth"):
        base = C("teeth") if mat == "teeth" else C("bone")
        col = np.tile(base, (n, 1)) * (0.85 + 0.2 * fine)[:, None]
        if mat == "claw":
            col = lerp(col, np.tile(C("dark"), (n, 1)), np.clip(0.55 + 0.4 * (big - 0.5), 0, 1))
        col *= (1 + 0.25 * (value_noise(P * 4, 41) > 0.85))[:, None]
    elif mat == "crystal":
        F1, F2, cid = voronoi(P * 0.5, 51)
        col = np.tile(C("glow"), (n, 1)) * (0.65 + 0.35 * cid)[:, None] * (0.85 + 0.4 * smooth(0.12, 0.0, F2 - F1))[:, None]
        col = np.minimum(col * (0.9 + 0.3 * fine)[:, None], 255)
        glow[:] = True
    elif mat in ("flesh", "mouth"):
        col = np.tile(C("flesh"), (n, 1)) * (0.75 + 0.45 * big)[:, None]
        vn = fbm(P / 2.5, 3, 61)
        col[np.abs(vn - 0.5) < 0.03] *= 0.6
        col *= (1 + 0.35 * (value_noise(P * 3, 63) > 0.82))[:, None]
    elif mat in ("membrane", "fin"):
        col = np.tile(C("membrane"), (n, 1)) * (0.8 + 0.35 * big)[:, None]
        F1, F2, _ = voronoi(P * 0.35, 71)
        vein = (F2 - F1) < 0.07
        if pal.get("glow_membrane"):
            col[vein] = C("glow") * 0.95
            glow |= vein
        else:
            col[vein] *= 0.6
        col *= (0.92 + 0.12 * np.sin(P[:, 0] * 0.8 + P[:, 2] * 0.8))[:, None]
    elif mat == "eye":
        col = np.tile(C("eye"), (n, 1)) * (0.9 + 0.2 * fine)[:, None]
        pupil = np.abs(U - 0.5) < 0.12
        col[pupil] = C("dark")
        glow = ~pupil
    elif mat in ("rock", "shell"):
        col = np.tile(C(mat), (n, 1)) * (0.75 + 0.45 * big)[:, None] * (0.9 + 0.2 * fine)[:, None]
        F1, F2, cid = voronoi(P * (0.35 if mat == "rock" else 0.5), 81)
        crack = smooth(0.06, 0.0, F2 - F1)
        col *= (1 - 0.55 * crack)[:, None] * (0.9 + 0.2 * cid)[:, None]
        if mat == "shell":
            strata = np.sin(P[:, 1] * 1.3 + big * 5)
            col *= (0.9 + 0.12 * strata)[:, None]
        col *= (1 + 0.1 * np.clip(up, 0, 1))[:, None]
    elif mat == "magma":
        F1, F2, cid = voronoi(P * 0.14, 91)
        g1, g2, _ = voronoi(P * 0.45, 93)
        hot = fbm(P / 18.0, 3, 95)                           # where the crust is thin
        e = F2 - F1
        crack = (e < 0.035 + 0.03 * smooth(0.5, 0.8, hot)) | ((g2 - g1 < 0.025) & (hot > 0.62))
        col = np.tile(C("rock"), (n, 1)) * (0.75 + 0.45 * big)[:, None] * (0.85 + 0.3 * cid)[:, None]
        col *= (0.75 + 0.25 * smooth(0.0, 0.08, g2 - g1))[:, None]          # small fractures in the crust
        heat = (smooth(0.22, 0.0, e) * (0.4 + 0.6 * smooth(0.45, 0.75, hot)))[:, None]
        col = col * (1 - heat * 0.35) + np.array([150, 40, 10]) * heat * 0.45
        col[crack] = np.minimum(C("glow") * (0.85 + 0.45 * fine[crack])[:, None], 255)
        col *= (1 + 0.12 * np.clip(up, 0, 1))[:, None]
        glow |= crack
    elif mat == "chitin":
        F1, F2, cid = voronoi(P * 0.22, 103)
        col = np.tile(C("hide"), (n, 1)) * (0.8 + 0.35 * big)[:, None] * (0.85 + 0.3 * cid)[:, None]
        seam = smooth(0.05, 0.0, F2 - F1)
        col *= (1 - 0.6 * seam)[:, None]
        mark = smooth(0.55, 0.62, fbm(P * np.array([0.12, 0.35, 0.12]), 2, 105)) * (1 - ventral)
        col = lerp(col, np.tile(C("belly"), (n, 1)), mark * 0.8)
        pits = value_noise(P * 2.2, 107) > 0.86
        col[pits] *= 0.6
        sheen = smooth(0.35, 0.95, N @ np.array([0.35, 0.8, -0.45])) * (0.6 + 0.4 * fine)
        col += (np.array([210, 200, 235]) - col) * (0.32 * sheen)[:, None]
    elif mat == "eggs":
        F1, F2, cid = voronoi(P * 0.7, 113)
        inner = smooth(0.55, 0.15, F1)
        col = np.tile(C("membrane"), (n, 1)) * 0.7
        col = lerp(col, np.tile(C("glow"), (n, 1)) * (0.55 + 0.45 * cid)[:, None], inner)
        shell = (F2 - F1) < 0.08
        col[shell] = C("dark") * 1.5
        glow |= (inner > 0.35) & ~shell
    elif mat == "lamp":
        F1, _, _ = voronoi(P * 0.9, 111)
        col = np.tile(C("glow"), (n, 1)) * (1.15 - 0.4 * np.clip(F1, 0, 1))[:, None]
        glow[:] = True
    elif mat == "dark":
        col = np.tile(C("dark"), (n, 1)) * (0.8 + 0.4 * fine)[:, None]
    else:
        raise ValueError(mat)
    if mat not in ("crystal", "lamp", "eye", "eggs"):
        key = np.clip(N @ np.array([0.25, 0.85, -0.45]) / 0.98, 0, 1)
        rim = np.clip(1 - np.abs(N[:, 1]), 0, 1) ** 3
        col *= (0.78 + 0.32 * key + 0.06 * rim)[:, None]
        col *= (0.45 + 0.55 * ao)[:, None]
    return np.clip(col, 0, 255), glow


# =============================================================================== occupancy (ambient occlusion)
class Occupancy:
    def __init__(self, cubes, res=1.0):
        allc = np.concatenate([corners(c) for c in cubes])
        self.lo = allc.min(0) - 6
        hi = allc.max(0) + 6
        self.res = res
        self.shape = np.ceil((hi - self.lo) / res).astype(int) + 1
        self.grid = np.zeros(self.shape, bool)
        for c in cubes:
            mn, mx, R, piv = cube_frame(c)
            steps = [np.arange(mn[i] + 0.25, mx[i], 0.5) if mx[i] - mn[i] > 0.5 else np.array([(mn[i] + mx[i]) / 2]) for i in range(3)]
            g = np.stack(np.meshgrid(*steps, indexing="ij"), -1).reshape(-1, 3)
            g = (g - piv) @ R.T + piv
            idx = np.floor((g - self.lo) / res).astype(int)
            idx = np.clip(idx, 0, self.shape - 1)
            self.grid[idx[:, 0], idx[:, 1], idx[:, 2]] = True

    def occupied(self, P):
        idx = np.floor((P - self.lo) / self.res).astype(int)
        inside = np.all((idx >= 0) & (idx < self.shape), axis=1)
        out = np.zeros(len(P), bool)
        i = idx[inside]
        out[inside] = self.grid[i[:, 0], i[:, 1], i[:, 2]]
        return out

    def ao(self, P, N):
        rng = np.random.default_rng(5)
        dirs = rng.normal(size=(10, 3))
        dirs /= np.linalg.norm(dirs, axis=1, keepdims=True)
        occ = np.zeros(len(P), np.float32)
        cnt = 0
        for d in dirs:
            dd = np.where((N @ d)[:, None] < 0, -d, d)          # flip into the hemisphere around the normal
            for dist in (1.6, 3.5, 6.0):
                occ += self.occupied(P + N * 0.6 + dd * dist) * (1.0 if dist < 4 else 0.6)
                cnt += 1 if dist < 4 else 0.6
        return np.clip(1 - 1.4 * occ / cnt, 0, 1)


# =============================================================================== build
def _pack(cubes, D, max_w):
    regions = []
    for ci, c in enumerate(cubes):
        for f in FACES:
            w, h = face_extent(f, c["size"])
            regions.append((max(1, int(math.ceil(w * D))), max(1, int(math.ceil(h * D))), ci, f))
    regions.sort(key=lambda r: (-r[1], -r[0]))
    x = y = shelf = 0
    pos = {}
    for w, h, ci, f in regions:
        if x + w + 1 > max_w:
            x, y, shelf = 0, y + shelf + 1, 0
        pos[(ci, f)] = (x, y, w, h)
        x += w + 1
        shelf = max(shelf, h)
    th = 16
    while th < y + shelf + 1: th *= 2
    return pos, th


def build_real(name, sc, pal, max_texels=2_400_000, max_w=2048, min_density=3.4, stages=None, shader=None, overlays=None):
    """shader: optional fn(mat, P, N, U, V, FW, FH, CI, pal, ao) -> (rgb, glow); FW/FH are the face size in model px
    and CI the cube index, so hard-surface skins can lay out panel lines and worn edges per face.
    stages: optional fn(mat, P, N, ao, col, glow, pal) -> list of RGBA arrays (one per extra texture variant),
    written as <name>_carcass1.png ... at half resolution (used for the kaiju corpse decay stages)."""
    bones = sc.bones
    cubes = [c for b in bones for c in b["cubes"]]
    area = sum(face_extent(f, c["size"])[0] * face_extent(f, c["size"])[1] for c in cubes for f in FACES)
    D = max(2.0, min(8.0, math.sqrt(max_texels / max(area, 1)) * 0.82))
    if D < min_density:                       # big creature: allow a 2048x2048 atlas rather than blurrier skin
        D = min(min_density, math.sqrt(3_900_000 / max(area, 1)) * 0.82)
    tw = 64
    while tw < min(max_w, math.sqrt(area * D * D) * 1.25): tw *= 2
    pos, th = _pack(cubes, D, tw)
    if th > 2048:
        while th > 2048:
            D *= 0.95
            pos, th = _pack(cubes, D, tw)
    elif th > tw // 2 and tw >= 1024:          # prefer a squarer, smaller atlas if a slightly lower density fits
        for k in (0.97, 0.94, 0.91, 0.88):
            p2, t2 = _pack(cubes, D * k, tw)
            if t2 < th:
                pos, th, D = p2, t2, D * k
                break
    rgb = np.zeros((th, tw, 3), np.float32)
    glow = np.zeros((th, tw), bool)
    occ = Occupancy(cubes)
    # gather every texel of every face, then shade per material in big batches
    batches = {}
    for ci, c in enumerate(cubes):
        mn, mx, R, piv = cube_frame(c)
        for f, (nrm, fn) in FACES.items():
            px, py, w, h = pos[(ci, f)]
            jj, ii = np.mgrid[0:h, 0:w]
            u = (ii.ravel() + 0.5) / w
            v = (jj.ravel() + 0.5) / h
            P = fn(u, v, mn, mx)
            P = (P - piv) @ R.T + piv
            N = smooth_normals(c, P, np.tile(R @ nrm, (len(u), 1)))
            b = batches.setdefault(c["mat"], {"P": [], "N": [], "U": [], "V": [], "X": [], "Y": [], "FW": [], "FH": [], "CI": []})
            b["P"].append(P); b["N"].append(N); b["U"].append(u); b["V"].append(v)
            fw_px, fh_px = face_extent(f, c["size"])
            b["FW"].append(np.full(len(u), fw_px)); b["FH"].append(np.full(len(u), fh_px)); b["CI"].append(np.full(len(u), ci))
            b["X"].append(px + ii.ravel()); b["Y"].append(py + jj.ravel())
    variants = None
    overlay_imgs = None
    for mat, b in batches.items():
        P = np.concatenate(b["P"]); N = np.concatenate(b["N"])
        ao = occ.ao(P, N)
        if shader is not None:
            col, gl = shader(mat, P, N, np.concatenate(b["U"]), np.concatenate(b["V"]), np.concatenate(b["FW"]),
                             np.concatenate(b["FH"]), np.concatenate(b["CI"]), pal, ao)
        else:
            col, gl = shade(mat, P, N, np.concatenate(b["U"]), np.concatenate(b["V"]), pal, ao)
        X = np.concatenate(b["X"]); Y = np.concatenate(b["Y"])
        rgb[Y, X] = col
        glow[Y, X] = gl
        if overlays is not None:
            ov = overlays(mat, P, N, ao, col, gl, pal, CI=np.concatenate(b["CI"])) if getattr(overlays, "wants_ci", False) \
                else overlays(mat, P, N, ao, col, gl, pal)
            if overlay_imgs is None:
                overlay_imgs = [np.zeros((th, tw, 4), np.uint8) for _ in ov]
            for v, o in zip(overlay_imgs, ov):
                v[Y, X] = np.clip(o, 0, 255).astype(np.uint8)
        if stages is not None:
            outs = stages(mat, P, N, ao, col, gl, pal)
            if variants is None:
                variants = [np.zeros((th, tw, 4), np.float32) for _ in outs]
            for v, o in zip(variants, outs):
                v[Y, X] = o
    # bleed colours one texel into the padding to avoid dark seams
    filled = np.zeros((th, tw), bool)
    for (ci, f), (px, py, w, h) in pos.items():
        filled[py:py + h, px:px + w] = True
    for _ in range(1):
        for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):
            src = np.roll(np.roll(filled, dy, 0), dx, 1)
            take = src & ~filled
            rgb[take] = np.roll(np.roll(rgb, dy, 0), dx, 1)[take]
    rgb8 = rgb.clip(0, 255).astype(np.uint8)
    alpha = np.full((th, tw), 255, np.uint8)
    for d in ("geo/entity", "textures/entity", "collision"):
        os.makedirs(f"{ASSETS}/{d}", exist_ok=True)
    Image.fromarray(np.dstack([rgb8, alpha])).save(f"{ASSETS}/textures/entity/{name}.png")
    gl = np.dstack([rgb8, (glow * 255).astype(np.uint8)])
    gl[~glow] = 0
    Image.fromarray(gl).save(f"{ASSETS}/textures/entity/{name}_glowmask.png")
    if overlay_imgs is not None:
        for i, v in enumerate(overlay_imgs, 1):
            v[v[..., 3] < 128] = 0
            Image.fromarray(v).save(f"{ASSETS}/textures/entity/{name}_damage{i}.png", optimize=False, compress_level=9)
    if variants is not None:
        for i, v in enumerate(variants, 1):
            for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):     # bleed into padding like the base texture
                src = np.roll(np.roll(filled, dy, 0), dx, 1)
                take = src & ~filled
                v[take] = np.roll(np.roll(v, dy, 0), dx, 1)[take]
            Image.fromarray(half_cutout(v)).save(f"{ASSETS}/textures/entity/{name}_carcass{i}.png")
    # geometry json
    out_bones = []
    for b in bones:
        jb = {"name": b["name"], "pivot": [round(v, 4) for v in b["pivot"]]}
        if b["parent"]: jb["parent"] = b["parent"]
        cl = []
        for c in b["cubes"]:
            ci = cubes.index(c)
            jc = {"origin": [round(v, 4) for v in c["origin"]], "size": [round(v, 4) for v in c["size"]],
                  "uv": {f: {"uv": [pos[(ci, f)][0], pos[(ci, f)][1]], "uv_size": [pos[(ci, f)][2], pos[(ci, f)][3]]} for f in FACES}}
            if "rotation" in c:
                jc["rotation"] = [round(v, 4) for v in c["rotation"]]
                jc["pivot"] = [round(v, 4) for v in c["pivot"]]
            cl.append(jc)
        if cl: jb["cubes"] = cl
        out_bones.append(jb)
    allc = np.concatenate([corners(c) for c in cubes])
    lo, hi = allc.min(0), allc.max(0)
    desc = {"identifier": "geometry." + name, "texture_width": tw, "texture_height": th,
            "visible_bounds_width": float(max(hi[0] - lo[0], hi[2] - lo[2]) / 16 * 1.2 + 2),
            "visible_bounds_height": float((hi[1] - lo[1]) / 16 * 1.2 + 2), "visible_bounds_offset": [0, float((hi[1] + lo[1]) / 32), 0]}
    with open(f"{ASSETS}/geo/entity/{name}.geo.json", "w") as fh:
        json.dump({"format_version": "1.12.0", "minecraft:geometry": [{"description": desc, "bones": out_bones}]}, fh)
    # collision: JSON-space bounding boxes of the bigger pieces
    boxes = []
    for c in cubes:
        if c.get("dup") or c["mat"] in ("crystal", "teeth", "eye", "lamp") or c["size"][0] * c["size"][1] * c["size"][2] < 90: continue
        cc = corners(c)
        a, b2 = cc.min(0), cc.max(0)
        boxes.append([round(float(-b2[0]), 3), round(float(a[1]), 3), round(float(a[2]), 3),
                      round(float(b2[0] - a[0]), 3), round(float(b2[1] - a[1]), 3), round(float(b2[2] - a[2]), 3)])
    with open(f"{ASSETS}/collision/{name}.json", "w") as fh:
        json.dump({"boxes": boxes}, fh)
    preview_real(name, cubes, pos, rgb8, glow)
    print(f"{name}: {len(cubes)} cubes, {D:.1f} texels/px, texture {tw}x{th}, {len(boxes)} collision boxes, height {hi[1]:.0f}px")
    return bones


def half_cutout(v):
    """Halve an RGBA float texture: colour = mean of opaque texels, alpha = opaque if at least 2 of 4 are."""
    h, w = v.shape[0] // 2, v.shape[1] // 2
    q = v[:h * 2, :w * 2].reshape(h, 2, w, 2, 4)
    a = (q[..., 3] > 127).astype(np.float32)
    n = a.sum((1, 3))
    rgb = (q[..., :3] * a[..., None]).sum((1, 3)) / np.maximum(n, 1)[..., None]
    rgb_all = q[..., :3].mean((1, 3))
    rgb = np.where((n > 0)[..., None], rgb, rgb_all)
    alpha = np.where(n >= 2, 255, 0)
    return np.dstack([rgb, alpha]).clip(0, 255).astype(np.uint8)


# =============================================================================== preview rasteriser (GeckoLib vertex/UV rules)
QUADS = {  # vertex corner codes: (x: 0=min 1=max, y, z) in GeckoLib order, uv corner per vertex
    "west":  [(0, 1, 1), (0, 1, 0), (0, 0, 0), (0, 0, 1)],
    "east":  [(1, 1, 0), (1, 1, 1), (1, 0, 1), (1, 0, 0)],
    "north": [(0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)],
    "south": [(1, 1, 1), (0, 1, 1), (0, 0, 1), (1, 0, 1)],
    "up":    [(0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)],
    "down":  [(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)],
}
UVS = [(1, 0), (0, 0), (0, 1), (1, 1)]   # (u+uSize, v), (u, v), (u, v+vSize), (u+uSize, v+vSize)


def preview_real(name, cubes, pos, tex, glow, size=520, mats=None, out_path=None, views=None, alpha=None):
    """mats: optional 4x4 internal-space matrix per cube (posed bones); alpha: optional cut-out mask (h x w)."""
    views = views or [("front", 0, 10), ("three_quarter", 35, 12), ("side", 90, 8)]
    def posed(ci, P):
        if mats is None: return P
        return (np.c_[P, np.ones(len(P))] @ mats[ci].T)[:, :3]
    panels = []
    for vname, yaw, pitch in views:
        img = np.zeros((size, size, 3), np.float32)
        img[:] = (148, 182, 214)
        zbuf = np.full((size, size), np.inf)
        cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
        cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
        # model faces -Z; look at it from the front (camera on -Z side looking +Z), rotate by yaw around Y
        Ry = np.array([[cy, 0, -sy], [0, 1, 0], [sy, 0, cy]])
        Rp = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]])
        M = Rp @ Ry
        allp = np.concatenate([posed(ci, corners(c)) for ci, c in enumerate(cubes)]) @ M.T
        lo, hi = allp.min(0), allp.max(0)
        scale = (size - 20) / max(hi[0] - lo[0], hi[1] - lo[1])
        L0 = np.array([0.2, 1.0, -0.7]); L0 /= np.linalg.norm(L0)
        L1 = np.array([-0.2, 1.0, 0.7]); L1 /= np.linalg.norm(L1)
        for ci, c in enumerate(cubes):
            mn, mx, R, piv = cube_frame(c)
            for f, verts in QUADS.items():
                px, py, w, h = pos[(ci, f)]
                V3 = np.array([[(mx if cx else mn)[0], (mx if cyy else mn)[1], (mx if cz else mn)[2]] for cx, cyy, cz in verts])
                V3 = posed(ci, (V3 - piv) @ R.T + piv)
                Vc = V3 @ M.T
                nrm = np.cross(Vc[1] - Vc[0], Vc[2] - Vc[0])
                if np.linalg.norm(nrm) < 1e-9: continue
                nrm /= np.linalg.norm(nrm)
                nw = -(np.cross(V3[1] - V3[0], V3[2] - V3[0])); nw /= max(np.linalg.norm(nw), 1e-9)
                shade_k = min(1.0, 0.4 + 0.6 * (max(0.0, float(nw @ L0)) + max(0.0, float(nw @ L1))))
                sx = -(Vc[:, 0] - lo[0]) * scale + size - 10          # screen x (mirror so the model's left is on the right, as seen from the front)
                sy2 = (hi[1] - Vc[:, 1]) * scale + 10
                depth = Vc[:, 2]
                uvs = np.array([[px + uu * w, py + vv * h] for uu, vv in UVS])
                for tri in ((0, 1, 2), (0, 2, 3)):
                    xs, ys, ds, us = sx[list(tri)], sy2[list(tri)], depth[list(tri)], uvs[list(tri)]
                    x0, x1 = int(max(0, math.floor(xs.min()))), int(min(size - 1, math.ceil(xs.max())))
                    y0, y1 = int(max(0, math.floor(ys.min()))), int(min(size - 1, math.ceil(ys.max())))
                    if x1 < x0 or y1 < y0: continue
                    gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
                    den = (ys[1] - ys[2]) * (xs[0] - xs[2]) + (xs[2] - xs[1]) * (ys[0] - ys[2])
                    if abs(den) < 1e-9: continue
                    a = ((ys[1] - ys[2]) * (gx - xs[2]) + (xs[2] - xs[1]) * (gy - ys[2])) / den
                    b = ((ys[2] - ys[0]) * (gx - xs[2]) + (xs[0] - xs[2]) * (gy - ys[2])) / den
                    cc = 1 - a - b
                    m = (a >= 0) & (b >= 0) & (cc >= 0)
                    if not m.any(): continue
                    d = a * ds[0] + b * ds[1] + cc * ds[2]
                    yy, xx = np.nonzero(m)
                    Y, X = yy + y0, xx + x0
                    dz = d[m]
                    closer = dz < zbuf[Y, X]
                    if not closer.any(): continue
                    U = (a * us[0, 0] + b * us[1, 0] + cc * us[2, 0])[m][closer]
                    Vv = (a * us[0, 1] + b * us[1, 1] + cc * us[2, 1])[m][closer]
                    ui = np.clip(U.astype(int), px, px + w - 1); vi = np.clip(Vv.astype(int), py, py + h - 1)
                    Yc, Xc, dzc = Y[closer], X[closer], dz[closer]
                    if alpha is not None:
                        keep = alpha[vi, ui]
                        ui, vi, Yc, Xc, dzc = ui[keep], vi[keep], Yc[keep], Xc[keep], dzc[keep]
                    col = tex[vi, ui].astype(np.float32)
                    k = np.where(glow[vi, ui], 1.0, shade_k)
                    img[Yc, Xc] = col * k[:, None]
                    zbuf[Yc, Xc] = dzc
        panels.append(img.clip(0, 255).astype(np.uint8))
    out = Image.fromarray(np.concatenate(panels, 1))
    os.makedirs(os.path.join(ROOT, "preview"), exist_ok=True)
    out.save(out_path or os.path.join(ROOT, "preview", name + ".png"))
    return out
