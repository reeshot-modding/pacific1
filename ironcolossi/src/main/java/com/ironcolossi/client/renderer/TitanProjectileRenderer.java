package com.ironcolossi.client.renderer;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.TitanProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Titan projectiles drawn as light: glowing cores and halos, long additive streaks along the flight path, a fading
 * ribbon trail, and real missile bodies with fins and an engine flare.
 */
public class TitanProjectileRenderer extends EntityRenderer<TitanProjectile> {
    private static final ResourceLocation GLOW = new ResourceLocation(IronColossi.MODID, "textures/entity/fx_glow.png");
    private static final ResourceLocation STREAK = new ResourceLocation(IronColossi.MODID, "textures/entity/fx_streak.png");
    private static final ResourceLocation MISSILE = new ResourceLocation(IronColossi.MODID, "textures/entity/fx_missile.png");
    private static final Map<Integer, ArrayDeque<Vec3>> TRAILS = new HashMap<>();
    private static final Map<Integer, Integer> LAST_TICK = new HashMap<>();

    public TitanProjectileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0;
    }

    @Override public boolean shouldRender(TitanProjectile e, Frustum f, double x, double y, double z) { return true; }
    @Override public ResourceLocation getTextureLocation(TitanProjectile e) { return GLOW; }

    /** r, g, b, core size, streak length, streak width */
    private static float[] style(TitanProjectile.Kind k) {
        return switch (k) {
            case PLASMA -> new float[]{0.36f, 1f, 0.81f, 3.0f, 12f, 2.2f};
            case BEAM -> new float[]{0.82f, 0.55f, 1f, 1.4f, 16f, 0.9f};
            case FLAK -> new float[]{1f, 0.62f, 0.2f, 0.9f, 5f, 0.45f};
            case MAGMA -> new float[]{1f, 0.45f, 0.1f, 2.6f, 6f, 2.0f};
            case SHARD -> new float[]{0.3f, 1f, 0.9f, 1.4f, 6f, 0.8f};
            case ACID -> new float[]{0.78f, 1f, 0.25f, 2.4f, 4f, 1.8f};
            case WEB -> new float[]{0.95f, 0.95f, 0.9f, 1.8f, 3f, 1.2f};
            case MISSILE -> new float[]{1f, 0.6f, 0.2f, 1.6f, 4f, 0.7f};
        };
    }

    @Override
    public void render(TitanProjectile e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        TitanProjectile.Kind kind = e.getKind();
        float[] st = style(kind);
        Vec3 vel = e.getDeltaMovement();
        Vec3 dir = vel.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : vel.normalize();
        Camera cam = entityRenderDispatcher.camera;
        Vec3 pos = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
        Vec3 view = pos.subtract(cam.getPosition()).normalize();
        float flicker = 0.85f + 0.15f * Mth.sin((e.tickCount + pt) * 1.7f);

        // trail history (one point per tick)
        ArrayDeque<Vec3> trail = TRAILS.computeIfAbsent(e.getId(), id -> new ArrayDeque<>());
        Integer last = LAST_TICK.get(e.getId());
        if (last == null || last != e.tickCount) {
            trail.addFirst(e.position());
            while (trail.size() > (kind == TitanProjectile.Kind.MISSILE ? 14 : 9)) trail.removeLast();
            LAST_TICK.put(e.getId(), e.tickCount);
        }
        if (TRAILS.size() > 256) prune();

        VertexConsumer add = buffers.getBuffer(RenderType.eyes(STREAK));
        // ribbon trail
        Vec3 prev = pos;
        int i = 0, n = trail.size();
        for (Vec3 p : trail) {
            if (i++ == 0) continue;
            float fade = 1f - (float) i / (n + 1);
            ribbon(ps, add, prev.subtract(pos), p.subtract(pos), view, st[5] * 0.5f * fade, st[0] * fade * 0.7f, st[1] * fade * 0.7f, st[2] * fade * 0.7f);
            prev = p;
        }
        // streak along the flight path
        ribbon(ps, add, Vec3.ZERO, dir.scale(-st[4]), view, st[5], st[0] * flicker, st[1] * flicker, st[2] * flicker);
        // glowing core and halo
        VertexConsumer glow = buffers.getBuffer(RenderType.eyes(GLOW));
        billboard(ps, glow, st[3] * 1.8f * flicker, st[0] * 0.6f, st[1] * 0.6f, st[2] * 0.6f);
        billboard(ps, glow, st[3] * 0.8f, Math.min(1, st[0] + 0.5f), Math.min(1, st[1] + 0.5f), Math.min(1, st[2] + 0.5f));
        if (kind == TitanProjectile.Kind.MISSILE) missile(ps, buffers, dir, light);
        super.render(e, yaw, pt, ps, buffers, light);
    }

    private static void prune() {
        Minecraft mc = Minecraft.getInstance();
        for (Iterator<Integer> it = TRAILS.keySet().iterator(); it.hasNext(); ) {
            int id = it.next();
            if (mc.level == null || mc.level.getEntity(id) == null) { it.remove(); LAST_TICK.remove(id); }
        }
    }

    private void billboard(PoseStack ps, VertexConsumer vc, float size, float r, float g, float b) {
        ps.pushPose();
        ps.mulPose(entityRenderDispatcher.cameraOrientation());
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        v(vc, m, n, -size, -size, 0, 0, 1, r, g, b);
        v(vc, m, n, size, -size, 0, 1, 1, r, g, b);
        v(vc, m, n, size, size, 0, 1, 0, r, g, b);
        v(vc, m, n, -size, size, 0, 0, 0, r, g, b);
        ps.popPose();
    }

    /** A camera-facing strip from a to b (relative to the projectile), width w. */
    private static void ribbon(PoseStack ps, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 view, float w, float r, float g, float bl) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-6) return;
        Vec3 side = d.cross(view);
        if (side.lengthSqr() < 1e-8) return;
        side = side.normalize().scale(w);
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        v(vc, m, n, (float) (a.x - side.x), (float) (a.y - side.y), (float) (a.z - side.z), 0, 0, r, g, bl);
        v(vc, m, n, (float) (a.x + side.x), (float) (a.y + side.y), (float) (a.z + side.z), 0, 1, r, g, bl);
        v(vc, m, n, (float) (b.x + side.x), (float) (b.y + side.y), (float) (b.z + side.z), 1, 1, r, g, bl);
        v(vc, m, n, (float) (b.x - side.x), (float) (b.y - side.y), (float) (b.z - side.z), 1, 0, r, g, bl);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float vv, float r, float g, float b) {
        vc.vertex(m, x, y, z).color(r, g, b, 1f).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(n, 0, 1, 0).endVertex();
    }

    /** A 3-block missile body with four fins, nose forward. */
    private static void missile(PoseStack ps, MultiBufferSource buffers, Vec3 dir, int light) {
        ps.pushPose();
        float yaw = (float) Math.atan2(dir.x, dir.z), pitch = (float) Math.asin(-Mth.clamp(dir.y, -1, 1));
        ps.mulPose(com.mojang.math.Axis.YP.rotation(yaw));
        ps.mulPose(com.mojang.math.Axis.XP.rotation(pitch));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(MISSILE));
        box(ps, vc, -0.3f, -0.3f, -2.6f, 0.3f, 0.3f, 0.4f, light);                 // body (tail at -z, nose at +z)
        box(ps, vc, -0.2f, -0.2f, 0.4f, 0.2f, 0.2f, 0.9f, light);                   // nose cone
        box(ps, vc, -0.9f, -0.04f, -2.6f, 0.9f, 0.04f, -1.9f, light);               // fins
        box(ps, vc, -0.04f, -0.9f, -2.6f, 0.04f, 0.9f, -1.9f, light);
        ps.popPose();
    }

    private static void box(PoseStack ps, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float[][] f = {
                {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1}, {x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1},
                {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0}, {x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0},
                {x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0}, {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0}};
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (float[] q : f) {
            for (int k = 0; k < 4; k++) {
                vc.vertex(m, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).color(1f, 1f, 1f, 1f).uv(uv[k][0], uv[k][1])
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, q[12], q[13], q[14]).endVertex();
            }
        }
    }
}
