package com.ironcolossi.entity;

import com.ironcolossi.network.ModNetwork;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Skyreaver: a storm-winged flyer. Circles its prey high up, then dives, blasts a wing gale,
 * breathes a lightning beam, rakes with its talons or shrieks.
 */
public class SkyreaverEntity extends KaijuEntity {
    private static final DustParticleOptions STORM = new DustParticleOptions(new Vector3f(0.37f, 0.84f, 1f), 3f);
    private static final List<Attack> ATTACKS = List.of(
            new Attack("dive", 60, 160), new Attack("gale", 32, 120), new Attack("breath", 48, 160),
            new Attack("rake", 24, 60), new Attack("roar", 40, 600));

    private double orbitAngle;
    private Vec3 breathTarget;
    private final Set<Integer> diveHits = new HashSet<>();

    public SkyreaverEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setMaxUpStep(2f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 12).add(Attributes.ARMOR_TOUGHNESS, 8).add(Attributes.ATTACK_DAMAGE, 40)
                .add(Attributes.FOLLOW_RANGE, 200).add(Attributes.FLYING_SPEED, 1.0);
    }

    @Override public String kaijuId() { return "skyreaver"; }
    @Override protected int impactTick(String n) { return switch (n) { case "dive" -> 28; case "gale" -> 16; case "breath" -> 14; case "rake" -> 12; case "roar" -> 16; default -> -1; }; }
    @Override protected float roarPitch() { return 1.3f; }
    @Override protected boolean flies() { return true; }
    @Override public Vec3 headPoint() { return local(0, 70, -38); }
    @Override protected Vector3f ichorColor() { return new Vector3f(0.37f, 0.84f, 1f); }
    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.PURPLE; }
    @Override protected List<Attack> attacks() { return ATTACKS; }
    @Override protected double arrivalHeight() { return 110; }

    // ------------------------------------------------------------------ flight
    @Override
    public void travel(Vec3 input) {
        if (isHeld()) { setDeltaMovement(Vec3.ZERO); return; }
        if (isNoGravity()) {
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.9));
        } else {
            setDeltaMovement(getDeltaMovement().add(0, -0.08, 0).scale(0.98));
            move(MoverType.SELF, getDeltaMovement());
        }
        calculateEntityAnimation(true);
    }

    private void flyTo(Vec3 p, double accel, double max) {
        Vec3 d = p.subtract(position());
        if (d.lengthSqr() < 1) return;
        Vec3 v = getDeltaMovement().add(d.normalize().scale(accel));
        if (v.length() > max) v = v.normalize().scale(max);
        setDeltaMovement(v);
    }

    private void faceDirection(Vec3 dir, float step) {
        if (dir.horizontalDistanceSqr() < 1.0E-4) return;
        float want = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90f;
        float yaw = Mth.approachDegrees(getYRot(), want, step);
        setYRot(yaw); yBodyRot = yaw; yHeadRot = yaw;
    }

    private double groundY(double x, double z) {
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    @Override
    protected void tickEmerge() {
        int t = getEmerging() - 1;
        setEmerging(t);
        double floor = groundY(getX(), getZ()) + 45;
        flyTo(new Vec3(getX(), Math.max(floor, getY() - 2), getZ()), 0.15, 1.6);
        if (t == 30) roarSound();
    }

    @Override
    protected void wander() {
        orbitAngle += 0.01;
        double r = 60;
        Vec3 home = new Vec3(getX() - Math.cos(orbitAngle - 0.01) * r, 0, getZ() - Math.sin(orbitAngle - 0.01) * r);
        Vec3 p = new Vec3(home.x + Math.cos(orbitAngle) * r, groundY(home.x, home.z) + 60, home.z + Math.sin(orbitAngle) * r);
        flyTo(p, 0.06, 0.9);
        faceDirection(getDeltaMovement(), 4f);
        setMode(0);
    }

    @Override
    protected void approach(LivingEntity target, double edge) {
        orbitAngle += 0.012;
        double r = 75;
        double alt = Math.max(target.getY() + target.getBbHeight() + 25, groundY(target.getX(), target.getZ()) + 55);
        Vec3 p = new Vec3(target.getX() + Math.cos(orbitAngle) * r, alt, target.getZ() + Math.sin(orbitAngle) * r);
        flyTo(p, 0.08, 1.2);
        faceDirection(target.position().subtract(position()), 5f);
        setMode(getDeltaMovement().length() > 0.5 ? 0 : 0);
    }

    @Override
    protected boolean canStartAttack(LivingEntity target, String name) { return true; }

    @Override
    protected String chooseAttack(LivingEntity target, double edge) {
        double dist = distanceTo(target);
        if (ready("roar") && random.nextFloat() < 0.006f) return "roar";
        if (dist < 45 && ready("rake")) return "rake";
        if (random.nextFloat() < 0.025f) {
            if (dist > 50 && ready("dive")) return "dive";
            if (ready("breath")) return "breath";
            if (ready("gale")) return "gale";
        }
        return null;
    }

    @Override
    protected void onAttackStart(String name) {
        diveHits.clear();
        switch (name) {
            case "roar" -> { roarSound(); playAt(SoundEvents.PHANTOM_SWOOP, 10f, 0.3f); }
            case "dive" -> playAt(SoundEvents.PHANTOM_SWOOP, 10f, 0.4f);
            case "breath" -> playAt(SoundEvents.BEACON_POWER_SELECT, 8f, 0.4f);
            default -> playAt(SoundEvents.ENDER_DRAGON_FLAP, 8f, 0.5f);
        }
    }

    @Override
    protected void onAttackEnd(String name) { setMode(0); }

    @Override
    protected void attackTick(String name, int t, LivingEntity target) {
        ServerLevel sl = (ServerLevel) level();
        Vec3 tp = target != null ? target.getBoundingBox().getCenter() : local(0, 0, -60);
        switch (name) {
            case "dive" -> {
                if (t < 15) {                                   // climb and line up
                    flyTo(new Vec3(tp.x, tp.y + 70, tp.z), 0.1, 1.0);
                    faceDirection(tp.subtract(position()), 6f);
                } else if (t < 45) {                            // dive
                    setMode(2);
                    flyTo(tp, 0.35, 2.8);
                    faceDirection(getDeltaMovement(), 8f);
                    AABB box = getBoundingBox().inflate(6);
                    for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != this && !(e instanceof KaijuEntity))) {
                        if (diveHits.add(e.getId())) {
                            e.hurt(damageSources().mobAttack(this), dmg(110));
                            TitanUtil.push(e, position(), 4.0, 1.5);
                            TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, e.position().add(0, 20, 0), 1, 0, 0, 0, 0);
                            ModNetwork.shake(sl, e.position(), 1.6f, 140);
                        }
                    }
                    TitanUtil.particles(sl, ParticleTypes.CLOUD, position().add(0, 30, 0), 6, 6, 6, 6, 0.05);
                } else {                                        // pull up
                    setMode(0);
                    flyTo(position().add(getDeltaMovement().normalize().scale(20)).add(0, 40, 0), 0.25, 1.6);
                }
            }
            case "gale" -> {
                setDeltaMovement(getDeltaMovement().scale(0.8));
                faceDirection(tp.subtract(position()), 6f);
                if (t != 16) return;
                Vec3 eye = local(0, 50, -20);
                Vec3 fwd = tp.subtract(eye).normalize();
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(90),
                        e -> e.isAlive() && e != this && !(e instanceof KaijuEntity))) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                    if (to.length() < 90 && to.normalize().dot(fwd) > 0.6) {
                        e.hurt(damageSources().mobAttack(this), dmg(45));
                        e.setDeltaMovement(e.getDeltaMovement().add(fwd.scale(5)).add(0, 1, 0));
                        e.hurtMarked = true;
                    }
                }
                for (int k = 1; k <= 8; k++) {
                    Vec3 p = eye.add(fwd.scale(k * 10));
                    TitanUtil.particles(sl, ParticleTypes.CLOUD, p, 30, k * 1.5, k * 1.5, k * 1.5, 0.3);
                    TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, p, 3, k, k, k, 0);
                }
                playAt(SoundEvents.ENDER_DRAGON_FLAP, 10f, 0.3f);
                ModNetwork.shake(sl, eye, 1.2f, 150);
            }
            case "breath" -> {
                setDeltaMovement(getDeltaMovement().scale(0.85));
                faceDirection(tp.subtract(position()), 4f);
                if (t == 12 || breathTarget == null) breathTarget = tp;
                breathTarget = breathTarget.add(tp.subtract(breathTarget).scale(0.08));   // sweep slowly toward the target
                if (t < 14 || t > 40) return;
                Vec3 mouth = local(0, 64, -50);
                Vec3 dir = breathTarget.subtract(mouth);
                double len = Math.min(dir.length(), 160);
                dir = dir.normalize();
                for (double d = 4; d < len; d += 4) {
                    Vec3 p = mouth.add(dir.scale(d));
                    if (t % 2 == 0) TitanUtil.particles(sl, STORM, p, 3, 0.6, 0.6, 0.6, 0.02);
                    if (t % 4 == 0) TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, p, 2, 0.5, 0.5, 0.5, 0.2);
                    if (t % 2 == 0) {
                        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(3),
                                e -> e.isAlive() && e != this && !(e instanceof KaijuEntity))) {
                            e.hurt(damageSources().mobAttack(this), dmg(7));
                        }
                    }
                }
                if (t % 8 == 0) {
                    Vec3 end = mouth.add(dir.scale(len));
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level());
                    if (bolt != null) {
                        bolt.moveTo(end.x, groundY(end.x, end.z), end.z);
                        bolt.setVisualOnly(true);
                        level().addFreshEntity(bolt);
                    }
                    ModNetwork.shake(sl, end, 0.8f, 120);
                }
                if (t % 6 == 0) level().playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 6f, 2f);
            }
            case "rake" -> {
                if (t < 12) { flyTo(tp.add(0, 25, 0), 0.25, 1.5); faceDirection(tp.subtract(position()), 8f); }
                if (t != 12) return;
                Vec3 c = local(0, 6, -6);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 16, 20, 16), dmg(90), 2.5, 0.4);
                TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, c, 10, 8, 6, 8, 0);
                playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 9f, 0.4f);
                ModNetwork.shake(sl, c, 0.9f, 100);
            }
            case "roar" -> {
                setDeltaMovement(getDeltaMovement().scale(0.8));
                if (t != 16) return;
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(100), e -> e.isAlive() && e != this)) {
                    if (e instanceof Player p) {
                        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0));
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                    }
                }
                TitanUtil.particles(sl, ParticleTypes.SONIC_BOOM, local(0, 64, -46), 8, 4, 4, 4, 0);
                ModNetwork.shake(sl, position(), 1.5f, 220);
            }
            default -> {}
        }
    }

    @Override
    protected void clientTick(double moved) {
        if (!isDeadOrDying() && tickCount % 18 == 0) {
            level().playLocalSound(getX(), getY() + 50, getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 6f, 0.5f, false);
        }
        if (getMode() == 2) {
            for (int i = 0; i < 4; i++)
                level().addAlwaysVisibleParticle(STORM, getX() + (random.nextDouble() - 0.5) * 20, getY() + 40 + random.nextDouble() * 20,
                        getZ() + (random.nextDouble() - 0.5) * 20, 0, 0, 0);
        }
    }

    @Override
    protected void tickDeath() {
        if (deathTime == 0) setNoGravity(false);
        super.tickDeath();
    }

    @Override public boolean onClimbable() { return false; }
    @Override public float getVoicePitch() { return 0.3f; }
}
