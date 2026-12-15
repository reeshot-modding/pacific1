"""Realistic, sculpted versions of every kaiju (all original designs). Bone names and pivots match the
animation rigs in gen_anims.py / gen_anims2.py, so the same animations drive the new bodies."""
import math
import numpy as np
from gen_real import Sculpt


def gravemaw():
    """Apex brute: hunched, massive shoulders, a long armoured skull full of teeth, a ridge of glowing acid
    crystals down its back and a crystal-bladed tail."""
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("hips", "root", [0, 32, 6])
    s.blob("hips", [0, 31, 8], [10.5, 7, 9], "hide", n=6)
    for x in (-7, 7):
        s.spike("hips", [x, 36, 10], [x * 0.05, 1, 0.5], 6, 1.6, "bone")
    s.bone("torso", "hips", [0, 36, 2])
    s.blob("torso", [0, 43, 0], [11, 8, 10], "hide", n=7)
    s.blob("torso", [0, 53, -5], [15, 10, 13], "scale", n=8, rot=[12, 0, 0])
    s.blob("torso", [0, 62, -2], [12, 6.5, 11], "scale", n=6, rot=[18, 0, 0])
    for x in (-13, 13):
        s.blob("torso", [x, 58, -8], [7, 7, 8], "scale", n=5)
        s.box("torso", [x * 1.08, 64, -9], [8, 2, 10], "bone", rot=[10, 0, -x * 1.3])
        for i, z in enumerate((-13, -8, -3)):
            s.spike("torso", [x * 1.1, 64, z], [x * 0.04, 1, 0.3], 5 - i, 1.1, "horn")
    for x in (-10, 10):                                     # ribs under the skin
        for y in (40, 45, 50):
            s.seg("torso", [x, y, -6], [x * 1.05, y - 1, 4], 0.9, "bone")
    ridge = [(-10, 66, 12, 2.2), (-6, 68, 15, 2.6), (-1, 68, 17, 2.8), (4, 67, 15, 2.6), (9, 65, 12, 2.2), (14, 62, 9, 1.8)]
    for z, y, L, r in ridge:                                # dorsal crystal ridge
        s.spike("torso", [0, y, z], [0, 1, 0.35], L, r, "crystal", bend=(0, 0, 3))
        for x in (-5, 5):
            s.spike("torso", [x, y - 2, z + 1], [x * 0.08, 1, 0.4], L * 0.55, r * 0.6, "crystal")
    s.blob("torso", [0, 48, -14], [8, 6, 3], "hide", n=4)  # chest plate
    s.bone("neck", "torso", [0, 58, -12])
    s.tube("neck", [[0, 58, -10], [0, 60, -17], [0, 61, -23]], [7.5, 6.8, 6.2], "scale")
    s.blob("neck", [0, 53, -17], [4.5, 3.5, 5], "flesh", n=4)
    for z in (-12, -16, -20):
        s.spike("neck", [0, 66, z], [0, 1, 0.5], 5, 1.4, "crystal")
    s.bone("head", "neck", [0, 60, -21])
    s.blob("head", [0, 62, -30], [8, 5.5, 8.5], "hide", n=6)
    s.tube("head", [[0, 62, -33], [0, 61, -39], [0, 60, -44]], [6.2, 5.2, 4.2], "scale")
    for x in (-1, 1):
        s.tube("head", [[x * 5.5, 66, -27], [x * 6.5, 65.5, -33], [x * 5.5, 64, -39]], [1.6, 1.5, 1.1], "bone")
        s.spike("head", [x * 6, 66, -25], [x * 0.35, 0.55, 0.75], 15, 2.2, "horn", bend=(x * 1.5, 3, 2))
        s.spike("head", [x * 7.5, 60, -28], [x * 0.9, -0.1, 0.4], 6, 1.2, "horn")
        s.box("head", [x * 6.4, 63.2, -36], [1.4, 1.6, 2.4], "eye")
        for z in np.arange(-43.5, -29, 2.2):                # upper teeth
            s.spike("head", [x * (3.2 + (z + 44) * 0.08), 57.6, z], [0, -1, -0.15], 3.2, 0.55, "teeth")
    for z in (-36, -31):
        s.spike("head", [0, 67, z], [0, 1, 0.3], 6, 1.4, "crystal")
    s.bone("jaw", "head", [0, 56, -23])
    s.tube("jaw", [[0, 55.5, -25], [0, 54, -35], [0, 53, -43]], [5.2, 4.4, 3.4], "hide")
    s.box("jaw", [0, 56.0, -34], [5.4, 0.8, 15], "mouth")
    for x in (-1, 1):
        for z in np.arange(-42, -27, 2.3):
            s.spike("jaw", [x * (2.6 + (z + 43) * 0.07), 56.2, z], [0, 1, -0.1], 2.6, 0.5, "teeth")
        s.spike("jaw", [x * 3, 51, -40], [x * 0.3, -0.6, -0.5], 3.5, 0.9, "horn")
    s.bone("left_arm", "torso", [15, 58, -6])
    s.tube("left_arm", [[15, 58, -6], [17, 50, -6], [18, 42, -6]], [6, 5.4, 4.6], "hide")
    s.blob("left_arm", [17.5, 51, -8], [4.5, 5.5, 4], "scale", n=4)
    s.spike("left_arm", [19, 44, -2], [0.2, 0.2, 1], 6, 1.5, "horn")
    s.bone("left_forearm", "left_arm", [17, 41, -6])
    s.tube("left_forearm", [[18, 42, -6], [18, 32, -7], [17, 23, -8]], [4.6, 4.3, 3.9], "scale")
    s.box("left_forearm", [22.2, 32, -6], [1.2, 16, 7], "bone", rot=[0, 0, -4])
    for y in (38, 32, 26):
        s.spike("left_forearm", [22.5, y, -4], [1, 0.4, 0.6], 4, 1.1, "horn")
    s.bone("left_hand", "left_forearm", [17, 22, -6])
    s.blob("left_hand", [17, 19.5, -10], [5.5, 3, 5], "hide", n=4)
    for i, x in enumerate((11, 16, 21)):
        s.bone(f"left_claw{i}", "left_hand", [x + 1, 16, -14])
        s.tube(f"left_claw{i}", [[x + 1, 17, -13], [x + 1, 12, -16]], [1.6, 1.3], "hide")
        s.bone(f"left_claw{i}_tip", f"left_claw{i}", [x + 1, 10, -15])
        s.spike(f"left_claw{i}_tip", [x + 1, 12, -16], [0, -0.75, -0.65], 8, 1.2, "claw", bend=(0, -1, 1))
    s.bone("left_thumb", "left_hand", [11, 18, -4])
    s.spike("left_thumb", [12, 19, -6], [-0.4, -0.7, -0.4], 7, 1.2, "claw")
    s.bone("left_leg", "root", [9, 30, 6])
    s.blob("left_leg", [10.5, 24, 7], [6.2, 8, 7.5], "scale", n=6, rot=[-12, 0, 0])
    s.bone("left_shin", "left_leg", [10, 18, 6])
    s.tube("left_shin", [[10.5, 18, 6], [11, 12, 10], [11, 6.5, 11]], [4.6, 3.8, 3.2], "hide")
    s.spike("left_shin", [11, 14, 12], [0, 0.2, 1], 6, 1.3, "horn")
    s.bone("left_foot", "left_shin", [10, 6, 8])
    s.tube("left_foot", [[11, 5.5, 10], [11, 3, 2], [11, 2.2, -5]], [3.6, 3.4, 3], "hide")
    for x in (7.5, 11, 14.5):
        s.spike("left_foot", [x, 2.5, -6], [0, -0.35, -1], 6, 1.2, "claw", bend=(0, -1.5, 0))
    s.spike("left_foot", [11, 3, 12], [0, -0.2, 1], 4, 1, "claw")
    s.mirror(["left_arm", "left_forearm", "left_hand", "left_claw0", "left_claw0_tip", "left_claw1", "left_claw1_tip",
              "left_claw2", "left_claw2_tip", "left_thumb", "left_leg", "left_shin", "left_foot"])
    s.bone("tail", "hips", [0, 32, 14])
    s.tube("tail", [[0, 31, 13], [0, 30, 22], [0, 29.5, 31]], [7.2, 6.6, 6], "scale")
    s.bone("tail2", "tail", [0, 30, 30])
    s.tube("tail2", [[0, 29.5, 30], [0, 29, 40], [0, 28.5, 49]], [6, 5.2, 4.5], "hide")
    s.bone("tail3", "tail2", [0, 29, 48])
    s.tube("tail3", [[0, 28.5, 48], [0, 28.5, 58], [0, 28.5, 67]], [4.5, 3.7, 3], "scale")
    s.bone("tail_tip", "tail3", [0, 30, 66])
    s.tube("tail_tip", [[0, 28.5, 66], [0, 29, 74], [0, 29.5, 81]], [3, 2.2, 1.4], "hide")
    for bn, z0, z1, L in (("tail", 16, 30, 8), ("tail2", 33, 47, 6), ("tail3", 51, 64, 4)):
        for z in np.linspace(z0, z1, 3):
            s.spike(bn, [0, 29 + (40 - z) * 0.12 + 6, z], [0, 1, 0.5], L * (1 - (z - z0) / 40), 1.6 * L / 8, "crystal")
    for x in (-1, 1):
        s.spike("tail_tip", [x * 1.5, 29, 72], [x, 0.3, 0.8], 7, 1.2, "crystal")
    s.spike("tail_tip", [0, 30.5, 72], [0, 1, 0.6], 8, 1.4, "crystal")
    pal = {"hide": "#3b4d47", "belly": "#73806a", "scale": "#3f6a62", "bone": "#c8bfa6", "glow": "#c8ff3a",
           "flesh": "#7a2634", "teeth": "#efe8d4", "eye": "#ffef5a", "dark": "#0e1414", "membrane": "#3b2a4f",
           "rock": "#5a5046", "shell": "#4a4038", "veins": True}
    return s, pal


