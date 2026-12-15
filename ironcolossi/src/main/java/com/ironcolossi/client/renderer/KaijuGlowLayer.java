package com.ironcolossi.client.renderer;

import com.ironcolossi.entity.KaijuEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Kaiju glow that breathes: crystals, veins and eyes pulse slowly, faster and hotter when the kaiju is enraged, and
 * flare while it is charging an attack; they dim as it dies.
 */
public class KaijuGlowLayer<T extends KaijuEntity> extends AutoGlowingGeoLayer<T> {
    public KaijuGlowLayer(GeoRenderer<T> renderer) { super(renderer); }

    @Override
    public void render(PoseStack poseStack, T kaiju, BakedGeoModel bakedModel, RenderType renderType, MultiBufferSource bufferSource,
                       VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        float t = kaiju.tickCount + partialTick;
        boolean rage = kaiju.isEnraged();
        float pulse = 0.5f + 0.5f * Mth.sin(t * (rage ? 0.22f : 0.07f) + kaiju.getId());
        float b = rage ? 0.75f + 0.25f * pulse : 0.6f + 0.4f * pulse;
        if (kaiju.isDeadOrDying()) b *= Math.max(0f, 1f - kaiju.deathTime / 30f);
        float r = b, g = b * (rage ? 0.82f : 1f), bl = b * (rage ? 0.78f : 1f);
        RenderType glow = getRenderType(kaiju);
        getRenderer().reRender(bakedModel, poseStack, bufferSource, kaiju, glow, bufferSource.getBuffer(glow), partialTick,
                15728640, OverlayTexture.NO_OVERLAY, r, g, bl, 1f);
    }
}
