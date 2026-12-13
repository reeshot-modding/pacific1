package com.ironcolossi.network;

import com.ironcolossi.entity.MechEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Either "board the nearest mech" or "this is where my crosshair points" (from the third-person camera). */
public class PilotPacket {
    private final boolean board;
    private final double x, y, z;

    public static PilotPacket board() { return new PilotPacket(true, Vec3.ZERO); }
    public static PilotPacket aim(Vec3 at) { return new PilotPacket(false, at); }

    private PilotPacket(boolean board, Vec3 at) { this.board = board; this.x = at.x; this.y = at.y; this.z = at.z; }

    public PilotPacket(FriendlyByteBuf buf) {
        board = buf.readBoolean(); x = buf.readDouble(); y = buf.readDouble(); z = buf.readDouble();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(board); buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null) return;
        if (board) {
            if (player.getVehicle() != null) return;
            MechEntity mech = MechEntity.nearestEmpty(player, 48);
            if (mech != null) mech.board(player);
        } else if (player.getVehicle() instanceof MechEntity mech && mech.getControllingPassenger() == player) {
            Vec3 at = new Vec3(x, y, z);
            if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) mech.setAim(at);
        }
    }
}
