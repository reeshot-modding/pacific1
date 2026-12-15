package com.ironcolossi.network;

import com.ironcolossi.entity.MechParts;
import com.ironcolossi.item.CustomCoreItem;
import com.ironcolossi.registry.ModBlocks;
import com.ironcolossi.registry.ModItems;
import com.ironcolossi.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: assemble a build at a Mech Assembly Station (materials are taken, a Custom Mech Core is given). */
public class StationPacket {
    private final BlockPos pos;
    private final int parts, extra;
    private final String name;

    public StationPacket(BlockPos pos, int parts, int extra, String name) { this.pos = pos; this.parts = parts; this.extra = extra; this.name = name; }

    public StationPacket(FriendlyByteBuf buf) { pos = buf.readBlockPos(); parts = buf.readInt(); extra = buf.readInt(); name = buf.readUtf(32); }

    public void encode(FriendlyByteBuf buf) { buf.writeBlockPos(pos); buf.writeInt(parts); buf.writeInt(extra); buf.writeUtf(name == null ? "" : name, 32); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer p = ctx.get().getSender();
        if (p == null || p.distanceToSqr(pos.getCenter()) > 64 || !p.level().getBlockState(pos).is(ModBlocks.MECH_STATION.get())) return;
        int[] cost = MechParts.cost(parts, extra);
        Item[] items = {ModItems.TITAN_ALLOY.get(), Items.IRON_INGOT, ModItems.REACTOR_CORE.get()};
        if (!p.getAbilities().instabuild) {
            for (int i = 0; i < 3; i++) {
                if (p.getInventory().countItem(items[i]) < cost[i]) {
                    p.displayClientMessage(Component.translatable("message.ironcolossi.station_missing", cost[i], new ItemStack(items[i]).getHoverName())
                            .withStyle(ChatFormatting.RED), true);
                    return;
                }
            }
            for (int i = 0; i < 3; i++) take(p, items[i], cost[i]);
        }
        ItemStack core = CustomCoreItem.make(ModItems.CUSTOM_CORE.get(), parts, extra, name);
        if (!p.getInventory().add(core)) p.drop(core, false);
        p.level().playSound(null, pos, ModSounds.MECH_POWER_UP.get(), SoundSource.BLOCKS, 1.5f, 1.1f);
        p.displayClientMessage(Component.translatable("message.ironcolossi.station_built").withStyle(ChatFormatting.AQUA), true);
    }

    private static void take(ServerPlayer p, Item item, int n) {
        for (int i = 0; i < p.getInventory().getContainerSize() && n > 0; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) { int k = Math.min(n, s.getCount()); s.shrink(k); n -= k; }
        }
    }
}
