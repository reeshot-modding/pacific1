package com.ironcolossi.client.renderer;

import com.ironcolossi.client.model.MechModel;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.TitanUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class MechRenderer extends GeoEntityRenderer<MechEntity> {
    public MechRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new MechModel());
        withScale(TitanUtil.SCALE);
        this.shadowRadius = 10f;
        addRenderLayer(new MechPaintLayer(this));
        addRenderLayer(new MechDamageLayer(this));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(MechEntity mech, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, mech.visualYOffset(partialTick), 0);   // ease up and down steps
        super.render(mech, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }

    /** Paint scheme chosen at the Paint Console. */
    @Override
    public Color getRenderColor(MechEntity mech, float partialTick, int packedLight) {
        if (mech.isCustom()) return Color.WHITE;                     // built mechs are repainted by MechPaintLayer
        float[] t = MechEntity.LIVERY_TINT[mech.getLivery()];
        return Color.ofRGBA(t[0], t[1], t[2], 1f);
    }

    @Override
    protected float getDeathMaxRotation(MechEntity e) { return 0f; }
}
