package com.ironcolossi.client.model;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.BastionWardenEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public class BastionWardenModel extends GeoModel<BastionWardenEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(IronColossi.MODID, "geo/entity/bastion_warden.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(IronColossi.MODID, "textures/entity/bastion_warden.png");
    private static final ResourceLocation ANIM = new ResourceLocation(IronColossi.MODID, "animations/entity/bastion_warden.animation.json");

    @Override public ResourceLocation getModelResource(BastionWardenEntity e) { return MODEL; }
    @Override public ResourceLocation getTextureResource(BastionWardenEntity e) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(BastionWardenEntity e) { return ANIM; }

    @Override
    public void setCustomAnimations(BastionWardenEntity mech, long instanceId, AnimationState<BastionWardenEntity> state) {
        super.setCustomAnimations(mech, instanceId, state);
        CoreGeoBone blade = getAnimationProcessor().getBone("left_blade");
        if (blade != null) blade.setHidden(!mech.isBladeOut());

        CoreGeoBone head = getAnimationProcessor().getBone("head");
        if (head == null) return;
        Minecraft mc = Minecraft.getInstance();
        // hide the helmet when you are sitting inside it in first person, so the visor doesn't block your view
        boolean cockpitView = mc.player != null && mech.hasPassenger(mc.player) && mc.options.getCameraType().isFirstPerson();
        head.setHidden(cockpitView);
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (data != null && !mech.isDeadOrDying() && mech.isVehicle()) {
            head.setRotX(data.headPitch() * Mth.DEG_TO_RAD);
            head.setRotY(data.netHeadYaw() * Mth.DEG_TO_RAD);
        }
    }
}
