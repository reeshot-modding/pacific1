"""Render a titan read back from its written geo / textures / animations, in any animation pose, optionally with mech
damage plates hidden and the damage overlay applied. Used to check new models and animations without the game.

    python3 preview_pose.py bastion_warden combo3:0.65 --stage 3 --bones left_hand,left_forearm --out /tmp/x.png
"""
import argparse, json, os
import numpy as np
from PIL import Image
from gen_core import ASSETS
from gen_real import preview_real
from gen_carcass import _bone_matrices, _pose_at

PLATES = {1: ["left_pauldron_plate", "right_thigh_plate"],
          2: ["right_arm_plate", "left_shin_plate", "left_chest_plate"],
          3: ["left_arm_plate", "right_shin_plate", "left_thigh_plate", "right_pauldron_plate", "right_chest_plate"]}


def descendants(bones, roots):
    keep = set(roots)
    changed = True
    while changed:
        changed = False
        for b in bones:
            if b.get("parent") in keep and b["name"] not in keep:
                keep.add(b["name"]); changed = True
    return keep


def render(name, anim=None, t=0.0, stage=0, only=None, views=None, size=520, out=None):
    geo = json.load(open(f"{ASSETS}/geo/entity/{name}.geo.json"))["minecraft:geometry"][0]
    bones = geo["bones"]
    pose = {}
    if anim:
        an = json.load(open(f"{ASSETS}/animations/entity/{name}.animation.json"))["animations"][f"animation.{name}.{anim}"]
        pose = _pose_at(an, t)
    mats = _bone_matrices(bones, pose)
    hidden = descendants(bones, [b["name"] for b in bones if b["name"].endswith("_blade")])   # retracted in game
    for s in range(1, stage + 1):
        hidden |= descendants(bones, PLATES.get(s, []))
    shown = descendants(bones, only) if only else None
    cubes, pos, cm = [], {}, []
    for b in bones:
        if b["name"] in hidden or (shown is not None and b["name"] not in shown):
            continue
        for c in b.get("cubes", []):
            ci = len(cubes)
            cubes.append({k: c[k] for k in ("origin", "size", "rotation", "pivot") if k in c})
            for f, uv in c["uv"].items():
                pos[(ci, f)] = (uv["uv"][0], uv["uv"][1], uv["uv_size"][0], uv["uv_size"][1])
            cm.append(mats[b["name"]])
    tex = np.array(Image.open(f"{ASSETS}/textures/entity/{name}.png").convert("RGB"))
    gm = f"{ASSETS}/textures/entity/{name}_glowmask.png"
    glow = np.array(Image.open(gm))[..., 3] > 0 if os.path.exists(gm) else np.zeros(tex.shape[:2], bool)
    if stage > 0 and os.path.exists(f"{ASSETS}/textures/entity/{name}_damage{stage}.png"):
        ov = np.array(Image.open(f"{ASSETS}/textures/entity/{name}_damage{stage}.png"))
        m = ov[..., 3] > 127
        tex = tex.copy(); tex[m] = ov[m, :3]
    return preview_real(name, cubes, pos, tex, glow, size=size, mats=cm, out_path=out or "/tmp/_pose.png",
                        views=views or [("three_quarter", 35, 12)])


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("name")
    ap.add_argument("anims", nargs="*", help="anim:time entries, one panel each (empty = rest pose)")
    ap.add_argument("--stage", type=int, default=0)
    ap.add_argument("--bones", default=None)
    ap.add_argument("--yaw", type=float, default=35)
    ap.add_argument("--pitch", type=float, default=12)
    ap.add_argument("--size", type=int, default=420)
    ap.add_argument("--out", default="/tmp/pose.png")
    a = ap.parse_args()
    only = a.bones.split(",") if a.bones else None
    panels = []
    for spec in (a.anims or [None]):
        an, t = (spec.split(":")[0], float(spec.split(":")[1])) if spec else (None, 0.0)
        img = render(a.name, an, t, a.stage, only, views=[("v", a.yaw, a.pitch)], size=a.size, out="/tmp/_pose_panel.png")
        panels.append(np.array(img))
    Image.fromarray(np.concatenate(panels, 1)).save(a.out)
    print("wrote", a.out)
