package com.ironcolossi.entity;

import java.util.List;

import static com.ironcolossi.entity.WeaponType.*;

/**
 * Everything that makes one mech different from another. Positions are in model pixels
 * (see tools/generate_assets.py): armX = left arm X, the right arm mirrors it.
 */
public record MechSpec(String id, String displayName, double maxHealth, double speed, float width,
                       double cockpitY, double cockpitZ,
                       double armX, double shoulderY, double reach, double footX,
                       double podX, double podY, double podZ,
                       List<WeaponType> weapons) {

    public static final MechSpec BASTION_WARDEN = new MechSpec("bastion_warden", "Bastion Warden", 800, 0.35, 18f,
            62.4, -2.3, 16, 57, 40, 6, 16, 70, 0,
            List.of(HAMMER_FIST, PLASMA_LANCE, ARC_BLADE, HORNET_MISSILES, QUAKE_STOMP));

    public static final MechSpec IRONROOT_GOLIATH = new MechSpec("ironroot_goliath", "Ironroot Goliath", 1000, 0.26, 24f,
            63.85, -2.8, 23, 56, 46, 8, 23, 69, -8,
            List.of(HAMMER_FIST, SEISMIC_SLAM, FLAK_BARRAGE, QUAKE_STOMP, FORTIFY));

    public static final MechSpec SKYLANCE = new MechSpec("skylance", "Skylance", 650, 0.45, 14f,
            64.85, -1.3, 13, 56, 34, 4, 5, 63, 7,
            List.of(TWIN_BLADES, LANCE_BURST, JET_DASH, HORNET_MISSILES, SKY_LEAP));

    public static final MechSpec EMBERCLAD = new MechSpec("emberclad", "Emberclad", 850, 0.32, 20f,
            64.4, -2.3, 17, 55, 40, 7, 17, 60, 0,
            List.of(HAMMER_FIST, FLAMETHROWER, MAGMA_MORTAR, INFERNO_BURST, QUAKE_STOMP));

    public static final List<MechSpec> ALL = List.of(BASTION_WARDEN, IRONROOT_GOLIATH, SKYLANCE, EMBERCLAD);
}
