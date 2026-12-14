package com.ironcolossi.client.model;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.KaijuEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** One model class for every kaiju; the files come from the kaiju's id. */
public class KaijuModel<T extends KaijuEntity> extends GeoModel<T> {
    private static ResourceLocation rl(String path) { return new ResourceLocation(IronColossi.MODID, path); }

    @Override public ResourceLocation getModelResource(T e) { return rl("geo/entity/" + e.kaijuId() + ".geo.json"); }
    @Override public ResourceLocation getTextureResource(T e) { return rl("textures/entity/" + e.kaijuId() + ".png"); }
    @Override public ResourceLocation getAnimationResource(T e) { return rl("animations/entity/" + e.kaijuId() + ".animation.json"); }
}
