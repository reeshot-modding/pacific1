package com.ironcolossi.client.renderer;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.ParasiteEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class ParasiteRenderer extends GeoEntityRenderer<ParasiteEntity> {
    public ParasiteRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override public ResourceLocation getModelResource(ParasiteEntity e) { return new ResourceLocation(IronColossi.MODID, "geo/entity/parasite.geo.json"); }
            @Override public ResourceLocation getTextureResource(ParasiteEntity e) { return new ResourceLocation(IronColossi.MODID, "textures/entity/parasite.png"); }
            @Override public ResourceLocation getAnimationResource(ParasiteEntity e) { return new ResourceLocation(IronColossi.MODID, "animations/entity/parasite.animation.json"); }
        });
        withScale(1.6f);
        this.shadowRadius = 0.5f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
