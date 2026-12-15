package com.ironcolossi.client;

import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

/**
 * Client-side targeting.
 * <ul>
 *   <li>Hard lock (R in a mech, Y to cycle): the camera and the mech keep facing the kaiju, weapons go for its head.</li>
 *   <li>Soft target: the kaiju nearest your crosshair (within ~20 degrees) is picked automatically and your shots
 *       are guided to its head, without turning the camera.</li>
 * </ul>
 */
public final class TargetLock {
    private static int targetId = -1, softId = -1;
    private static float lockAnim = 1f;

    private TargetLock() {}

    public static int id() { return targetId; }
    public static float lockAnim() { return lockAnim; }

    public static KaijuEntity target(Minecraft mc) { return get(mc, targetId); }
    public static KaijuEntity soft(Minecraft mc) { return get(mc, softId); }

    private static KaijuEntity get(Minecraft mc, int id) {
        if (id < 0 || mc.level == null) return null;
        Entity e = mc.level.getEntity(id);
        return e instanceof KaijuEntity k && k.isAlive() && !k.isDeadOrDying() ? k : null;
    }

    public static void clear() { targetId = -1; }

    /** Weak point to aim at (the head), or the middle of the body. */
    public static Vec3 aimPoint(LivingEntity e) {
        return e instanceof KaijuEntity k ? k.headPoint() : e.getBoundingBox().getCenter();
    }

    private static List<KaijuEntity> candidates(Minecraft mc, MechEntity mech) {
        return mc.level.getEntitiesOfClass(KaijuEntity.class, mech.getBoundingBox().inflate(mech.lockRange()),
                k -> k.isAlive() && !k.isDeadOrDying() && k.getEmerging() <= 0);
    }

    /** Angle in degrees between the camera's look and the direction to the kaiju. */
    private static double angleTo(Camera cam, LivingEntity k) {
        Vector3f l = cam.getLookVector();
        Vec3 to = k.getBoundingBox().getCenter().subtract(cam.getPosition()).normalize();
        return Math.toDegrees(Math.acos(Mth.clamp(to.x * l.x() + to.y * l.y() + to.z * l.z(), -1, 1)));
    }

    /** R: lock the kaiju nearest the crosshair (or the nearest one at all), or release the lock. */
    public static void toggle(Minecraft mc, MechEntity mech) {
        if (targetId >= 0) { clear(); play(mc, 0.6f); return; }
        Camera cam = mc.gameRenderer.getMainCamera();
        List<KaijuEntity> list = candidates(mc, mech);
        if (list.isEmpty()) { play(mc, 0.5f); return; }
        KaijuEntity best = list.stream().filter(k -> angleTo(cam, k) < 35).min(Comparator.comparingDouble(k -> angleTo(cam, k)))
                .orElse(list.stream().min(Comparator.comparingDouble(k -> k.distanceToSqr(mech))).get());
        targetId = best.getId();
        lockAnim = 0f;
        play(mc, 1.6f);
    }

    /** Y: switch the lock to the next kaiju (ordered by how close it is to the crosshair). */
    public static void cycle(Minecraft mc, MechEntity mech) {
        Camera cam = mc.gameRenderer.getMainCamera();
        List<KaijuEntity> list = candidates(mc, mech);
        list.sort(Comparator.comparingDouble(k -> angleTo(cam, k)));
        if (list.isEmpty()) { clear(); return; }
        int idx = 0;
        for (int i = 0; i < list.size(); i++) if (list.get(i).getId() == targetId) { idx = (i + 1) % list.size(); break; }
        targetId = list.get(idx).getId();
        lockAnim = 0f;
        play(mc, 1.8f);
    }

    private static void play(Minecraft mc, float pitch) {
        if (mc.player != null) mc.player.playSound(com.ironcolossi.registry.ModSounds.UI_LOCK.get(), 0.7f, pitch * 0.6f);
    }

    public static void tick(Minecraft mc, MechEntity mech) {
        if (mech == null) { clear(); softId = -1; return; }
        LivingEntity t = target(mc);
        if (t == null || t.distanceToSqr(mech) > 480 * 480) targetId = -1;
        lockAnim = Math.min(1f, lockAnim + 0.18f);
        Camera cam = mc.gameRenderer.getMainCamera();
        softId = candidates(mc, mech).stream().filter(k -> angleTo(cam, k) < 20)
                .min(Comparator.comparingDouble(k -> angleTo(cam, k))).map(Entity::getId).orElse(-1);
        // camera assist: while hard-locked, keep the view on the target (hold Free Look to look away)
        KaijuEntity lock = target(mc);
        if (lock != null && !mech.freeLook && mc.player != null) {
            Vec3 from = cam.getPosition();
            Vec3 to = aimPoint(lock).subtract(from);
            float wantYaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
            float wantPitch = (float) -(Mth.atan2(to.y, Math.hypot(to.x, to.z)) * Mth.RAD_TO_DEG);
            wantPitch = Mth.clamp(wantPitch + (mc.options.getCameraType().isFirstPerson() ? 0 : 8), -60, 60);
            mc.player.setYRot(Mth.approachDegrees(mc.player.getYRot(), wantYaw, 6f));
            mc.player.setXRot(Mth.approach(mc.player.getXRot(), wantPitch, 4f));
        }
    }
}
