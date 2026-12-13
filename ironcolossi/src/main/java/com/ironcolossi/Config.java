package com.ironcolossi;

import net.minecraftforge.common.ForgeConfigSpec;

public class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue TITANS_CRUSH_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue MECH_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MONSTER_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MECH_SPEED_MULTIPLIER;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("titans");
        TITANS_CRUSH_BLOCKS = b.comment("Titans flatten leaves, logs, plants, glass and other soft blocks they walk through.",
                "Also requires the mobGriefing gamerule.").define("crushBlocks", true);
        MECH_DAMAGE_MULTIPLIER = b.comment("Multiplier for all mech weapon damage.")
                .defineInRange("mechDamageMultiplier", 1.0, 0.0, 100.0);
        MONSTER_DAMAGE_MULTIPLIER = b.comment("Multiplier for all Gravemaw attack damage.")
                .defineInRange("monsterDamageMultiplier", 1.0, 0.0, 100.0);
        MECH_SPEED_MULTIPLIER = b.comment("Multiplier for every mech's walking speed.")
                .defineInRange("mechSpeedMultiplier", 1.0, 0.1, 5.0);
        b.pop();
        SPEC = b.build();
    }
}