def _fan_plate(s, bone, base, direction, length, width, mat, thin=0.35):
    """Thin membrane/fin plate; thin across world X when the direction lies in the YZ plane (spin 90)."""
    p1 = np.array(base, float) + np.array(direction, float) / np.linalg.norm(direction) * length
    s.seg(bone, base, p1, width / 2, mat, flat=thin / width, octa=False, overlap=0.3)


def _flat_plate(s, bone, base, direction, length, width, mat, thin=0.35):
    """Thin plate whose thin side is world X (for vertical fins along the body axis)."""
    p0 = np.array(base, float)
    p1 = p0 + np.array(direction, float) / np.linalg.norm(direction) * length
    s.seg(bone, p0, p1, width / 2, mat, flat=thin / width, octa=False, overlap=0.3, spin=90.0)


def cragback():
    """Walking mountain: a slow quadruped carrying a boulder shell overgrown with glowing crystal, a tusked,
    beaked head, pillar legs and a spiked rock club on its tail."""
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("body", "root", [0, 30, 0])
    s.blob("body", [0, 31, -1], [16, 9, 29], "hide")
    s.blob("body", [0, 41, -1], [21, 12, 32], "rock", n=6)
    s.blob("body", [0, 50, 1], [16, 8, 25], "rock", n=5)
    s.blob("body", [0, 56, 2], [10, 5, 16], "shell", n=4)
    rng = np.random.default_rng(3)
    for a in np.arange(0, 360, 24):                       # shell rim plates
        r0, r1 = math.radians(a), math.radians(a + 24)
        p0 = [21.5 * math.sin(r0), 33, 32.5 * math.cos(r0)]
        p1 = [21.5 * math.sin(r1), 33, 32.5 * math.cos(r1)]
        s.seg("body", p0, p1, 3.2, "shell", flat=0.7)
    for (x, y, z, r) in [(-11, 50, -15, 6), (12, 49, -12, 5), (-13, 48, 13, 6), (11, 51, 14, 6.5), (0, 57, -10, 5),
                         (-4, 56, 18, 4.5), (16, 43, 0, 5), (-17, 42, -2, 5), (7, 54, 2, 4)]:
        s.blob("body", [x, y, z], [r * 1.1, r * 0.8, r], "rock", n=3, rot=[rng.uniform(-20, 20), rng.uniform(0, 60), rng.uniform(-20, 20)])
    for x in (-1, 1):                                       # shoulder and hip armour
        s.blob("body", [x * 17, 33, -20], [5, 6, 8], "shell", n=3)
        s.blob("body", [x * 17, 33, 21], [5, 6, 8], "shell", n=3)
    s.blob("body", [0, 29, -31], [10, 7, 5], "hide", n=3)  # neck root
    s.bone("crystals", "body", [0, 58, 0])
    clusters = [((0, 58, -4), 5, 20), ((-9, 54, 9), 4, 15), ((10, 54, 3), 4, 16), ((3, 55, 17), 4, 13),
                ((-7, 54, -15), 4, 12), ((9, 52, -16), 3, 10), ((-14, 47, 1), 3, 10), ((15, 46, 13), 3, 9)]
    for (cx, cy, cz), k, L in clusters:
        for i in range(k):
            ang = i / k * 2 * math.pi + rng.uniform(0, 1)
            lean = 0.15 + 0.35 * (i > 0)
            d = [math.cos(ang) * lean, 1, math.sin(ang) * lean]
            s.spike("crystals", [cx + math.cos(ang) * 1.2 * (i > 0), cy - 1, cz + math.sin(ang) * 1.2 * (i > 0)], d,
                    L * (1.0 if i == 0 else rng.uniform(0.45, 0.75)), 2.6 if i == 0 else 1.6, "crystal", tip=0.3, segs=2)
    s.bone("head", "body", [0, 34, -40])
    s.blob("head", [0, 35, -47], [10, 8, 9], "hide", n=4)
    s.blob("head", [0, 38, -45], [9, 5, 8], "shell", n=3)
    s.tube("head", [[0, 35, -52], [0, 33, -60], [0, 30, -67]], [7.5, 6, 3.8], "horn")
    for x in (-1, 1):
        s.box("head", [x * 6.8, 39.5, -53], [4.5, 2.2, 5], "rock", rot=[-8, 0, x * 12])
        s.box("head", [x * 7.6, 37.3, -53.5], [1.3, 1.4, 2], "eye")
        s.spike("head", [x * 7, 30, -57], [x * 0.45, 0.45, -0.75], 16, 2.3, "bone", bend=(x * 1, 5, -1), segs=4)
        s.spike("head", [x * 7, 42, -44], [x * 0.5, 0.45, 0.7], 11, 2, "horn", bend=(0, -2, 2))
        for z in (-58, -55, -52, -49):
            s.spike("head", [x * 4.5, 28.8, z], [0, -1, 0], 2.4, 0.6, "teeth")
    s.bone("jaw", "head", [0, 28, -44])
    s.tube("jaw", [[0, 27, -45], [0, 26, -53], [0, 25, -61]], [6.2, 5, 3.6], "hide")
    s.box("jaw", [0, 29.0, -52], [6.5, 0.8, 14], "mouth")
    for x in (-1, 1):
        for z in (-59, -56, -53, -50, -47):
            s.spike("jaw", [x * 3.8, 29, z], [0, 1, 0], 2, 0.55, "teeth")
    for side, z in (("front", -22), ("back", 22)):
        leg, shin, foot = f"left_{side}_leg", f"left_{side}_shin", f"left_{side}_foot"
        s.bone(leg, "body", [16, 32, z])
        s.tube(leg, [[16, 33, z], [17, 25, z], [17, 17, z]], [7.2, 6.5, 6], "hide")
        s.blob(leg, [20, 27, z], [3, 6, 6], "shell", n=3)
        s.bone(shin, leg, [17, 16, z])
        s.tube(shin, [[17, 17, z], [17, 10, z], [17, 4.5, z]], [6, 5.6, 6], "hide")
        s.box(shin, [17, 12, z], [12.5, 4, 12.5], "shell", rot=[0, 45, 0])
        s.bone(foot, shin, [17, 4, z])
        s.blob(foot, [17, 2.6, z - 1.5], [7.5, 2.6, 8.5], "hide", n=3)
        for dx in (-4, 0, 4):
            s.spike(foot, [17 + dx, 1.8, z - 8], [dx * 0.05, -0.2, -1], 4, 1.6, "claw", tip=0.3, segs=2)
    s.mirror(["left_front_leg", "left_front_shin", "left_front_foot", "left_back_leg", "left_back_shin", "left_back_foot"])
    s.bone("tail", "body", [0, 34, 30])
    s.tube("tail", [[0, 33, 29], [0, 33, 38], [0, 32, 46]], [7.5, 6.6, 5.8], "hide")
    for z in (34, 41):
        s.blob("tail", [0, 38, z], [4.5, 2.5, 3.5], "shell", n=3)
    s.bone("tail2", "tail", [0, 32, 46])
    s.tube("tail2", [[0, 32, 46], [0, 31.5, 54], [0, 31, 62]], [5.8, 5, 4.5], "hide")
    s.blob("tail2", [0, 36, 53], [3.5, 2, 3], "shell", n=3)
    s.bone("tail_club", "tail2", [0, 31, 62])
    s.blob("tail_club", [0, 32, 69], [9.5, 7.5, 8.5], "rock", n=5)
    for d in ((1, 0.3, 0.1), (-1, 0.3, 0.1), (0.6, 0.8, 0.3), (-0.6, 0.8, 0.3), (0.7, -0.5, 0.4), (-0.7, -0.5, 0.4), (0, 0.4, 1), (0, 1, 0)):
        dd = np.array(d) / np.linalg.norm(d)
        s.spike("tail_club", (np.array([0, 32, 69]) + dd * np.array([8, 6, 7])).tolist(), dd, 7, 2, "bone", tip=0.2, segs=2)
    pal = {"hide": "#5b5144", "belly": "#857861", "scale": "#6a5d4c", "bone": "#d6cbb0", "glow": "#58eeff",
           "flesh": "#6e2b2b", "teeth": "#ebe3cb", "eye": "#ffd447", "dark": "#1d1a17", "membrane": "#3d3a33",
           "rock": "#7b776c", "shell": "#62594d"}
    return s, pal


