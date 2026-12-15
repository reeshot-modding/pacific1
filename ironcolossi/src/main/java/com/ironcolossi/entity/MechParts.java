package com.ironcolossi.entity;

import java.util.ArrayList;
import java.util.List;

import static com.ironcolossi.entity.MechPartsData.*;

/**
 * Custom mechs are assembled from four parts: head, torso, arms and legs. Each comes from one of the preset mechs or
 * is one of the new standalone parts. The parts decide the stats; the sockets (MechPartsData, generated with the
 * model) decide where the arms, head and body sit on the chosen torso and legs.
 * A build is packed into one int: 8 bits per slot. v0.12: a second int, "extra", holds the back module (bits 0-7) and
 * the paint scheme (bits 8-22: primary, secondary and accent colour, 5 bits each; 31 = factory finish).
 */
public final class MechParts {
    public static final int HEAD = 0, TORSO = 1, ARMS = 2, LEGS = 3;
    public static final int BACK = 4;
    public static final String[] SLOT_NAMES = {"Head", "Torso", "Arms", "Legs", "Back"};

    // ---------------------------------------------------------------- v0.12 extra: back module + paint
    public static final int FACTORY = 31;
    public static final String[] PAINT_NAMES = {"Gunmetal", "Graphite", "Arctic White", "Sand", "Olive Drab", "Forest", "Navy",
            "Cobalt", "Crimson", "Rust", "Safety Orange", "Hazard Yellow", "Royal Purple", "Teal", "Gold Leaf", "Bone"};
    public static final int[] PAINT_RGB = {0x5d666e, 0x2c2f33, 0xe4e7ea, 0xc8b48a, 0x5f6b3e, 0x2f5a3a, 0x24375a, 0x2e6fd1,
            0x9e1f26, 0x8a4a2a, 0xe2702a, 0xe8c12a, 0x5a2e8a, 0x2a8a84, 0xc9a227, 0xd8cfb8};
    /** Named schemes: {primary, secondary, accent}. */
    public static final String[] SCHEME_NAMES = {"Factory", "Ranger", "Arctic", "Blood Moon", "Admiral", "Hornet", "Phantom", "Desert Fox"};
    public static final int[][] SCHEMES = {{FACTORY, FACTORY, FACTORY}, {4, 1, 10}, {2, 0, 7}, {1, 8, 14}, {6, 2, 14}, {11, 1, 1},
            {1, 0, 13}, {3, 9, 1}};

    public static int back(int extra) { return Math.min(extra & 255, BACKS.length - 1); }
    public static int paint(int extra, int channel) { return extra >>> (8 + channel * 5) & 31; }
    public static int withBack(int extra, int back) { return (extra & ~255) | Math.floorMod(back, BACKS.length); }
    public static int withPaint(int extra, int channel, int colour) {
        int sh = 8 + channel * 5;
        return (extra & ~(31 << sh)) | (colour & 31) << sh;
    }
    public static int scheme(int extra, int i) {
        int[] c = SCHEMES[Math.floorMod(i, SCHEMES.length)];
        for (int k = 0; k < 3; k++) extra = withPaint(extra, k, c[k]);
        return extra;
    }
    /** A fresh build: no back module, factory paint. */
    public static int defaultExtra() { return scheme(0, 0); }

    public static String backName(int b) {
        return switch (BACKS[b]) {
            case "thrusters" -> "Thruster Pack"; case "missile_rack" -> "Missile Rack"; case "radar" -> "Radar Mast";
            case "aegis" -> "Aegis Plate"; case "reactor" -> "Overcharge Reactor"; default -> "None";
        };
    }
    public static String backBack(int extra) { return BACKS[back(extra)]; }
    /** Ranged weapon damage multiplier. */
    public static float ranged(int extra) { return backBack(extra).equals("missile_rack") ? 1.25f : 1f; }
    /** Weapon cooldown multiplier. */
    public static float cooldown(int extra) { return backBack(extra).equals("reactor") ? 0.8f : 1f; }
    /** Ticks for a dodge charge to come back. */
    public static int dodgeRecharge(int extra) { return backBack(extra).equals("thrusters") ? 45 : 70; }
    public static final String CUSTOM_ID = "custom_mech";

