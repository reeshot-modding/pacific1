package com.ironcolossi.client.renderer;

import com.ironcolossi.client.model.GravemawModel;
import com.ironcolossi.entity.GravemawEntity;
import com.ironcolossi.entity.TitanUtil;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class GravemawRenderer extends GeoEntityRenderer<GravemawEntity> {
    public GravemawRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GravemawModel());
        withScale(TitanUtil.SCALE);
        this.shadowRadius = 12f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this)); // eyes, crystal spines and veins glow
    }

    @Override
    protected float getDeathMaxRotation(GravemawEntity e) { return 0f; }
}