def skyreaver():
    """Storm wyvern: long-necked flyer with spar-and-membrane wings full of glowing veins, a swept crest,
    taloned legs and a bladed tail."""
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("body", "root", [0, 44, 0])
    s.blob("body", [0, 50, 3], [9, 7.5, 15], "hide")
    s.blob("body", [0, 47, -7], [7.5, 7.5, 8], "scale", n=4)
    s.blob("body", [0, 54, -6], [10, 5, 6], "scale", n=3)     # flight muscles
    for z in np.arange(-8, 18, 4.5):
        s.spike("body", [0, 56.5 - z * 0.05, z], [0, 1, 0.8], 5.5 - z * 0.1, 1.2, "horn", segs=2)
    s.bone("neck1", "body", [0, 52, -14])
    s.tube("neck1", [[0, 53, -12], [0, 55, -18], [0, 57, -24]], [5.2, 4.8, 4.4], "scale")
    s.bone("neck2", "neck1", [0, 56, -24])
    s.tube("neck2", [[0, 57, -24], [0, 62, -27], [0, 67, -29]], [4.4, 4.2, 4.2], "scale")
    for y, z in ((60, -24), (64, -26)):
        s.spike("neck2", [0, y + 3, z + 2], [0, 0.6, 1], 4, 1, "horn", segs=2)
    s.bone("head", "neck2", [0, 68, -28])
    s.blob("head", [0, 72, -34], [6.2, 4.8, 7.5], "hide", n=4)
    s.tube("head", [[0, 71.5, -38], [0, 70.5, -44], [0, 69.5, -50]], [4.5, 3.4, 2.1], "scale", flat=0.85)
    for x in (-1, 1):
        s.box("head", [x * 5.2, 73.4, -38], [1.2, 1.3, 3], "eye", rot=[0, x * 12, 0])
        s.tube("head", [[x * 4.5, 75.5, -42], [x * 5.8, 75.5, -36], [x * 5, 75, -30]], [1.1, 1.3, 1.1], "bone")
        s.spike("head", [x * 3.5, 76, -31], [x * 0.35, 0.45, 1], 16, 1.5, "horn", bend=(x * 1, -2, 0), segs=4)
        _fan_plate(s, "head", [x * 2.0, 76.5, -31], [x * 0.2, 0.55, 1], 13, 4, "membrane")
        for z in np.arange(-49, -38, 2):
            s.spike("head", [x * (1.8 + (z + 50) * 0.12), 67.2, z], [0, -1, -0.2], 2.4, 0.45, "teeth")
    s.spike("head", [0, 77, -33], [0, 0.4, 1], 19, 1.8, "horn", bend=(0, 2, 0), segs=4)
    s.bone("jaw", "head", [0, 67, -32])
    s.tube("jaw", [[0, 66.5, -33], [0, 65.8, -42], [0, 65.5, -50]], [3.6, 2.8, 1.8], "hide", flat=0.8)
    s.box("jaw", [0, 67.4, -41], [3.8, 0.6, 15], "mouth")
    for x in (-1, 1):
        for z in np.arange(-48.5, -36, 2.1):
            s.spike("jaw", [x * (1.4 + (z + 50) * 0.1), 67.3, z], [0, 1, -0.1], 2, 0.4, "teeth")
    # wings (left built, mirrored)
    s.bone("left_wing", "body", [10, 50, -6])
    s.tube("left_wing", [[8, 51, -6], [19, 52, -6], [30, 51.5, -5]], [3.6, 3, 2.6], "hide")
    for x0, x1, z0, z1 in ((9, 30, -4, 8), (9, 26, 8, 14), (9, 19, 14, 19)):
        s.box("left_wing", [(x0 + x1) / 2, 50.5, (z0 + z1) / 2], [x1 - x0, 0.6, z1 - z0], "membrane")
    s.bone("left_wing_fore", "left_wing", [30, 50, -6])
    s.tube("left_wing_fore", [[30, 51.5, -5], [41, 52, -5.5], [52, 51.5, -6]], [2.6, 2.3, 1.9], "hide")
    for x0, x1, z0, z1 in ((30, 52, -4, 10), (30, 46, 10, 17), (30, 40, 17, 21)):
        s.box("left_wing_fore", [(x0 + x1) / 2, 50.8, (z0 + z1) / 2], [x1 - x0, 0.5, z1 - z0], "membrane")
    s.bone("left_wing_tip", "left_wing_fore", [52, 51, -6])
    s.tube("left_wing_tip", [[52, 51.5, -6], [64, 51.5, -5], [77, 51, -2]], [1.8, 1.3, 0.7], "bone")
    s.spike("left_wing_tip", [52.5, 52, -7], [0.2, 0.2, -1], 6, 1.1, "claw", bend=(0, -1, 0), segs=2)
    for x0, x1, z0, z1 in ((52, 64, -5, 10), (52, 58, 10, 15), (64, 72, -4, 4), (72, 76, -3, 0)):
        s.box("left_wing_tip", [(x0 + x1) / 2, 51.0, (z0 + z1) / 2], [x1 - x0, 0.45, z1 - z0], "membrane")
    s.bone("left_wing_spar", "left_wing_fore", [51, 51, -6])
    s.tube("left_wing_spar", [[51.5, 51.4, -5], [49, 51.2, 9], [46, 51, 24]], [1.6, 1.2, 0.6], "bone")
    s.box("left_wing_spar", [48, 51.0, 14], [5, 0.45, 18], "membrane")
    s.bone("left_leg", "body", [7, 38, 10])
    s.tube("left_leg", [[7, 41, 9], [7.5, 33, 12], [7, 27, 11]], [4.2, 3.6, 2.9], "hide")
    s.bone("left_shin", "left_leg", [7, 26, 10])
    s.tube("left_shin", [[7, 27, 11], [7, 20, 9], [7, 13, 9]], [2.6, 2.2, 1.9], "scale")
    s.bone("left_foot", "left_shin", [7, 12, 10])
    s.blob("left_foot", [7, 11, 8.5], [2.6, 2, 3.4], "scale", n=3)
    for dx in (-2.4, 0, 2.4):
        s.spike("left_foot", [7 + dx, 10, 6], [dx * 0.1, -0.6, -1], 7, 1.1, "claw", bend=(0, -2, 0), segs=3)
    s.spike("left_foot", [7, 10, 11], [0, -0.7, 1], 5, 1, "claw", bend=(0, -1.5, 0), segs=2)
    s.mirror(["left_wing", "left_wing_fore", "left_wing_tip", "left_wing_spar", "left_leg", "left_shin", "left_foot"])
    s.bone("tail", "body", [0, 42, 20])
    s.tube("tail", [[0, 46, 17], [0, 44.5, 27], [0, 43, 36]], [5.6, 4.6, 3.8], "hide")
    s.bone("tail2", "tail", [0, 41, 36])
    s.tube("tail2", [[0, 43, 36], [0, 42, 44], [0, 41, 52]], [3.8, 3.2, 2.6], "scale")
    s.bone("tail3", "tail2", [0, 40, 52])
    s.tube("tail3", [[0, 41, 52], [0, 40.5, 60], [0, 40, 68]], [2.6, 2.1, 1.7], "hide")
    for bn, z in (("tail", 26), ("tail2", 44), ("tail3", 60)):
        s.spike(bn, [0, 44 + (40 - z) * 0.05 + 2.5, z], [0, 1, 0.9], 4, 1, "horn", segs=2)
    s.bone("tail_tip", "tail3", [0, 40, 68])
    s.tube("tail_tip", [[0, 40, 68], [0, 40, 76], [0, 40, 85]], [1.7, 1.4, 0.4], "bone")
    for x in (-1, 1):
        _fan_plate(s, "tail_tip", [0, 40, 69], [x * 0.9, 0, 1], 12, 3.4, "membrane")
        s.spike("tail_tip", [x * 1, 40, 72], [x * 1, 0.1, 0.5], 7, 1, "horn", segs=2)
    pal = {"hide": "#2d3448", "belly": "#5e6880", "scale": "#3a4664", "bone": "#cbc5b9", "glow": "#6fe8ff",
           "flesh": "#7a2c45", "teeth": "#f2ecdf", "eye": "#a8f7ff", "dark": "#10131c", "membrane": "#3f3a5e",
           "rock": "#555", "shell": "#444", "veins": True, "glow_membrane": True}
    return s, pal


