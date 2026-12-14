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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Tidewrath: a colossal sea serpent that rears up behind a glowing hood. Lunging strikes, water geysers under its
 * prey, a whirling tail coil, and a blinding hood pulse. Fast in water.
 */
public class TidewrathEntity extends KaijuEntity {
    private static final DustParticleOptions LURE = new DustParticleOptions(new Vector3f(0.26f, 0.96f, 1f), 3f);
    private static final List<Attack> ATTACKS = List.of(
            new Attack("strike", 24, 45), new Attack("geyser", 40, 170), new Attack("coil", 36, 110),
            new Attack("pulse", 44, 200), new Attack("roar", 48, 600));
    private final List<Vec3> geysers = new ArrayList<>();

    public TidewrathEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 960).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 14).add(Attributes.ARMOR_TOUGHNESS, 10).add(Attributes.ATTACK_DAMAGE, 40)
                .add(Attributes.FOLLOW_RANGE, 160).add(ForgeMod.SWIM_SPEED.get(), 12.0);
    }

    @Override public String kaijuId() { return "tidewrath"; }
    @Override protected int impactTick(String n) { return switch (n) { case "strike" -> 12; case "geyser" -> 28; case "coil" -> 18; case "pulse" -> 10; case "roar" -> 20; default -> -1; }; }
    @Override protected float roarPitch() { return 1.1f; }
    @Override protected boolean isGrappleAttack(String n) { return n.equals("coil"); }
    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.BLUE; }
    @Override protected List<Attack> attacks() { return ATTACKS; }
    @Override protected double footX() { return 0; }
    @Override protected double stride() { return 30; }
    @Override public Vec3 headPoint() { return local(0, 66, -24); }
    @Override protected Vector3f ichorColor() { return new Vector3f(0.26f, 0.96f, 1f); }

    @Override
    protected String chooseAttack(LivingEntity target, double edge) {
        if (ready("roar") && random.nextFloat() < 0.008f) return "roar";
        if (edge < 30) {
            if (ready("coil") && random.nextFloat() < 0.2f) return "coil";
            if (ready("strike")) return "strike";
        }
        if (edge < 140) {
            if (ready("geyser") && random.nextFloat() < 0.03f) return "geyser";
            if (ready("pulse") && edge < 80 && random.nextFloat() < 0.02f) return "pulse";
        }
        return null;
    }

    @Override
    protected boolean canStartAttack(LivingEntity target, String name) {
        return name.equals("coil") || name.equals("roar") || name.equals("geyser") || super.canStartAttack(target, name);
    }

    @Override
    protected void onAttackStart(String name) {
        switch (name) {
            case "roar" -> roarSound();
            case "geyser", "pulse" -> playAt(SoundEvents.ELDER_GUARDIAN_CURSE, 8f, 0.5f);
            default -> playAt(SoundEvents.ELDER_GUARDIAN_AMBIENT, 8f, 0.4f);
        }
    }

    @Override
    protected void attackTick(String name, int t, LivingEntity target) {
        ServerLevel sl = (ServerLevel) level();
        switch (name) {
            case "strike" -> {
                if (target != null && t < 10) turnToward(target.getX(), target.getZ(), 5f);
                if (t != 12) return;
                Vec3 c = local(0, 50, -48);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 14, 22, 16), dmg(110), 3.0, 0.6);
                TitanUtil.particles(sl, ParticleTypes.DAMAGE_INDICATOR, c, 40, 4, 4, 4, 0.3);
                playAt(SoundEvents.EVOKER_FANGS_ATTACK, 9f, 0.35f);
                ModNetwork.shake(sl, c, 1.0f, 110);
            }
            case "geyser" -> {
                if (t == 10) {
                    geysers.clear();
                    Vec3 base = target != null ? target.position() : local(0, 0, -80);
                    geysers.add(ground(base));
                    for (int i = 0; i < 4; i++) geysers.add(ground(base.add(random.nextGaussian() * 18, 0, random.nextGaussian() * 18)));
                }
                if (t > 10 && t < 28 && t % 2 == 0)
                    for (Vec3 p : geysers) TitanUtil.particles(sl, ParticleTypes.BUBBLE_COLUMN_UP, p.add(0, 0.5, 0), 20, 5, 0.2, 5, 0.1);
                if (t == 28) {
                    for (Vec3 p : geysers) {
                        TitanUtil.shockwave(this, p, 8, 40, dmg(80), 0.5, 3.0);
                        for (int y = 0; y < 40; y += 2) {
                            TitanUtil.particles(sl, ParticleTypes.SPLASH, p.add(0, y, 0), 25, 2, 1, 2, 0.4);
                            TitanUtil.particles(sl, ParticleTypes.CLOUD, p.add(0, y, 0), 3, 2, 1, 2, 0.05);
                        }
                        level().playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 8f, 0.5f);
                        ModNetwork.shake(sl, p, 1.0f, 100);
                    }
                }
            }
            case "coil" -> {
                if (t != 18) return;
                TitanUtil.shockwave(this, position(), 50, 30, dmg(75), 4.5, 0.6);
                for (int i = 0; i < 40; i++) {
                    double a = i / 40.0 * Math.PI * 2;
                    TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, position().add(Math.cos(a) * 44, 8, Math.sin(a) * 44), 1, 1, 1, 1, 0);
                    TitanUtil.particles(sl, ParticleTypes.SPLASH, position().add(Math.cos(a) * 40, 2, Math.sin(a) * 40), 6, 2, 1, 2, 0.2);
                }
                playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 9f, 0.3f);
                ModNetwork.shake(sl, position(), 1.2f, 140);
            }
            case "pulse" -> {
                if (t < 10 || t > 38 || t % 4 != 0) return;
                Vec3 hood = local(0, 62, -14);
                Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(80), e -> e.isAlive() && !TitanUtil.isFriendly(this, e))) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(hood);
                    if (to.length() < 80 && to.normalize().dot(fwd) > 0.3) {
                        e.hurt(damageSources().mobAttack(this), dmg(9));
                        if (e instanceof Player p) {
                            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
                        }
                    }
                }
                for (int k = 1; k <= 6; k++) TitanUtil.particles(sl, LURE, hood.add(fwd.scale(k * 12)), 20, k * 2, k * 2, k * 2, 0.05);
                TitanUtil.particles(sl, ParticleTypes.SONIC_BOOM, hood.add(fwd.scale(8)), 1, 0, 0, 0, 0);
                level().playSound(null, hood.x, hood.y, hood.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 6f, 1.4f);
            }
            case "roar" -> { if (t == 20) roarWave(80); }
            default -> {}
        }
    }

    private Vec3 ground(Vec3 p) {
        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(p.x), (int) Math.floor(p.z));
        return new Vec3(p.x, y, p.z);
    }

    @Override
    protected void clientTick(double moved) {
        super.clientTick(moved);
        if (tickCount % 4 == 0 && !isDeadOrDying()) {
            Vec3 p = local(random.nextInt(30) - 15, 50 + random.nextInt(20), -11);
            level().addAlwaysVisibleParticle(LURE, p.x, p.y, p.z, 0, 0.02, 0);
        }
    }

    @Override public float getVoicePitch() { return 0.4f; }
}
