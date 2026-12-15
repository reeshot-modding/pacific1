package com.ironcolossi.entity;

import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.registry.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import org.joml.Vector3f;

import java.util.List;

/**
 * Voltspine: a fast, sprawling storm lizard whose double row of conductor spines stores lightning. It bites, lashes
 * with its forked tail, pours a crackling arc of lightning from its jaws along a line, and discharges everything at
 * once in a blast that knocks nearby mechs' weapons offline.
 */
public class VoltspineEntity extends KaijuEntity {
    private static final DustParticleOptions SPARK = new DustParticleOptions(new Vector3f(0.4f, 0.85f, 1f), 3f);
    private static final List<Attack> ATTACKS = List.of(
            new Attack("bite", 22, 36), new Attack("whip", 30, 70), new Attack("arc", 48, 170),
            new Attack("discharge", 44, 300), new Attack("roar", 48, 600));
    private Vec3 arcFrom, arcDir;

    public VoltspineEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 16).add(Attributes.ARMOR_TOUGHNESS, 10).add(Attributes.ATTACK_DAMAGE, 34)
                .add(Attributes.FOLLOW_RANGE, 170).add(ForgeMod.SWIM_SPEED.get(), 5.0);
    }

    @Override public String kaijuId() { return "voltspine"; }
    @Override protected int impactTick(String n) {
        return switch (n) { case "bite" -> 11; case "whip" -> 15; case "arc" -> 18; case "discharge" -> 20; case "roar" -> 20; default -> -1; };
    }
    @Override protected int dodgeHint(String n) {
        return switch (n) { case "discharge" -> 2; case "bite" -> 3; default -> super.dodgeHint(n); };
    }
    @Override public Vec3 headPoint() { return local(0, 35, -62); }
    @Override protected Vector3f ichorColor() { return new Vector3f(0.4f, 0.85f, 1f); }
    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.BLUE; }
    @Override protected List<Attack> attacks() { return ATTACKS; }
    @Override protected double footX() { return 27; }
    @Override protected double stride() { return 18; }
    @Override protected double frontReach() { return 66; }

    @Override
    protected String chooseAttack(LivingEntity target, double edge) {
        if (ready("roar") && random.nextFloat() < 0.008f) return "roar";
        float behind = Math.abs(angleTo(target.getX(), target.getZ()));
        if (edge < 30 && behind > 100 && ready("whip")) return "whip";
        if (edge < 40 && ready("discharge") && random.nextFloat() < (isEnraged() ? 0.06f : 0.03f)) return "discharge";
        if (edge < 22) {
            if (ready("bite")) return "bite";
            if (ready("whip") && random.nextFloat() < 0.25f) return "whip";
        } else if (edge < 150 && ready("arc") && random.nextFloat() < 0.04f) return "arc";
        return null;
    }

    @Override
    protected boolean canStartAttack(LivingEntity target, String name) {
        return name.equals("whip") || name.equals("roar") || name.equals("discharge") || super.canStartAttack(target, name);
    }

    @Override
    protected void onAttackStart(String name) {
        switch (name) {
            case "roar" -> roarSound();
            case "arc", "discharge" -> playAt(ModSounds.EMP_CHARGE.get(), 9f, 0.6f);
            default -> {}
        }
    }

    @Override
    protected void attackTick(String name, int t, LivingEntity target) {
        ServerLevel sl = (ServerLevel) level();
        if (t % 3 == 0 && (name.equals("arc") || name.equals("discharge")))              // spines crackle while charging
            TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, local(0, 52, 0), 30, 6, 8, 22, 0.3);
        switch (name) {
            case "bite" -> {
                if (target != null && t < 9) turnToward(target.getX(), target.getZ(), 6f);
                if (t != 11) return;
                Vec3 c = local(0, 30, -66);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 12, 14, 14), dmg(80), 3.0, 0.4);
                TitanUtil.particles(sl, ParticleTypes.CRIT, c, 60, 6, 6, 6, 0.6);
                playAt(ModSounds.voice(kaijuId(), "snarl"), 8f, 1.1f);
                ModNetwork.shake(sl, c, 0.8f, 90);
            }
            case "whip" -> {
                if (t != 15) return;
                Vec3 c = local(0, 26, 80);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 40, 18, 32), dmg(85), 4.0, 0.6);
                TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, c, 20, 20, 6, 12, 0);
                TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, c, 80, 20, 6, 12, 0.4);
                playAt(ModSounds.ARC_CRACKLE.get(), 8f, 1.3f);
                ModNetwork.shake(sl, c, 1.0f, 120);
            }
            case "arc" -> {
                if (target != null && t < 16) turnToward(target.getX(), target.getZ(), 4f);
                if (t == 18) {
                    arcFrom = local(0, 30, -66);
                    Vec3 aim = target != null ? target.getBoundingBox().getCenter() : local(0, 20, -160);
                    arcDir = aim.subtract(arcFrom).normalize();
                    playAt(ModSounds.ARC_CRACKLE.get(), 12f, 0.9f);
                }
                if (arcDir == null || t < 18 || t > 38 || t % 2 != 0) return;
                double len = 150;
                for (double d = 4; d < len; d += 3) {                      // the beam: a jagged line of sparks
                    Vec3 p = arcFrom.add(arcDir.scale(d)).add(random.nextGaussian() * 1.2, random.nextGaussian() * 1.2, random.nextGaussian() * 1.2);
                    TitanUtil.particles(sl, SPARK, p, 2, 0.4, 0.4, 0.4, 0);
                    if (d % 12 < 3) TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, p, 6, 1, 1, 1, 0.4);
                }
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(arcFrom, arcFrom.add(arcDir.scale(len))).inflate(6),
                        e -> e != this && !(e instanceof KaijuEntity) && e.isAlive())) {
                    Vec3 c = e.getBoundingBox().getCenter();
                    double along = c.subtract(arcFrom).dot(arcDir);
                    Vec3 closest = arcFrom.add(arcDir.scale(Math.max(0, Math.min(len, along))));
                    double r = e.getBbWidth() / 2 + 4;
                    if (closest.distanceToSqr(c) > r * r) continue;
                    e.hurt(damageSources().mobAttack(this), dmg(e instanceof MechEntity ? 18 : 8));
                    if (t == 18 + 2 && e instanceof MechEntity) strike(sl, c);
                }
                if (t == 30) {                                              // a bolt from the sky where the arc ends
                    Vec3 end = arcFrom.add(arcDir.scale(len * 0.6));
                    strike(sl, new Vec3(end.x, sl.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) end.x, (int) end.z), end.z));
                }
            }
            case "discharge" -> {
                if (t != 20) return;
                Vec3 c = position().add(0, 20, 0);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(42, 30, 42),
                        e -> e != this && !(e instanceof KaijuEntity) && e.isAlive())) {
                    e.hurt(damageSources().mobAttack(this), dmg(e instanceof MechEntity ? 60 : 20));
                    if (e instanceof MechEntity m && m.getDodgeTime() <= 0) m.overload(isEnraged() ? 120 : 80);
                    else if (!(e instanceof MechEntity)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                }
                for (int i = 0; i < 6; i++) {
                    double a = i / 6.0 * Math.PI * 2 + random.nextDouble();
                    Vec3 p = position().add(Math.cos(a) * 30, 0, Math.sin(a) * 30);
                    strike(sl, new Vec3(p.x, sl.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) p.x, (int) p.z), p.z));
                }
                for (int i = 0; i < 120; i++) {
                    double a = i / 120.0 * Math.PI * 2;
                    for (ServerPlayer pl : sl.players())
                        if (pl.distanceToSqr(c) < 400 * 400)
                            sl.sendParticles(pl, ParticleTypes.ELECTRIC_SPARK, true, getX() + Math.cos(a) * 8, getY() + 6, getZ() + Math.sin(a) * 8,
                                    0, Math.cos(a) * 2.5, 0.05, Math.sin(a) * 2.5, 1.0);
                }
                TitanUtil.particles(sl, ParticleTypes.FLASH, c, 4, 6, 6, 6, 0);
                playAt(ModSounds.EMP_BLAST.get(), 12f, 0.7f);
                playAt(ModSounds.ARC_CRACKLE.get(), 12f, 0.8f);
                ModNetwork.shake(sl, c, 1.6f, 200);
            }
            case "roar" -> { if (t == 20) roarWave(80); }
        }
    }

    /** A visual lightning bolt (no fire, no damage of its own) with a thunderclap. */
    private void strike(ServerLevel sl, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt == null) return;
        bolt.moveTo(at.x, at.y, at.z);
        bolt.setVisualOnly(true);
        sl.addFreshEntity(bolt);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.ARC_CRACKLE.get(), SoundSource.HOSTILE, 10f, 0.7f + random.nextFloat() * 0.2f);
    }
}