def tidewrath():
    """Abyssal serpent: rises from a coiled body, spreads a ribbed glowing frill, hunts with a lure on a stalk
    and needle teeth. Bioluminescent spots run down its flanks."""
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("body0", "root", [0, 9, 0])
    s.blob("body0", [0, 10, 1], [12, 9, 11], "scale", n=4)
    s.tube("body0", [[-9, 7, 6], [-11, 6, -4], [-4, 6, -10], [6, 6, -8], [11, 6, 2]], [6, 6, 5.5, 5, 4.5], "scale")
    s.bone("rise1", "body0", [0, 18, -6])
    s.tube("rise1", [[0, 16, -3], [0, 25, -6], [0, 34, -8]], [9, 8.6, 8.2], "scale")
    s.bone("rise2", "rise1", [0, 34, -7])
    s.tube("rise2", [[0, 34, -8], [0, 42, -8.5], [0, 50, -9]], [8.2, 7.8, 7.3], "scale")
    s.bone("rise3", "rise2", [0, 50, -8])
    s.tube("rise3", [[0, 50, -9], [0, 57, -10], [0, 63, -11]], [7.3, 6.9, 6.5], "scale")
    for bn, y0, y1, r in (("rise1", 18, 34, 8.6), ("rise2", 34, 50, 7.8), ("rise3", 50, 63, 6.9)):
        for y in np.arange(y0 + 2, y1, 4):
            _flat_plate(s, bn, [0, y, -8 + r * 0.9], [0, 0.3, 1], 4.5, 3.5, "fin")
            for x in (-1, 1):
                s.box(bn, [x * r * 0.97, y, -8], [0.6, 0.9, 0.9], "lamp")
    s.bone("hood", "rise3", [0, 52, -10])
    for a in np.linspace(-84, 84, 11):                      # ribbed frill
        ar = math.radians(a)
        d = [math.sin(ar), math.cos(ar), 0.18]
        base = [math.sin(ar) * 3.5, 57, -9.5]
        L = 24 - abs(a) * 0.08
        s.spike("hood", base, d, L + 2, 1.0, "bone", segs=3, tip=0.3, bend=(0, 0, 2.5))
        _fan_plate(s, "hood", base, d, L, 5.6, "membrane", thin=0.3)
        s.box("hood", (np.array(base) + np.array(d) / np.linalg.norm(d) * (L + 1.5)).tolist(), [1.4, 1.4, 1.4], "lamp")
    s.bone("head", "rise3", [0, 64, -10])
    s.blob("head", [0, 70, -19], [7.5, 6, 10], "hide", n=4)
    s.tube("head", [[0, 69, -26], [0, 68, -30], [0, 67, -34]], [5.2, 4.3, 3.2], "scale")
    for x in (-1, 1):
        s.box("head", [x * 6.4, 72, -24], [1.4, 2.2, 3.2], "eye", rot=[0, x * 15, 0])
        s.tube("head", [[x * 5, 75, -27], [x * 6.5, 75.5, -21], [x * 6, 75, -14]], [1.1, 1.4, 1.2], "bone")
        s.spike("head", [x * 4.5, 66, -31], [x * 0.35, -0.6, -0.5], 11, 0.65, "hide", bend=(x * 1, -2, 0), segs=3)
        s.box("head", [x * 8.5, 58.5, -38], [1.8, 1.8, 1.8], "lamp")
        for z in np.arange(-33, -21, 1.8):
            s.spike("head", [x * (2.2 + (z + 34) * 0.25), 64.6, z], [0, -1, -0.25], 3.6, 0.35, "teeth", segs=2)
        _flat_plate(s, "head", [x * 7.2, 70, -15], [x * 0.0 + 0.0001, 0.2, 1], 7, 4, "fin")
    s.tube("head", [[0, 76, -18], [0, 83, -23], [0, 86, -31], [0, 84, -37]], [1.1, 0.9, 0.75, 0.6], "hide")
    s.blob("head", [0, 82, -38], [2.2, 2.2, 2.2], "lamp", n=3)
    s.bone("jaw", "head", [0, 62, -16])
    s.tube("jaw", [[0, 62.5, -16], [0, 61, -25], [0, 60, -34]], [5.2, 4.2, 2.8], "hide")
    s.box("jaw", [0, 64.4, -25], [6.5, 0.7, 16], "mouth")
    for x in (-1, 1):
        for z in np.arange(-33, -19, 1.9):
            s.spike("jaw", [x * (1.8 + (z + 34) * 0.22), 64.2, z], [0, 1, -0.3], 3.2, 0.35, "teeth", segs=2)
    tails = [("tail1", "body0", [0, 10, 10], [0, 10, 28], 9.5, 8.5), ("tail2", "tail1", [0, 8, 28], [0, 8, 46], 8.5, 7.5),
             ("tail3", "tail2", [0, 7, 46], [0, 7, 64], 7.5, 6.2), ("tail4", "tail3", [0, 6, 64], [0, 6, 82], 6.2, 5),
             ("tail5", "tail4", [0, 5, 82], [0, 5, 98], 5, 3.8)]
    for bn, par, p0, p1, r0, r1 in tails:
        s.bone(bn, par, p0)
        mid = [(p0[i] + p1[i]) / 2 for i in range(3)]
        s.tube(bn, [p0, mid, p1], [r0, (r0 + r1) / 2, r1], "scale", flat=0.9)
        for z in np.linspace(p0[2] + 2, p1[2] - 2, 3):
            t = (z - p0[2]) / (p1[2] - p0[2])
            rr = r0 + (r1 - r0) * t
            _flat_plate(s, bn, [0, p0[1] + rr * 0.85, z], [0, 1, 0.9], 3 + rr * 0.35, 4.5, "fin")
            for x in (-1, 1):
                s.box(bn, [x * rr * 0.97, p0[1] + rr * 0.15, z], [0.6, 0.9, 0.9], "lamp")
    s.bone("tail_fin", "tail5", [0, 4, 98])
    s.tube("tail_fin", [[0, 5, 98], [0, 5, 106]], [3.8, 1.6], "scale")
    _flat_plate(s, "tail_fin", [0, 6, 99], [0, 0.75, 1], 15, 7, "fin")
    _flat_plate(s, "tail_fin", [0, 4, 99], [0, -0.45, 1], 12, 6, "fin")
    pal = {"hide": "#1f3b4d", "belly": "#6c9497", "scale": "#2a5b6b", "bone": "#d6dccb", "glow": "#46ffd8",
           "flesh": "#5c1f3a", "teeth": "#e8f4f0", "eye": "#86ffec", "dark": "#081418", "membrane": "#1c5864",
           "rock": "#445", "shell": "#334", "glow_membrane": True}
    return s, pal


