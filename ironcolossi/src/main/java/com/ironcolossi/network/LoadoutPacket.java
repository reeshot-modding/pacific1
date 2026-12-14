package com.ironcolossi.network;

import com.ironcolossi.client.ClientHooks;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.WeaponType;
import com.ironcolossi.interior.Interiors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: open the loadout screen. Client -> server: apply a new loadout. */
public class LoadoutPacket {
    private final int[] slots;
    private final String mechName;

    public LoadoutPacket(int[] slots, String mechName) { this.slots = slots; this.mechName = mechName; }

    public LoadoutPacket(FriendlyByteBuf buf) {
        slots = buf.readVarIntArray();
        mechName = buf.readUtf(64);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarIntArray(slots);
        buf.writeUtf(mechName, 64);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null) {   // arrived on the client
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openLoadout(slots, mechName));
            return;
        }
        MechEntity mech = Interiors.mechFor(player);
        if (mech == null || slots.length != MechEntity.SLOTS) return;
        WeaponType[] all = WeaponType.values();
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] >= 0 && slots[i] < all.length && mech.getWeapon(i).ordinal() != slots[i]) mech.setWeapon(i, all[slots[i]]);
        }
        player.displayClientMessage(Component.translatable("message.ironcolossi.loadout_saved").withStyle(ChatFormatting.AQUA), true);
    }
}
