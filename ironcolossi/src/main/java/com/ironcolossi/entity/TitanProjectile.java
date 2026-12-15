package com.ironcolossi.entity;

import com.ironcolossi.Config;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** One entity class for every titan-scale projectile: plasma bolts, homing missiles and acid globs. */
public class TitanProjectile extends AbstractHurtingProjectile {
    public enum Kind { PLASMA, MISSILE, ACID, FLAK, BEAM, MAGMA, SHARD, WEB }

    public static final double MAGMA_GRAVITY = 0.05;
    public static final double SHARD_GRAVITY = 0.04;
    private static final DustParticleOptions SHARD_DUST = new DustParticleOptions(new Vector3f(0.24f, 1f, 0.88f), 2.5f);

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(TitanProjectile.class, EntityDataSerializers.INT);
    private static final DustParticleOptions PLASMA_DUST = new DustParticleOptions(new Vector3f(0.36f, 1f, 0.81f), 4f);
    private static final DustParticleOptions PLASMA_CORE = new DustParticleOptions(new Vector3f(0.9f, 1f, 0.98f), 2.5f);
    private static final DustParticleOptions ACID_DUST = new DustParticleOptions(new Vector3f(0.78f, 1f, 0.23f), 3.5f);
    private static final DustParticleOptions MISSILE_DUST = new DustParticleOptions(new Vector3f(1f, 0.55f, 0.15f), 1.5f);
    private static final DustParticleOptions BEAM_DUST = new DustParticleOptions(new Vector3f(0.82f, 0.55f, 1f), 3f);
    private static final DustParticleOptions MAGMA_DUST = new DustParticleOptions(new Vector3f(1f, 0.45f, 0.08f), 3.5f);

    private int life;
    private Entity homingEntity;
    private Vec3 homingPoint;

    public TitanProjectile(EntityType<? extends TitanProjectile> type, Level level) {
        super(type, level);
    }

    public static TitanProjectile shoot(LivingEntity owner, Kind kind, Vec3 from, Vec3 velocity) {
        TitanProjectile p = new TitanProjectile(ModEntities.TITAN_PROJECTILE.get(), owner.level());
        p.setOwner(owner);
        p.setKind(kind);
        p.setPos(from.x, from.y, from.z);
        p.xPower = p.yPower = p.zPower = 0;
        p.setDeltaMovement(velocity);
        owner.level().addFreshEntity(p);
        return p;
    }

    public TitanProjectile homeOn(Entity target, Vec3 point) {
        this.homingEntity = target;
        this.homingPoint = point;
        return this;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(KIND, 0);
    }

    public Kind getKind() { return Kind.values()[Math.floorMod(entityData.get(KIND), Kind.values().length)]; }
    public void setKind(Kind k) { entityData.set(KIND, k.ordinal()); }

    @Override
    public void tick() {
        if (!level().isClientSide) {
            int maxLife = getKind() == Kind.MISSILE || getKind() == Kind.MAGMA || getKind() == Kind.SHARD ? 160 : 100;
            if (++life > maxLife) { detonate(position()); discard(); return; }
            if (getKind() == Kind.MISSILE && life > 6) steer();
        } else {
            if (tickCount == 1 && getKind() != Kind.ACID && getKind() != Kind.WEB) {
                level().addAlwaysVisibleParticle(ParticleTypes.FLASH, getX(), getY(), getZ(), 0, 0, 0);
            }
            spawnTrail();
        }
        // arcing projectiles fall (both sides, so the client path matches the server)
        if (getKind() == Kind.ACID) setDeltaMovement(getDeltaMovement().add(0, -0.035, 0));
        if (getKind() == Kind.MAGMA) setDeltaMovement(getDeltaMovement().add(0, -MAGMA_GRAVITY, 0));
        if (getKind() == Kind.SHARD) setDeltaMovement(getDeltaMovement().add(0, -SHARD_GRAVITY, 0));
        super.tick();
    }