    private MechParts() {}

    public static String[] variants(int slot) {
        return switch (slot) { case HEAD -> HEADS; case TORSO -> TORSOS; case ARMS -> MechPartsData.ARMS; case BACK -> BACKS; default -> MechPartsData.LEGS; };
    }

    public static int count(int slot) { return variants(slot).length; }

    public static int pack(int head, int torso, int arms, int legs) {
        return (head & 255) | (torso & 255) << 8 | (arms & 255) << 16 | (legs & 255) << 24;
    }

    public static int get(int packed, int slot) {
        int v = packed >>> (slot * 8) & 255;
        return Math.min(v, count(slot) - 1);
    }

    public static int with(int packed, int slot, int value) {
        int sh = slot * 8;
        return (packed & ~(255 << sh)) | (Math.floorMod(value, count(slot)) & 255) << sh;
    }

    /** The preset mech whose four parts this is (or -1). */
    public static int preset(int index) { return pack(index, index, index, index); }

    public static String partName(int slot, int variant) {
        String v = variants(slot)[variant];
        return switch (v) {
            case "bastion_warden" -> "Bastion";
            case "ironroot_goliath" -> "Ironroot";
            case "skylance" -> "Skylance";
            case "emberclad" -> "Emberclad";
            default -> slot == BACK ? backName(variant) : Character.toUpperCase(v.charAt(0)) + v.substring(1);
        };
    }

    // ---------------------------------------------------------------- stats per part
    private static double torsoHull(String v) {
        return switch (v) { case "ironroot_goliath" -> 760; case "skylance" -> 500; case "emberclad" -> 640; case "citadel" -> 840; case "vector" -> 470; default -> 600; };
    }

    private static double armsHull(String v) {
        return switch (v) { case "ironroot_goliath" -> 110; case "skylance" -> 50; case "emberclad" -> 90; case "vanguard" -> 130; case "breaker" -> 100; case "lancer" -> 90; case "gunner" -> 85; default -> 80; };
    }

    private static double legsHull(String v) {
        return switch (v) { case "ironroot_goliath" -> 130; case "skylance" -> 100; case "emberclad" -> 120; case "strider" -> 80; case "bulwark" -> 180; case "sabre" -> 95; case "colossus" -> 170; default -> 120; };
    }

    private static double headHull(String v) {
        return switch (v) { case "ironroot_goliath" -> 40; case "sentinel" -> 30; case "hunter" -> 10; case "oracle" -> 15; case "warlord" -> 45; default -> 20; };
    }

    public static double speed(String legs) {
        return switch (legs) { case "ironroot_goliath" -> 0.26; case "skylance" -> 0.45; case "emberclad" -> 0.32; case "strider" -> 0.43; case "bulwark" -> 0.25; case "sabre" -> 0.41; case "colossus" -> 0.27; default -> 0.35; };
    }

    /** Melee damage multiplier from the arms. */
    public static float melee(int packed) {
        return switch (variants(ARMS)[get(packed, ARMS)]) {
            case "ironroot_goliath" -> 1.15f; case "skylance" -> 0.9f; case "emberclad" -> 1.1f; case "vanguard" -> 0.95f; case "breaker" -> 1.3f; case "lancer" -> 1.4f; case "gunner" -> 0.9f; default -> 1.0f;
        };
    }

    /** Share of a frontal hit that gets through the guard. */
    public static float guard(int packed) {
        return switch (variants(ARMS)[get(packed, ARMS)]) { case "vanguard" -> 0.15f; case "ironroot_goliath" -> 0.25f; case "skylance" -> 0.35f; case "lancer" -> 0.32f; default -> 0.3f; };
    }

    /** Extra ticks a grabbed kaiju can be held. */
    public static int grip(int packed) {
        return switch (variants(ARMS)[get(packed, ARMS)]) { case "breaker" -> 30; case "ironroot_goliath" -> 15; case "skylance" -> -10; case "gunner" -> -5; default -> 0; };
    }

    /** Lock-on range multiplier from the head's sensors. */
    public static float sensors(int packed) {
        return switch (variants(HEAD)[get(packed, HEAD)]) { case "sentinel" -> 1.5f; case "hunter" -> 1.25f; case "skylance" -> 1.1f; case "oracle" -> 1.6f; case "warlord" -> 0.95f; default -> 1.0f; };
    }

