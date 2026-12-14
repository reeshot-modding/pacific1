"""Kaiju carcasses: decay-stage skins, the held death pose and the corpse's collision boxes.

- stage_textures(): hook for gen_real.build_real that paints three extra skins from the same 3D texel positions:
  1 = torn (open wounds), 2 = gutted (deep wounds, exposed ribs), 3 = bones (bleached remains).
  Wing membranes and fins tear into holes (alpha cut-out).
- finish(name): after the animations exist, adds "animation.<id>.carcass" (the last frame of the death animation,
  held still) and writes data/ironcolossi/carcass_shapes/<id>.json: the posed body as a few dozen boxes in model
  pixels, which the game turns into solid, hittable parts of the corpse.
"""
import json, math, os
import numpy as np

from gen_core import ASSETS
from PIL import Image
from gen_real import fbm, value_noise, voronoi, smooth, lerp, rot_matrix, to_internal, cube_frame, preview_real, ROOT

DATA = os.path.join(ASSETS, "..", "..", "data", "ironcolossi")
SOFT = {"hide", "scale", "skin", "flesh", "mouth", "chitin", "eye", "lamp", "eggs"}
THIN = {"membrane", "fin"}


# ================================================================================= decay skins
def _light(N, ao):
    key = np.clip(N @ np.array([0.25, 0.85, -0.45]) / 0.98, 0, 1)
    rim = np.clip(1 - np.abs(N[:, 1]), 0, 1) ** 3
    return (0.78 + 0.32 * key + 0.06 * rim) * (0.45 + 0.55 * ao)


def stage_textures(mat, P, N, ao, col, glow, pal):
    n = len(P)
    lk = _light(N, ao)[:, None]
    fine = value_noise(P * 1.9, 311)
    T = fbm(P / 9.0, 3, 301)                                   # where the body gets torn open, in order
    # ---- the dead body: lights out
    dead = col.copy()
    if mat == "eye":
        dead = np.tile(np.array([150.0, 158, 150]), (n, 1)) * (0.75 + 0.2 * fine)[:, None]
    elif mat in ("crystal", "lamp", "eggs"):
        grey = dead.mean(1, keepdims=True)
        dead = (dead * 0.35 + grey * 0.65) * 0.55
    elif glow.any():
        dead[glow] = dead[glow] * 0.25
    dead *= 0.88
    # ---- materials
    meat_dir = np.array([0.3, 0.9, 0.3])
    stri = np.sin(P @ meat_dir * 2.4 + fbm(P / 3.0, 2, 321) * 7.0)
    meat = lerp(np.tile(np.array([84.0, 18, 18]), (n, 1)), np.tile(np.array([150.0, 44, 38]), (n, 1)), 0.5 + 0.5 * stri)
    meat *= (0.75 + 0.35 * fine)[:, None]
    fat = value_noise(P * 2.6, 323) > 0.84
    meat[fat] = np.array([214.0, 186, 160]) * (0.85 + 0.2 * fine[fat])[:, None]
    meat *= lk
    streak = value_noise(P * np.array([0.35, 2.4, 0.35]), 331)
    bone = np.tile(np.array([226.0, 214, 190]), (n, 1)) * (0.78 + 0.25 * streak)[:, None]
    F1, F2, _ = voronoi(P * 0.5, 333)
    bone *= (0.7 + 0.3 * smooth(0.0, 0.05, F2 - F1))[:, None]
    bone *= lk
    blood = np.array([62.0, 8, 10])
    cavity = np.array([34.0, 6, 8]) * lk
    dried = np.tile(np.array([78.0, 44, 34]), (n, 1)) * (0.7 + 0.4 * fine)[:, None] * lk

    def wound(base, th, deep=None):
        out = base.copy()
        edge = smooth(th - 0.07, th, T)
        out = out * (1 - 0.75 * edge[:, None]) + blood * 0.75 * edge[:, None] * lk / lk.mean()
        open_ = T > th
        out[open_] = meat[open_]
        if deep is not None:
            d = T > deep
            ribs = np.sin(P[:, 1] * 1.15 + P[:, 2] * 0.15) > 0.15
            out[d & ribs] = bone[d & ribs]
            out[d & ~ribs] = cavity[d & ~ribs]
        return out

    alpha = np.full(n, 255.0)
    outs = []
    for stage in (1, 2, 3):
        a = alpha.copy()
        if mat in SOFT:
            if stage == 1:
                c = wound(dead, 0.6)
            elif stage == 2:
                c = wound(dead * 0.85, 0.45, deep=0.6)
            else:
                if mat == "chitin":                             # empty husk
                    c = dead.mean(1, keepdims=True) * 0.5 + dead * 0.35
                    c[T > 0.55] = cavity[T > 0.55]
                else:
                    c = bone.copy()
                    keep = T < 0.36
                    c[keep] = dried[keep]
                    c[(T > 0.58) & (np.sin(P[:, 1] * 1.15) < -0.2)] = cavity[(T > 0.58) & (np.sin(P[:, 1] * 1.15) < -0.2)]
        elif mat in THIN:
            hole = {1: 0.66, 2: 0.5, 3: 0.32}[stage]
            c = dead * (1.0 - 0.15 * stage)
            edge = smooth(hole - 0.05, hole, T)
            c = c * (1 - 0.6 * edge[:, None]) + blood * 0.6 * edge[:, None]
            a[T > hole] = 0
        else:                                                   # hard parts: grime, dried blood, then bleaching
            c = dead.copy()
            if mat == "magma":                                   # the lava seams cool to ash-grey cracks
                c[glow] = np.array([70.0, 62, 58]) * (0.8 + 0.3 * fine[glow])[:, None]
            spl = (T > 0.55) & (value_noise(P * 1.3, 341) > 0.5)
            c[spl] = c[spl] * 0.55 + blood * 0.45
            if stage >= 2:
                c *= 0.88
            if stage == 3:
                grey = c.mean(1, keepdims=True)
                c = c * 0.55 + grey * 0.45 + 18
        c = np.clip(c, 0, 255)
        outs.append(np.concatenate([c, a[:, None]], 1).astype(np.float32))
    return outs


