package com.ironcolossi.client.renderer;

import com.ironcolossi.IronColossi;
import com.ironcolossi.client.model.AirliftModel;
import com.ironcolossi.entity.AirliftEntity;
import com.ironcolossi.entity.MechEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Draws the four lifters (1 model pixel = 1 block) and the steel cables running down to the mech. */
public class AirliftRenderer extends GeoEntityRenderer<AirliftEntity> {
    private static final ResourceLocation CABLE_TEX = new ResourceLocation(IronColossi.MODID, "textures/entity/airlift_cable.png");
    private static final float CABLE_R = 0.18f;

    public AirliftRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AirliftModel());
        withScale(16f);
        this.shadowRadius = 0f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    /** Face the flight heading (GeckoLib only turns living entities) and dip the noses when flying forward. */
    @Override
    protected void applyRotations(AirliftEntity e, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(e, poseStack, ageInTicks, Mth.rotLerp(partialTick, e.yRotO, e.getYRot()), partialTick);
        poseStack.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTick, e.xRotO, e.getXRot())));
    }

    @Override
    public void render(AirliftEntity e, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        super.render(e, entityYaw, partialTick, poseStack, buffers, packedLight);
        float cable = e.cable();
        if (cable <= 0.001f) return;
        Entity m = e.level().getEntity(e.mechEntityId());
        if (!(m instanceof MechEntity mech)) return;
        double ex = Mth.lerp(partialTick, e.xo, e.getX()), ey = Mth.lerp(partialTick, e.yo, e.getY()), ez = Mth.lerp(partialTick, e.zo, e.getZ());
        double mx = Mth.lerp(partialTick, mech.xo, mech.getX()), my = Mth.lerp(partialTick, mech.yo, mech.getY()), mz = Mth.lerp(partialTick, mech.zo, mech.getZ());
        float yaw = Mth.rotLerp(partialTick, e.yRotO, e.getYRot());
        float mechYaw = Mth.rotLerp(partialTick, mech.yBodyRotO, mech.yBodyRot);
        double spread = mech.getSpec().width() * AirliftEntity.SHOULDER_SPREAD;
        VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(CABLE_TEX));
        for (int i = 0; i < AirliftEntity.HUBS.length; i++) {
            Vec3 a = offset(yaw, AirliftEntity.HUBS[i][0], AirliftEntity.HOIST_Y, AirliftEntity.HUBS[i][1]);
            Vec3 b = new Vec3(mx - ex, my - ey, mz - ez).add(offset(mechYaw, AirliftEntity.ATTACH[i][0] * spread,
                    AirliftEntity.SHOULDER_Y, AirliftEntity.ATTACH[i][1]));
            cable(poseStack, vc, a, a.add(b.subtract(a).scale(cable)), packedLight);
        }
    }

    /** Model-local offset (blocks; +x is the left side, -z the front, as everywhere in the mod) turned by a yaw. */
    private static Vec3 offset(float yawDeg, double px, double py, double pz) {
        float yaw = yawDeg * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        double fwd = -pz, right = -px;
        return new Vec3(fx * fwd + rx * right, py, fz * fwd + rz * right);
    }

    /** A thin square steel tube from a to b. */
    private static void cable(PoseStack ps, VertexConsumer vc, Vec3 a, Vec3 b, int light) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        if (len < 1e-3) return;
        Vec3 dir = d.scale(1 / len);
        Vec3 side = dir.cross(new Vec3(0, 0, 1));
        if (side.lengthSqr() < 1e-4) side = dir.cross(new Vec3(1, 0, 0));
        side = side.normalize().scale(CABLE_R);
        Vec3 up = dir.cross(side).normalize().scale(CABLE_R);
        Matrix4f pose = ps.last().pose();
        Matrix3f normal = ps.last().normal();
        Vec3[] ring = {side.add(up), side.subtract(up), side.scale(-1).subtract(up), side.scale(-1).add(up)};
        float v1 = (float) (len / 2);
        for (int k = 0; k < 4; k++) {
            Vec3 p0 = ring[k], p1 = ring[(k + 1) % 4];
            Vec3 n = p0.add(p1).normalize();
            quad(vc, pose, normal, a.add(p0), a.add(p1), b.add(p1), b.add(p0), n, v1, light);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 n, float v1, int light) {
        vertex(vc, pose, normal, p0, 0, 0, n, light);
        vertex(vc, pose, normal, p1, 1, 0, n, light);
        vertex(vc, pose, normal, p2, 1, v1, n, light);
        vertex(vc, pose, normal, p3, 0, v1, n, light);
    }

    private static void vertex(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vec3 p, float u, float v, Vec3 n, int light) {
        vc.vertex(pose, (float) p.x, (float) p.y, (float) p.z).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(normal, (float) n.x, (float) n.y, (float) n.z).endVertex();
    }
}
