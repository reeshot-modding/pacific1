package com.ironcolossi.interior;

import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.WeaponType;
import com.ironcolossi.network.LoadoutPacket;
import com.ironcolossi.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.PacketDistributor;

import java.util.Comparator;

/** The interactive blocks inside a mech: pilot seat, exit hatch, loadout / paint / status consoles. */
public class ConsoleBlock extends HorizontalDirectionalBlock {
    public enum Kind { PILOT_SEAT, HATCH, LOADOUT, PAINT, STATUS }

    private final Kind kind;

    public ConsoleBlock(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (!Interiors.inInterior(sp)) {
            sp.displayClientMessage(Component.translatable("message.ironcolossi.only_inside").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.2f);
        switch (kind) {
            case PILOT_SEAT -> Interiors.pilotFromInterior(sp);
            case HATCH -> Interiors.exitOutside(sp);
            case LOADOUT -> {
                MechEntity mech = Interiors.mechFor(sp);
                if (mech == null) { offline(sp); break; }
                int[] lo = new int[MechEntity.SLOTS];
                for (int i = 0; i < lo.length; i++) lo[i] = mech.getWeapon(i).ordinal();
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new LoadoutPacket(lo, mech.getSpec().displayName()));
            }
            case PAINT -> {
                MechEntity mech = Interiors.mechFor(sp);
                if (mech == null) { offline(sp); break; }
                mech.setLivery(mech.getLivery() + (sp.isSecondaryUseActive() ? -1 : 1));
                sp.displayClientMessage(Component.translatable("message.ironcolossi.paint", MechEntity.LIVERIES[mech.getLivery()]).withStyle(ChatFormatting.GOLD), true);
            }
            case STATUS -> status(sp);
        }
        return InteractionResult.CONSUME;
    }

    private static void offline(ServerPlayer sp) {
        sp.displayClientMessage(Component.translatable("message.ironcolossi.offline").withStyle(ChatFormatting.RED), true);
    }

    private static void status(ServerPlayer sp) {
        MechEntity mech = Interiors.mechFor(sp);
        if (mech == null) { offline(sp); return; }
        int hp = (int) Math.ceil(mech.getHealth()), max = (int) Math.ceil(mech.getMaxHealth());
        sp.sendSystemMessage(Component.literal("=== " + mech.getSpec().displayName().toUpperCase() + " STATUS ===").withStyle(ChatFormatting.AQUA));
        sp.sendSystemMessage(Component.literal("Hull integrity: " + hp + " / " + max + " (" + (100 * hp / Math.max(1, max)) + "%)")
                .withStyle(hp * 4 < max ? ChatFormatting.RED : ChatFormatting.GREEN));
        sp.sendSystemMessage(Component.literal("Position: " + mech.blockPosition().toShortString() + "  Paint: " + MechEntity.LIVERIES[mech.getLivery()])
                .withStyle(ChatFormatting.GRAY));
        StringBuilder w = new StringBuilder("Weapons: ");
        for (int i = 0; i < MechEntity.SLOTS; i++) { WeaponType t = mech.getWeapon(i); w.append(i + 1).append(") ").append(t.displayName).append("  "); }
        sp.sendSystemMessage(Component.literal(w.toString()).withStyle(ChatFormatting.DARK_AQUA));
        mech.level().getEntitiesOfClass(KaijuEntity.class, mech.getBoundingBox().inflate(400), KaijuEntity::isAlive).stream()
                .min(Comparator.comparingDouble(mech::distanceToSqr))
                .ifPresentOrElse(k -> sp.sendSystemMessage(Component.literal("Nearest kaiju: " + k.getDisplayName().getString() + " at "
                                + (int) Math.sqrt(mech.distanceToSqr(k)) + "m").withStyle(ChatFormatting.RED)),
                        () -> sp.sendSystemMessage(Component.literal("No kaiju within 400m.").withStyle(ChatFormatting.GREEN)));
    }
}