# ================================================================================= held pose + corpse shape
def _last(channel):
    if isinstance(channel, list):
        return channel
    keys = sorted(channel, key=lambda k: float(k))
    v = channel[keys[-1]]
    return v["vector"] if isinstance(v, dict) else v


def _bone_matrices(bones, pose):
    """4x4 internal-space matrices per bone, following GeckoLib: T(pos) T(pivot) Rz Ry Rx T(-pivot)."""
    by = {b["name"]: b for b in bones}
    mats = {}

    def get(name):
        if name in mats:
            return mats[name]
        b = by[name]
        M = get(b["parent"]) if b.get("parent") else np.eye(4)
        rot, pos = pose.get(name, ([0, 0, 0], [0, 0, 0]))
        piv = to_internal(b["pivot"])
        L = np.eye(4)
        L[:3, 3] = np.array([-pos[0], pos[1], pos[2]], float)
        T1 = np.eye(4); T1[:3, 3] = piv
        R = np.eye(4); R[:3, :3] = rot_matrix(rot)
        T2 = np.eye(4); T2[:3, 3] = -piv
        mats[name] = M @ L @ T1 @ R @ T2
        return mats[name]

    for b in bones:
        get(b["name"])
    return mats


def _posed_corners(cube, M):
    mn, mx, R, piv = cube_frame(cube)
    pts = np.array([[x, y, z] for x in (mn[0], mx[0]) for y in (mn[1], mx[1]) for z in (mn[2], mx[2])])
    pts = (pts - piv) @ R.T + piv
    return (np.c_[pts, np.ones(8)] @ M.T)[:, :3]


