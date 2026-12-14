package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtils;

/**
 * The cockpit in the mech's head. In first person the head is hidden (MechModel) and this cockpit is drawn around
 * your eyes instead: a wide window in front, a dashboard of screens and switches below it, side consoles, an
 * overhead panel and the seat. It turns with the mech's body, not with your view.
 */
@Mod.EventBusSubscriber(modid = IronColossi.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CockpitView {
    private static final Cockpit COCKPIT = new Cockpit();
    private static Renderer renderer;

    private CockpitView() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !(mc.player.getVehicle() instanceof MechEntity mech)
                || !mc.options.getCameraType().isFirstPerson()) return;
        if (renderer == null) renderer = new Renderer();
        float pt = event.getPartialTick();
        PoseStack ps = event.getPoseStack();
        ps.pushPose();                                      // origin is the camera, which is the pilot's eye
        ps.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(pt, mech.yBodyRotO, mech.yBodyRot)));
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int sky = mc.level.getBrightness(LightLayer.SKY, BlockPos.containing(event.getCamera().getPosition()));
        renderer.render(ps, COCKPIT, buffers, null, null, LightTexture.pack(11, sky));
        buffers.endBatch();
        ps.popPose();
    }

    static class Cockpit implements GeoAnimatable {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
        @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
        @Override public double getTick(Object object) { return RenderUtils.getCurrentTick(); }
    }

    static class Model extends GeoModel<Cockpit> {
        private static final ResourceLocation GEO = new ResourceLocation(IronColossi.MODID, "geo/entity/cockpit.geo.json");
        private static final ResourceLocation TEX = new ResourceLocation(IronColossi.MODID, "textures/entity/cockpit.png");
        private static final ResourceLocation ANIM = new ResourceLocation(IronColossi.MODID, "animations/entity/cockpit.animation.json");
        @Override public ResourceLocation getModelResource(Cockpit c) { return GEO; }
        @Override public ResourceLocation getTextureResource(Cockpit c) { return TEX; }
        @Override public ResourceLocation getAnimationResource(Cockpit c) { return ANIM; }
    }

    static class Renderer extends GeoObjectRenderer<Cockpit> {
        Renderer() {
            super(new Model());
            withScale(16f);                                   // 1 model pixel = 1 block
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        /** Same as GeckoLib's, minus the half-block offset meant for block-like objects: the cockpit centres on the eye. */
        @Override
        public void preRender(PoseStack poseStack, Cockpit animatable, BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer,
                              boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
            this.objectRenderTranslations = new Matrix4f(poseStack.last().pose());
            scaleModelForRender(this.scaleWidth, this.scaleHeight, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
        }
    }
}
