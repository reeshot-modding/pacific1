package com.ironcolossi.client;

import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

/** Client-side lock-on: press the Lock key to grab the kaiju nearest your crosshair, press again to cycle. */
public final class TargetLock {
    private static int targetId = -1;

    private TargetLock() {}

    public static int id() { return targetId; }

    public static LivingEntity target(Minecraft mc) {
        if (targetId < 0 || mc.level == null) return null;
        Entity e = mc.level.getEntity(targetId);
        return e instanceof LivingEntity le && le.isAlive() ? le : null;
    }

    public static void clear() { targetId = -1; }

    public static void cycle(Minecraft mc, MechEntity mech) {
        Camera cam = mc.gameRenderer.getMainCamera();
        Vector3f l = cam.getLookVector();
        Vec3 look = new Vec3(l.x(), l.y(), l.z());
        Vec3 from = cam.getPosition();
        List<KaijuEntity> list = mc.level.getEntitiesOfClass(KaijuEntity.class, mech.getBoundingBox().inflate(450),
                k -> k.isAlive() && !k.isDeadOrDying());
        list.sort(Comparator.comparingDouble(k -> -k.getBoundingBox().getCenter().subtract(from).normalize().dot(look)));
        if (list.isEmpty()) { clear(); return; }
        int idx = 0;
        for (int i = 0; i < list.size(); i++) if (list.get(i).getId() == targetId) { idx = i + 1; break; }
        if (idx >= list.size()) { clear(); play(mc, 0.6f); return; }   // cycled past the last one: unlock
        targetId = list.get(idx).getId();
        play(mc, 1.6f);
    }

    private static void play(Minecraft mc, float pitch) {
        if (mc.player != null) mc.player.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.7f, pitch);
    }

    public static void tick(Minecraft mc, MechEntity mech) {
        if (mech == null) { clear(); return; }
        LivingEntity t = target(mc);
        if (t == null || t.distanceToSqr(mech) > 480 * 480) clear();
    }
}