def _boxes(cubes_posed, cell=3.0, max_boxes=64):
    """Voxelise the posed body (internal space) and greedy-merge the voxels into at most max_boxes boxes."""
    while True:
        pts = []
        for corners_, cube in cubes_posed:
            # sample the solid by its 8 corners' trilinear interior (good enough at this resolution)
            steps = [max(2, int(math.ceil(s / (cell * 0.5))) + 1) for s in cube["size"]]
            u = np.stack(np.meshgrid(*[np.linspace(0, 1, k) for k in steps], indexing="ij"), -1).reshape(-1, 3)
            c = corners_.reshape(2, 2, 2, 3)                    # c[xi, yi, zi]; the posed box is affine
            o = c[0, 0, 0]
            p = o + u[:, :1] * (c[1, 0, 0] - o) + u[:, 1:2] * (c[0, 1, 0] - o) + u[:, 2:] * (c[0, 0, 1] - o)
            pts.append(p)
        P = np.concatenate(pts)
        P = P[P[:, 1] > -cell]                                  # underground parts don't matter
        lo = np.floor(P.min(0) / cell) * cell
        idx = np.floor((P - lo) / cell).astype(int)
        shape = idx.max(0) + 1
        g = np.zeros(shape, bool)
        g[idx[:, 0], idx[:, 1], idx[:, 2]] = True
        # drop isolated specks
        boxes = []
        used = np.zeros_like(g)
        for x, y, z in sorted(zip(*np.nonzero(g)), key=lambda t: (t[1], t[0], t[2])):
            if used[x, y, z]:
                continue
            x1 = x
            while x1 + 1 < shape[0] and g[x1 + 1, y, z] and not used[x1 + 1, y, z]: x1 += 1
            z1 = z
            while z1 + 1 < shape[2] and np.all(g[x:x1 + 1, y, z1 + 1]) and not np.any(used[x:x1 + 1, y, z1 + 1]): z1 += 1
            y1 = y
            while y1 + 1 < shape[1] and np.all(g[x:x1 + 1, y1 + 1, z:z1 + 1]) and not np.any(used[x:x1 + 1, y1 + 1, z:z1 + 1]): y1 += 1
            used[x:x1 + 1, y:y1 + 1, z:z1 + 1] = True
            boxes.append((x, y, z, x1 + 1, y1 + 1, z1 + 1))
        vol = lambda b: (b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2])
        boxes.sort(key=vol, reverse=True)
        covered = sum(vol(b) for b in boxes[:max_boxes]) / max(1, sum(vol(b) for b in boxes))
        if covered > 0.88 or cell >= 8:
            out = []
            for b in boxes[:max_boxes]:
                a = lo + np.array(b[:3]) * cell
                c = lo + np.array(b[3:]) * cell
                # internal -> JSON (mirror x)
                out.append([round(float(-c[0]), 2), round(float(a[1]), 2), round(float(a[2]), 2),
                            round(float(-a[0]), 2), round(float(c[1]), 2), round(float(c[2]), 2)])
            return out, cell, covered
        cell *= 1.15


def _eval(channel, t):
    """Value of a keyframe channel at time t (linear between keyframes; easing is ignored, close enough here)."""
    if isinstance(channel, list):
        return np.array(channel, float)
    keys = sorted(channel, key=lambda k: float(k))
    ts = [float(k) for k in keys]
    vs = [np.array(channel[k]["vector"] if isinstance(channel[k], dict) else channel[k], float) for k in keys]
    if t <= ts[0]: return vs[0]
    if t >= ts[-1]: return vs[-1]
    for i in range(len(ts) - 1):
        if ts[i] <= t <= ts[i + 1]:
            f = (t - ts[i]) / max(ts[i + 1] - ts[i], 1e-6)
            return vs[i] + (vs[i + 1] - vs[i]) * f
    return vs[-1]


def _pose_at(death, t):
    return {bn: (_eval(ch["rotation"], t) if "rotation" in ch else np.zeros(3),
                 _eval(ch["position"], t) if "position" in ch else np.zeros(3)) for bn, ch in death["bones"].items()}


def _body_points(bones, mats):
    """Points through the volume of every sizeable cube (so the body, not a stray claw, decides where the ground is)."""
    pts = []
    for b in bones:
        for c in b.get("cubes", []):
            if c["size"][0] * c["size"][1] * c["size"][2] < 20:
                continue
            cr = _posed_corners(c, mats[b["name"]]).reshape(2, 2, 2, 3)
            o = cr[0, 0, 0]
            u = np.stack(np.meshgrid(*[np.linspace(0, 1, 3)] * 3, indexing="ij"), -1).reshape(-1, 3)
            pts.append(o + u[:, :1] * (cr[1, 0, 0] - o) + u[:, 1:2] * (cr[0, 1, 0] - o) + u[:, 2:] * (cr[0, 0, 1] - o))
    return np.concatenate(pts)


