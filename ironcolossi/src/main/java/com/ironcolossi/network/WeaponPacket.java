package com.ironcolossi.network;

import com.ironcolossi.entity.BastionWardenEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class WeaponPacket {
    private final int weapon;

    public WeaponPacket(int weapon) { this.weapon = weapon; }
    public WeaponPacket(FriendlyByteBuf buf) { this.weapon = buf.readVarInt(); }

    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(weapon); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        BastionWardenEntity.Weapon[] all = BastionWardenEntity.Weapon.values();
        if (player == null || weapon < 0 || weapon >= all.length) return;
        if (player.getVehicle() instanceof BastionWardenEntity mech && mech.getControllingPassenger() == player) {
            mech.tryFire(all[weapon], player);
        }
    }
}
