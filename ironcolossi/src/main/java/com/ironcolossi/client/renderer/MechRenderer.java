package com.ironcolossi.client.renderer;

import com.ironcolossi.client.model.MechModel;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.TitanUtil;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class MechRenderer extends GeoEntityRenderer<MechEntity> {
    public MechRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new MechModel());
        withScale(TitanUtil.SCALE);
        this.shadowRadius = 10f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected float getDeathMaxRotation(MechEntity e) { return 0f; }
}