    /** Lock-on range multiplier including the back module. */
    public static float sensors(int packed, int extra) { return sensors(packed) + (backBack(extra).equals("radar") ? 0.4f : 0f); }

    public static double hull(int packed, int extra) {
        String b = backBack(extra);
        return hull(packed) + (b.equals("aegis") ? 150 : b.equals("none") ? 0 : 30);
    }

    public static double speed(int packed, int extra) {
        String b = backBack(extra);
        return speed(variants(LEGS)[get(packed, LEGS)]) * (b.equals("thrusters") ? 1.1 : b.equals("aegis") ? 0.95 : 1.0);
    }

    public static double hull(int packed) {
        return torsoHull(variants(TORSO)[get(packed, TORSO)]) + armsHull(variants(ARMS)[get(packed, ARMS)])
                + legsHull(variants(LEGS)[get(packed, LEGS)]) + headHull(variants(HEAD)[get(packed, HEAD)]);
    }

    /** Body lift above the standard hip height, from the legs. */
    public static double lift(int packed) { return LEGS_HIP[get(packed, LEGS)] - STD_HIP; }

    /** Runtime socket offsets (model pixels): {shoulder dx, shoulder dy, neck dy, body lift}. */
    public static double[] sockets(int packed) {
        int t = get(packed, TORSO), a = get(packed, ARMS);
        return new double[]{TORSO_SX[t] - ARMS_SX[a], TORSO_SY[t] - ARMS_SY[a], TORSO_NECK[t] - STD_NECK, lift(packed)};
    }

    /** Full spec for a build: positions follow the sockets, stats follow the parts. */
    public static MechSpec spec(int packed, String name) { return spec(packed, defaultExtra(), name); }

    public static MechSpec spec(int packed, int extra, String name) {
        int h = get(packed, HEAD), t = get(packed, TORSO), a = get(packed, ARMS), l = get(packed, LEGS);
        double[] s = sockets(packed);
        double lift = s[3];
        double shoulderY = TORSO_SY[t] + lift;
        double armX = ARMS_ARMX[a] + s[0];
        double cockpitY = HEAD_COCKPIT_Y[h] + s[2] + lift;
        List<WeaponType> weapons = new ArrayList<>(MechSpec.ALL.get(Math.min(t, MechSpec.ALL.size() - 1)).weapons());
        if (variants(ARMS)[a].equals("skylance")) weapons.set(0, WeaponType.TWIN_BLADES);
        if (variants(ARMS)[a].equals("gunner")) weapons.set(1, WeaponType.ROTARY_CANNON);
        if (variants(ARMS)[a].equals("lancer")) weapons.set(0, WeaponType.PILE_DRIVER);
        return new MechSpec(CUSTOM_ID, name == null || name.isEmpty() ? "Custom Colossus" : name, hull(packed, extra),
                speed(packed, extra), 18f, cockpitY, HEAD_COCKPIT_Z[h], armX, shoulderY - 2, ARMS_REACH[a],
                LEGS_FOOT_X[l], ARMS_POD_X[a] + s[0], ARMS_POD_Y[a] + s[1] + lift, ARMS_POD_Z[a], List.copyOf(weapons));
    }

    /** Materials for one build at the station: titan alloy and iron, more for heavier parts. */
    public static int[] cost(int packed) { return cost(packed, 0); }

    public static int[] cost(int packed, int extra) {
        int alloy = 4 + (back(extra) > 0 ? 2 : 0), iron = 16 + (back(extra) > 0 ? 6 : 0);
        for (int slot = 0; slot < 4; slot++) {
            String v = variants(slot)[get(packed, slot)];
            if (v.equals("ironroot_goliath") || v.equals("bulwark") || v.equals("breaker") || v.equals("citadel") || v.equals("colossus")) { alloy += 2; iron += 8; }
            else if (!v.equals("skylance") && !v.equals("hunter")) { alloy += 1; iron += 4; }
        }
        return new int[]{alloy, iron, 1};          // + 1 reactor core
    }
}
