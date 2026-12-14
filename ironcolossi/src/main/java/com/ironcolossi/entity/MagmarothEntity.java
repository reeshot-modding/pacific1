package com.ironcolossi.entity;

import com.ironcolossi.network.ModNetwork;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import org.joml.Vector3f;

import java.util.List;

/**
 * Magmaroth: a volcanic brute. Haymakers, a two-fisted overhead smash, a lava breath cone, an expanding ring of
 * fire, and an eruption from the volcano on its back that rains magma bombs around its target.
 */
public class MagmarothEntity extends KaijuEntity {
    private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(1f, 0.42f, 0.1f), 3f);
    private static final List<Attack> ATTACKS = List.of(
            new Attack("punch", 24, 35), new Attack("smash", 36, 120), new Attack("breath", 52, 160),
            new Attack("wave", 40, 180), new Attack("eruption", 48, 220), new Attack("roar", 50, 600));
    private Vec3 eruptTarget;

    public MagmarothEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1024).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 22).add(Attributes.ARMOR_TOUGHNESS, 14).add(Attributes.ATTACK_DAMAGE, 40)
                .add(Attributes.FOLLOW_RANGE, 160).add(ForgeMod.SWIM_SPEED.get(), 3.0);
    }

    @Override public String kaijuId() { return "magmaroth"; }
    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.RED; }
    @Override protected List<Attack> attacks() { return ATTACKS; }
    @Override protected double footX() { return 11; }
    @Override protected double stride() { return 22; }
    @Override public Vec3 headPoint() { return local(0, 69, -16); }
    @Override protected Vector3f ichorColor() { return new Vector3f(1f, 0.45f, 0.1f); }

    @Override
    protected String chooseAttack(LivingEntity target, double edge) {
        if (ready("roar") && random.nextFloat() < 0.008f) return "roar";
        if (edge < 18) {
            if (ready("wave") && random.nextFloat() < 0.15f) return "wave";
            if (ready("smash") && random.nextFloat() < 0.3f) return "smash";
            if (ready("punch")) return "punch";
        } else if (edge < 60 && ready("breath") && random.nextFloat() < 0.04f) {
            return "breath";
        } else if (edge < 150 && ready("eruption") && random.nextFloat() < 0.03f) {
            return "eruption";
        }
        return null;
    }

    @Override
    protected boolean canStartAttack(LivingEntity target, String name) {
        return name.equals("eruption") || name.equals("wave") || name.equals("roar") || super.canStartAttack(target, name);
    }

    @Override
    protected void onAttackStart(String name) {
        switch (name) {
            case "roar" -> roarSound();
            case "eruption" -> playAt(SoundEvents.LAVA_AMBIENT, 10f, 0.4f);
            case "breath" -> playAt(SoundEvents.BLAZE_AMBIENT, 9f, 0.4f);
            default -> playAt(SoundEvents.RAVAGER_ATTACK, 7f, 0.3f);
        }
    }

    @Override
    protected void attackTick(String name, int t, LivingEntity target) {
        ServerLevel sl = (ServerLevel) level();
        if (target != null && t < 10) turnToward(target.getX(), target.getZ(), 4f);
        switch (name) {
            case "punch" -> {
                if (t != 11) return;
                Vec3 c = local(-14, 40, -34);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 16, 30, 16), dmg(95), 3.5, 0.6);
                burn(c, 16, 6);
                TitanUtil.particles(sl, ParticleTypes.LAVA, c, 30, 6, 6, 6, 0);
                playAt(SoundEvents.ANVIL_LAND, 9f, 0.3f);
                ModNetwork.shake(sl, c, 1.0f, 110);
            }
            case "smash" -> {
                if (t != 17) return;
                Vec3 c = local(0, 0, -30);
                TitanUtil.shockwave(this, c, 36, 30, dmg(100), 3.0, 1.6);
                burn(c, 30, 8);
                for (int i = 0; i < 40; i++) {
                    double a = i / 40.0 * Math.PI * 2;
                    TitanUtil.particles(sl, ParticleTypes.FLAME, c.add(Math.cos(a) * 20, 1, Math.sin(a) * 20), 6, 2, 1, 2, 0.1);
                }
                TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, c, 3, 6, 0, 6, 0);
                level().playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 10f, 0.4f);
                ModNetwork.shake(sl, c, 1.8f, 180);
            }
            case "breath" -> {
                if (t < 14 || t > 44 || t % 2 != 0) return;
                Vec3 mouth = local(0, 62, -26);
                Vec3 aim = target != null ? target.getBoundingBox().getCenter() : local(0, 30, -60);
                Vec3 dir = aim.subtract(mouth).normalize();
                for (int k = 1; k <= 8; k++) {
                    Vec3 p = mouth.add(dir.scale(k * 8));
                    double r = 3 + k * 1.8;
                    for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(r), e -> e.isAlive() && !TitanUtil.isFriendly(this, e))) {
                        e.hurt(damageSources().mobAttack(this), dmg(8));
                        e.setSecondsOnFire(8);
                    }
                    TitanUtil.particles(sl, ParticleTypes.FLAME, p, 10, r * 0.4, r * 0.4, r * 0.4, 0.08);
                    TitanUtil.particles(sl, EMBER, p, 4, r * 0.4, r * 0.4, r * 0.4, 0.02);
                }
                if (t % 6 == 0) level().playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 6f, 0.4f);
            }
            case "wave" -> {
                if (t < 18 || t > 38 || t % 2 != 0) return;
                double r = (t - 16) * 3.2;
                Vec3 c = position();
                for (int i = 0; i < 48; i++) {
                    double a = i / 48.0 * Math.PI * 2;
                    TitanUtil.particles(sl, ParticleTypes.FLAME, c.add(Math.cos(a) * r, 1, Math.sin(a) * r), 3, 1, 1, 1, 0.05);
                    if (i % 4 == 0) TitanUtil.particles(sl, ParticleTypes.LAVA, c.add(Math.cos(a) * r, 1, Math.sin(a) * r), 1, 0.5, 0.5, 0.5, 0);
                }
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r + 4, 20, r + 4), e -> e.isAlive() && !TitanUtil.isFriendly(this, e))) {
                    double d = Math.hypot(e.getX() - c.x, e.getZ() - c.z);
                    if (Math.abs(d - r) < 5 && e.getY() < c.y + 20) {
                        e.hurt(damageSources().mobAttack(this), dmg(22));
                        e.setSecondsOnFire(6);
                        TitanUtil.push(e, c, 1.5, 0.6);
                    }
                }
                if (t == 18) ModNetwork.shake(sl, c, 1.4f, 160);
            }
            case "eruption" -> {
                if (t == 12) eruptTarget = target != null ? target.position() : local(0, 0, -90);
                Vec3 vent = local(0, 78, 10);
                if (t >= 14 && t <= 42) {
                    TitanUtil.particles(sl, ParticleTypes.LAVA, vent, 6, 2, 1, 2, 0);
                    TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, vent, 10, 2, 2, 2, 0.1);
                }
                if (t >= 16 && t <= 40 && t % 3 == 0 && eruptTarget != null) {
                    Vec3 to = eruptTarget.add(random.nextGaussian() * 18, 0, random.nextGaussian() * 18);
                    double dx = to.x - vent.x, dy = to.y - vent.y, dz = to.z - vent.z;
                    double ticks = Math.max(30, Math.hypot(dx, dz) / 1.5);
                    double g = TitanProjectile.MAGMA_GRAVITY;
                    TitanProjectile.shoot(this, TitanProjectile.Kind.MAGMA, vent, new Vec3(dx / ticks, (dy + 0.5 * g * ticks * ticks) / ticks, dz / ticks));
                    if (t % 6 == 0) level().playSound(null, vent.x, vent.y, vent.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 6f, 0.7f);
                }
                if (t == 16) ModNetwork.shake(sl, vent, 1.2f, 180);
            }
            case "roar" -> { if (t == 20) roarWave(70); }
            default -> {}
        }
    }

    private void burn(Vec3 c, double r, int seconds) {
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r), e -> e.isAlive() && !TitanUtil.isFriendly(this, e)))
            e.setSecondsOnFire(seconds);
    }

    @Override
    protected void clientTick(double moved) {
        super.clientTick(moved);
        if (isDeadOrDying()) return;
        if (tickCount % 3 == 0) {
            Vec3 v = local(random.nextInt(6) - 3, 78, 8 + random.nextInt(6));
            level().addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, v.x, v.y, v.z, 0, 0.15, 0);
        }
        if (tickCount % 5 == 0) {
            Vec3 p = local(random.nextInt(30) - 15, 10 + random.nextInt(60), random.nextInt(16) - 8);
            level().addAlwaysVisibleParticle(EMBER, p.x, p.y, p.z, 0, 0.05, 0);
        }
    }

    @Override public boolean fireImmune() { return true; }
    @Override public boolean isInvulnerableTo(DamageSource s) { return s.is(DamageTypes.LAVA) || s.is(DamageTypes.IN_FIRE) || s.is(DamageTypes.ON_FIRE) || super.isInvulnerableTo(s); }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.BLAZE_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override public float getVoicePitch() { return 0.3f; }
}
