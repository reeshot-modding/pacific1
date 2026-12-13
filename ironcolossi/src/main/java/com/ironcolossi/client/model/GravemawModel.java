package com.ironcolossi.client.model;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.GravemawEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class GravemawModel extends GeoModel<GravemawEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(IronColossi.MODID, "geo/entity/gravemaw.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(IronColossi.MODID, "textures/entity/gravemaw.png");
    private static final ResourceLocation ANIM = new ResourceLocation(IronColossi.MODID, "animations/entity/gravemaw.animation.json");

    @Override public ResourceLocation getModelResource(GravemawEntity e) { return MODEL; }
    @Override public ResourceLocation getTextureResource(GravemawEntity e) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(GravemawEntity e) { return ANIM; }
}
