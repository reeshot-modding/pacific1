"""Skyhaul airlift formation: four heavy-lift crane helicopters (original design) that carry a mech on cables.
One model, 1 model pixel = 1 block (rendered at scale 16). Noses face -Z like every other model in the mod."""
from gen_core import C, bone, build
from gen_anims import save

# Hub positions of the four lifters (formation-local, blocks). The Java side uses the same numbers for cables.
HUBS = [(-19, -20), (19, -20), (-19, 18), (19, 18)]


def lifter(i, ox, oz):
    def c(o, s, m, **f):
        return C((o[0] + ox, o[1], o[2] + oz), s, m, **f)
    body = [
        # cockpit pod with wrap-around glazing
        c((-3, -4, -15), (6, 5, 8), "plate", north="visor_wide", east="visor", west="visor"),
        c((-2.5, -4.5, -15.5), (5, 1, 6), "dark"),
        c((-1.5, -5, -16), (3, 1, 2), "lamp"),                                   # landing light
        # crane spine: an open truss back to the tail
        c((-2.5, -2, -7), (5, 4, 13), "plate", east="trim", west="trim"),
        c((-3, -3, -6), (1, 1, 11), "steel"), c((2, -3, -6), (1, 1, 11), "steel"),
        c((-3.5, 0, -5), (1, 3, 9), "plate2"), c((2.5, 0, -5), (1, 3, 9), "plate2"),
        # twin turbine nacelles on top, exhausts at the back
        c((-3.5, 2, -5), (2.5, 2.5, 9), "steel", south="vent"),
        c((1, 2, -5), (2.5, 2.5, 9), "steel", south="vent"),
        c((-1.5, 2, -3), (3, 1.5, 6), "plate2"),
        c((-0.75, 3.5, -0.75), (1.5, 1.7, 1.5), "dark"),                         # rotor mast
        # tail boom, fin, stabiliser
        c((-1, -0.5, 6), (2, 2, 14), "plate", east="trim", west="trim"),
        c((-0.4, 1.5, 16.5), (0.8, 5, 4), "accent"),
        c((-4.5, 0.5, 18), (9, 0.6, 2.5), "plate2"),
        c((-0.6, 6.2, 17.5), (1.2, 0.8, 1.2), "lamp2"),                          # anti-collision beacon on the fin
        # landing gear
        c((-4, -6.5, -11), (1, 2.5, 1), "dark"), c((3, -6.5, -11), (1, 2.5, 1), "dark"),
        c((-4, -6.5, 3), (1, 2.5, 1), "dark"), c((3, -6.5, 3), (1, 2.5, 1), "dark"),
        c((-4.5, -7.5, -12), (2, 1, 17), "steel"), c((2.5, -7.5, -12), (2, 1, 17), "steel"),
        # cargo hoist: winch drum and hook block under the centre
        c((-2, -4, -2), (4, 2, 4), "plate2", north="hazard", south="hazard", east="hazard", west="hazard"),
        c((-1, -5.5, -1), (2, 1.5, 2), "dark"),
        # wingtip-style position lights on the nacelles
        c((-4, 2.5, -5.5), (0.6, 0.6, 0.6), "lamp2"), c((3.4, 2.5, -5.5), (0.6, 0.6, 0.6), "lamp"),
    ]
    hub = (ox, 5.2, oz)
    rotor = [
        C((ox - 1.2, 5.2, oz - 1.2), (2.4, 1, 2.4), "dark"),
        C((ox - 13, 5.5, oz - 0.7), (26, 0.3, 1.4), "blade"),
        C((ox - 0.7, 5.55, oz - 13), (1.4, 0.3, 26), "blade"),
    ]
    tail_piv = (ox + 0.9, 3.6, oz + 18.5)
    tail = [
        C((ox + 0.6, 3.1, oz + 18), (0.6, 1, 1), "dark"),
        C((ox + 1.1, 0.1, oz + 18.2), (0.25, 7, 0.6), "blade"),
        C((ox + 1.1, 3.3, oz + 15.0), (0.25, 0.6, 7), "blade"),
    ]
    return [bone(f"lifter{i}", "root", (ox, 0, oz), body),
            bone(f"rotor{i}", f"lifter{i}", hub, rotor),
            bone(f"tail_rotor{i}", f"lifter{i}", tail_piv, tail)]


def airlift():
    bones = [bone("root", None, (0, 0, 0))]
    for i, (ox, oz) in enumerate(HUBS):
        bones += lifter(i, ox, oz)
    pal = {"plate": "#56616e", "plate2": "#3d4652", "dark": "#20252b", "accent": "#e8892b", "steel": "#a2a8ae",
           "glow": "#d8f0ff", "glow2": "#ff4a3d", "blade": "#2b3036", "moss": "#555555"}
    return bones, pal


def airlift_anims(have):
    """Constant-speed rotor spin (linear keyframes, so the blades never ease in and out)."""
    def lin(frames):
        return {("0.0" if t == 0 else f"{t:g}"): {"vector": v, "easing": "linear"} for t, v in frames}
    bones = {}
    for i in range(len(HUBS)):
        d = 1 if i % 2 == 0 else -1                 # neighbouring lifters spin opposite ways
        if f"rotor{i}" in have:
            bones[f"rotor{i}"] = {"rotation": lin([(0, [0, 0, 0]), (0.24, [0, 360 * d, 0])])}
        if f"tail_rotor{i}" in have:
            bones[f"tail_rotor{i}"] = {"rotation": lin([(0, [0, 0, 0]), (0.24, [1440, 0, 0])])}
    save("airlift", {"fly": {"animation_length": 0.24, "loop": True, "bones": bones}})


if __name__ == "__main__":
    b, pal = airlift()
    build("airlift", b, pal, {"visible_bounds_width": 80, "visible_bounds_height": 24, "visible_bounds_offset": [0, 0, 0]})
    airlift_anims({x["name"] for x in b})
