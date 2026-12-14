package com.ironcolossi.client.model;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.KaijuCarcassEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** A carcass uses its kaiju's model and animations; the skin changes as it is torn open, gutted and stripped to bones. */
public class CarcassModel extends GeoModel<KaijuCarcassEntity> {
    private static ResourceLocation rl(String path) { return new ResourceLocation(IronColossi.MODID, path); }

    private static String kind(KaijuCarcassEntity e) {
        String k = e.kind();
        return k.isEmpty() ? "gravemaw" : k;
    }

    public static ResourceLocation baseTexture(KaijuCarcassEntity e) { return rl("textures/entity/" + kind(e) + ".png"); }

    @Override public ResourceLocation getModelResource(KaijuCarcassEntity e) { return rl("geo/entity/" + kind(e) + ".geo.json"); }
    @Override public ResourceLocation getAnimationResource(KaijuCarcassEntity e) { return rl("animations/entity/" + kind(e) + ".animation.json"); }

    @Override
    public ResourceLocation getTextureResource(KaijuCarcassEntity e) {
        int stage = e.stage();
        return stage == 0 ? baseTexture(e) : rl("textures/entity/" + kind(e) + "_carcass" + stage + ".png");
    }
}
