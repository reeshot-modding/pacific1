package com.ironcolossi.client;

import com.ironcolossi.entity.MechEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;
import org.joml.Vector3f;

import java.lang.reflect.Field;

/**
 * Third-person "chase" camera for piloting: it orbits far behind the mech (scroll to zoom),
 * never goes inside terrain, and switches on automatically when you climb in.
 */
public final class TitanCamera {
    private static double zoom = 75, zoomTarget = 75;
    private static CameraType before;
    private static boolean wasPiloting;
    private static Field positionField, blockPosField;

    private TitanCamera() {}

    public static void tick(Minecraft mc) {
        boolean piloting = mc.player != null && mc.player.getVehicle() instanceof MechEntity;
        if (piloting && !wasPiloting) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (!piloting && wasPiloting) {
            if (before != null) mc.options.setCameraType(before);
            before = null;
        }
        wasPiloting = piloting;
        zoom += (zoomTarget - zoom) * 0.3;
    }

    public static void toggle(Minecraft mc) {
        mc.options.setCameraType(mc.options.getCameraType().isFirstPerson() ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }

    public static void zoom(double scroll) {
        zoomTarget = Mth.clamp(zoomTarget - scroll * 8, 25, 180);
    }

    /** Moves the camera out behind the mech. Runs while the camera angles are being set up each frame. */
    public static void position(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        Camera cam = event.getCamera();
        if (mc.player == null || mc.level == null || !cam.isDetached() || !(mc.player.getVehicle() instanceof MechEntity mech)) return;
        double pt = event.getPartialTick();
        Vec3 look = Vec3.directionFromRotation(event.getPitch(), event.getYaw());
        Vec3 pivot = new Vec3(Mth.lerp(pt, mech.xo, mech.getX()),
                Mth.lerp(pt, mech.yo, mech.getY()) + mech.visualYOffset((float) pt) + mech.getBbHeight() * 0.8,
                Mth.lerp(pt, mech.zo, mech.getZ()));
        Vec3 want = pivot.subtract(look.scale(zoom)).add(0, zoom * 0.12, 0);
        BlockHitResult hit = mc.level.clip(new ClipContext(pivot, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        Vec3 pos = hit.getType() == HitResult.Type.MISS ? want : hit.getLocation().add(look.scale(1.5));
        setPosition(cam, pos);
    }

    /** Where the centre of the screen points, so weapons hit what you aim at in third person too. With a kaiju
     *  near the crosshair (soft target) the shot is guided to its head, the weak point. */
    public static Vec3 crosshairTarget(Minecraft mc, MechEntity mech) {
        var soft = TargetLock.soft(mc);
        if (soft != null) return TargetLock.aimPoint(soft);
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 from = cam.getPosition();
        Vector3f l = cam.getLookVector();
        Vec3 to = from.add(new Vec3(l.x(), l.y(), l.z()).scale(450));
        BlockHitResult block = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        Vec3 end = block.getLocation();
        EntityHitResult ent = ProjectileUtil.getEntityHitResult(mc.level, mc.player, from, end, new AABB(from, end).inflate(2),
                e -> e.isAlive() && e != mech && e != mc.player && e.isPickable());
        return ent != null ? ent.getEntity().getBoundingBox().getCenter() : end;
    }

    private static void setPosition(Camera cam, Vec3 pos) {
        try {
            if (positionField == null) {
                for (Field f : Camera.class.getDeclaredFields()) {
                    if (f.getType() == Vec3.class) { f.setAccessible(true); positionField = f; }
                    if (f.getType() == BlockPos.MutableBlockPos.class) { f.setAccessible(true); blockPosField = f; }
                }
            }
            if (positionField == null) return;
            positionField.set(cam, pos);
            if (blockPosField != null) ((BlockPos.MutableBlockPos) blockPosField.get(cam)).set(pos.x, pos.y, pos.z);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            positionField = null;
        }
    }
}
