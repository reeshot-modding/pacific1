package com.ironcolossi.client.model;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/** One model class for every mech; the files come from the mech's spec id. */
public class MechModel extends GeoModel<MechEntity> {
    private static ResourceLocation rl(String path) { return new ResourceLocation(IronColossi.MODID, path); }

    @Override public ResourceLocation getModelResource(MechEntity e) { return rl("geo/entity/" + e.getSpec().id() + ".geo.json"); }
    @Override public ResourceLocation getTextureResource(MechEntity e) { return rl("textures/entity/" + e.getSpec().id() + ".png"); }
    @Override public ResourceLocation getAnimationResource(MechEntity e) { return rl("animations/entity/" + e.getSpec().id() + ".animation.json"); }

    @Override
    public void setCustomAnimations(MechEntity mech, long instanceId, AnimationState<MechEntity> state) {
        super.setCustomAnimations(mech, instanceId, state);
        for (String name : new String[]{"left_blade", "right_blade"}) {
            CoreGeoBone blade = getAnimationProcessor().getBone(name);
            if (blade != null) blade.setHidden(!mech.isBladeOut());
        }
        CoreGeoBone head = getAnimationProcessor().getBone("head");
        if (head == null) return;
        Minecraft mc = Minecraft.getInstance();
        // in cockpit (first-person) view, hide your own helmet so it doesn't block the view
        boolean cockpitView = mc.player != null && mech.hasPassenger(mc.player) && mc.options.getCameraType().isFirstPerson();
        head.setHidden(cockpitView);
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (data != null && !mech.isDeadOrDying() && mech.isVehicle()) {
            head.setRotX(data.headPitch() * Mth.DEG_TO_RAD);
            head.setRotY(data.netHeadYaw() * Mth.DEG_TO_RAD);
        }
    }
}
