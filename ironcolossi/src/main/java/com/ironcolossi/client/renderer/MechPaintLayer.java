package com.ironcolossi.client.renderer;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.MechParts;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Custom paint for built mechs: each paint mask holds the shading (wear, grime, panel lines) of one paint layer
 * (primary, secondary, accent) in grey; drawn tinted with the chosen colour over the factory texture, it repaints
 * that layer while keeping all its detail. "Factory" leaves a layer as built.
 */
public class MechPaintLayer extends GeoRenderLayer<MechEntity> {
    private static final java.util.Map<String, ResourceLocation[]> MASKS = new java.util.HashMap<>();

    private static ResourceLocation[] masks(String id) {
        return MASKS.computeIfAbsent(id, k -> new ResourceLocation[]{
                new ResourceLocation(IronColossi.MODID, "textures/entity/" + k + "_paint1.png"),
                new ResourceLocation(IronColossi.MODID, "textures/entity/" + k + "_paint2.png"),
                new ResourceLocation(IronColossi.MODID, "textures/entity/" + k + "_paint3.png")});
    }

    public MechPaintLayer(GeoRenderer<MechEntity> renderer) { super(renderer); }

    @Override
    public void render(PoseStack poseStack, MechEntity mech, BakedGeoModel bakedModel, RenderType renderType, MultiBufferSource bufferSource,
                       VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        int extra = mech.getExtra();
        ResourceLocation[] masks = masks(mech.getSpec().id());
        for (int ch = 0; ch < 3; ch++) {
            int c = MechParts.paint(extra, ch);
            if (c >= MechParts.PAINT_RGB.length) continue;                  // factory finish
            int rgb = MechParts.PAINT_RGB[c];
            // the masks store shading / 1.25, so the colour is brightened to match
            float r = Math.min(1f, ((rgb >> 16) & 255) / 255f * 1.25f), g = Math.min(1f, ((rgb >> 8) & 255) / 255f * 1.25f),
                    b = Math.min(1f, (rgb & 255) / 255f * 1.25f);
            RenderType rt = RenderType.entityCutoutNoCull(masks[ch]);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, mech, rt, bufferSource.getBuffer(rt), partialTick,
                    packedLight, packedOverlay, r, g, b, 1f);
        }
    }
}
