package com.ironcolossi.client.model;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.AirliftEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class AirliftModel extends GeoModel<AirliftEntity> {
    private static final ResourceLocation GEO = new ResourceLocation(IronColossi.MODID, "geo/entity/airlift.geo.json");
    private static final ResourceLocation TEX = new ResourceLocation(IronColossi.MODID, "textures/entity/airlift.png");
    private static final ResourceLocation ANIM = new ResourceLocation(IronColossi.MODID, "animations/entity/airlift.animation.json");

    @Override public ResourceLocation getModelResource(AirliftEntity e) { return GEO; }
    @Override public ResourceLocation getTextureResource(AirliftEntity e) { return TEX; }
    @Override public ResourceLocation getAnimationResource(AirliftEntity e) { return ANIM; }
}
