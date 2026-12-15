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
    public static final ForgeConfigSpec.EnumValue<QteDifficulty> QTE_DIFFICULTY;
    public static final ForgeConfigSpec.BooleanValue KAIJU_SEIZE;
    public static final ForgeConfigSpec.BooleanValue RANDOM_EVENTS;
    public static final ForgeConfigSpec.DoubleValue DOUBLE_EVENT_CHANCE;
    public static final ForgeConfigSpec.DoubleValue EVENT_MODIFIER_CHANCE;
    public static final ForgeConfigSpec.BooleanValue NPC_REINFORCEMENTS;
    public static final ForgeConfigSpec.IntValue NPC_SKILL;
    public static final ForgeConfigSpec.BooleanValue HANGAR_NPC_PILOTS;
    public static final ForgeConfigSpec.BooleanValue CITY_ATTACKS;
    public static final ForgeConfigSpec.BooleanValue CUTSCENES, CINEMATIC_LOOK, KAIJU_STORMS;
    public static final ForgeConfigSpec.DoubleValue CITY_ATTACK_CHANCE;
    public static final ForgeConfigSpec.IntValue CITY_ATTACK_COOLDOWN;
    public static final ForgeConfigSpec.IntValue CITY_DEFENDERS;

    /** How forgiving the quick-time events are: timing windows, mashing, and whether the prompt suggests an answer. */
    public enum QteDifficulty { EASY, NORMAL, HARD, EXTREME }

    /** Pick the value for the current QTE difficulty. */
    public static int qte(int easy, int normal, int hard, int extreme) {
        return switch (QTE_DIFFICULTY.get()) { case EASY -> easy; case NORMAL -> normal; case HARD -> hard; case EXTREME -> extreme; };
    }

    /** Multiplier on the presses needed to mash free of a grapple. */
    public static float qteMash() {
        return switch (QTE_DIFFICULTY.get()) { case EASY -> 0.7f; case NORMAL -> 1f; case HARD -> 1.35f; case EXTREME -> 1.7f; };
    }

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
        QTE_DIFFICULTY = b.comment("Quick-time event difficulty. EASY: wide timing windows, fewer presses to break free.",
                "NORMAL: the default. HARD: tight windows, more mashing. EXTREME: very tight windows and the prompt no longer suggests the answer.")
                .defineEnum("qteDifficulty", QteDifficulty.NORMAL);
        KAIJU_SEIZE = b.comment("Kaiju lunge to grab mechs. Counter with middle click in time to clinch them; fail and lose an arm.").define("kaijuSeize", true);
        b.pop();
        b.push("events");
        RANDOM_EVENTS = b.comment("When a kaiju arrives it can come with a random event (storm, swarm, enraged, titan-class, reinforcements...).").define("randomEvents", true);
        DOUBLE_EVENT_CHANCE = b.comment("Chance that a second kaiju of another kind surfaces alongside the first (a double event).").defineInRange("doubleEventChance", 0.2, 0.0, 1.0);
        EVENT_MODIFIER_CHANCE = b.comment("Chance that an arrival rolls a random event modifier.").defineInRange("eventModifierChance", 0.6, 0.0, 1.0);
        NPC_REINFORCEMENTS = b.comment("Allow the 'Reinforcements' event: NPC-piloted mechs are airlifted in to help.").define("npcReinforcements", true);
        NPC_SKILL = b.comment("How good NPC pilots are (1-10): reaction chance and accuracy.").defineInRange("npcSkill", 6, 1, 10);
        HANGAR_NPC_PILOTS = b.comment("Mechs in generated hangars come with an NPC pilot on standby who defends the area.").define("hangarNpcPilots", true);
        CITY_ATTACKS = b.comment("Kaiju occasionally attack generated cities while a player is inside one; NPC pilots are flown in to defend it.").define("cityAttacks", true);
        CITY_ATTACK_CHANCE = b.comment("Chance per 10-second check (while a player is in a city that is off cooldown).").defineInRange("cityAttackChance", 0.03, 0.0, 1.0);
        CITY_ATTACK_COOLDOWN = b.comment("Minimum minutes between attacks on the same city.").defineInRange("cityAttackCooldownMinutes", 30, 1, 100000);
        CITY_DEFENDERS = b.comment("NPC mechs (random part builds) sent to defend a city under attack.").defineInRange("cityDefenders", 2, 0, 6);
        b.pop();
        b.push("cinematics");
        CUTSCENES = b.comment("Play short cutscenes at big moments (kaiju arrivals, finishers, kaiju going down, mech drops, city alerts). Jump skips one.")
                .define("cutscenes", true);
        CINEMATIC_LOOK = b.comment("Film look: colour grade, bloom, grain, vignette and impact aberration while piloting / near kaiju, and darker, foggier air around kaiju.")
                .define("cinematicLook", true);
        KAIJU_STORMS = b.comment("Kaiju events roll in with a storm.").define("kaijuStorms", true);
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
