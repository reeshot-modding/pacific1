package com.ironcolossi.item;

import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.MechParts;
import com.ironcolossi.entity.TitanUtil;
import com.ironcolossi.registry.ModEntities;
import com.ironcolossi.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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

/** A mech assembled at the Mech Assembly Station. Use it on the ground to deploy that build. */
public class CustomCoreItem extends Item {
    public CustomCoreItem(Properties props) { super(props); }

    public static ItemStack make(Item item, int parts, int extra, String name) {
        ItemStack s = new ItemStack(item);
        CompoundTag t = s.getOrCreateTag();
        t.putInt("Parts", parts);
        t.putInt("Extra", extra);
        if (name != null && !name.isBlank()) {
            t.putString("MechName", name);
            s.setHoverName(Component.literal(name + " Core").withStyle(ChatFormatting.AQUA));
        }
        return s;
    }

    public static int parts(ItemStack s) { return s.hasTag() ? s.getTag().getInt("Parts") : 0; }
    public static int extra(ItemStack s) { return s.hasTag() && s.getTag().contains("Extra") ? s.getTag().getInt("Extra") : MechParts.defaultExtra(); }
    public static String name(ItemStack s) { return s.hasTag() ? s.getTag().getString("MechName") : ""; }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = ctx.getPlayer();
        float yaw = player != null ? player.getYRot() : 0f;
        Vec3 at = ctx.getClickLocation().add(Vec3.directionFromRotation(0, yaw).scale(16));
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        MechEntity mech = ModEntities.CUSTOM_MECH.get().create(level);
        if (mech == null) return InteractionResult.FAIL;
        mech.moveTo(at.x, y, at.z, yaw, 0);
        mech.yBodyRot = yaw;
        mech.yHeadRot = yaw;
        mech.setParts(parts(ctx.getItemInHand()), extra(ctx.getItemInHand()), name(ctx.getItemInHand()));
        level.addFreshEntity(mech);
        level.playSound(null, at.x, y + 40, at.z, ModSounds.MECH_POWER_UP.get(), SoundSource.NEUTRAL, 6f, 0.9f);
        TitanUtil.particles(level, ParticleTypes.CLOUD, new Vec3(at.x, y + 1, at.z), 200, 12, 1, 12, 0.2);
        if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        int p = parts(stack);
        tip.add(Component.translatable("item.ironcolossi.mech_core.tip1").withStyle(ChatFormatting.AQUA));
        for (int slot = 0; slot < 4; slot++)
            tip.add(Component.literal(" " + MechParts.SLOT_NAMES[slot] + ": " + MechParts.partName(slot, MechParts.get(p, slot))).withStyle(ChatFormatting.GRAY));
        int e = extra(stack);
        if (MechParts.back(e) > 0) tip.add(Component.literal(" Back: " + MechParts.backName(MechParts.back(e))).withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(" Hull " + (int) MechParts.hull(p, e)).withStyle(ChatFormatting.DARK_AQUA));
    }
}
