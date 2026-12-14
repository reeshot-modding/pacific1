package com.ironcolossi.entity;

import java.util.ArrayList;
import java.util.List;

import static com.ironcolossi.entity.MechPartsData.*;

/**
 * Custom mechs are assembled from four parts: head, torso, arms and legs. Each comes from one of the preset mechs or
 * is one of the new standalone parts. The parts decide the stats; the sockets (MechPartsData, generated with the
 * model) decide where the arms, head and body sit on the chosen torso and legs.
 * A build is packed into one int: 8 bits per slot.
 */
public final class MechParts {
    public static final int HEAD = 0, TORSO = 1, ARMS = 2, LEGS = 3;
    public static final String[] SLOT_NAMES = {"Head", "Torso", "Arms", "Legs"};
    public static final String CUSTOM_ID = "custom_mech";

    private MechParts() {}

    public static String[] variants(int slot) {
        return switch (slot) { case HEAD -> HEADS; case TORSO -> TORSOS; case ARMS -> MechPartsData.ARMS; default -> MechPartsData.LEGS; };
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
            default -> Character.toUpperCase(v.charAt(0)) + v.substring(1);
        };
    }

    // ---------------------------------------------------------------- stats per part
    private static double torsoHull(String v) {
        return switch (v) { case "ironroot_goliath" -> 760; case "skylance" -> 500; case "emberclad" -> 640; default -> 600; };
    }

    private static double armsHull(String v) {
        return switch (v) { case "ironroot_goliath" -> 110; case "skylance" -> 50; case "emberclad" -> 90; case "vanguard" -> 130; case "breaker" -> 100; default -> 80; };
    }

    private static double legsHull(String v) {
        return switch (v) { case "ironroot_goliath" -> 130; case "skylance" -> 100; case "emberclad" -> 120; case "strider" -> 80; case "bulwark" -> 180; default -> 120; };
    }

    private static double headHull(String v) {
        return switch (v) { case "ironroot_goliath" -> 40; case "sentinel" -> 30; case "hunter" -> 10; default -> 20; };
    }

    public static double speed(String legs) {
        return switch (legs) { case "ironroot_goliath" -> 0.26; case "skylance" -> 0.45; case "emberclad" -> 0.32; case "strider" -> 0.43; case "bulwark" -> 0.25; default -> 0.35; };
    }

    /** Melee damage multiplier from the arms. */
    public static float melee(int packed) {
        return switch (variants(ARMS)[get(packed, ARMS)]) {
            case "ironroot_goliath" -> 1.15f; case "skylance" -> 0.9f; case "emberclad" -> 1.1f; case "vanguard" -> 0.95f; case "breaker" -> 1.3f; default -> 1.0f;
        };
    }

    /** Share of a frontal hit that gets through the guard. */
    public static float guard(int packed) {
        return switch (variants(ARMS)[get(packed, ARMS)]) { case "vanguard" -> 0.15f; case "ironroot_goliath" -> 0.25f; case "skylance" -> 0.35f; default -> 0.3f; };
    }

    /** Extra ticks a grabbed kaiju can be held. */
    public static int grip(int packed) {
        return switch (variants(ARMS)[get(packed, ARMS)]) { case "breaker" -> 30; case "ironroot_goliath" -> 15; case "skylance" -> -10; default -> 0; };
    }

    /** Lock-on range multiplier from the head's sensors. */
    public static float sensors(int packed) {
        return switch (variants(HEAD)[get(packed, HEAD)]) { case "sentinel" -> 1.5f; case "hunter" -> 1.25f; case "skylance" -> 1.1f; default -> 1.0f; };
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
    public static MechSpec spec(int packed, String name) {
        int h = get(packed, HEAD), t = get(packed, TORSO), a = get(packed, ARMS), l = get(packed, LEGS);
        double[] s = sockets(packed);
        double lift = s[3];
        double shoulderY = TORSO_SY[t] + lift;
        double armX = ARMS_ARMX[a] + s[0];
        double cockpitY = HEAD_COCKPIT_Y[h] + s[2] + lift;
        List<WeaponType> weapons = new ArrayList<>(MechSpec.ALL.get(Math.min(t, MechSpec.ALL.size() - 1)).weapons());
        if (variants(ARMS)[a].equals("skylance")) weapons.set(0, WeaponType.TWIN_BLADES);
        return new MechSpec(CUSTOM_ID, name == null || name.isEmpty() ? "Custom Colossus" : name, hull(packed),
                speed(variants(LEGS)[l]), 18f, cockpitY, HEAD_COCKPIT_Z[h], armX, shoulderY - 2, ARMS_REACH[a],
                LEGS_FOOT_X[l], ARMS_POD_X[a] + s[0], ARMS_POD_Y[a] + s[1] + lift, ARMS_POD_Z[a], List.copyOf(weapons));
    }

    /** Materials for one build at the station: titan alloy and iron, more for heavier parts. */
    public static int[] cost(int packed) {
        int alloy = 4, iron = 16;
        for (int slot = 0; slot < 4; slot++) {
            String v = variants(slot)[get(packed, slot)];
            if (v.equals("ironroot_goliath") || v.equals("bulwark") || v.equals("breaker")) { alloy += 2; iron += 8; }
            else if (!v.equals("skylance") && !v.equals("hunter")) { alloy += 1; iron += 4; }
        }
        return new int[]{alloy, iron, 1};          // + 1 reactor core
    }
}