def ground_death(name, geo, an):
    """Make the death animation fall onto the ground instead of through it: sample the fall, measure how far the body
    sinks, and add a root lift so it lands and finally rests on the surface (a few claws may dig in)."""
    death = an["animations"][f"animation.{name}.death"]
    length = float(death["animation_length"])
    root = death["bones"].setdefault("root", {})
    base = root.get("position")
    keys = {}
    for t in np.linspace(0, length, 13):
        pose = _pose_at(death, t)
        pts = _body_points(geo["bones"], _bone_matrices(geo["bones"], pose))
        low = np.percentile(pts[:, 1], 3)
        fallen = t >= length * 0.66
        lift = -low if fallen else max(0.0, -low)          # once down, rest on the ground (lift or lower to it)
        b = _eval(base, t) if base is not None else np.zeros(3)
        keys[f"{t:.4g}" if t else "0.0"] = {"vector": [float(b[0]), float(b[1] + lift), float(b[2])], "easing": "linear"}
    root["position"] = keys
    return float(-np.percentile(_body_points(geo["bones"], _bone_matrices(geo["bones"], _pose_at(death, length)))[:, 1], 3))


def finish(name, mass):
    geo = json.load(open(f"{ASSETS}/geo/entity/{name}.geo.json"))["minecraft:geometry"][0]
    apath = f"{ASSETS}/animations/entity/{name}.animation.json"
    an = json.load(open(apath))
    ground_death(name, geo, an)
    death = an["animations"][f"animation.{name}.death"]
    pose, chans = {}, {}
    for bn, ch in death["bones"].items():
        rot = _last(ch["rotation"]) if "rotation" in ch else [0, 0, 0]
        pos = _last(ch["position"]) if "position" in ch else [0, 0, 0]
        pose[bn] = (rot, pos)
        chans[bn] = {k: {"0.0": {"vector": list(map(float, _last(v)))}} for k, v in ch.items() if k in ("rotation", "position", "scale")}
    an["animations"][f"animation.{name}.carcass"] = {"loop": True, "animation_length": 1.0, "bones": chans}
    json.dump(an, open(apath, "w"))
    bones = geo["bones"]
    mats = _bone_matrices(bones, pose)
    posed = []
    for b in bones:
        for c in b.get("cubes", []):
            if c["size"][0] * c["size"][1] * c["size"][2] < 20:
                continue
            posed.append((_posed_corners(c, mats[b["name"]]), c))
    boxes, cell, cov = _boxes(posed)
    os.makedirs(f"{DATA}/carcass_shapes", exist_ok=True)
    allp = np.concatenate([p for p, _ in posed])
    json.dump({"mass": mass, "boxes": boxes, "top": round(float(allp[:, 1].max()), 2)},
              open(f"{DATA}/carcass_shapes/{name}.json", "w"))
    preview(name, bones, mats)
    print(f"  {name} carcass: {len(boxes)} boxes (cell {cell:.1f}px, {cov * 100:.0f}% of volume), lies {allp[:, 1].max():.0f}px high")
    return boxes


def preview(name, bones, mats):
    """Corpse previews read back from the written geo + textures: fresh, gutted and bones (one view each)."""
    geo = json.load(open(f"{ASSETS}/geo/entity/{name}.geo.json"))["minecraft:geometry"][0]
    cubes, pos, cm = [], {}, []
    for b in geo["bones"]:
        for c in b.get("cubes", []):
            ci = len(cubes)
            cubes.append({k: c[k] for k in ("origin", "size", "rotation", "pivot") if k in c})
            for f, uv in c["uv"].items():
                pos[(ci, f)] = (uv["uv"][0], uv["uv"][1], uv["uv_size"][0], uv["uv_size"][1])
            cm.append(mats[b["name"]])
    base = np.array(Image.open(f"{ASSETS}/textures/entity/{name}.png").convert("RGB"))
    panels = []
    for stage in (0, 2, 3):
        if stage == 0:
            tex = (base * 0.88).astype(np.uint8); alpha = None
        else:
            im = np.array(Image.open(f"{ASSETS}/textures/entity/{name}_carcass{stage}.png"))
            im = im.repeat(2, 0).repeat(2, 1)
            tex = np.zeros_like(base); tex[:im.shape[0], :im.shape[1]] = im[..., :3]
            alpha = np.zeros(base.shape[:2], bool); alpha[:im.shape[0], :im.shape[1]] = im[..., 3] > 127
        img = preview_real(name, cubes, pos, tex, np.zeros(base.shape[:2], bool), size=420, mats=cm,
                           out_path="/tmp/_carcass_tmp.png", views=[("three_quarter", 40, 28)], alpha=alpha)
        panels.append(np.array(img))
    Image.fromarray(np.concatenate(panels, 1)).save(os.path.join(ROOT, "preview", f"{name}_carcass.png"))
