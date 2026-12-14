package com.ironcolossi.client.renderer;

import com.ironcolossi.entity.DebrisEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** A tumbling chunk of block. */
public class DebrisRenderer extends EntityRenderer<DebrisEntity> {
    public DebrisRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.3f;
    }

    @Override
    public void render(DebrisEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        BlockState s = e.state();
        if (s.getRenderShape() != RenderShape.MODEL) return;
        ps.pushPose();
        ps.translate(0, 0.45, 0);
        Vector3f axis = new Vector3f(e.axisX, 0.3f, e.axisZ).normalize();
        ps.mulPose(Axis.of(axis).rotationDegrees(Mth.lerp(pt, e.spinO, e.spin)));
        ps.scale(0.9f, 0.9f, 0.9f);
        ps.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(s, ps, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        ps.popPose();
        super.render(e, yaw, pt, ps, buffers, light);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(DebrisEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
