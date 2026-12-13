package com.ironcolossi.network;

import com.ironcolossi.entity.MechEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Pilot pressed a weapon key (slot 0-4). */
public class WeaponPacket {
    private final int slot;

    public WeaponPacket(int slot) { this.slot = slot; }
    public WeaponPacket(FriendlyByteBuf buf) { this.slot = buf.readVarInt(); }

    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(slot); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null) return;
        if (player.getVehicle() instanceof MechEntity mech && mech.getControllingPassenger() == player) {
            mech.tryFire(slot, player);
        }
    }
}