def magmaroth():
    """Basalt titan: a hunched giant of cooling rock split by glowing magma seams, with a smoking crater on its
    back, curled horns and fists like boulders."""
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("hips", "root", [0, 32, 0])
    s.blob("hips", [0, 33, 0], [13, 6, 9], "magma", n=4)
    s.bone("torso", "hips", [0, 36, 0])
    s.blob("torso", [0, 45, -1], [13.5, 9, 10.5], "magma")
    s.blob("torso", [0, 58, -3], [19, 10, 12.5], "magma", rot=[8, 0, 0])
    s.blob("torso", [0, 66, 4], [13, 7, 9], "rock", n=4)
    for x in (-1, 1):                                          # trapezius rock humps (the pauldrons ride on the arms)
        s.blob("torso", [x * 12, 66, 1], [7, 5, 7], "rock", n=3)
    for x, y, z, rx in ((-8.5, 58, -15.5, 20), (8.5, 58, -15.5, 20), (-7, 45, -12.5, 5), (7, 45, -12.5, 5)):
        s.box("torso", [x, y, z], [9, 7.5, 2.8], "rock", rot=[rx, x * 1.2, 0])
    s.box("torso", [0, 52, -14.6], [8, 13, 1.5], "lamp", rot=[10, 0, 0])     # molten core behind a rib cage
    for y in (47, 51.5, 56):
        s.box("torso", [0, y, -16.2], [11, 1.6, 2.2], "rock", rot=[10, 0, 0], pivot=[0, 52, -14.6])
    s.box("torso", [0, 51.5, -16.4], [1.8, 13, 2.2], "rock", rot=[10, 0, 0], pivot=[0, 52, -14.6])
    for x in (-1, 1):                                          # glowing seams running down the flanks
        s.box("torso", [x * 14.5, 50, -6], [0.8, 14, 1.2], "lamp", rot=[0, 0, -x * 8])
    s.bone("vent", "torso", [0, 64, 8])
    for a in np.arange(0, 360, 36):
        ar = math.radians(a)
        base = [math.sin(ar) * 6.5, 70, 10 + math.cos(ar) * 6.5]
        s.spike("vent", base, [math.sin(ar) * 0.45, 1, math.cos(ar) * 0.45], 6 + 2 * (a % 72 == 0), 2.4, "rock", tip=0.45, segs=2)
    s.blob("vent", [0, 69, 10], [7, 3, 7], "rock", n=3)
    s.box("vent", [0, 72.2, 10], [8, 1.5, 8], "lamp", rot=[0, 45, 0])
    s.box("vent", [0, 72.0, 10], [9, 1.4, 9], "lamp")
    s.bone("head", "torso", [0, 66, -8])
    s.blob("head", [0, 70, -15], [8, 6.5, 8], "magma", n=4)
    s.box("head", [0, 74.6, -18.5], [14, 3, 7.5], "rock", rot=[-14, 0, 0])            # heavy brow
    s.box("head", [0, 76.2, -14], [9, 2.2, 8], "rock", rot=[-6, 0, 0])
    for x in (-1, 1):
        s.spike("head", [x * 6, 74.5, -13], [x * 0.85, 0.5, 0.15], 22, 2.8, "horn", bend=(0, 6, 8), segs=5)
        s.box("head", [x * 3.9, 71.6, -22.9], [3.0, 1.5, 0.6], "lamp")
        s.box("head", [x * 3.9, 71.6, -22.5], [3.6, 2.1, 0.4], "dark")
        s.spike("head", [x * 7, 67, -19], [x * 0.8, -0.2, -0.3], 6, 1.5, "rock", segs=2)
        s.spike("head", [x * 4, 66, -21], [x * 0.3, -1, -0.4], 4, 1.2, "rock", segs=2)
    s.bone("jaw", "head", [0, 65, -12])
    s.tube("jaw", [[0, 64, -13], [0, 63, -18], [0, 62, -22]], [5, 4.4, 3.8], "magma")
    s.box("jaw", [0, 66.3, -18], [6, 0.7, 8], "mouth")
    for x in (-1, 1):
        for k, z in enumerate((-15, -18, -21)):
            s.spike("jaw", [x * (4.2 - k * 0.6), 65.5, z], [x * 0.2, 1, -0.2], 4.5 - k * 0.5, 0.9, "teeth", segs=2)
    s.spike("jaw", [0, 61, -21], [0, -1, -0.5], 5, 1.6, "rock", segs=2)                           # chin spike
    s.bone("left_arm", "torso", [23, 61, -2])
    s.tube("left_arm", [[23, 63, -2], [25.5, 52, -1.5], [26.5, 43, -2]], [6.8, 6.2, 5.6], "magma")
    s.blob("left_arm", [25, 67, -2], [9.5, 7, 9.5], "rock", n=4)                                 # boulder pauldron
    s.box("left_arm", [28, 71.5, -2], [7, 2.5, 11], "rock", rot=[0, 0, -25])
    for z, L in ((-6, 10), (-1, 13), (4, 9)):
        s.spike("left_arm", [27, 72, z], [0.35, 1, 0.1], L, 1.9, "horn", tip=0.2, segs=2)
    s.blob("left_arm", [30.5, 54, -2], [3.2, 8, 6], "rock", n=3)
    s.box("left_arm", [30.8, 50, -2], [0.8, 9, 1.2], "lamp", rot=[0, 0, 6])
    s.bone("left_forearm", "left_arm", [26.5, 42, -2])
    s.tube("left_forearm", [[26.5, 43, -2], [27.5, 34, -2.5], [27, 25, -3]], [6.2, 6.8, 7.2], "magma")
    s.blob("left_forearm", [31, 33, -3], [3.6, 9.5, 7.5], "rock", n=3)                          # gauntlet slabs
    s.blob("left_forearm", [27, 33, -9.5], [6, 8.5, 2.6], "rock", n=3)
    for y in (39, 33, 27):
        s.spike("left_forearm", [33.5, y, 0], [1, 0.35, 0.4], 5.5, 1.8, "rock", tip=0.3, segs=2)
    s.bone("left_hand", "left_forearm", [26, 22, -2])
    s.blob("left_hand", [27, 18, -3], [9, 7, 9], "rock", n=4)
    for x in (21, 24.5, 28, 31.5):
        s.blob("left_hand", [x, 15.5, -11], [2, 2.4, 2], "rock", n=2)
        s.box("left_hand", [x, 17.5, -11.6], [1.6, 0.6, 0.6], "lamp")                            # glowing knuckle cracks
    s.spike("left_hand", [21, 19, -8], [-0.6, -0.4, -0.7], 4, 1.8, "rock", segs=2)              # thumb
    s.bone("left_leg", "root", [10, 32, 0])
    s.tube("left_leg", [[10, 33, 0], [10.5, 26, 0], [11, 19, 0]], [7.6, 7, 6.5], "magma")
    s.blob("left_leg", [13.5, 27, -2.5], [4.5, 7, 5], "rock", n=3)                              # thigh slab
    s.bone("left_shin", "left_leg", [11, 18, 0])
    s.tube("left_shin", [[11, 19, 0], [11, 12, 0], [11, 6, 0]], [6.5, 6.2, 6], "magma")
    s.box("left_shin", [11, 15, -6], [9, 7, 2.5], "rock", rot=[8, 0, 0])
    s.bone("left_foot", "left_shin", [11, 5, 0])
    s.blob("left_foot", [11, 2.8, -3], [8, 2.8, 10], "rock", n=4)
    for dx in (-4.5, 0, 4.5):
        s.spike("left_foot", [11 + dx, 2, -12], [0, -0.3, -1], 3.5, 1.8, "claw", tip=0.3, segs=2)
    s.mirror(["left_arm", "left_forearm", "left_hand", "left_leg", "left_shin", "left_foot"])
    s.bone("tail", "hips", [0, 30, 8])
    s.tube("tail", [[0, 31, 7], [0, 27, 18], [0, 22, 28], [0, 18, 37]], [6.2, 5, 3.8, 2.2], "magma")
    for z, y in ((14, 33), (22, 29), (30, 24)):
        s.spike("tail", [0, y, z], [0, 1, 0.5], 5, 1.5, "rock", tip=0.3, segs=2)
    pal = {"hide": "#3a322e", "belly": "#4a3d36", "scale": "#3a322e", "bone": "#bfae95", "glow": "#ff7d1f",
           "flesh": "#d2501c", "teeth": "#e8dccb", "eye": "#ffd27a", "dark": "#120e0c", "membrane": "#4a2a20",
           "rock": "#2f2a28", "shell": "#3d3531"}
    return s, pal


