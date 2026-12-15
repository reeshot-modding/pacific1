package com.ironcolossi.network;

import com.ironcolossi.client.ClientHooks;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.WeaponType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: open the cockpit menu (loadout + paint). Client -> server: apply the new loadout and paint. */
public class LoadoutPacket {
    private final int[] slots;
    private final String mechName;
    private final int livery;

    public LoadoutPacket(int[] slots, String mechName, int livery) { this.slots = slots; this.mechName = mechName; this.livery = livery; }

    public LoadoutPacket(FriendlyByteBuf buf) {
        slots = buf.readVarIntArray();
        mechName = buf.readUtf(64);
        livery = buf.readVarInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarIntArray(slots);
        buf.writeUtf(mechName, 64);
        buf.writeVarInt(livery);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null) {   // arrived on the client
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openLoadout(slots, mechName, livery));
            return;
        }
        MechEntity mech = player.getVehicle() instanceof MechEntity m && m.getControllingPassenger() == player ? m : null;
        if (mech == null || slots.length != MechEntity.SLOTS) return;
        WeaponType[] all = WeaponType.values();
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] >= 0 && slots[i] < all.length && mech.getWeapon(i).ordinal() != slots[i]) mech.setWeapon(i, all[slots[i]]);
        }
        if (livery >= 1000 && mech.isCustom()) {
            if (livery > 1000) mech.setPaintScheme(com.ironcolossi.entity.MechParts.scheme(mech.getExtra(), livery - 1001));
        } else if (livery >= 0) mech.setLivery(livery);
        player.displayClientMessage(Component.translatable("message.ironcolossi.loadout_saved").withStyle(ChatFormatting.AQUA), true);
    }
}
