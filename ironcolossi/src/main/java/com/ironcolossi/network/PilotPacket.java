package com.ironcolossi.network;

import com.ironcolossi.entity.MechEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> server pilot actions: board, the per-tick aim / lock / boost / guard state, the cockpit menu, dodge,
 * the melee combo (left click), and grab / throw (middle click).
 */
public class PilotPacket {
    public static final int BOARD = 0, AIM = 1, COCKPIT = 2, DODGE = 3, MELEE = 4, GRAB = 5;
    public static final int FLAG_BOOST = 1, FLAG_BLOCK = 2;
    private final int action, lockId, flags;
    private final double x, y, z;

    public static PilotPacket board() { return new PilotPacket(BOARD, Vec3.ZERO, -1, 0); }
    public static PilotPacket cockpit() { return new PilotPacket(COCKPIT, Vec3.ZERO, -1, 0); }
    public static PilotPacket melee() { return new PilotPacket(MELEE, Vec3.ZERO, -1, 0); }
    public static PilotPacket grab() { return new PilotPacket(GRAB, Vec3.ZERO, -1, 0); }
    /** dir: 0 left, 1 right, 2 back, 3 forward. */
    public static PilotPacket dodge(int dir) { return new PilotPacket(DODGE, Vec3.ZERO, dir, 0); }
    public static PilotPacket aim(Vec3 at, int lockId, boolean boost, boolean block) {
        return new PilotPacket(AIM, at, lockId, (boost ? FLAG_BOOST : 0) | (block ? FLAG_BLOCK : 0));
    }

    private PilotPacket(int action, Vec3 at, int lockId, int flags) {
        this.action = action; this.x = at.x; this.y = at.y; this.z = at.z; this.lockId = lockId; this.flags = flags;
    }

    public PilotPacket(FriendlyByteBuf buf) {
        action = buf.readByte(); x = buf.readDouble(); y = buf.readDouble(); z = buf.readDouble();
        lockId = buf.readVarInt() - 1; flags = buf.readByte();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByte(action); buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z);
        buf.writeVarInt(lockId + 1); buf.writeByte(flags);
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
                        new LoadoutPacket(slots, piloted.getSpec().displayName(), piloted.isCustom() ? 1000 : piloted.getLivery()));
            }
            case DODGE -> { if (piloted != null) piloted.serverDodge(lockId); }
            case MELEE -> { if (piloted != null) piloted.serverMelee(); }
            case GRAB -> { if (piloted != null) piloted.serverGrab(); }
            case AIM -> {
                if (piloted != null) {
                    if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) piloted.setAim(new Vec3(x, y, z));
                    piloted.setLockId(lockId);
                    piloted.setBoosting((flags & FLAG_BOOST) != 0);
                    piloted.setGuard((flags & FLAG_BLOCK) != 0);
                }
            }
            default -> {}
        }
    }
}
