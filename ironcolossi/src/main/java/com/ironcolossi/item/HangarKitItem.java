package com.ironcolossi.item;

import com.ironcolossi.world.HangarJobs;
import com.ironcolossi.world.HangarPiece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;

/** Use on the ground to construct a full two-bay mech hangar in front of you (with two parked mechs). */
public class HangarKitItem extends Item {
    public HangarKitItem(Properties props) { super(props); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = ctx.getPlayer();
        Direction dir = player != null ? player.getDirection() : Direction.NORTH;
        BlockPos p = ctx.getClickedPos();
        int y = p.getY();
        int half = HangarPiece.W / 2, gap = 6;
        BoundingBox box = switch (dir) {
            case SOUTH -> HangarPiece.box(p.getX() - half, y, p.getZ() + gap, dir);
            case EAST -> HangarPiece.box(p.getX() + gap, y, p.getZ() - half, dir);
            case WEST -> HangarPiece.box(p.getX() - gap - HangarPiece.D + 1, y, p.getZ() - half, dir);
            default -> HangarPiece.box(p.getX() - half, y, p.getZ() - gap - HangarPiece.D + 1, dir);
        };
        HangarJobs.start(level, new HangarPiece(box, dir, level.getRandom().nextLong(), true));
        level.playSound(null, p, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 2f, 0.5f);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.ironcolossi.hangar").withStyle(ChatFormatting.AQUA), true);
            if (!player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.ironcolossi.hangar_kit.tip").withStyle(ChatFormatting.GRAY));
    }
}
