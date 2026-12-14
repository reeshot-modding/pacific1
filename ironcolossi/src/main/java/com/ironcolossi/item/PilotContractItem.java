package com.ironcolossi.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Use on one of your empty mechs: an NPC pilot climbs in, follows you and fights any kaiju it sees. */
public class PilotContractItem extends Item {
    public PilotContractItem(Properties props) { super(props); }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.ironcolossi.pilot_contract.tip1").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("item.ironcolossi.pilot_contract.tip2").withStyle(ChatFormatting.GRAY));
    }
}
