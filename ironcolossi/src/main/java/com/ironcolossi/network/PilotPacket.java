package com.ironcolossi.network;

import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.interior.Interiors;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Pilot controls that are not weapons: board, go inside, and the per-tick aim / lock / boost state. */
public class PilotPacket {
    public static final int BOARD = 0, AIM = 1, INTERIOR = 2;
    private final int action, lockId;
    private final boolean boost;
    private final double x, y, z;

    public static PilotPacket board() { return new PilotPacket(BOARD, Vec3.ZERO, -1, false); }
    public static PilotPacket interior() { return new PilotPacket(INTERIOR, Vec3.ZERO, -1, false); }
    public static PilotPacket aim(Vec3 at, int lockId, boolean boost) { return new PilotPacket(AIM, at, lockId, boost); }

    private PilotPacket(int action, Vec3 at, int lockId, boolean boost) {
        this.action = action; this.x = at.x; this.y = at.y; this.z = at.z; this.lockId = lockId; this.boost = boost;
    }

    public PilotPacket(FriendlyByteBuf buf) {
        action = buf.readByte(); x = buf.readDouble(); y = buf.readDouble(); z = buf.readDouble();
        lockId = buf.readVarInt() - 1; boost = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByte(action); buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z);
        buf.writeVarInt(lockId + 1); buf.writeBoolean(boost);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null) return;
        switch (action) {
            case BOARD -> {
                if (Interiors.inInterior(player)) { Interiors.pilotFromInterior(player); return; }
                if (player.getVehicle() != null) return;
                MechEntity mech = MechEntity.nearestEmpty(player, 48);
                if (mech != null) mech.board(player);
            }
            case INTERIOR -> {
                if (Interiors.inInterior(player)) { Interiors.exitOutside(player); return; }
                if (player.getVehicle() instanceof MechEntity) { Interiors.cockpitToInterior(player); return; }
                MechEntity mech = MechEntity.nearest(player, 48);
                if (mech != null) Interiors.enter(player, mech);
            }
            case AIM -> {
                if (player.getVehicle() instanceof MechEntity mech && mech.getControllingPassenger() == player) {
                    if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) mech.setAim(new Vec3(x, y, z));
                    mech.setLockId(lockId);
                    mech.setBoosting(boost);
                }
            }
            default -> {}
        }
    }
}
