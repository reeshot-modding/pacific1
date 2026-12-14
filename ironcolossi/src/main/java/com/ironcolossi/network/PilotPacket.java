package com.ironcolossi.network;

import com.ironcolossi.entity.MechEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Pilot controls that are not weapons: board, go inside, and the per-tick aim / lock / boost state. */
/** Client -> server pilot actions: board, aim/lock/boost updates, open the cockpit menu, dodge. */
public class PilotPacket {
    public static final int BOARD = 0, AIM = 1, COCKPIT = 2, DODGE = 3;
    private final int action, lockId;
    private final boolean boost;
    private final double x, y, z;

    public static PilotPacket board() { return new PilotPacket(BOARD, Vec3.ZERO, -1, false); }
    public static PilotPacket cockpit() { return new PilotPacket(COCKPIT, Vec3.ZERO, -1, false); }
    /** dir: 0 left, 1 right, 2 back, 3 forward. */
    public static PilotPacket dodge(int dir) { return new PilotPacket(DODGE, Vec3.ZERO, dir, false); }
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
        MechEntity piloted = player.getVehicle() instanceof MechEntity m && m.getControllingPassenger() == player ? m : null;
        switch (action) {
            case BOARD -> {
                if (player.getVehicle() != null) return;
                MechEntity mech = MechEntity.nearestEmpty(player, 48);
                if (mech != null) mech.board(player);
            }
            case COCKPIT -> {
                if (piloted == null) return;
                int[] slots = new int[MechEntity.SLOTS];
                for (int i = 0; i < slots.length; i++) slots[i] = piloted.getWeapon(i).ordinal();
                ModNetwork.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                        new LoadoutPacket(slots, piloted.getSpec().displayName(), piloted.getLivery()));
            }
            case DODGE -> { if (piloted != null) piloted.serverDodge(lockId); }
            case AIM -> {
                if (piloted != null) {
                    if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) piloted.setAim(new Vec3(x, y, z));
                    piloted.setLockId(lockId);
                    piloted.setBoosting(boost);
                }
            }
            default -> {}
        }
    }
}
