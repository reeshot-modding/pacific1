package com.ironcolossi.interior;

import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.MechSpec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Moving players between the world, a mech's cockpit and its pocket-dimension interior. */
public final class Interiors {
    public static final TicketType<ChunkPos> MECH_TICKET = TicketType.create("ironcolossi_mech", Comparator.comparingLong(ChunkPos::toLong), 120);

    private record PendingMount(UUID mech, int ticksLeft) {}
    private static final Map<UUID, PendingMount> PENDING = new HashMap<>();

    private Interiors() {}

    public static boolean inInterior(Entity e) {
        return e.level().dimension().equals(MechInteriors.DIMENSION);
    }

    /** Walk into the mech: teleport to its interior, building it the first time. */
    public static void enter(ServerPlayer player, MechEntity mech) {
        MinecraftServer server = player.getServer();
        ServerLevel interior = server.getLevel(MechInteriors.DIMENSION);
        if (interior == null) {
            player.displayClientMessage(Component.translatable("message.ironcolossi.no_interior").withStyle(ChatFormatting.RED), true);
            return;
        }
        int id = mech.ensureInterior();
        MechInteriors data = MechInteriors.get(server);
        data.update(id, mech);
        MechInteriors.Entry e = data.get(id);
        if (!e.built) {
            InteriorBuilder.build(interior, MechInteriors.origin(id), mech.getSpec());
            data.markBuilt(id);
        }
        if (player.isPassenger()) player.stopRiding();
        BlockPos o = MechInteriors.origin(id);
        player.teleportTo(interior, o.getX() + 0.5, o.getY() + 1, o.getZ() + 3.5, 0f, 0f);
        interior.playSound(null, o.getX(), o.getY() + 1, o.getZ() + 2, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1f, 0.6f);
        player.displayClientMessage(Component.translatable("message.ironcolossi.entered", mech.getSpec().displayName()).withStyle(ChatFormatting.AQUA), true);
    }

    public static MechInteriors.Entry entryFor(ServerPlayer player) {
        if (!inInterior(player)) return null;
        return MechInteriors.get(player.getServer()).get(MechInteriors.cellOf(player.getX()));
    }

    /** The mech whose interior the player is standing in, if it is loaded. */
    public static MechEntity mechFor(ServerPlayer player) {
        MechInteriors.Entry e = entryFor(player);
        if (e == null || e.mech == null) return null;
        ServerLevel lvl = player.getServer().getLevel(e.dim);
        if (lvl == null) return null;
        return lvl.getEntity(e.mech) instanceof MechEntity m ? m : null;
    }

    /** Leave through the hatch: back to the ground in front of the mech. */
    public static void exitOutside(ServerPlayer player) {
        MechInteriors.Entry e = entryFor(player);
        MinecraftServer server = player.getServer();
        MechEntity mech = mechFor(player);
        if (mech != null) {
            Vec3 p = mech.groundInFront();
            player.teleportTo((ServerLevel) mech.level(), p.x, p.y + 0.5, p.z, mech.getYRot() + 180, 0);
        } else if (e != null && server.getLevel(e.dim) != null) {
            ServerLevel lvl = server.getLevel(e.dim);
            int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, e.pos.getX() + 20, e.pos.getZ());
            player.teleportTo(lvl, e.pos.getX() + 20.5, y + 0.5, e.pos.getZ() + 0.5, 0, 0);
        } else {
            ServerLevel ow = server.overworld();
            BlockPos s = ow.getSharedSpawnPos();
            player.teleportTo(ow, s.getX() + 0.5, s.getY() + 1, s.getZ() + 0.5, 0, 0);
        }
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
    }

    /** Sit in the pilot seat: jump to the mech's cockpit in the world and take the controls. */
    public static void pilotFromInterior(ServerPlayer player) {
        MechInteriors.Entry e = entryFor(player);
        if (e == null || e.mech == null) return;
        ServerLevel lvl = player.getServer().getLevel(e.dim);
        if (lvl == null) return;
        MechEntity mech = lvl.getEntity(e.mech) instanceof MechEntity m ? m : null;
        if (mech != null && mech.isVehicle()) {
            player.displayClientMessage(Component.translatable("message.ironcolossi.seat_taken").withStyle(ChatFormatting.RED), true);
            return;
        }
        Vec3 c = mech != null ? mech.cockpit() : Vec3.atCenterOf(e.pos).add(0, 72, 0);
        lvl.getChunkSource().addRegionTicket(MECH_TICKET, new ChunkPos(BlockPos.containing(c)), 3, new ChunkPos(BlockPos.containing(c)));
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false));
        player.teleportTo(lvl, c.x, c.y - 1.6, c.z, mech != null ? mech.getYRot() : 0, 0);
        PENDING.put(player.getUUID(), new PendingMount(e.mech, 100));
    }

    /** From the cockpit (Interior key): climb down into the interior. */
    public static void cockpitToInterior(ServerPlayer player) {
        if (player.getVehicle() instanceof MechEntity mech) enter(player, mech);
    }

    /** The mech was destroyed: everyone inside is thrown out next to the wreck. */
    public static void evict(MinecraftServer server, int id, ServerLevel where, Vec3 pos) {
        ServerLevel interior = server.getLevel(MechInteriors.DIMENSION);
        if (interior == null) return;
        for (ServerPlayer p : interior.players().toArray(new ServerPlayer[0])) {
            if (MechInteriors.cellOf(p.getX()) == id) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false));
                p.teleportTo(where, pos.x, pos.y + 1, pos.z, 0, 0);
                p.displayClientMessage(Component.translatable("message.ironcolossi.ejected").withStyle(ChatFormatting.RED), false);
            }
        }
    }

    /** Called every server tick. */
    public static void tick(MinecraftServer server) {
        // finish cockpit transfers once the mech entity is loaded next to the player
        Iterator<Map.Entry<UUID, PendingMount>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PendingMount> en = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            PendingMount pm = en.getValue();
            if (p == null || pm.ticksLeft() <= 0) { it.remove(); continue; }
            Entity e = p.serverLevel().getEntity(pm.mech());
            if (e instanceof MechEntity mech && mech.isAlive()) {
                if (!mech.isVehicle()) mech.board(p);
                it.remove();
            } else {
                en.setValue(new PendingMount(pm.mech(), pm.ticksLeft() - 1));
            }
        }
        // keep mechs loaded while somebody is inside them
        if (server.getTickCount() % 20 != 0) return;
        ServerLevel interior = server.getLevel(MechInteriors.DIMENSION);
        if (interior == null) return;
        MechInteriors data = MechInteriors.get(server);
        for (ServerPlayer p : interior.players()) {
            MechInteriors.Entry e = data.get(MechInteriors.cellOf(p.getX()));
            if (e == null || e.pos == null) continue;
            ServerLevel lvl = server.getLevel(e.dim);
            if (lvl == null) continue;
            ChunkPos cp = new ChunkPos(e.pos);
            lvl.getChunkSource().addRegionTicket(MECH_TICKET, cp, 3, cp);
        }
    }

    public static Level levelOf(MinecraftServer server, MechInteriors.Entry e) {
        return e == null ? null : server.getLevel(e.dim);
    }

    public static String specName(MechInteriors.Entry e) {
        if (e == null) return "?";
        for (MechSpec s : MechSpec.ALL) if (s.id().equals(e.spec)) return s.displayName();
        return e.spec;
    }
}