def broodmother():
    """Hive queen: a glossy armoured arachnid horror with arched legs, slicing pincers, a cluster of red eyes,
    and a glowing egg sac slung under its swollen abdomen."""
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("body", "root", [0, 40, 0])
    s.blob("body", [0, 45, -3], [11.5, 8, 13], "chitin")
    s.blob("body", [0, 50, -4], [8, 4, 9], "chitin", n=3)
    for x in (-1, 1):
        for z in (-10, -3, 4):
            s.spike("body", [x * 5, 52, z], [x * 0.3, 1, 0.4], 4, 1, "horn", segs=2)
    s.bone("abdomen", "body", [0, 42, 10])
    s.blob("abdomen", [0, 54, 27], [16, 17, 19], "chitin", n=6, rot=[-25, 0, 0])
    s.blob("abdomen", [0, 40, 26], [10.5, 7.5, 12], "eggs", n=4, rot=[-10, 0, 0])
    for z in (16, 24, 32, 40):                               # armour bands across the abdomen
        s.seg("abdomen", [-15.5, 54 + (z - 27) * 0.45, z], [15.5, 54 + (z - 27) * 0.45, z], 1.6, "chitin", flat=1.0)
    for a in np.arange(-60, 61, 30):                         # back spines
        ar = math.radians(a)
        s.spike("abdomen", [math.sin(ar) * 9, 66 + math.cos(ar) * 3, 30], [math.sin(ar) * 0.6, 1, 0.3], 6, 1.4, "horn", segs=2)
    for x in (-1, 1):
        for y, z in ((48, 18), (55, 34), (46, 36), (60, 22)):
            s.blob("abdomen", [x * 14.5, y, z], [1.5, 1.5, 1.5], "lamp", n=2)
    s.spike("abdomen", [0, 50, 44], [0, -0.3, 1], 6, 2, "horn", segs=2)
    s.bone("head", "body", [0, 40, -16])
    s.blob("head", [0, 41, -22], [8, 6.5, 7], "chitin", n=4)
    for (x, y, z, r) in ((2, 45, -28.6, 1.3), (5, 44, -27.8, 1.1), (3.5, 47.8, -27.2, 1.0), (6.7, 46.6, -26.3, 0.9), (1.2, 42.6, -28.8, 0.8)):
        for sx in (-1, 1):
            s.box("head", [sx * x, y, z], [2 * r, 2 * r, 1.0], "eye")
    s.box("head", [0, 49, -26.5], [1.6, 1.6, 1.0], "eye")
    s.bone("left_mandible", "head", [5, 34, -28])
    s.blob("left_mandible", [5, 36, -28], [2.5, 3, 2.5], "chitin", n=3)
    s.spike("left_mandible", [5, 35, -29], [0.1, -0.55, -1], 13, 1.8, "claw", bend=(-1.5, -2, 0), segs=4)
    s.bone("left_pincer", "body", [11, 42, -18])
    s.tube("left_pincer", [[11, 42, -18], [12, 42.5, -24], [13, 42, -30]], [2.9, 2.6, 2.4], "chitin")
    s.bone("left_pincer_claw", "left_pincer", [13, 42, -30])
    s.blob("left_pincer_claw", [13, 42, -32], [3.2, 3.2, 3.4], "chitin", n=3)
    s.spike("left_pincer_claw", [13, 43.5, -34], [0, 0.1, -1], 17, 2.2, "claw", bend=(-2.5, 0, 0), segs=4)
    s.spike("left_pincer_claw", [13.4, 40.6, -34], [0.15, -0.25, -1], 11, 1.5, "claw", bend=(-2, 1.5, 0), segs=3)
    names = ["left_mandible", "left_pincer", "left_pincer_claw"]
    for i, z in enumerate((-10, 2, 14)):
        leg, tip = f"left_leg{i}", f"left_leg{i}_tip"
        s.bone(leg, "body", [12, 44, z])
        s.tube(leg, [[11, 44, z], [24, 61, z], [36, 70, z]], [3.4, 3, 2.6], "chitin")
        s.spike(leg, [30, 67, z], [0.2, 1, 0], 4, 0.8, "horn", segs=2)
        s.spike(leg, [22, 60, z], [-0.4, 1, 0], 3, 0.7, "horn", segs=2)
        s.bone(tip, leg, [36, 70, z])
        s.blob(tip, [36, 70, z], [3, 3, 3], "chitin", n=3)
        # jointed lower leg: tibia out to a spiked knee, then the tarsus angling back in to a hooked claw
        s.tube(tip, [[36, 70, z], [40, 52, z]], [2.6, 2.3], "chitin")
        s.blob(tip, [40, 52, z], [2.7, 2.7, 2.7], "chitin", n=3)
        s.spike(tip, [41.5, 53, z], [1, 0.7, 0], 4, 1.0, "horn", segs=2)
        s.tube(tip, [[40, 52, z], [39.5, 34, z], [36.5, 20, z]], [2.2, 1.9, 1.6], "chitin")
        s.blob(tip, [36.5, 20, z], [2, 2, 2], "chitin", n=2)
        s.tube(tip, [[36.5, 20, z], [34, 6, z]], [1.5, 1.2], "chitin")
        s.spike(tip, [34, 6.5, z], [-0.2, -1, -0.05], 6, 1.3, "claw", bend=(-1, 0, 0), segs=2)
        for y in (62, 46, 38, 28, 14):
            s.spike(tip, [40.5 if y > 45 else 39 if y > 25 else 36.5, y, z], [1, 0.25, 0], 2.5, 0.45, "dark", segs=1)
        names += [leg, tip]
    s.mirror(names)
    pal = {"hide": "#2b2433", "belly": "#7a3d55", "scale": "#2b2433", "bone": "#b9a88f", "glow": "#cf6bff",
           "flesh": "#5a1f3d", "teeth": "#e6dcc8", "eye": "#ff3d63", "dark": "#0b080c", "membrane": "#4a2150",
           "rock": "#2a2230", "shell": "#2a2230"}
    return s, pal


