package com.ironcolossi.entity;

/** Every mech weapon. Behaviour lives in {@link MechEntity#tickWeapon}. */
public enum WeaponType {
    //               anim        display name        duration cooldown impulse
    HAMMER_FIST("punch", "Hammer Fist", 20, 25, Impulse.NONE),
    PLASMA_LANCE("cannon", "Plasma Lance", 25, 60, Impulse.NONE),
    ARC_BLADE("blade", "Arc Blade", 30, 80, Impulse.NONE),
    HORNET_MISSILES("missiles", "Hornet Missiles", 40, 200, Impulse.NONE),
    QUAKE_STOMP("stomp", "Quake Stomp", 30, 100, Impulse.NONE),
    SEISMIC_SLAM("slam", "Seismic Slam", 32, 120, Impulse.NONE),
    FLAK_BARRAGE("flak", "Flak Barrage", 40, 140, Impulse.NONE),
    FORTIFY("fortify", "Fortify", 30, 400, Impulse.NONE),
    TWIN_BLADES("dual", "Twin Blades", 28, 60, Impulse.NONE),
    LANCE_BURST("beam", "Lance Burst", 32, 90, Impulse.NONE),
    JET_DASH("dash", "Jet Dash", 20, 120, Impulse.DASH),
    SKY_LEAP("leap", "Sky Leap", 60, 200, Impulse.LEAP),
    FLAMETHROWER("flame", "Flamethrower", 50, 160, Impulse.NONE),
    MAGMA_MORTAR("mortar", "Magma Mortar", 32, 120, Impulse.NONE),
    INFERNO_BURST("burst", "Inferno Burst", 36, 180, Impulse.NONE),
    // v0.12
    RAILGUN("cannon", "Railgun", 34, 170, Impulse.NONE),
    ROTARY_CANNON("beam", "Rotary Cannon", 44, 110, Impulse.NONE),
    PILE_DRIVER("punch", "Pile Driver", 22, 90, Impulse.NONE),
    EMP_PULSE("fortify", "EMP Pulse", 30, 520, Impulse.NONE),
    CLUSTER_SALVO("missiles", "Cluster Salvo", 44, 260, Impulse.NONE);

    public enum Impulse { NONE, DASH, LEAP }

    public final String anim, displayName;
    public final int duration, cooldown;
    public final Impulse impulse;

    WeaponType(String anim, String displayName, int duration, int cooldown, Impulse impulse) {
        this.anim = anim; this.displayName = displayName;
        this.duration = duration; this.cooldown = cooldown; this.impulse = impulse;
    }
}
