package com.ironcolossi.client.renderer;

import com.ironcolossi.client.model.CarcassModel;
import com.ironcolossi.entity.KaijuCarcassEntity;
import com.ironcolossi.entity.TitanUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.texture.AutoGlowingTexture;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class CarcassRenderer extends GeoEntityRenderer<KaijuCarcassEntity> {
    public CarcassRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CarcassModel());
        withScale(TitanUtil.SCALE);
        this.shadowRadius = 0f;
        addRenderLayer(new FadingGlow(this));
    }

    /** GeckoLib only turns living entities; a carcass faces its own (quarter-turn) yaw. */
    @Override
    protected void applyRotations(KaijuCarcassEntity e, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(e, poseStack, ageInTicks, Mth.rotLerp(partialTick, e.yRotO, e.getYRot()), partialTick);
    }

    /** The body darkens a little over its first minute. */
    @Override
    public Color getRenderColor(KaijuCarcassEntity e, float partialTick, int packedLight) {
        float k = 1f - 0.12f * Math.min(1f, (e.age() + partialTick) / 1200f);
        return Color.ofRGBA(k, k, k, 1f);
    }

    /** Eyes, crystals and lights keep glowing briefly after death, then fade to a faint glimmer (fresh body only). */
    private static class FadingGlow extends AutoGlowingGeoLayer<KaijuCarcassEntity> {
        FadingGlow(CarcassRenderer renderer) { super(renderer); }

        @Override
        protected RenderType getRenderType(KaijuCarcassEntity e) {
            return AutoGlowingTexture.getRenderType(CarcassModel.baseTexture(e));
        }

        @Override
        public void render(PoseStack poseStack, KaijuCarcassEntity e, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            if (e.stage() > 0) return;
            float fade = Mth.clamp(1f - (e.age() + partialTick) / 2400f, 0.12f, 1f);
            RenderType glow = getRenderType(e);
            getRenderer().reRender(model, poseStack, buffers, e, glow, buffers.getBuffer(glow), partialTick,
                    LightTexture.FULL_SKY, OverlayTexture.NO_OVERLAY, fade, fade, fade, 1f);
        }
    }
}
