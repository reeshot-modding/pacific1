package com.ironcolossi.client.renderer;

import com.ironcolossi.client.model.BastionWardenModel;
import com.ironcolossi.entity.BastionWardenEntity;
import com.ironcolossi.entity.TitanUtil;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class BastionWardenRenderer extends GeoEntityRenderer<BastionWardenEntity> {
    public BastionWardenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BastionWardenModel());
        withScale(TitanUtil.SCALE);
        this.shadowRadius = 10f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this)); // reactor, visor, plasma coils, thrusters glow in the dark
    }

    @Override
    protected float getDeathMaxRotation(BastionWardenEntity e) { return 0f; }
}
