package com.ironcolossi.world;

import com.ironcolossi.Config;
import com.ironcolossi.entity.DebrisEntity;
import com.ironcolossi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Procedural destruction for titan fights.
 * <ul>
 *   <li>{@link #crater}: an irregular bowl blasted out of the ground. Some of the broken blocks fly out as tumbling
 *       debris, the rim gets scorched (and set alight by fire weapons).</li>
 *   <li>{@link #crushed}: blocks a titan walks through get knocked forward as debris.</li>
 *   <li>Collapse: after damage, nearby blocks that are no longer connected to the ground come down
 *       (a building whose walls were knocked out falls in), checked a little at a time.</li>
 * </ul>
 * All of it follows the "crushBlocks" config and the mobGriefing gamerule.
 */
public final class Destruction {
    private record Job(ResourceKey<Level> dim, BlockPos center, int radius) {}

    private static final ArrayDeque<Job> COLLAPSE = new ArrayDeque<>();
    private static final int SUPPORT_LIMIT = 700;

    private Destruction() {}

    public static boolean allowed(ServerLevel sl) {
        return Config.TITANS_CRUSH_BLOCKS.get() && sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private static int debrisCount(ServerLevel sl, Vec3 near) {
        return sl.getEntities(ModEntities.DEBRIS.get(), new AABB(near, near).inflate(96), e -> true).size();
    }

    public static boolean breakable(Level level, BlockPos p, BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || level.getBlockEntity(p) != null) return false;
        float h = s.getDestroySpeed(level, p);
        return h >= 0 && h < 30 && s.getBlock().getExplosionResistance() < 600;
    }

    private static double noise(int x, int y, int z, int seed) {
        long h = x * 73856093L ^ y * 19349663L ^ z * 83492791L ^ seed * 2654435761L;
        h ^= h >>> 13; h *= 0x5bd1e995L; h ^= h >>> 15;
        return (h & 0xFFFF) / 65535.0;
    }

    /**
     * Blast an irregular crater. radius in blocks; debris: fraction of broken blocks thrown as flying debris;
     * scorch: blacken the rim; fire: set the rim alight.
     */
    public static void crater(ServerLevel sl, Vec3 c, double radius, @Nullable Entity source, float debris, boolean scorch, boolean fire) {
        if (!allowed(sl) || radius < 0.8) return;
        radius *= Config.CRATER_SCALE.get();
        RandomSource rnd = sl.getRandom();
        int seed = rnd.nextInt(1 << 20);
        int r = Mth.ceil(radius * 1.35) + 1;
        BlockPos cp = BlockPos.containing(c);
        int budget = Config.DEBRIS.get() ? Math.max(0, Config.MAX_DEBRIS.get() - debrisCount(sl, c)) : 0;
        List<BlockPos> rim = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(cp.offset(-r, -r, -r), cp.offset(r, r, r))) {
            double dx = p.getX() + 0.5 - c.x, dy = (p.getY() + 0.5 - c.y) * 1.35, dz = p.getZ() + 0.5 - c.z;
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double rr = radius * (0.72 + 0.56 * noise(p.getX() >> 1, p.getY() >> 1, p.getZ() >> 1, seed));
            if (d > rr + 1.3) continue;
            BlockState s = sl.getBlockState(p);
            if (!breakable(sl, p, s)) continue;
            if (d > rr) { rim.add(p.immutable()); continue; }
            sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            if (budget > 0 && rnd.nextFloat() < debris && !s.is(BlockTags.LEAVES)) {
                Vec3 out = new Vec3(dx, Math.abs(dy) + radius * 0.6, dz).normalize();
                double speed = 0.5 + rnd.nextDouble() * 1.0 + radius * 0.04;
                DebrisEntity.launch(sl, p, s, out.scale(speed).add(rnd.nextGaussian() * 0.15, 0.2, rnd.nextGaussian() * 0.15), 0.18f);
                budget--;
            } else if (rnd.nextInt(5) == 0) {
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.15);
            }
        }
        for (BlockPos p : rim) {                                   // scorched, sometimes burning rim
            if (!sl.getBlockState(p.above()).isAir()) continue;
            if (scorch && rnd.nextFloat() < 0.45f) {
                BlockState s = sl.getBlockState(p);
                BlockState burnt = s.is(BlockTags.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(BlockTags.SAND) ? Blocks.COARSE_DIRT.defaultBlockState()
                        : s.is(BlockTags.BASE_STONE_OVERWORLD) ? (rnd.nextBoolean() ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState() : null;
                if (burnt != null) sl.setBlock(p, burnt, 3);
            }
            if (fire && rnd.nextFloat() < 0.15f && BaseFireBlock.canBePlacedAt(sl, p.above(), Direction.UP))
                sl.setBlock(p.above(), BaseFireBlock.getState(sl, p.above()), 11);
        }
        queueCollapse(sl, cp, r + 5);
    }

    /** A titan smashed through this block: knock it forward as debris (or just break it). */
    public static void crushed(ServerLevel sl, BlockPos p, BlockState s, Vec3 push) {
        sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        RandomSource rnd = sl.getRandom();
        if (Config.DEBRIS.get() && rnd.nextFloat() < 0.18f && !s.is(BlockTags.LEAVES) && debrisCount(sl, Vec3.atCenterOf(p)) < Config.MAX_DEBRIS.get()) {
            DebrisEntity.launch(sl, p, s, push.scale(0.6 + rnd.nextDouble() * 0.6).add(rnd.nextGaussian() * 0.2, 0.35 + rnd.nextDouble() * 0.4, rnd.nextGaussian() * 0.2), 0.35f);
        } else if (rnd.nextInt(6) == 0) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.15);
        }
    }

    public static void queueCollapse(ServerLevel sl, BlockPos center, int radius) {
        if (!Config.COLLAPSE.get() || COLLAPSE.size() > 64) return;
        for (Job j : COLLAPSE) if (j.dim() == sl.dimension() && j.center().distSqr(center) < 36) return;   // already queued nearby
        COLLAPSE.add(new Job(sl.dimension(), center.immutable(), Math.min(radius, 14)));
    }

    public static void tick(MinecraftServer server) {
        for (int i = 0; i < 2 && !COLLAPSE.isEmpty(); i++) {
            Job j = COLLAPSE.poll();
            ServerLevel sl = server.getLevel(j.dim());
            if (sl != null && allowed(sl)) collapse(sl, j.center(), j.radius());
        }
    }

    private static boolean solid(ServerLevel sl, BlockPos p) {
        BlockState s = sl.getBlockState(p);
        return !s.isAir() && s.getFluidState().isEmpty() && (s.is(BlockTags.LEAVES) || !s.getCollisionShape(sl, p).isEmpty());
    }

    /** Find chunks of blocks around the damage that no longer connect to the ground, and drop them. */
    private static void collapse(ServerLevel sl, BlockPos c, int r) {
        int minY = c.getY() - r, maxY = c.getY() + r + 24;
        Set<BlockPos> supported = new HashSet<>();
        List<BlockPos> falling = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r + 24, r))) {
            if (supported.contains(q) || !solid(sl, q)) continue;
            BlockPos start = q.immutable();
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> open = new ArrayDeque<>();
            open.add(start); seen.add(start);
            boolean grounded = false;
            while (!open.isEmpty()) {
                BlockPos p = open.poll();
                if (p.getY() <= minY || p.getY() >= maxY || Math.abs(p.getX() - c.getX()) > r + 2 || Math.abs(p.getZ() - c.getZ()) > r + 2
                        || supported.contains(p) || seen.size() > SUPPORT_LIMIT || !sl.isLoaded(p)) { grounded = true; break; }
                for (Direction d : Direction.values()) {
                    BlockPos n = p.relative(d);
                    if (!seen.contains(n) && solid(sl, n)) { seen.add(n); open.add(n); }
                }
            }
            if (grounded) supported.addAll(seen);
            else falling.addAll(seen);
            if (falling.size() > 600) break;
        }
        if (falling.isEmpty()) return;
        if (falling.size() > 60) {                                            // a real collapse: rumble, rubble and glass
            BlockPos mid = falling.get(falling.size() / 2);
            sl.playSound(null, mid, com.ironcolossi.registry.ModSounds.BUILDING_COLLAPSE.get(), net.minecraft.sounds.SoundSource.BLOCKS,
                    Math.min(14f, 4f + falling.size() / 60f), 0.9f + sl.getRandom().nextFloat() * 0.2f);
            com.ironcolossi.network.ModNetwork.shake(sl, Vec3.atCenterOf(mid), Math.min(1.5f, falling.size() / 300f), 160);
        }
        RandomSource rnd = sl.getRandom();
        falling.sort((a, b) -> Integer.compare(a.getY(), b.getY()));          // bottom first, so the pile stacks up
        int budget = Config.DEBRIS.get() ? Math.max(0, Config.MAX_DEBRIS.get() - debrisCount(sl, Vec3.atCenterOf(c))) : 0;
        for (BlockPos p : falling) {
            BlockState s = sl.getBlockState(p);
            sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            if (budget-- > 0) DebrisEntity.launch(sl, p, s, new Vec3(rnd.nextGaussian() * 0.08, -0.05, rnd.nextGaussian() * 0.08), 0.6f);
            else if (rnd.nextInt(3) == 0)
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.1);
        }
    }
}
