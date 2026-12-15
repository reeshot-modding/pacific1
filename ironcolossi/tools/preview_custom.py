"""Preview a custom mech build from the combined model: python3 preview_custom.py h t a l [anim:time] [--out f]"""
import json, re, sys
import numpy as np
from PIL import Image
from gen_core import ASSETS
from gen_real import preview_real
from gen_carcass import _bone_matrices, _pose_at

def data():
    src = open("../src/main/java/com/ironcolossi/entity/MechPartsData.java").read()
    def arr(n):
        m = re.search(n + r" = \{([^}]*)\}", src); return [x.strip().strip('"') for x in m.group(1).split(",")]
    return {k: arr(k) for k in ["HEADS", "TORSOS", "ARMS", "LEGS", "TORSO_SX", "TORSO_SY", "TORSO_NECK", "ARMS_SX", "ARMS_SY", "LEGS_HIP",
                                "TORSO_BACK_Y", "TORSO_BACK_Z", "BACKS"]}

def render(parts, anim=None, t=0.0, yaw=30, pitch=10, size=360, out="/tmp/custom.png", stage=0, back=0, paint=None):
    """paint: optional (primary, secondary, accent) hex colours applied through the paint masks, like the game does."""
    D = data(); h, tt, a, l = parts
    sel = {"head": D["HEADS"][h], "torso": D["TORSOS"][tt], "arms": D["ARMS"][a], "legs": D["LEGS"][l], "back": D["BACKS"][back]}
    geo = json.load(open(f"{ASSETS}/geo/entity/custom_mech.geo.json"))["minecraft:geometry"][0]
    bones = geo["bones"]
    pose = {}
    if anim:
        an = json.load(open(f"{ASSETS}/animations/entity/custom_mech.animation.json"))["animations"][f"animation.custom_mech.{anim}"]
        pose = _pose_at(an, t)
    dx = float(D["TORSO_SX"][tt]) - float(D["ARMS_SX"][a]); dy = float(D["TORSO_SY"][tt]) - float(D["ARMS_SY"][a])
    neck = float(D["TORSO_NECK"][tt]) - 58.0; lift = float(D["LEGS_HIP"][l]) - 36.0
    Z = np.zeros(3)
    pose["left_socket"] = (Z, np.array([dx, dy, 0.])); pose["right_socket"] = (Z, np.array([-dx, dy, 0.]))
    pose["neck_socket"] = (Z, np.array([0., neck, 0.])); pose["lift"] = (Z, np.array([0., lift, 0.]))
    pose["back_socket"] = (Z, np.array([0., float(D["TORSO_BACK_Y"][tt]), float(D["TORSO_BACK_Z"][tt])]))
    mats = _bone_matrices(bones, pose)
    hidden = set()
    by = {b["name"]: b for b in bones}
    for b in bones:
        n = b["name"]
        if "__" in n:
            slot, var = n.split("__")[1].split("_", 1)
            if sel[slot] != var or n.split("__")[0].endswith("_blade"): hidden.add(n)
    def gone(n):
        while n:
            if n in hidden: return True
            n = by[n].get("parent")
        return False
    cubes, pos, cm = [], {}, []
    for b in bones:
        if gone(b["name"]): continue
        for c in b.get("cubes", []):
            ci = len(cubes)
            cubes.append({k: c[k] for k in ("origin", "size", "rotation", "pivot") if k in c})
            for f, uv in c["uv"].items(): pos[(ci, f)] = (uv["uv"][0], uv["uv"][1], uv["uv_size"][0], uv["uv_size"][1])
            cm.append(mats[b["name"]])
    tex = np.array(Image.open(f"{ASSETS}/textures/entity/custom_mech.png").convert("RGB")).astype(np.float32)
    if paint:
        for i, hx in enumerate(paint, 1):
            if hx is None: continue
            m = Image.open(f"{ASSETS}/textures/entity/custom_mech_paint{i}.png")
            m = np.array(m.resize((tex.shape[1], tex.shape[0]), Image.NEAREST))
            on = m[..., 3] > 0
            c = np.array([min(255, int(hx[k:k + 2], 16) * 1.25) for k in (1, 3, 5)], np.float32)
            tex[on] = c * (m[on][:, :1] / 255.0)
    tex = tex.clip(0, 255).astype(np.uint8)
    glow = np.array(Image.open(f"{ASSETS}/textures/entity/custom_mech_glowmask.png"))[..., 3] > 0
    return preview_real("custom_mech", cubes, pos, tex, glow, size=size, mats=cm, out_path=out, views=[("v", yaw, pitch)])

if __name__ == "__main__":
    p = [int(x) for x in sys.argv[1:5]]
    an = sys.argv[5] if len(sys.argv) > 5 else None
    render(p, an.split(":")[0] if an else None, float(an.split(":")[1]) if an else 0)
