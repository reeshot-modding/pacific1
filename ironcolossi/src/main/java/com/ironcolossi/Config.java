package com.ironcolossi;

import net.minecraftforge.common.ForgeConfigSpec;

public class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue TITANS_CRUSH_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue MECH_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MONSTER_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue MECH_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue DEBRIS;
    public static final ForgeConfigSpec.IntValue MAX_DEBRIS;
    public static final ForgeConfigSpec.BooleanValue COLLAPSE;
    public static final ForgeConfigSpec.DoubleValue CRATER_SCALE;
    public static final ForgeConfigSpec.BooleanValue BREACHES;
    public static final ForgeConfigSpec.DoubleValue BREACH_CHANCE;
    public static final ForgeConfigSpec.IntValue BREACH_GRACE_DAYS;
    public static final ForgeConfigSpec.BooleanValue QUICK_TIME_EVENTS;
    public static final ForgeConfigSpec.BooleanValue KAIJU_GRAPPLES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("titans");
        TITANS_CRUSH_BLOCKS = b.comment("Titans flatten leaves, logs, plants, glass and other soft blocks they walk through.",
                "Also requires the mobGriefing gamerule.").define("crushBlocks", true);
        MECH_DAMAGE_MULTIPLIER = b.comment("Multiplier for all mech weapon damage.")
                .defineInRange("mechDamageMultiplier", 1.0, 0.0, 100.0);
        MONSTER_DAMAGE_MULTIPLIER = b.comment("Multiplier for all kaiju attack damage.")
                .defineInRange("monsterDamageMultiplier", 1.0, 0.0, 100.0);
        MECH_SPEED_MULTIPLIER = b.comment("Multiplier for every mech's walking speed.")
                .defineInRange("mechSpeedMultiplier", 1.0, 0.1, 5.0);
        b.pop();
        b.push("combat");
        QUICK_TIME_EVENTS = b.comment("Show a dodge / block prompt when a kaiju winds up an attack on your mech.").define("quickTimeEvents", true);
        KAIJU_GRAPPLES = b.comment("Some kaiju attacks can pin a mech; the pilot mashes attack to break free.").define("kaijuGrapples", true);
        b.pop();
        b.push("destruction");
        DEBRIS = b.comment("Destroyed blocks fly off as tumbling debris (some settle as rubble).").define("debris", true);
        MAX_DEBRIS = b.comment("Most debris pieces in the air near one spot at a time.").defineInRange("maxDebris", 260, 0, 2000);
        COLLAPSE = b.comment("Blocks left without a connection to the ground after an impact fall down.").define("collapse", true);
        CRATER_SCALE = b.comment("Size of the craters blasted by titan weapons and slams (0 = no craters).").defineInRange("craterScale", 1.0, 0.0, 3.0);
        b.pop();
        b.push("breaches");
        BREACHES = b.comment("Kaiju Breaches: a kaiju may surface near a random player at nightfall.").define("enabled", true);
        BREACH_CHANCE = b.comment("Chance per night that a breach happens.").defineInRange("chancePerNight", 0.2, 0.0, 1.0);
        BREACH_GRACE_DAYS = b.comment("No breaches during the first N days of a world.").defineInRange("graceDays", 3, 0, 1000);
        b.pop();
        SPEC = b.build();
    }
}
