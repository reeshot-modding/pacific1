package com.ironcolossi.entity;

import com.ironcolossi.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Shared maths and effects for the giant entities. */
public final class TitanUtil {
    /** Render scale: one model pixel = 17.5/16 blocks, so a 74 px model stands ~81 blocks tall. */
    public static final float SCALE = 17.5f;
    public static final double K = SCALE / 16.0;

    private TitanUtil() {}

    /**
     * Converts a point in model space (pixels, Blockbench axes: -Z is the front, -X is the entity's right)
     * into world coordinates, using the entity's body yaw.
     */
    public static Vec3 local(Entity e, double px, double py, double pz) {
        float yaw = (e instanceof LivingEntity le ? le.yBodyRot : e.getYRot()) * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);      // forward
        double rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);     // right
        double fwd = -pz * K, right = -px * K;
        return new Vec3(e.getX() + fx * fwd + rx * right, e.getY() + py * K, e.getZ() + fz * fwd + rz * right);
    }

    public static AABB boxAt(Vec3 c, double hx, double hy, double hz) {
        return new AABB(c.x - hx, c.y - hy, c.z - hz, c.x + hx, c.y + hy, c.z + hz);
    }

    public static boolean isTitan(Entity e) {
        return e instanceof MechEntity || e instanceof KaijuEntity;
    }

    /** True if this damage came from another titan (full damage) rather than a regular-sized attacker. */
    public static boolean isTitanDamage(DamageSource s) {
        return isTitan(s.getEntity()) || s.getDirectEntity() instanceof TitanProjectile;
    }

    public static boolean isFriendly(Entity attacker, Entity target) {
        boolean kaijuSide = (attacker instanceof KaijuEntity || attacker instanceof ParasiteEntity)
                && (target instanceof KaijuEntity || target instanceof ParasiteEntity);
        return kaijuSide || target == attacker || attacker.hasPassenger(target) || target.hasPassenger(attacker)
                || (attacker.getVehicle() != null && attacker.getVehicle() == target);
    }

    /** Damages and knocks back every living entity in the box. Returns the total damage dealt. */
    public static float hurtArea(LivingEntity attacker, AABB box, float damage, double knock, double lift) {
        float dealt = 0;
        List<LivingEntity> list = attacker.level().getEntitiesOfClass(LivingEntity.class, box,
                t -> t.isAlive() && !isFriendly(attacker, t));
        for (LivingEntity t : list) {
            if (t.hurt(attacker.damageSources().mobAttack(attacker), damage)) dealt += damage;
            push(t, attacker.position(), knock, lift);
        }
        hitCarcasses(attacker, box, damage);
        return dealt;
    }

    /** Mech blows that land on a kaiju carcass carve it (once per carcass per blow). Kaiju leave the dead alone. */
    public static void hitCarcasses(Entity attacker, AABB box, float damage) {
        if (attacker.level().isClientSide || attacker instanceof KaijuEntity) return;
        Map<KaijuCarcassEntity, AABB> hit = new LinkedHashMap<>();
        for (Entity e : attacker.level().getEntities((Entity) null, box, e -> e instanceof CarcassPart cp && cp.isActive())) {
            CarcassPart part = (CarcassPart) e;
            hit.putIfAbsent(part.getParent(), part.getBoundingBox());
        }
        Vec3 c = box.getCenter();
        hit.forEach((carcass, pb) -> carcass.harvest(attacker, damage, KaijuCarcassEntity.Harvest.MECH,
                new Vec3(Mth.clamp(c.x, pb.minX, pb.maxX), pb.maxY + 0.5, Mth.clamp(c.z, pb.minZ, pb.maxZ))));
    }

    /** Radial blast around a point: damage falls off with distance. */
    public static void shockwave(LivingEntity attacker, Vec3 c, double radius, double height, float damage, double knock, double lift) {
        if (radius >= 12 && attacker.level() instanceof ServerLevel sl && isTitan(attacker))     // slams and stomps dent the ground
            com.ironcolossi.world.Destruction.crater(sl, c.add(0, -1.5, 0), Math.min(7, radius * 0.18), attacker, 0.45f, false, false);
        AABB box = new AABB(c.x - radius, c.y - 4, c.z - radius, c.x + radius, c.y + height, c.z + radius);
        for (LivingEntity t : attacker.level().getEntitiesOfClass(LivingEntity.class, box,
                t -> t.isAlive() && !isFriendly(attacker, t))) {
            double d = Math.sqrt(t.distanceToSqr(c.x, t.getY(), c.z)) - t.getBbWidth() / 2;
            if (d > radius) continue;
            float f = (float) Mth.clamp(1.0 - d / radius, 0.25, 1.0);
            t.hurt(attacker.damageSources().mobAttack(attacker), damage * f);
            push(t, c, knock * f, lift * f);
        }
        hitCarcasses(attacker, box, damage * 0.6f);
    }

    public static void push(LivingEntity t, Vec3 from, double knock, double lift) {
        double resist = 1.0 - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (resist <= 0.01) return;
        Vec3 dir = new Vec3(t.getX() - from.x, 0, t.getZ() - from.z);
        if (dir.lengthSqr() < 1.0E-4) dir = new Vec3(0, 0, 1);
        dir = dir.normalize().scale(knock * resist);
        t.setDeltaMovement(t.getDeltaMovement().add(dir.x, lift * resist, dir.z));
        t.hurtMarked = true;
    }

    /** Sends particles to every player within range, bypassing the normal 32-block particle cull. */
    public static void particles(ServerLevel level, ParticleOptions p, Vec3 pos, int count, double dx, double dy, double dz, double speed) {
        for (ServerPlayer pl : level.players()) {
            if (pl.distanceToSqr(pos) < 300 * 300) {
                level.sendParticles(pl, p, true, pos.x, pos.y, pos.z, count, dx, dy, dz, speed);
            }
        }
    }

    // ------------------------------------------------------------------ terrain crushing
    public static void crush(Mob e, double dx, double dz) {
        if (!(e.level() instanceof ServerLevel sl)) return;
        if (!Config.TITANS_CRUSH_BLOCKS.get() || !sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        double len = Math.hypot(dx, dz);
        if (len < 0.03) return;
        double ux = dx / len * 3.0, uz = dz / len * 3.0;
        AABB bb = e.getBoundingBox();
        AABB ahead = bb.move(ux, 0, uz).expandTowards(ux, 0, uz);
        int minY = Mth.floor(bb.minY) + 1;
        int maxY = Math.min(Mth.floor(bb.minY) + 48, Mth.floor(bb.maxY));
        int broken = 0;
        Vec3 push = new Vec3(dx / len, 0, dz / len);
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(ahead.minX), minY, Mth.floor(ahead.minZ),
                Mth.floor(ahead.maxX), maxY, Mth.floor(ahead.maxZ))) {
            BlockState s = sl.getBlockState(p);
            if (s.isAir() || !canCrush(sl, p, s)) continue;
            com.ironcolossi.world.Destruction.crushed(sl, p.immutable(), s, push);
            if (++broken > 1500) break;
        }
        // whatever is left of a building we just walked through may come down
        if (broken > 0 && e.tickCount % 20 == 0)
            com.ironcolossi.world.Destruction.queueCollapse(sl, BlockPos.containing(bb.getCenter().x + ux * 2, bb.minY + 8, bb.getCenter().z + uz * 2), 12);
    }

    private static boolean canCrush(Level level, BlockPos p, BlockState s) {
        if (!s.getFluidState().isEmpty() || level.getBlockEntity(p) != null) return false;
        float h = s.getDestroySpeed(level, p);
        if (h < 0) return false;
        if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) return true;
        if (s.is(BlockTags.MINEABLE_WITH_AXE)) return h <= 2.5f;
        if (s.is(BlockTags.MINEABLE_WITH_SHOVEL) || s.is(BlockTags.MINEABLE_WITH_PICKAXE)) return false;
        return h <= 1.0f;
    }
}
