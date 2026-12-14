package com.ironcolossi.item;

import com.ironcolossi.world.Airlifts;
import com.ironcolossi.world.MechDirectory;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Calls a mech you have piloted to where you're looking: an airlift formation brings it in on cables.
 * Use: call the selected mech. Sneak + use: pick the next mech you've piloted.
 */
public class AirliftBeaconItem extends Item {
    private static final int COOLDOWN = 600;

    public AirliftBeaconItem(Properties props) {
        super(props.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        List<MechDirectory.Entry> known = MechDirectory.get(sp.server).knownTo(sp.getUUID());
        if (known.isEmpty()) {
            sp.displayClientMessage(Component.translatable("message.ironcolossi.beacon_none"), true);
            return InteractionResultHolder.fail(stack);
        }
        MechDirectory.Entry sel = selected(stack, known);
        if (player.isSecondaryUseActive()) {                         // cycle through your mechs
            sel = known.get((known.indexOf(sel) + 1) % known.size());
            select(stack, sel);
            boolean here = sel.dim == level.dimension();
            int dist = (int) Math.sqrt(sel.pos.distToCenterSqr(player.position()));
            sp.displayClientMessage(here
                    ? Component.translatable("message.ironcolossi.beacon_selected", sel.displayName(), dist)
                    : Component.translatable("message.ironcolossi.beacon_selected_elsewhere", sel.displayName()), true);
            level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6f, 1.6f);
            return InteractionResultHolder.success(stack);
        }
        select(stack, sel);
        if (Airlifts.request(sp, sel, landingZone(sp))) {
            player.getCooldowns().addCooldown(this, COOLDOWN);
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.4f);
            return InteractionResultHolder.success(stack);
        }
        player.getCooldowns().addCooldown(this, 30);
        return InteractionResultHolder.fail(stack);
    }

    /** Where you're looking (up to 160 blocks), but never right on top of you. */
    private static Vec3 landingZone(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        HitResult hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(160)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, p));
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 lz = hit.getType() == HitResult.Type.BLOCK ? ((BlockHitResult) hit).getLocation() : p.position().add(flat.scale(30));
        double d = Math.hypot(lz.x - p.getX(), lz.z - p.getZ());
        if (d < 20) lz = p.position().add(flat.scale(20));
        return new Vec3(lz.x, lz.y, lz.z);
    }

    private static MechDirectory.Entry selected(ItemStack stack, List<MechDirectory.Entry> known) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.hasUUID("Mech")) {
            UUID id = tag.getUUID("Mech");
            for (MechDirectory.Entry e : known) if (e.id.equals(id)) return e;
        }
        return known.get(0);
    }

    private static void select(ItemStack stack, MechDirectory.Entry e) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putUUID("Mech", e.id);
        tag.putString("MechName", Component.Serializer.toJson(e.displayName()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("MechName")) {
            Component name = Component.Serializer.fromJson(tag.getString("MechName"));
            if (name != null) tooltip.add(Component.translatable("tooltip.ironcolossi.beacon_selected", name).withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable("tooltip.ironcolossi.beacon_use").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.ironcolossi.beacon_sneak").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) { return false; }
}
