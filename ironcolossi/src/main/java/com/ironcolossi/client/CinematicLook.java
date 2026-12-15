package com.ironcolossi.client;

import com.ironcolossi.Config;
import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.ViewportEvent;

import java.lang.reflect.Field;
import java.util.List;

/**
 * The film look: a full-screen colour grade (filmic contrast, teal/orange split, soft bloom, grain, vignette) that
 * fades in while you pilot, when a kaiju is near and fully in cutscenes; chromatic aberration kicks on big hits and
 * roars; the picture drains of colour and pulses red at the edges as your hull fails. When a kaiju is near, the
 * world darkens and the fog closes in.
 */
public final class CinematicLook {
    private CinematicLook() {}

    private static final ResourceLocation POST = new ResourceLocation("minecraft", "shaders/post/ironcolossi_cinematic.json");
    private static boolean loaded, failed;
    private static Field passesField;
    private static float grade, vignette, aberration, desat, danger, grain, bloom, kick;
    /** 0..1: how close the nearest kaiju is (drives the atmosphere). */
    private static float kaijuNear, kaijuNearTarget;

    public static void kick(float amount) { kick = Math.min(2f, kick + amount); }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        if (mc.player.tickCount % 10 == 0) {
            double best = Double.MAX_VALUE;
            for (KaijuEntity k : mc.level.getEntitiesOfClass(KaijuEntity.class, mc.player.getBoundingBox().inflate(280)))
                if (k.isAlive()) best = Math.min(best, Math.sqrt(k.distanceToSqr(mc.player)) - k.getBbWidth() / 2);
            kaijuNearTarget = best == Double.MAX_VALUE ? 0f : (float) Mth.clamp(1 - (best - 60) / 200, 0, 1);
        }
        kaijuNear += (kaijuNearTarget - kaijuNear) * 0.03f;

        MechEntity mech = mc.player.getVehicle() instanceof MechEntity m ? m : null;
        boolean scene = Cinematics.anyCamera() || Cinematics.booting();
        float hull = mech == null ? 1f : mech.getHealth() / Math.max(1f, mech.getMaxHealth());
        float pilot = mech != null ? 1f : 0f;
        float tg = scene ? 1f : Math.max(pilot * 0.55f, kaijuNear * 0.75f);
        float tv = scene ? 0.55f : pilot * (0.22f + 0.2f * kaijuNear) + (1 - pilot) * 0.3f * kaijuNear;
        float tb = scene ? 0.6f : Math.max(pilot * 0.35f, kaijuNear * 0.3f);
        float tn = scene ? 0.45f : 0.15f * Math.max(pilot, kaijuNear);
        float td = mech != null && hull < 0.35f ? (0.35f - hull) / 0.35f * 0.55f : 0f;
        float tr = mech != null && (hull < 0.25f || mech.getSeized() > 0) ? (mech.getSeized() > 0 ? 0.8f : (0.25f - hull) / 0.25f) : 0f;
        grade += (tg - grade) * 0.06f;
        vignette += (tv - vignette) * 0.06f;
        bloom += (tb - bloom) * 0.06f;
        grain += (tn - grain) * 0.08f;
        desat += (td - desat) * 0.05f;
        danger += (tr - danger) * 0.1f;
        kick *= 0.82f;
        aberration = kick + ClientShake.get() * 0.5f;

        boolean want = Config.CINEMATIC_LOOK.get() && (grade > 0.01f || vignette > 0.01f || danger > 0.01f || aberration > 0.02f);
        var gr = mc.gameRenderer;
        PostChain cur = gr.currentEffect();
        boolean ours = cur != null && cur.getName().equals(POST.toString());
        if (loaded && !ours) loaded = false;                  // something else (spectating a mob...) took over: leave it be
        if (want && !loaded && !failed && cur == null) {
            gr.loadEffect(POST);
            loaded = gr.currentEffect() != null && gr.currentEffect().getName().equals(POST.toString());
            failed = !loaded;                                  // e.g. shader packs or old drivers: don't keep retrying
        } else if (!want && loaded && ours) {
            gr.shutdownEffect();
            loaded = false;
        }
        if (loaded) push(gr.currentEffect());
    }

    @SuppressWarnings("unchecked")
    private static void push(PostChain chain) {
        try {
            if (passesField == null) {
                for (Field f : PostChain.class.getDeclaredFields())
                    if (List.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        Object v = f.get(chain);
                        if (v instanceof List<?> l && !l.isEmpty() && l.get(0) instanceof PostPass) { passesField = f; break; }
                    }
                if (passesField == null) return;
            }
            for (PostPass p : (List<PostPass>) passesField.get(chain)) {
                var e = p.getEffect();
                e.safeGetUniform("Grade").set(grade);
                e.safeGetUniform("Vignette").set(vignette);
                e.safeGetUniform("Aberration").set(aberration);
                e.safeGetUniform("Desat").set(desat);
                e.safeGetUniform("Danger").set(danger);
                e.safeGetUniform("Grain").set(grain);
                e.safeGetUniform("Bloom").set(bloom);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {}
    }

    // ---------------------------------------------------------------- atmosphere
    public static void fog(ViewportEvent.RenderFog event) {
        if (kaijuNear < 0.01f || !Config.CINEMATIC_LOOK.get() || event.getType() != FogType.NONE) return;
        float k = kaijuNear * 0.8f;
        event.setFarPlaneDistance(Mth.lerp(k, event.getFarPlaneDistance(), event.getFarPlaneDistance() * 0.55f));
        event.setNearPlaneDistance(Mth.lerp(k, event.getNearPlaneDistance(), event.getFarPlaneDistance() * 0.08f));
        event.setCanceled(true);
    }

    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (kaijuNear < 0.01f || !Config.CINEMATIC_LOOK.get()) return;
        float d = 1 - 0.38f * kaijuNear;
        event.setRed(event.getRed() * d * (1 + 0.06f * kaijuNear));
        event.setGreen(event.getGreen() * d * 0.97f);
        event.setBlue(event.getBlue() * d * 0.95f);
    }
}