    private void steer() {
        Vec3 aim = null;
        if (homingEntity != null && homingEntity.isAlive()) aim = homingEntity.getBoundingBox().getCenter();
        else if (homingPoint != null) aim = homingPoint;
        if (aim == null) return;
        Vec3 v = getDeltaMovement();
        double speed = Math.min(Math.max(v.length(), 0.8) * 1.05, 2.8);
        Vec3 to = aim.subtract(position()).normalize();
        setDeltaMovement(v.normalize().scale(0.8).add(to.scale(0.2)).normalize().scale(speed));
    }

    private void spawnTrail() {
        Level l = level();
        Vec3 p = position();
        Vec3 back = getDeltaMovement().normalize().scale(-1.2);
        switch (getKind()) {
            case PLASMA -> {
                for (int i = 0; i < 10; i++)
                    l.addAlwaysVisibleParticle(PLASMA_DUST, p.x + rand(1.4), p.y + rand(1.4), p.z + rand(1.4), 0, 0, 0);
                for (int i = 0; i < 4; i++)
                    l.addAlwaysVisibleParticle(PLASMA_CORE, p.x + rand(0.5), p.y + rand(0.5), p.z + rand(0.5), 0, 0, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.END_ROD, p.x + back.x, p.y + back.y, p.z + back.z, rand(0.1), rand(0.1), rand(0.1));
            }
            case MISSILE -> {
                l.addAlwaysVisibleParticle(MISSILE_DUST, p.x, p.y, p.z, 0, 0, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.FLAME, p.x + back.x, p.y + back.y, p.z + back.z, rand(0.05), rand(0.05), rand(0.05));
                l.addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, p.x + back.x * 2, p.y + back.y * 2, p.z + back.z * 2, 0, 0.02, 0);
            }
            case WEB -> {
                for (int i = 0; i < 4; i++)
                    l.addAlwaysVisibleParticle(ParticleTypes.WHITE_ASH, p.x + rand(0.8), p.y + rand(0.8), p.z + rand(0.8), 0, 0, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.ITEM_SLIME, p.x, p.y, p.z, 0, 0, 0);
            }
            case SHARD -> {
                for (int i = 0; i < 4; i++)
                    l.addAlwaysVisibleParticle(SHARD_DUST, p.x + rand(0.8), p.y + rand(0.8), p.z + rand(0.8), 0, 0, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, 0, 0, 0);
            }
            case FLAK -> {
                l.addAlwaysVisibleParticle(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, 0, 0, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.SMOKE, p.x + back.x, p.y + back.y, p.z + back.z, 0, 0, 0);
            }
            case BEAM -> {
                for (int i = 0; i < 5; i++)
                    l.addAlwaysVisibleParticle(BEAM_DUST, p.x + rand(0.6), p.y + rand(0.6), p.z + rand(0.6), 0, 0, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, 0, 0, 0);
            }
            case MAGMA -> {
                for (int i = 0; i < 6; i++)
                    l.addAlwaysVisibleParticle(MAGMA_DUST, p.x + rand(1.0), p.y + rand(1.0), p.z + rand(1.0), 0, 0, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.LAVA, p.x, p.y, p.z, 0, 0, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, p.x + back.x, p.y + back.y, p.z + back.z, 0, 0.02, 0);
            }
            case ACID -> {
                for (int i = 0; i < 8; i++)
                    l.addAlwaysVisibleParticle(ACID_DUST, p.x + rand(1.2), p.y + rand(1.2), p.z + rand(1.2), 0, -0.05, 0);
                l.addAlwaysVisibleParticle(ParticleTypes.ITEM_SLIME, p.x, p.y, p.z, 0, 0, 0);
            }
        }
    }

    private double rand(double r) { return (random.nextDouble() - 0.5) * 2 * r; }

    @Override
    protected boolean canHitEntity(Entity e) {
        if (e instanceof TitanProjectile) return false;
        Entity owner = getOwner();
        if (owner != null && TitanUtil.isFriendly(owner, e)) return false;
        return super.canHitEntity(e);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            detonate(result.getLocation());
            discard();
        }
    }

    private void detonate(Vec3 at) {
        if (!(level() instanceof ServerLevel sl)) return;
        Entity owner = getOwner();
        LivingEntity livingOwner = owner instanceof LivingEntity le ? le : null;
        double multD = livingOwner instanceof KaijuEntity ? Config.MONSTER_DAMAGE_MULTIPLIER.get() : Config.MECH_DAMAGE_MULTIPLIER.get();
        float mult = (float) multD;
        switch (getKind()) {
            case PLASMA -> {
                sl.explode(this, at.x, at.y, at.z, 5f, Level.ExplosionInteraction.NONE);
                com.ironcolossi.world.Destruction.crater(sl, at, 5.5, owner, 0.5f, true, false);
                ring(sl, at, PLASMA_DUST, 9, 1.6);
                blast(at, 9, 70 * mult, livingOwner);
                TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, at, 3, 2, 2, 2, 0);
                TitanUtil.particles(sl, PLASMA_DUST, at, 120, 5, 5, 5, 0.2);
                TitanUtil.particles(sl, ParticleTypes.END_ROD, at, 80, 1, 1, 1, 0.6);
                sl.playSound(null, at.x, at.y, at.z, com.ironcolossi.registry.ModSounds.EXPLOSION.get(), SoundSource.HOSTILE, 9f, 0.85f);
                sl.playSound(null, at.x, at.y, at.z, com.ironcolossi.registry.ModSounds.PLASMA_FIRE.get(), SoundSource.HOSTILE, 5f, 0.6f);
                ModNetwork.shake(sl, at, 1.2f, 140);
            }
            case MISSILE -> {
                sl.explode(this, at.x, at.y, at.z, 3f, Level.ExplosionInteraction.NONE);
                com.ironcolossi.world.Destruction.crater(sl, at, 3.2, owner, 0.45f, true, true);
                ring(sl, at, ParticleTypes.CLOUD, 5, 0.9);
                blast(at, 5, 26 * mult, livingOwner);
                TitanUtil.particles(sl, ParticleTypes.EXPLOSION, at, 6, 2, 2, 2, 0);
                TitanUtil.particles(sl, ParticleTypes.FLAME, at, 30, 1.5, 1.5, 1.5, 0.15);
                sl.playSound(null, at.x, at.y, at.z, com.ironcolossi.registry.ModSounds.EXPLOSION.get(), SoundSource.HOSTILE, 6f, 1.15f + random.nextFloat() * 0.2f);
                ModNetwork.shake(sl, at, 0.4f, 80);
            }
            case WEB -> {
                blast(at, 6, 18 * mult, livingOwner);
                for (LivingEntity t : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(8))) {
                    if (livingOwner != null && TitanUtil.isFriendly(livingOwner, t)) continue;
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 3));
                }
                TitanUtil.particles(sl, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                        net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState()), at, 120, 5, 3, 5, 0.2);
                sl.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 6f, 0.5f);
            }
            case SHARD -> {
                sl.explode(this, at.x, at.y, at.z, 2.0f, Level.ExplosionInteraction.NONE);
                com.ironcolossi.world.Destruction.crater(sl, at, 2.2, owner, 0.4f, false, false);
                blast(at, 5, 34 * mult, livingOwner);
                TitanUtil.particles(sl, SHARD_DUST, at, 40, 2, 2, 2, 0.2);
                sl.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 5f, 0.6f);
            }
            case FLAK -> {
                sl.explode(this, at.x, at.y, at.z, 1.5f, Level.ExplosionInteraction.NONE);
                com.ironcolossi.world.Destruction.crater(sl, at, 1.6, owner, 0.35f, true, false);
                blast(at, 3.5, 14 * mult, livingOwner);
                TitanUtil.particles(sl, ParticleTypes.EXPLOSION, at, 2, 1, 1, 1, 0);
                sl.playSound(null, at.x, at.y, at.z, com.ironcolossi.registry.ModSounds.FLAK_FIRE.get(), SoundSource.HOSTILE, 4f, 1.2f + random.nextFloat() * 0.2f);
            }
            case BEAM -> {
                blast(at, 3, 24 * mult, livingOwner);
                TitanUtil.particles(sl, BEAM_DUST, at, 30, 1.5, 1.5, 1.5, 0.1);
                TitanUtil.particles(sl, ParticleTypes.END_ROD, at, 20, 0.5, 0.5, 0.5, 0.3);
                sl.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 4f, 0.6f);
            }
            case MAGMA -> {
                sl.explode(this, at.x, at.y, at.z, 3.5f, false, Level.ExplosionInteraction.NONE);
                com.ironcolossi.world.Destruction.crater(sl, at, 4.5, owner, 0.5f, true, true);
                ring(sl, at, MAGMA_DUST, 7, 1.2);
                blast(at, 6, 40 * mult, livingOwner);
                TitanUtil.particles(sl, ParticleTypes.LAVA, at, 40, 3, 2, 3, 0);
                TitanUtil.particles(sl, MAGMA_DUST, at, 60, 4, 3, 4, 0.1);
                sl.playSound(null, at.x, at.y, at.z, com.ironcolossi.registry.ModSounds.EXPLOSION.get(), SoundSource.HOSTILE, 7f, 1.0f);
                ModNetwork.shake(sl, at, 0.6f, 90);
            }
            case ACID -> {
                blast(at, 6, 32 * mult, livingOwner);
                AreaEffectCloud cloud = new AreaEffectCloud(sl, at.x, at.y, at.z);
                cloud.setRadius(7f);
                cloud.setDuration(140);
                cloud.setRadiusPerTick(-0.03f);
                cloud.setParticle(ACID_DUST);
                cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                cloud.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0));
                if (livingOwner != null) cloud.setOwner(livingOwner);
                sl.addFreshEntity(cloud);
                TitanUtil.particles(sl, ACID_DUST, at, 90, 4, 2, 4, 0.1);
                sl.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 6f, 0.4f);
                sl.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 5f, 0.6f);
            }
        }
    }

    /** An expanding ring of particles along the ground: the impact's shockwave. */
    private static void ring(ServerLevel sl, Vec3 at, ParticleOptions p, double r, double speed) {
        for (int i = 0; i < 40; i++) {
            double a = i / 40.0 * Math.PI * 2;
            for (net.minecraft.server.level.ServerPlayer pl : sl.players())
                if (pl.distanceToSqr(at) < 300 * 300)
                    sl.sendParticles(pl, p, true, at.x + Math.cos(a) * r * 0.2, at.y + 0.3, at.z + Math.sin(a) * r * 0.2, 0,
                            Math.cos(a) * speed, 0.02, Math.sin(a) * speed, 1.0);
        }
        TitanUtil.particles(sl, ParticleTypes.FLASH, at, 1, 0, 0, 0, 0);
    }

    private void blast(Vec3 at, double r, float dmg, LivingEntity owner) {
        DamageSource src = damageSources().mobProjectile(this, owner);
        if (owner instanceof MechEntity m) dmg *= m.rangedMultiplier();
        for (LivingEntity t : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r))) {
            if (owner != null && TitanUtil.isFriendly(owner, t)) continue;
            t.hurt(src, dmg);
        }
    }

    // keep velocity exact on the client (vanilla sends "power" here instead)
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        Entity owner = getOwner();
        return new ClientboundAddEntityPacket(this, owner == null ? 0 : owner.getId());
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        xPower = yPower = zPower = 0;
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    @Override protected float getInertia() { return 1.0f; }
    @Override protected boolean shouldBurn() { return false; }
    @Override protected ParticleOptions getTrailParticle() { return ParticleTypes.SMOKE; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isOnFire() { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Kind", entityData.get(KIND));
        tag.putInt("Life", life);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(KIND, tag.getInt("Kind"));
        life = tag.getInt("Life");
    }
}
