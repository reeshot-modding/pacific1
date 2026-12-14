package com.ironcolossi.entity;

import com.ironcolossi.network.ModNetwork;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Gravemaw: hunched crystal-backed brute. Claws, bite, spinning tail sweep, acid barrage, roar and charge. */
public class GravemawEntity extends KaijuEntity {
    private static final DustParticleOptions ACID = new DustParticleOptions(new Vector3f(0.78f, 1f, 0.23f), 3f);
    private static final List<Attack> ATTACKS = List.of(
            new Attack("claw", 24, 40), new Attack("bite", 20, 70), new Attack("tail", 32, 120),
            new Attack("spit", 28, 140), new Attack("roar", 50, 600));

    private int chargeTicks, chargeCooldown = 200;
    private final Set<Integer> chargeHits = new HashSet<>();

    public GravemawEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1024).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 16).add(Attributes.ARMOR_TOUGHNESS, 10).add(Attributes.ATTACK_DAMAGE, 40)
                .add(Attributes.FOLLOW_RANGE, 160).add(ForgeMod.SWIM_SPEED.get(), 6.0);
    }

    @Override public String kaijuId() { return "gravemaw"; }
    @Override protected int impactTick(String n) { return switch (n) { case "claw" -> 12; case "bite" -> 10; case "tail" -> 14; case "spit" -> 15; case "roar" -> 20; default -> -1; }; }
    @Override protected float roarPitch() { return 0.9f; }
    @Override protected boolean isGrappleAttack(String n) { return n.equals("bite"); }
    @Override public Vec3 headPoint() { return local(0, 62, -32); }
    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.GREEN; }
    @Override protected List<Attack> attacks() { return ATTACKS; }

    @Override
    protected String chooseAttack(LivingEntity target, double edge) {
        if (ready("roar") && random.nextFloat() < 0.01f) return "roar";
        if (edge < 16) {
            if (ready("tail") && random.nextFloat() < 0.15f) return "tail";
            if (ready("bite") && random.nextFloat() < 0.35f) return "bite";
            if (ready("claw")) return "claw";
        } else if (edge < 110 && ready("spit") && random.nextFloat() < 0.03f) {
            return "spit";
        }
        return null;
    }

    @Override
    protected void onAttackStart(String name) {
        if (name.equals("roar")) roarSound(); else playAt(SoundEvents.RAVAGER_ATTACK, 6f, 0.4f);
    }

    @Override
    protected void attackTick(String name, int t, LivingEntity target) {
        ServerLevel sl = (ServerLevel) level();
        if (target != null && t < 12) turnToward(target.getX(), target.getZ(), 4f);
        switch (name) {
            case "claw" -> {
                if (t != 12) return;
                Vec3 c = local(-6, 32, -38);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 18, 32, 16), dmg(85), 2.5, 0.5);
                TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, c, 12, 8, 10, 4, 0);
                TitanUtil.particles(sl, ParticleTypes.CRIT, c, 60, 8, 12, 6, 0.6);
                playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 8f, 0.35f);
                ModNetwork.shake(sl, c, 0.8f, 100);
            }
            case "bite" -> {
                if (t != 10) return;
                Vec3 c = local(0, 52, -46);
                float dealt = TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 12, 16, 12), dmg(130), 1.5, 0.2);
                if (dealt > 0) heal(dealt * 0.1f);
                TitanUtil.particles(sl, ParticleTypes.DAMAGE_INDICATOR, c, 40, 4, 4, 4, 0.3);
                playAt(SoundEvents.EVOKER_FANGS_ATTACK, 8f, 0.4f);
                ModNetwork.shake(sl, c, 1.0f, 100);
            }
            case "tail" -> {
                if (t != 14) return;
                TitanUtil.shockwave(this, position(), 46, 40, dmg(70), 4.0, 0.8);
                for (int i = 0; i < 36; i++) {
                    double a = i / 36.0 * Math.PI * 2;
                    TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, position().add(Math.cos(a) * 40, 20, Math.sin(a) * 40), 1, 1, 1, 1, 0);
                }
                playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 9f, 0.3f);
                ModNetwork.shake(sl, position(), 1.0f, 120);
            }
            case "spit" -> {
                if (t != 15) return;
                Vec3 mouth = local(0, 54, -40);
                Vec3 aim = target != null ? target.getBoundingBox().getCenter() : local(0, 0, -80);
                Vec3 dir = aim.subtract(mouth);
                double flat = Math.hypot(dir.x, dir.z);
                for (int i = 0; i < 5; i++) {
                    Vec3 v = dir.normalize().scale(2.4).add(random.nextGaussian() * 0.25, flat * 0.0035 + random.nextGaussian() * 0.1, random.nextGaussian() * 0.25);
                    TitanProjectile.shoot(this, TitanProjectile.Kind.ACID, mouth, v);
                }
                TitanUtil.particles(sl, ACID, mouth, 60, 3, 3, 3, 0.2);
                playAt(SoundEvents.LLAMA_SPIT, 8f, 0.3f);
            }
            case "roar" -> { if (t == 20) roarWave(70); }
            default -> {}
        }
    }

    @Override
    protected boolean tickSpecial(LivingEntity target) {
        if (chargeCooldown > 0) chargeCooldown--;
        if (chargeTicks > 0) {
            chargeTicks--;
            if (target != null) turnToward(target.getX(), target.getZ(), 1.5f);
            walk(2.6f);
            if (tickCount % 3 == 0) {
                AABB box = TitanUtil.boxAt(local(0, 30, -16), 14, 32, 10);
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != this)) {
                    if (chargeHits.add(e.getId())) {
                        e.hurt(damageSources().mobAttack(this), dmg(60));
                        TitanUtil.push(e, position(), 4.0, 1.0);
                        ModNetwork.shake((ServerLevel) level(), e.position(), 1.2f, 120);
                    }
                }
            }
            if (chargeTicks <= 0) setMode(0);
            return true;
        }
        if (target != null && edgeDistance(target) > 55 && chargeCooldown <= 0 && random.nextFloat() < 0.02f) {
            chargeTicks = 60; chargeCooldown = 300; chargeHits.clear(); setMode(1); roarSound();
            return true;
        }
        return false;
    }

}
