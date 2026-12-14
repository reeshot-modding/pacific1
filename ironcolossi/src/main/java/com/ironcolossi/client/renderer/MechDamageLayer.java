package com.ironcolossi.client.renderer;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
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
 * Battle damage painted over the hull as it drops through the damage stages: scorch, gouges and bare metal, then
 * burnt-through holes and glowing tears. The overlay textures are transparent wherever the paint is still intact.
 */
public class MechDamageLayer extends GeoRenderLayer<MechEntity> {
    public MechDamageLayer(GeoRenderer<MechEntity> renderer) { super(renderer); }

    @Override
    public void render(PoseStack poseStack, MechEntity mech, BakedGeoModel bakedModel, RenderType renderType, MultiBufferSource bufferSource,
                       VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        int stage = mech.damageStage();
        if (stage <= 0) return;
        ResourceLocation tex = new ResourceLocation(IronColossi.MODID, "textures/entity/" + mech.getSpec().id() + "_damage" + stage + ".png");
        RenderType rt = RenderType.entityCutoutNoCull(tex);
        getRenderer().reRender(bakedModel, poseStack, bufferSource, mech, rt, bufferSource.getBuffer(rt), partialTick,
                packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
    }
}
