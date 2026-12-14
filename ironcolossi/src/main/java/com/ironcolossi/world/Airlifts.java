package com.ironcolossi.world;

import com.ironcolossi.entity.AirliftEntity;
import com.ironcolossi.entity.MechEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Airlift requests waiting to launch: first the mech has to be found (its chunk is loaded for a moment if needed),
 * then the formation's starting point is loaded, then the formation takes off.
 */
public final class Airlifts {
    private static final class Request {
        final UUID player, mech;
        final ResourceKey<Level> dim;
        final BlockPos lastKnown;
        final Vec3 target;
        final long deadline;
        Vec3 start;
        boolean pickup;
        double groundY, cruiseY;

        Request(UUID player, UUID mech, ResourceKey<Level> dim, BlockPos lastKnown, Vec3 target, long deadline) {
            this.player = player; this.mech = mech; this.dim = dim; this.lastKnown = lastKnown; this.target = target; this.deadline = deadline;
        }
    }

    private static final List<Request> REQUESTS = new ArrayList<>();
    private static final int PICKUP_RANGE = 220, CARRY_IN_DISTANCE = 190, PICKUP_START = 110;

    private Airlifts() {}

    /** Ask for an airlift of a directory mech to {@code target}. Returns false (with a message) if it can't happen. */
    public static boolean request(ServerPlayer player, MechDirectory.Entry entry, Vec3 target) {
        ServerLevel level = player.serverLevel();
        if (entry.dim != level.dimension()) {
            player.displayClientMessage(Component.translatable("message.ironcolossi.beacon_other_dimension", entry.displayName()), true);
            return false;
        }
        if (level.dimensionType().hasCeiling()) {
            player.displayClientMessage(Component.translatable("message.ironcolossi.beacon_ceiling"), true);
            return false;
        }
        for (Request r : REQUESTS) {
            if (r.mech.equals(entry.id)) {
                player.displayClientMessage(Component.translatable("message.ironcolossi.beacon_in_transit", entry.displayName()), true);
                return false;
            }
        }
        if (level.getEntity(entry.id) instanceof MechEntity m && m.isCarried()) {
            player.displayClientMessage(Component.translatable("message.ironcolossi.beacon_in_transit", entry.displayName()), true);
            return false;
        }
        REQUESTS.add(new Request(player.getUUID(), entry.id, entry.dim, entry.pos, target, level.getGameTime() + 300));
        player.displayClientMessage(Component.translatable("message.ironcolossi.beacon_requested", entry.displayName()), true);
        return true;
    }

    public static void tick(MinecraftServer server) {
        for (Iterator<Request> it = REQUESTS.iterator(); it.hasNext(); ) {
            Request r = it.next();
            ServerLevel level = server.getLevel(r.dim);
            ServerPlayer player = server.getPlayerList().getPlayer(r.player);
            if (level == null) { it.remove(); continue; }
            if (step(level, r, player)) it.remove();
        }
    }

    /** One tick of a request; returns true when it is finished (launched or failed). */
    private static boolean step(ServerLevel level, Request r, ServerPlayer player) {
        long now = level.getGameTime();
        MechEntity mech = level.getEntity(r.mech) instanceof MechEntity m && m.isAlive() ? m : null;
        if (mech == null) {
            if (now > r.deadline) {
                MechDirectory.Entry e = MechDirectory.get(level.getServer()).get(r.mech);
                tell(player, Component.translatable("message.ironcolossi.beacon_unreachable", e == null ? Component.literal("?") : e.displayName()));
                MechDirectory.get(level.getServer()).remove(r.mech);
                return true;
            }
            if (now % 20 == 0) {                                   // wake the mech's chunk so it loads
                ChunkPos cp = new ChunkPos(r.lastKnown);
                level.getChunkSource().addRegionTicket(AirliftEntity.TICKET, cp, 2, cp);
            }
            return false;
        }
        if (r.start == null) {
            if (mech.isVehicle()) {
                tell(player, Component.translatable("message.ironcolossi.beacon_piloted", mech.getDisplayName()));
                return true;
            }
            if (mech.isCarried()) {
                tell(player, Component.translatable("message.ironcolossi.beacon_in_transit", mech.getDisplayName()));
                return true;
            }
            double dist = Math.hypot(mech.getX() - r.target.x, mech.getZ() - r.target.z);
            if (dist < 30) {
                tell(player, Component.translatable("message.ironcolossi.beacon_already_here", mech.getDisplayName()));
                return true;
            }
            r.groundY = landingHeight(level, r.target);
            double top = Math.max(r.groundY, mech.getY());
            Vec3 from = new Vec3(mech.getX() - r.target.x, 0, mech.getZ() - r.target.z);
            Vec3 dir = from.lengthSqr() < 1 ? new Vec3(1, 0, 0) : from.normalize();
            for (int i = 1; i <= 8; i++) {                         // clear any loaded hills between the mech and the landing zone
                Vec3 s = r.target.add(dir.scale(Math.min(dist, CARRY_IN_DISTANCE) * i / 8));
                BlockPos bp = BlockPos.containing(s);
                if (level.hasChunkAt(bp)) top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bp.getX(), bp.getZ()));
            }
            r.cruiseY = top + mech.getBbHeight() + AirliftEntity.GAP + 30;
            r.pickup = dist <= PICKUP_RANGE && level.isPositionEntityTicking(mech.blockPosition());
            r.start = r.pickup
                    ? new Vec3(mech.getX(), r.cruiseY, mech.getZ()).add(dir.scale(PICKUP_START))
                    : new Vec3(r.target.x, r.cruiseY, r.target.z).add(dir.scale(CARRY_IN_DISTANCE));
        }
        BlockPos sp = BlockPos.containing(r.start);
        ChunkPos cp = new ChunkPos(sp);
        level.getChunkSource().addRegionTicket(AirliftEntity.TICKET, cp, 3, cp);
        if (!level.isPositionEntityTicking(sp)) {
            if (now > r.deadline + 200) {
                tell(player, Component.translatable("message.ironcolossi.beacon_unreachable", mech.getDisplayName()));
                return true;
            }
            return false;
        }
        AirliftEntity.launch(level, mech, r.start, r.target, r.groundY, r.cruiseY, r.pickup, player);
        int eta = (int) ((r.pickup ? Math.hypot(mech.getX() - r.start.x, mech.getZ() - r.start.z) + Math.hypot(mech.getX() - r.target.x, mech.getZ() - r.target.z) + 60
                : CARRY_IN_DISTANCE + 40) / 1.3 / 20 + 8);
        tell(player, Component.translatable(r.pickup ? "message.ironcolossi.beacon_pickup" : "message.ironcolossi.beacon_inbound",
                mech.getDisplayName(), eta));
        return true;
    }

    /** The highest ground in the mech's footprint around the landing zone, so it never lands inside a hill. */
    public static double landingHeight(ServerLevel level, Vec3 target) {
        int best = level.getMinBuildHeight();
        for (int dx = -8; dx <= 8; dx += 4) {
            for (int dz = -8; dz <= 8; dz += 4) {
                int x = Mth.floor(target.x) + dx, z = Mth.floor(target.z) + dz;
                best = Math.max(best, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
            }
        }
        return best;
    }

    private static void tell(ServerPlayer p, Component c) {
        if (p != null) p.displayClientMessage(c, true);
    }
}
