package com.ironcolossi.entity;

import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import org.joml.Vector3f;

import java.util.List;

/**
 * Broodmother: a six-legged brood horror on towering legs. Snaps with pincers, spits webbing that cripples mechs,
 * pounces, and releases swarms of Parasites from her glowing egg sac.
 */
public class BroodmotherEntity extends KaijuEntity {
    private static final DustParticleOptions SPORE = new DustParticleOptions(new Vector3f(1f, 0.35f, 0.82f), 2.5f);
    private static final List<Attack> ATTACKS = List.of(
            new Attack("pincer", 24, 35), new Attack("web", 28, 120), new Attack("brood", 40, 260),
            new Attack("leap", 48, 200), new Attack("roar", 44, 600));
    private Vec3 leapTarget;

    public BroodmotherEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 880).add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 14).add(Attributes.ARMOR_TOUGHNESS, 8).add(Attributes.ATTACK_DAMAGE, 40)
                .add(Attributes.FOLLOW_RANGE, 160).add(ForgeMod.SWIM_SPEED.get(), 3.0);
    }

    @Override public String kaijuId() { return "broodmother"; }
    @Override protected int impactTick(String n) { return switch (n) { case "pincer" -> 12; case "web" -> 12; case "leap" -> 18; case "roar" -> 18; default -> -1; }; }
    @Override protected float roarPitch() { return 1.45f; }
    @Override protected boolean isGrappleAttack(String n) { return n.equals("pincer"); }
    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.PINK; }
    @Override protected List<Attack> attacks() { return ATTACKS; }
    @Override protected double footX() { return 36; }
    @Override protected double stride() { return 14; }
    @Override public Vec3 headPoint() { return local(0, 38, -24); }
    @Override protected Vector3f ichorColor() { return new Vector3f(1f, 0.35f, 0.82f); }

    @Override
    protected String chooseAttack(LivingEntity target, double edge) {
        if (ready("roar") && random.nextFloat() < 0.008f) return "roar";
        long brood = level().getEntitiesOfClass(ParasiteEntity.class, getBoundingBox().inflate(120)).size();
        if (ready("brood") && brood < 16 && random.nextFloat() < 0.02f) return "brood";
        if (edge < 18 && ready("pincer")) return "pincer";
        if (edge > 30 && edge < 90 && ready("leap") && random.nextFloat() < 0.02f) return "leap";
        if (edge < 120 && ready("web") && random.nextFloat() < 0.03f) return "web";
        return null;
    }

    @Override
    protected boolean canStartAttack(LivingEntity target, String name) {
        return name.equals("brood") || name.equals("roar") || super.canStartAttack(target, name);
    }

    @Override
    protected void onAttackStart(String name) {
        switch (name) {
            case "roar" -> roarSound();
            case "brood" -> playAt(SoundEvents.SLIME_SQUISH, 9f, 0.3f);
            default -> playAt(SoundEvents.SPIDER_AMBIENT, 9f, 0.3f);
        }
    }

    @Override
    protected void attackTick(String name, int t, LivingEntity target) {
        ServerLevel sl = (ServerLevel) level();
        if (target != null && t < 10 && !name.equals("leap")) turnToward(target.getX(), target.getZ(), 5f);
        switch (name) {
            case "pincer" -> {
                if (t != 12 && t != 13) return;
                Vec3 c = local(t == 12 ? 12 : -12, 40, -46);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 12, 18, 12), dmg(60), 2.5, 0.4);
                TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, c, 6, 4, 4, 4, 0);
                playAt(SoundEvents.SPIDER_HURT, 8f, 0.3f);
                ModNetwork.shake(sl, c, 0.8f, 100);
            }
            case "web" -> {
                if (t != 12) return;
                Vec3 mouth = local(0, 34, -40);
                Vec3 aim = target != null ? target.getBoundingBox().getCenter() : local(0, 20, -80);
                for (int i = 0; i < 3; i++) {
                    Vec3 dir = aim.subtract(mouth).normalize().add(random.nextGaussian() * 0.05, 0.03, random.nextGaussian() * 0.05);
                    TitanProjectile.shoot(this, TitanProjectile.Kind.WEB, mouth, dir.scale(2.8));
                }
                playAt(SoundEvents.LLAMA_SPIT, 8f, 0.3f);
            }
            case "brood" -> {
                if (t < 12 || t > 32 || t % 4 != 0) return;
                Vec3 sac = local(0, 30, 40);
                for (int i = 0; i < 2; i++) {
                    ParasiteEntity p = ModEntities.PARASITE.get().create(level());
                    if (p == null) continue;
                    p.moveTo(sac.x + random.nextGaussian() * 3, sac.y, sac.z + random.nextGaussian() * 3, random.nextFloat() * 360, 0);
                    p.setDeltaMovement(random.nextGaussian() * 0.4, 0.5, random.nextGaussian() * 0.4);
                    if (getTarget() != null) p.setTarget(getTarget() instanceof MechEntity m && m.getControllingPassenger() != null ? m.getControllingPassenger() : getTarget());
                    level().addFreshEntity(p);
                }
                TitanUtil.particles(sl, SPORE, sac, 40, 4, 4, 4, 0.1);
                TitanUtil.particles(sl, ParticleTypes.ITEM_SLIME, sac, 20, 3, 3, 3, 0.1);
            }
            case "leap" -> {
                if (t == 10) {
                    leapTarget = target != null ? target.position() : local(0, 0, -60);
                    Vec3 d = leapTarget.subtract(position());
                    Vec3 flat = new Vec3(d.x, 0, d.z);
                    double dist = Math.min(flat.length(), 90);
                    setDeltaMovement(flat.normalize().scale(dist / 22.0).add(0, 2.2, 0));
                    hasImpulse = true;
                    playAt(SoundEvents.SPIDER_STEP, 10f, 0.4f);
                }
                if (t > 16 && onGround() && leapTarget != null) {
                    TitanUtil.shockwave(this, position(), 32, 20, dmg(85), 2.5, 1.2);
                    TitanUtil.particles(sl, ParticleTypes.EXPLOSION, position(), 10, 10, 1, 10, 0);
                    TitanUtil.particles(sl, ParticleTypes.CLOUD, position(), 80, 14, 1, 14, 0.2);
                    level().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 8f, 0.6f);
                    ModNetwork.shake(sl, position(), 1.6f, 160);
                    leapTarget = null;
                }
            }
            case "roar" -> { if (t == 18) roarWave(70); }
            default -> {}
        }
    }

    @Override
    protected void clientTick(double moved) {
        super.clientTick(moved);
        if (!isDeadOrDying() && tickCount % 6 == 0) {
            Vec3 p = local(random.nextInt(28) - 14, 32 + random.nextInt(24), 14 + random.nextInt(28));
            level().addAlwaysVisibleParticle(SPORE, p.x, p.y, p.z, 0, -0.02, 0);
        }
    }

    @Override public float getVoicePitch() { return 0.25f; }
}
