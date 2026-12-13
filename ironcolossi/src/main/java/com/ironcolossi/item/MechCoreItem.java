package com.ironcolossi.item;

import com.ironcolossi.entity.BastionWardenEntity;
import com.ironcolossi.entity.TitanUtil;
import com.ironcolossi.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Use on the ground to deploy a Bastion Warden ~16 blocks in front of you. */
public class MechCoreItem extends Item {
    public MechCoreItem(Properties props) { super(props); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = ctx.getPlayer();
        float yaw = player != null ? player.getYRot() : 0f;
        Vec3 dir = Vec3.directionFromRotation(0, yaw);
        Vec3 at = ctx.getClickLocation().add(dir.scale(16));
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        BastionWardenEntity mech = ModEntities.BASTION_WARDEN.get().create(level);
        if (mech == null) return InteractionResult.FAIL;
        mech.moveTo(at.x, y, at.z, yaw, 0);
        mech.yBodyRot = yaw;
        mech.yHeadRot = yaw;
        level.addFreshEntity(mech);
        level.playSound(null, at.x, y + 40, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 6f, 0.5f);
        level.playSound(null, at.x, y, at.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 6f, 0.3f);
        TitanUtil.particles(level, ParticleTypes.CLOUD, new Vec3(at.x, y + 1, at.z), 200, 12, 1, 12, 0.2);
        if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.ironcolossi.bastion_warden_core.tip1").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("item.ironcolossi.bastion_warden_core.tip2").withStyle(ChatFormatting.GRAY));
    }
}
