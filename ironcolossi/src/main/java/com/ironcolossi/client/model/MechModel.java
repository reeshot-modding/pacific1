package com.ironcolossi.client.model;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import com.ironcolossi.entity.MechParts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/** One model class for every mech; the files come from the mech's spec id. */
public class MechModel extends GeoModel<MechEntity> {
    private static final String[] PLATES = {"left_pauldron_plate", "right_thigh_plate", "right_arm_plate", "left_shin_plate",
            "left_chest_plate", "left_arm_plate", "right_shin_plate", "left_thigh_plate", "right_pauldron_plate", "right_chest_plate"};
    private static final int[] PLATE_STAGE = {1, 1, 2, 2, 2, 3, 3, 3, 3, 3};
    private static ResourceLocation rl(String path) { return new ResourceLocation(IronColossi.MODID, path); }

    @Override public ResourceLocation getModelResource(MechEntity e) { return rl("geo/entity/" + e.getSpec().id() + ".geo.json"); }
    @Override public ResourceLocation getTextureResource(MechEntity e) { return rl("textures/entity/" + e.getSpec().id() + ".png"); }
    @Override public ResourceLocation getAnimationResource(MechEntity e) { return rl("animations/entity/" + e.getSpec().id() + ".animation.json"); }

    /** Custom mechs: every bone of the combined model, with its slot variant and its original name. */
    private record PartBone(CoreGeoBone bone, int slot, String variant, String orig) {}
    private List<PartBone> partBones;
    private int bakedFor = -1;

    private List<PartBone> partBones() {
        java.util.Collection<CoreGeoBone> all = getAnimationProcessor().getRegisteredBones();
        if (partBones == null || bakedFor != all.size()) {
            partBones = new ArrayList<>();
            for (CoreGeoBone b : all) {
                String n = b.getName();
                int i = n.indexOf("__");
                if (i < 0) continue;
                String tag = n.substring(i + 2);
                int u = tag.indexOf('_');
                int slot = switch (tag.substring(0, u)) { case "head" -> 0; case "torso" -> 1; case "arms" -> 2; case "back" -> 4; default -> 3; };
                partBones.add(new PartBone(b, slot, tag.substring(u + 1), n.substring(0, i)));
            }
            bakedFor = all.size();
        }
        return partBones;
    }

    private static boolean plateGone(String orig, int stage) {
        for (int i = 0; i < PLATES.length; i++) if (PLATES[i].equals(orig)) return stage >= PLATE_STAGE[i];
        return false;
    }

    private static boolean hiddenPart(String orig, MechEntity mech, int stage) {
        if (orig.endsWith("_blade") && !mech.isBladeOut()) return true;
        if (orig.equals("left_arm") && mech.armLost(0) || orig.equals("right_arm") && mech.armLost(1)) return true;
        return plateGone(orig, stage);
    }

    @Override
    public void setCustomAnimations(MechEntity mech, long instanceId, AnimationState<MechEntity> state) {
        super.setCustomAnimations(mech, instanceId, state);
        int stage = mech.damageStage();
        if (mech.isCustom()) {
            int parts = mech.getBuild();
            int extra = mech.getExtra();
            String[] sel = {MechParts.variants(0)[MechParts.get(parts, 0)], MechParts.variants(1)[MechParts.get(parts, 1)],
                    MechParts.variants(2)[MechParts.get(parts, 2)], MechParts.variants(3)[MechParts.get(parts, 3)],
                    com.ironcolossi.entity.MechPartsData.BACKS[MechParts.back(extra)]};
            for (PartBone pb : partBones())
                pb.bone().setHidden(!pb.variant().equals(sel[pb.slot()]) || hiddenPart(pb.orig(), mech, stage));
            double[] sk = MechParts.sockets(parts);            // join the parts: shoulders, neck and body height
            setPos("left_socket", (float) sk[0], (float) sk[1]);
            setPos("right_socket", (float) -sk[0], (float) sk[1]);
            setPos("neck_socket", 0, (float) sk[2]);
            setPos("lift", 0, (float) sk[3]);
            int t = MechParts.get(parts, MechParts.TORSO);              // back module sits on the torso's backpack
            CoreGeoBone back = getAnimationProcessor().getBone("back_socket");
            if (back != null) {
                back.setPosY((float) com.ironcolossi.entity.MechPartsData.TORSO_BACK_Y[t]);
                back.setPosZ((float) com.ironcolossi.entity.MechPartsData.TORSO_BACK_Z[t]);
            }
            CoreGeoBone dish = getAnimationProcessor().getBone("radar_dish__back_radar");
            if (dish != null) dish.setRotY((mech.tickCount + state.getPartialTick()) * 0.06f);
        } else {
            for (String name : new String[]{"left_blade", "right_blade"}) {
                CoreGeoBone blade = getAnimationProcessor().getBone(name);
                if (blade != null) blade.setHidden(!mech.isBladeOut());
            }
            // armour plates blown off in each damage stage (the hull underneath shows through)
            for (int i = 0; i < PLATES.length; i++) {
                CoreGeoBone plate = getAnimationProcessor().getBone(PLATES[i]);
                if (plate != null) plate.setHidden(stage >= PLATE_STAGE[i]);
            }
            for (int side = 0; side < 2; side++) {
                CoreGeoBone arm = getAnimationProcessor().getBone(side == 0 ? "left_arm" : "right_arm");
                if (arm != null) arm.setHidden(mech.armLost(side));
            }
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

    private void setPos(String bone, float x, float y) {
        CoreGeoBone b = getAnimationProcessor().getBone(bone);
        if (b != null) { b.setPosX(x); b.setPosY(y); }
    }
}