def parasite():
    """Small hive crawler that drops from the Broodmother's sac."""
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("body", "root", [0, 4, 0])
    s.blob("body", [0, 4.6, 0.5], [3.2, 2.2, 4], "chitin", n=4)
    s.blob("body", [0, 4.2, 3], [2.2, 1.6, 2.2], "eggs", n=3)
    s.bone("head", "body", [0, 4, -4])
    s.blob("head", [0, 4.2, -5.6], [2.2, 1.8, 2.4], "chitin", n=3)
    for x in (-1, 1):
        s.box("head", [x * 0.9, 5.3, -7.7], [0.7, 0.7, 0.4], "eye")
        s.spike("head", [x * 1.0, 3.2, -7.4], [x * 0.1, -0.5, -1], 2.4, 0.4, "claw", segs=2)
    names = []
    for i, z in enumerate((-3, 0, 3)):
        leg = f"left_leg{i}"
        s.bone(leg, "body", [3, 4, z])
        s.tube(leg, [[2.6, 4.5, z], [5, 6, z + 0.3], [6.4, 0.2, z + 0.6]], [0.55, 0.45, 0.28], "chitin", octa=False)
        names.append(leg)
    s.mirror(names)
    pal = {"hide": "#2b2433", "belly": "#7a3d55", "scale": "#23202a", "bone": "#b9a88f", "glow": "#cf6bff",
           "flesh": "#5a1f3d", "teeth": "#e6dcc8", "eye": "#ff3d63", "dark": "#0b080c", "membrane": "#4a2150",
           "rock": "#2a2230", "shell": "#2a2230"}
    return s, pal


