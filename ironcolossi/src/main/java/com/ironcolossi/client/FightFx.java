package com.ironcolossi.client;

import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.network.FightPacket;
import com.ironcolossi.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;

/**
 * Client-side fight feedback for the pilot: the quick-time prompt for an incoming kaiju attack, result banners
 * (perfect dodge, parry, counter...), the pinned / break-free state, and the small camera and FOV kicks that make
 * hits feel heavy. Everything here is driven by {@link FightPacket}s and read by {@link PilotHud}.
 */
public final class FightFx {
    public static final int CYAN = 0x5DFFCF, AMBER = 0xFFB347, RED = 0xFF4A3A, WHITE = 0xEFFFFB, GREY = 0x86A39E;

    /** An incoming attack: impact at gameTime {@code impact}; {@code total} ticks of warning; suggested answer. */
    public record Prompt(int kaijuId, long start, long impact, int total, int hint, long answered, int window, boolean showHint) {
        Prompt answer(long now) { return new Prompt(kaijuId, start, impact, total, hint, now, window, showHint); }
    }

    private static Prompt prompt;
    private static String banner;
    private static int bannerColor;
    private static long bannerTime = -1000;
    private static long perfectTime = -1000, parryTime = -1000, hitTime = -1000, breachTime = -1000, comboTime = -1000;
    private static float hitStrength;
    private static int comboStep;
    private static boolean comboHit;
    private static long pinnedStart = -1000;
    private static int pinnedTotal = 1, mashNeeded = 12;

    private FightFx() {}

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    private static void play(SoundEvent s, float vol, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.playSound(s, vol, pitch);
    }

    private static void banner(String text, int color) {
        banner = text;
        bannerColor = color;
        bannerTime = now();
    }

    public static void onPacket(FightPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        MechEntity mech = mc.player.getVehicle() instanceof MechEntity m ? m : null;
        long t = now();
        switch (p.kind) {
            case FightPacket.TELEGRAPH -> {
                if (prompt == null || prompt.answered() > 0 || t + p.b < prompt.impact()) {
                    prompt = new Prompt(p.a, t, t + p.b, Math.max(1, p.b), p.c, 0, Math.max(2, (int) p.x), p.y > 0.5f);
                    play(ModSounds.UI_WARNING.get(), 0.7f, 1.0f);
                }
            }
            case FightPacket.PERFECT_DODGE -> {
                perfectTime = t;
                banner("PERFECT DODGE", CYAN);
                prompt = null;
                play(ModSounds.UI_PERFECT.get(), 1f, 1f);
            }
            case FightPacket.PARRY -> {
                parryTime = t;
                banner("PARRY", AMBER);
                prompt = null;
                play(ModSounds.UI_PERFECT.get(), 1f, 1.25f);
                if (mech != null) ClientShake.addFrom(null, mech.position(), 0.6f, 60);
            }
            case FightPacket.BLOCKED -> {
                if (mech != null) ClientShake.addFrom(null, mech.position(), Math.min(0.8f, 0.2f + p.b / 100f), 60);
                if (prompt != null) prompt = null;
            }
            case FightPacket.PINNED -> {
                pinnedStart = t;
                pinnedTotal = Math.max(1, p.b);
                mashNeeded = Math.max(1, p.c);
                prompt = null;
                play(ModSounds.MECH_ALARM.get(), 0.8f, 1f);
            }
            case FightPacket.FREED -> {
                pinnedStart = -1000;
                if (p.a == 1) { banner("BROKE FREE", CYAN); play(ModSounds.UI_PERFECT.get(), 0.8f, 0.9f); }
                else banner("RELEASED", GREY);
            }
            case FightPacket.IMPULSE -> {
                if (mech != null && mech.isControlledByLocalInstance())
                    mech.setDeltaMovement(mech.getDeltaMovement().add(p.x, p.y, p.z));
            }
            case FightPacket.HIT -> {
                hitTime = t;
                hitStrength = Mth.clamp(p.b / 80f, 0.3f, 1.4f);
                CinematicLook.kick(hitStrength * 0.8f);
                if (mech != null) ClientShake.addFrom(null, mech.position(), hitStrength, 60);
                if (prompt != null && prompt.answered() == 0 && Math.abs(prompt.impact() - t) < 6) prompt = null;
            }
            case FightPacket.COMBO -> {
                comboStep = p.a;
                comboHit = p.b == 1;
                comboTime = t;
                if (comboHit && mech != null) ClientShake.addFrom(null, mech.position(), p.a == 3 ? 0.7f : 0.35f, 60);
                if (p.c == 1 && comboHit) banner("COUNTER", AMBER);
            }
            case FightPacket.GRAB_MISS -> banner("NOTHING IN REACH", GREY);
            case FightPacket.ARMOR_BREACH -> {
                breachTime = t;
                banner(p.a >= 3 ? "HULL CRITICAL" : "ARMOR BREACH", RED);
                play(ModSounds.MECH_ALARM.get(), 0.7f, p.a >= 3 ? 1.15f : 1f);
            }
            case FightPacket.HOLD_BROKEN -> banner("IT BROKE FREE", RED);
            case FightPacket.ARM_LOST -> {
                banner(p.a == 0 ? "LEFT ARM LOST" : "RIGHT ARM LOST", RED);
                prompt = null;
                hitTime = t; hitStrength = 1.4f;
                play(ModSounds.MECH_ALARM.get(), 1f, 0.9f);
                if (mech != null) ClientShake.addFrom(null, mech.position(), 1.4f, 80);
            }
            case FightPacket.FINISHER -> {
                banner("FINISHER", 0xFFB347);
                prompt = null;
                if (mech != null) ClientShake.addFrom(null, mech.position(), 0.8f, 80);
            }
            case FightPacket.OVERLOAD -> {
                banner("SYSTEMS OVERLOADED", 0x7AD0FF);
                hitTime = t; hitStrength = 0.8f;
                play(ModSounds.MECH_ALARM.get(), 1f, 1.5f);
            }
            case FightPacket.SEIZED -> {
                banner("SEIZED", RED);
                prompt = null;
                hitTime = t; hitStrength = 1.0f;
                play(ModSounds.MECH_ALARM.get(), 1f, 1.2f);
                if (mech != null) ClientShake.addFrom(null, mech.position(), 1.0f, 80);
            }
            case FightPacket.CLINCH -> {
                banner("COUNTER GRAB", CYAN);
                prompt = null;
                perfectTime = t;
                play(ModSounds.UI_PERFECT.get(), 1f, 0.8f);
            }
            default -> {}
        }
    }

