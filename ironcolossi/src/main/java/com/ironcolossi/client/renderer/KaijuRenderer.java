package com.ironcolossi.client.renderer;

import com.ironcolossi.client.model.KaijuModel;
import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.TitanUtil;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class KaijuRenderer<T extends KaijuEntity> extends GeoEntityRenderer<T> {
    public KaijuRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KaijuModel<>());
        withScale(TitanUtil.SCALE);
        this.shadowRadius = 12f;
        addRenderLayer(new KaijuGlowLayer<>(this));        // eyes, crystals, veins glow (and breathe)
    }

    @Override
    protected float getDeathMaxRotation(T e) { return 0f; }
}