def voltspine():
    """Storm runner: a long, low, sprawling reptile with a hammer-crested head, a double row of tall conductor
    spines down its back that crackle with stored lightning, armoured flank plates and a whip tail ending in a
    forked prong."""
    s = Sculpt()
    s.bone("root", None, [0, 0, 0])
    s.bone("body", "root", [0, 26, 0])
    s.blob("body", [0, 26, 2], [13, 8.5, 24], "hide", n=8)
    s.blob("body", [0, 31, 0], [11, 5, 21], "scale", n=6)
    s.blob("body", [0, 21, 2], [10, 4, 20], "hide", n=5)                     # belly
    for x in (-1, 1):                                                       # flank armour plates
        for z in (-14, -5, 4, 13):
            s.box("body", [x * 12.5, 27, z], [2.2, 7, 8.5], "scale", rot=[0, 0, x * 18])
            s.box("body", [x * 13.6, 24.5, z + 1], [1.2, 1.2, 6.5], "bone", rot=[0, 0, x * 18])
    s.bone("spines", "body", [0, 34, 0])
    for i, z in enumerate(np.linspace(-20, 20, 7)):                          # conductor spines, tallest mid-back
        L = 14 + 9 * math.sin((i + 0.5) / 7 * math.pi)
        for x in (-1, 1):
            s.spike("spines", [x * 3.4, 33, z], [x * 0.22, 1, 0.12], L, 1.5, "crystal", bend=(x * 0.6, 0, 1.5), segs=3, tip=0.12)
            s.spike("spines", [x * 3.4, 32.5, z], [x * 0.2, 1, 0.1], L * 0.35, 2.1, "horn", segs=1)
        s.seg("spines", [-3.4, 33, z], [3.4, 33, z], 0.9, "bone")
    s.bone("chest", "body", [0, 27, -20])
    s.blob("chest", [0, 28, -26], [11, 8, 9], "hide", n=6)
    s.blob("chest", [0, 33, -25], [8, 3.5, 8], "scale", n=4)
    for x in (-1, 1):
        s.spike("chest", [x * 3.4, 33, -28], [x * 0.2, 1, 0.2], 9, 1.2, "crystal", segs=2)
    s.bone("neck", "chest", [0, 29, -33])
    s.tube("neck", [[0, 29, -32], [0, 30, -38], [0, 31, -44]], [6.5, 5.8, 5.2], "scale")
    s.blob("neck", [0, 25.5, -38], [4, 2.5, 5], "hide", n=3)
    s.bone("head", "neck", [0, 31, -44])
    s.blob("head", [0, 32, -50], [7, 4.5, 7], "hide", n=5)
    s.tube("head", [[0, 32, -54], [0, 31, -61], [0, 30, -67]], [5.2, 4.4, 3.2], "scale")
    for x in (-1, 1):                                                       # hammer crest with the eyes at its ends
        s.tube("head", [[x * 3, 35, -50], [x * 9, 36, -51], [x * 13, 35.5, -52]], [2.6, 2.2, 2.0], "bone", octa=True)
        s.blob("head", [x * 13.5, 35.5, -52], [2.6, 2.4, 2.6], "horn", n=3)
        s.box("head", [x * 14.2, 35.6, -54.1], [1.6, 1.5, 1.0], "eye")
        s.spike("head", [x * 12, 37, -50], [x * 0.3, 0.6, 0.75], 7, 0.9, "crystal", bend=(0, 1, 1), segs=2)
        for z in np.arange(-66, -54, 2.2):
            s.spike("head", [x * (2.2 + (z + 66) * 0.1), 28.3, z], [0, -1, -0.1], 2.4, 0.45, "teeth")
    s.spike("head", [0, 35.5, -56], [0, 0.4, -1], 8, 1.3, "horn", bend=(0, 1.5, 0), segs=3)
    s.bone("jaw", "head", [0, 28, -48])
    s.tube("jaw", [[0, 27.5, -49], [0, 26.5, -58], [0, 26, -66]], [4.4, 3.6, 2.6], "hide")
    s.box("jaw", [0, 28.6, -58], [4.4, 0.7, 15], "mouth")
    for x in (-1, 1):
        for z in np.arange(-65, -53, 2.4):
            s.spike("jaw", [x * (1.9 + (z + 66) * 0.08), 28.8, z], [0, 1, -0.05], 2.0, 0.4, "teeth")
    names = []
    for side, z, bone_parent in (("front", -24, "chest"), ("back", 16, "body")):
        leg, shin, foot = f"left_{side}_leg", f"left_{side}_shin", f"left_{side}_foot"
        s.bone(leg, bone_parent, [11, 25, z])
        s.tube(leg, [[10, 25, z], [17, 24, z], [23, 21, z]], [5.2, 4.6, 4.2], "hide")
        s.blob(leg, [17, 26.5, z], [4, 2.6, 4], "scale", n=3)
        s.bone(shin, leg, [23, 21, z])
        s.blob(shin, [23, 21, z], [3.6, 3.6, 3.6], "hide", n=3)
        s.tube(shin, [[23, 21, z], [25, 12, z - 1], [25, 4, z - 2]], [4, 3.4, 2.8], "scale")
        s.spike(shin, [25.5, 20, z], [1, 0.6, 0.2], 6, 1.1, "crystal", segs=2)
        s.bone(foot, shin, [25, 4, z - 2])
        s.blob(foot, [25, 2.2, z - 4], [4.2, 2, 5], "hide", n=3)
        for dx in (-3, 0, 3):
            s.spike(foot, [25 + dx, 1.6, z - 8.5], [dx * 0.06, -0.25, -1], 4.5, 0.9, "claw", bend=(0, -1, 0), segs=2)
        s.spike(foot, [22, 1.8, z - 2], [-1, -0.2, -0.3], 3.5, 0.8, "claw", segs=2)
        names += [leg, shin, foot]
    s.mirror(names)
    s.bone("tail", "body", [0, 25, 22])
    s.tube("tail", [[0, 25, 21], [0, 24.5, 32], [0, 24, 42]], [8, 6.8, 5.8], "scale")
    s.bone("tail2", "tail", [0, 24, 42])
    s.tube("tail2", [[0, 24, 42], [0, 23.5, 54], [0, 23, 66]], [5.8, 4.6, 3.6], "hide")
    s.bone("tail3", "tail2", [0, 23, 66])
    s.tube("tail3", [[0, 23, 66], [0, 22.8, 78], [0, 22.6, 89]], [3.6, 2.7, 2.0], "scale")
    for bn, z0, z1, L in (("tail", 26, 40, 10), ("tail2", 46, 62, 7), ("tail3", 70, 84, 4.5)):
        for z in np.linspace(z0, z1, 3):
            for x in (-1, 1):
                s.spike(bn, [x * 2.2, 25 + (90 - z) * 0.07, z], [x * 0.2, 1, 0.4], L * (1 - (z - z0) / 50), 1.0, "crystal", segs=2)
    s.bone("tail_fork", "tail3", [0, 22.6, 89])
    s.blob("tail_fork", [0, 22.6, 91], [2.4, 2, 3], "horn", n=3)
    for x in (-1, 1):
        s.spike("tail_fork", [x * 1.4, 22.6, 92], [x * 0.55, 0.05, 1], 11, 1.3, "bone", bend=(-x * 1.5, 0, 0), segs=3)
        s.spike("tail_fork", [x * 4.2, 22.8, 100.5], [x * 0.1, 0, 1], 4, 0.8, "crystal", segs=2)
    pal = {"hide": "#26313f", "belly": "#7d8796", "scale": "#304a66", "bone": "#c9cbd3", "glow": "#5fd0ff",
           "flesh": "#5a2433", "teeth": "#edeef2", "eye": "#c8f4ff", "dark": "#0a0d12", "membrane": "#2a3550",
           "rock": "#3d4652", "shell": "#2e3a48", "veins": True}
    return s, pal


ALL = {"voltspine": voltspine, "gravemaw": gravemaw, "cragback": cragback, "skyreaver": skyreaver, "tidewrath": tidewrath,
       "magmaroth": magmaroth, "broodmother": broodmother, "parasite": parasite}
