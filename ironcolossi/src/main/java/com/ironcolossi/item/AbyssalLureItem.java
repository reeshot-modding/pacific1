package com.ironcolossi.item;

import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Use to call a random kaiju: it bursts out of the ground (or swoops down from the sky) about 70 blocks ahead. */
public class AbyssalLureItem extends Item {
    public AbyssalLureItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel sl) {
            List<EntityType<? extends KaijuEntity>> types = com.ironcolossi.event.KaijuBreaches.types();
            KaijuEntity k = types.get(sl.random.nextInt(types.size())).create(sl);
            if (k == null) return InteractionResultHolder.fail(stack);
            k.arriveNear(sl, player);
            com.ironcolossi.event.KaijuEvents.begin(sl, k, player);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4f, 0.5f);
            player.displayClientMessage(Component.translatable("message.ironcolossi.lure", k.getDisplayName()).withStyle(ChatFormatting.DARK_GREEN), true);
            player.getCooldowns().addCooldown(this, 200);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.ironcolossi.abyssal_lure.tip").withStyle(ChatFormatting.GRAY));
    }
}