    /** The pilot dodged or raised the guard: mark the current prompt as answered so it can fade out. */
    /** Middle click while a kaiju grab is incoming counts as answering it. */
    public static boolean seizeIncoming() { return prompt != null && prompt.hint() == 4 && prompt.answered() == 0; }

    public static void answered() {
        if (prompt != null && prompt.answered() == 0) prompt = prompt.answer(now());
    }

    public static void tick(Minecraft mc, MechEntity mech) {
        long t = now();
        if (mech == null) { prompt = null; pinnedStart = -1000; return; }
        if (prompt != null) {
            boolean gone = !(mc.level.getEntity(prompt.kaijuId()) instanceof KaijuEntity k) || !k.isAlive();
            if (gone || t > prompt.impact() + 8 || (prompt.answered() > 0 && t > prompt.answered() + 10)) prompt = null;
        }
        if (mech.getPinned() <= 0 && t - pinnedStart > 4) pinnedStart = -1000;
    }

    // ------------------------------------------------------------------ read by the HUD
    public static Prompt prompt() { return prompt; }
    public static String banner() { return banner; }
    public static int bannerColor() { return bannerColor; }
    public static float bannerAge(float pt) { return now() - bannerTime + pt; }
    public static float sincePerfect(float pt) { return now() - perfectTime + pt; }
    public static float sinceParry(float pt) { return now() - parryTime + pt; }
    public static float sinceHit(float pt) { return now() - hitTime + pt; }
    public static float hitStrength() { return hitStrength; }
    public static float sinceBreach(float pt) { return now() - breachTime + pt; }
    public static float sinceCombo(float pt) { return now() - comboTime + pt; }
    public static int comboStep() { return comboStep; }
    public static boolean comboHit() { return comboHit; }
    public static boolean pinned() { return pinnedStart > -1000; }
    public static int pinnedTotal() { return pinnedTotal; }
    public static int mashNeeded() { return mashNeeded; }

    /** Window (ticks before impact) in which a dodge or guard counts as perfect. */
    public static boolean inWindow(Prompt p, long t) {
        long left = p.impact() - t;
        return left <= p.window() && left >= -2;
    }

    /** FOV multiplier: a punch-in on landed blows, a widening whoosh on perfect dodges. */
    public static float fovKick(float pt) {
        float k = 1f;
        float c = sinceCombo(pt);
        if (comboHit && c >= 0 && c < 6) k *= 1f - 0.035f * (comboStep == 3 ? 1.6f : 1f) * (1f - c / 6f);
        float pd = Math.min(sincePerfect(pt), sinceParry(pt));
        if (pd >= 0 && pd < 14) k *= 1f + 0.06f * Mth.sin((pd / 14f) * Mth.PI);
        return k;
    }
}
