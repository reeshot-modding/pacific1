"""v0.4 kaiju designs (all original): Tidewrath, Magmaroth, Broodmother and the Parasite minion."""
import numpy as np
from gen_core import C, bone, mirrored
from gen_models import teeth_row


def tidewrath():
    """A colossal sea serpent: the front third rears up like a cobra behind a glowing hood, the rest trails behind."""
    L = [bone("root", None, [0, 0, 0]),
         bone("body0", "root", [0, 9, 0], [C([-9, 0, -10], [18, 18, 20], "scale", down="belly_bands"),
                                          C([-1, 18, -6], [2, 4, 3], "bone"), C([-1, 18, 1], [2, 3, 3], "bone"),
                                          C([-11, 4, -6], [2, 8, 12], "membrane"), C([9, 4, -6], [2, 8, 12], "membrane")])]
    rise = [("rise1", "body0", 18, 16, 16, 14, -6), ("rise2", "rise1", 34, 16, 14, 12, -7), ("rise3", "rise2", 50, 14, 12, 10, -8)]
    for name, parent, y0, h, w, d, pz in rise:
        L.append(bone(name, parent, [0, y0, pz], [
            C([-w / 2, y0, pz - d / 2 - 2], [w, h, d], "scale", north="belly_bands"),
            C([-1, y0 + 2, pz + d / 2 - 2], [2, h - 4, 2], "crystal"),
            C([-w / 2 - 1, y0 + 3, pz - 2], [1, h - 6, 4], "bone"), C([w / 2, y0 + 3, pz - 2], [1, h - 6, 4], "bone")]))
    hood = [C([-18, 50, -11], [36, 22, 1], "membrane"), C([-18, 50, -12], [1, 22, 2], "bone"), C([17, 50, -12], [1, 22, 2], "bone")]
    for (x, y) in ((-14, 66), (-9, 69), (8, 69), (13, 66), (-15, 58), (14, 58), (-11, 54), (10, 54)):
        hood.append(C([x, y, -12], [2, 2, 1], "lamp"))
    L.append(bone("hood", "rise3", [0, 52, -10], hood))
    head = [C([-7, 62, -28], [14, 10, 20], "hide", north="face", down="mouth"),
            C([-5, 63, -33], [10, 7, 5], "scale"),
            C([-8, 70, -26], [16, 2, 12], "bone"),
            C([-6, 72, -24], [2, 6, 2], "bone"), C([4, 72, -24], [2, 6, 2], "bone"),
            C([-1, 72, -20], [2, 8, 2], "crystal"), C([-1, 72, -14], [2, 6, 2], "crystal"),
            C([-8, 66, -26], [1, 2, 3], "eye"), C([7, 66, -26], [1, 2, 3], "eye")]
    head += teeth_row(-4, 4, 63, -33)
    L.append(bone("head", "rise3", [0, 64, -10], head))
    jaw = [C([-6, 57, -32], [12, 5, 18], "hide", up="mouth"), C([-4, 57, -34], [8, 4, 2], "scale")]
    jaw += [C([x, 62, -33], [1, 2, 1], "teeth") for x in range(-4, 5, 2)]
    jaw += [C([-2, 52, -30], [1, 5, 1], "lamp"), C([1, 51, -29], [1, 6, 1], "lamp")]   # glowing chin lures
    L.append(bone("jaw", "head", [0, 62, -16], jaw))
    tail = [("tail1", "body0", 10, 16, 18, 10), ("tail2", "tail1", 28, 14, 18, 8), ("tail3", "tail2", 46, 12, 18, 7),
            ("tail4", "tail3", 64, 10, 18, 6), ("tail5", "tail4", 82, 8, 16, 5)]
    for name, parent, z0, w, d, py in tail:
        L.append(bone(name, parent, [0, py, z0], [
            C([-w / 2, 0, z0], [w, w, d], "scale" if z0 % 36 == 10 else "hide", down="belly_bands"),
            C([-1, w, z0 + 4], [2, 3, 3], "crystal"),
            C([-w / 2 - 2, 2, z0 + 4], [2, w // 2, d - 8], "membrane"), C([w / 2, 2, z0 + 4], [2, w // 2, d - 8], "membrane")]))
    L.append(bone("tail_fin", "tail5", [0, 4, 98], [C([-1, 0, 98], [2, 14, 14], "membrane"), C([-10, 3, 100], [20, 1, 10], "membrane"),
                                                    C([-1, 13, 100], [2, 2, 6], "lamp")]))
    pal = {"hide": "#1b2f3a", "scale": "#24465a", "bone": "#c9c2a7", "glow": "#43f5ff", "membrane": "#6a2f4f",
           "belly": "#8aa0a0", "flesh": "#5a2a3a", "teeth": "#eef0e6", "eye": "#b6fffb", "dark": "#081014", "steel": "#888888"}
    return L, pal


def magmaroth():
    """A volcanic brute: basalt hide split by glowing magma, a smoking volcano vent on its back, huge fists."""
    L = [bone("root", None, [0, 0, 0]),
         bone("hips", "root", [0, 32, 0], [C([-12, 28, -8], [24, 10, 16], "rock", north="magma_cracks"), C([-13, 30, -9], [26, 3, 18], "shell")])]
    torso = [C([-13, 36, -10], [26, 12, 20], "rock", north="magma_cracks", south="magma_cracks"),
             C([-17, 48, -13], [34, 18, 24], "rock", north="magma_cracks", east="magma_cracks", west="magma_cracks"),
             C([-10, 50, -14], [20, 10, 1], "magma"),
             C([-22, 58, -11], [10, 10, 20], "shell"), C([12, 58, -11], [10, 10, 20], "shell"),
             C([-20, 68, -6], [3, 6, 3], "dark"), C([17, 68, -6], [3, 6, 3], "dark"),
             C([-18, 66, 2], [2, 5, 2], "dark"), C([16, 66, 2], [2, 5, 2], "dark")]
    for y in range(38, 64, 5):
        torso.append(C([-18, y, -4], [1, 2, 8], "magma")); torso.append(C([17, y, -4], [1, 2, 8], "magma"))
    L.append(bone("torso", "hips", [0, 36, 0], torso))
    L.append(bone("vent", "torso", [0, 64, 8], [
        C([-9, 62, 4], [18, 6, 12], "rock"), C([-7, 68, 5], [14, 5, 10], "rock", north="magma_cracks"),
        C([-5, 73, 6], [10, 4, 8], "shell"), C([-4, 77, 7], [8, 1, 6], "rock", up="glowtop"),
        C([-6, 74, 5], [1, 3, 1], "magma"), C([5, 74, 12], [1, 3, 1], "magma")]))
    head = [C([-7, 64, -22], [14, 10, 14], "rock", north="face", down="mouth"),
            C([-8, 70, -21], [16, 3, 12], "shell"),
            C([-9, 72, -18], [3, 6, 3], "bone"), C([6, 72, -18], [3, 6, 3], "bone"),
            C([-10, 77, -17], [2, 3, 2], "dark"), C([8, 77, -17], [2, 3, 2], "dark"),
            C([-5, 66, -23], [10, 1, 1], "magma")]
    head += teeth_row(-5, 5, 65, -22)
    L.append(bone("head", "torso", [0, 66, -8], head))
    L.append(bone("jaw", "head", [0, 65, -12], [C([-6, 59, -22], [12, 5, 12], "rock", up="glowtop"), C([-5, 63, -23], [10, 1, 1], "teeth")]))
    left = [
        bone("left_arm", "torso", [21, 60, -2], [C([17, 40, -7], [11, 20, 12], "rock", east="magma_cracks"), C([16, 52, -8], [13, 4, 14], "shell")]),
        bone("left_forearm", "left_arm", [22, 42, -2], [C([16, 22, -8], [13, 20, 14], "rock", north="magma_cracks", east="magma_cracks"),
                                                        C([28, 26, -4], [2, 12, 6], "magma"), C([29, 30, -2], [2, 6, 2], "dark")]),
        bone("left_hand", "left_forearm", [22, 22, -2], [C([15, 13, -9], [15, 9, 16], "rock"), C([15, 14, -10], [15, 6, 1], "shell"),
                                                         C([16, 20, -11], [3, 2, 2], "dark"), C([21, 20, -11], [3, 2, 2], "dark"), C([26, 20, -11], [3, 2, 2], "dark")]),
        bone("left_leg", "root", [10, 32, 0], [C([5, 18, -7], [12, 15, 14], "rock", north="magma_cracks"), C([4, 26, -8], [14, 4, 16], "shell")]),
        bone("left_shin", "left_leg", [11, 18, 0], [C([6, 5, -7], [11, 14, 13], "rock", north="magma_cracks"), C([5, 12, -8], [13, 3, 15], "magma")]),
        bone("left_foot", "left_shin", [11, 5, 0], [C([3, 0, -12], [16, 5, 20], "rock"), C([3, 0, -15], [3, 3, 3], "dark"),
                                                    C([9, 0, -15], [3, 3, 3], "dark"), C([15, 0, -15], [3, 3, 3], "dark")])]
    L += mirrored(left)
    L.append(bone("tail", "hips", [0, 30, 8], [C([-6, 22, 8], [12, 10, 16], "rock", up="magma_cracks"), C([-4, 20, 24], [8, 8, 12], "shell"),
                                              C([-1, 32, 12], [2, 4, 2], "dark")]))
    pal = {"rock": "#2a2420", "shell": "#4a3a30", "hide": "#2a2420", "bone": "#8c8279", "glow": "#ff6a1a", "belly": "#5a3a2a",
           "flesh": "#7a2a14", "teeth": "#d8cbb4", "eye": "#ffd24a", "dark": "#120d0a", "steel": "#888888"}
    return L, pal


def broodmother():
    """A six-legged brood horror with towering arched legs, raised pincers and a glowing egg sac."""
    L = [bone("root", None, [0, 0, 0]),
         bone("body", "root", [0, 40, 0], [C([-12, 34, -16], [24, 14, 26], "hide", down="belly_bands"),
                                           C([-10, 48, -14], [20, 3, 22], "shell"),
                                           C([-1, 51, -12], [2, 4, 2], "crystal"), C([-1, 51, -4], [2, 5, 2], "crystal")]),
         bone("abdomen", "body", [0, 42, 10], [C([-16, 30, 10], [32, 28, 34], "hide", east="eggs", west="eggs", south="eggs", up="eggs"),
                                               C([-12, 58, 14], [24, 4, 26], "shell"),
                                               C([-2, 62, 16], [4, 10, 4], "crystal"), C([-2, 62, 28], [4, 14, 4], "crystal"),
                                               C([-8, 60, 22], [3, 7, 3], "crystal"), C([5, 60, 22], [3, 7, 3], "crystal"),
                                               C([-3, 24, 30], [6, 6, 8], "flesh", down="lamp")]),
         bone("head", "body", [0, 40, -16], [C([-8, 32, -28], [16, 12, 12], "hide", north="many_eyes", down="mouth"),
                                              C([-9, 42, -27], [18, 3, 10], "shell"),
                                              C([-6, 45, -24], [2, 4, 2], "bone"), C([4, 45, -24], [2, 4, 2], "bone")])]
    left = [bone("left_mandible", "head", [5, 34, -28], [C([3, 28, -38], [4, 6, 10], "bone"), C([4, 28, -42], [2, 4, 4], "claw")]),
            bone("left_pincer", "body", [11, 42, -18], [C([11, 40, -30], [5, 5, 14], "hide"), C([10, 39, -24], [7, 7, 4], "shell")]),
            bone("left_pincer_claw", "left_pincer", [13, 42, -30], [C([10, 38, -44], [7, 10, 14], "shell"), C([10, 36, -50], [3, 4, 6], "claw"),
                                                                     C([14, 36, -50], [3, 4, 6], "claw"), C([11, 46, -40], [5, 2, 6], "lamp")])]
    for i, z in enumerate((-10, 2, 14)):
        left.append(bone(f"left_leg{i}", "body", [12, 44, z], [
            C([12, 44, z - 2], [4, 26, 4], "hide"), C([12, 68, z - 2], [26, 4, 4], "shell"),
            C([34, 72, z - 1], [2, 8, 2], "claw"), C([15, 50, z - 3], [2, 2, 6], "lamp")]))
        left.append(bone(f"left_leg{i}_tip", f"left_leg{i}", [36, 70, z], [
            C([34, 3, z - 2], [4, 65, 4], "shell"), C([33, 30, z - 3], [6, 4, 6], "hide"),
            C([34, 0, z - 4], [4, 3, 2], "claw")]))
    L += mirrored(left)
    pal = {"hide": "#2c1f2a", "shell": "#4a3548", "scale": "#3a2838", "bone": "#cbb89a", "glow": "#ff5ad1", "belly": "#5c4352",
           "flesh": "#6a1f4a", "teeth": "#efe6d0", "eye": "#ff2a2a", "dark": "#0e080d", "steel": "#888888"}
    return L, pal


def parasite():
    """Broodmother's minion: a dog-sized crawler (rendered at 1.6x, so about 1.5 blocks long)."""
    L = [bone("root", None, [0, 0, 0]),
         bone("body", "root", [0, 4, 0], [C([-3, 2, -4], [6, 4, 8], "hide", up="eggs"), C([-2, 6, -2], [4, 1, 5], "shell")]),
         bone("head", "body", [0, 4, -4], [C([-2, 2, -7], [4, 3, 3], "hide", north="many_eyes"),
                                            C([-2, 1, -9], [1, 2, 2], "claw"), C([1, 1, -9], [1, 2, 2], "claw")])]
    legs = []
    for i, z in enumerate((-3, 0, 3)):
        legs.append(bone(f"left_leg{i}", "body", [3, 4, z], [C([3, 4, z], [3, 1, 1], "shell"), C([5, 0, z], [1, 4, 1], "claw")]))
    L += mirrored(legs)
    pal = {"hide": "#2c1f2a", "shell": "#4a3548", "bone": "#cbb89a", "glow": "#ff5ad1", "belly": "#5c4352",
           "flesh": "#6a1f4a", "teeth": "#efe6d0", "eye": "#ff2a2a", "dark": "#0e080d", "claw": "#cbb89a", "steel": "#888888"}
    return L, pal
