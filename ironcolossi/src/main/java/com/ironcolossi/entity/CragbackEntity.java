package com.ironcolossi.entity;

import com.ironcolossi.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Cragback: a quadruped with a crystal-studded rock shell. Gores with its tusks, swings a club tail,
 * rears up and slams, makes crystal spikes erupt under its prey, launches crystal shards and bulldozes.
 */
public class CragbackEntity extends KaijuEntity {
    private static final DustParticleOptions CRYSTAL = new DustParticleOptions(new Vector3f(0.24f, 1f, 0.88f), 3f);
    private static final List<Attack> ATTACKS = List.of(
            new Attack("gore", 24, 40), new Attack("tail", 32, 80), new Attack("slam", 40, 160),
            new Attack("eruption", 40, 180), new Attack("volley", 32, 140), new Attack("roar", 48, 600));

    private final List<Vec3> eruptions = new ArrayList<>();
    private int chargeTicks, chargeCooldown = 240;
    private final Set<Integer> chargeHits = new HashSet<>();

    public CragbackEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1024).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 26).add(Attributes.ARMOR_TOUGHNESS, 16).add(Attributes.ATTACK_DAMAGE, 40)
                .add(Attributes.FOLLOW_RANGE, 160).add(ForgeMod.SWIM_SPEED.get(), 4.0);
    }

    @Override public String kaijuId() { return "cragback"; }
    @Override public Vec3 headPoint() { return local(0, 34, -50); }
    @Override protected Vector3f ichorColor() { return new Vector3f(0.24f, 1f, 0.88f); }
    @Override protected BossEvent.BossBarColor barColor() { return BossEvent.BossBarColor.BLUE; }
    @Override protected List<Attack> attacks() { return ATTACKS; }
    @Override protected double footX() { return 17; }
    @Override protected double stride() { return 16; }

    @Override
    protected String chooseAttack(LivingEntity target, double edge) {
        if (ready("roar") && random.nextFloat() < 0.008f) return "roar";
        float behind = Math.abs(angleTo(target.getX(), target.getZ()));
        if (edge < 26 && behind > 100 && ready("tail")) return "tail";
        if (edge < 20) {
            if (ready("slam") && random.nextFloat() < 0.2f) return "slam";
            if (ready("gore")) return "gore";
            if (ready("tail") && random.nextFloat() < 0.2f) return "tail";
        } else if (edge < 130) {
            if (ready("eruption") && random.nextFloat() < 0.03f) return "eruption";
            if (ready("volley") && random.nextFloat() < 0.03f) return "volley";
        }
        return null;
    }

    @Override
    protected boolean canStartAttack(LivingEntity target, String name) {
        return name.equals("tail") || name.equals("roar") || name.equals("eruption") || super.canStartAttack(target, name);
    }

    @Override
    protected void onAttackStart(String name) {
        switch (name) {
            case "roar" -> roarSound();
            case "eruption", "volley" -> playAt(SoundEvents.AMETHYST_BLOCK_RESONATE, 8f, 0.4f);
            default -> playAt(SoundEvents.RAVAGER_ATTACK, 6f, 0.35f);
        }
    }

    @Override
    protected void attackTick(String name, int t, LivingEntity target) {
        ServerLevel sl = (ServerLevel) level();
        switch (name) {
            case "gore" -> {
                if (target != null && t < 10) turnToward(target.getX(), target.getZ(), 4f);
                if (t != 12) return;
                Vec3 c = local(0, 28, -66);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 15, 18, 14), dmg(100), 4.0, 0.8);
                TitanUtil.particles(sl, ParticleTypes.CRIT, c, 80, 8, 8, 8, 0.6);
                playAt(SoundEvents.ANVIL_LAND, 8f, 0.3f);
                ModNetwork.shake(sl, c, 1.0f, 100);
            }
            case "tail" -> {
                if (t != 16) return;
                Vec3 c = local(0, 30, 62);
                TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 42, 22, 30), dmg(90), 4.0, 0.6);
                TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, c, 20, 20, 6, 12, 0);
                playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 9f, 0.3f);
                ModNetwork.shake(sl, c, 1.0f, 120);
            }
            case "slam" -> {
                if (t != 23) return;
                Vec3 c = local(0, 0, -34);
                TitanUtil.shockwave(this, c, 42, 30, dmg(85), 3.0, 1.5);
                ring(sl, c, 42);
                TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, c, 3, 6, 0, 6, 0);
                level().playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 10f, 0.4f);
                ModNetwork.shake(sl, c, 2.0f, 200);
            }
            case "eruption" -> {
                if (t == 10) {
                    eruptions.clear();
                    Vec3 base = target != null ? target.position() : local(0, 0, -80);
                    eruptions.add(ground(base));
                    for (int i = 0; i < 3; i++)
                        eruptions.add(ground(base.add(random.nextGaussian() * 14, 0, random.nextGaussian() * 14)));
                }
                if (t > 10 && t < 30 && t % 2 == 0) {      // telegraph: glowing circles on the ground
                    for (Vec3 p : eruptions) {
                        for (int i = 0; i < 16; i++) {
                            double a = i / 16.0 * Math.PI * 2;
                            TitanUtil.particles(sl, CRYSTAL, p.add(Math.cos(a) * 8, 0.5, Math.sin(a) * 8), 1, 0, 0, 0, 0);
                        }
                    }
                }
                if (t == 30) {
                    for (Vec3 p : eruptions) {
                        TitanUtil.shockwave(this, p, 9, 30, dmg(95), 1.0, 2.2);
                        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState());
                        for (int y = 0; y < 30; y += 3) TitanUtil.particles(sl, CRYSTAL, p.add(0, y, 0), 12, 2, 1, 2, 0.1);
                        TitanUtil.particles(sl, dust, p.add(0, 2, 0), 120, 4, 6, 4, 0.4);
                        TitanUtil.particles(sl, ParticleTypes.END_ROD, p.add(0, 6, 0), 60, 2, 8, 2, 0.3);
                        level().playSound(null, p.x, p.y, p.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 8f, 0.5f);
                        level().playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 6f, 0.8f);
                        ModNetwork.shake(sl, p, 1.2f, 100);
                    }
                }
            }
            case "volley" -> {
                if (t != 14) return;
                Vec3 aim = target != null ? target.getBoundingBox().getCenter() : local(0, 0, -90);
                for (int i = 0; i < 8; i++) {
                    Vec3 from = local(random.nextInt(24) - 12, 72, random.nextInt(30) - 15);
                    double dx = aim.x - from.x, dy = aim.y - from.y, dz = aim.z - from.z;
                    double ticks = Math.max(20, Math.hypot(dx, dz) / 1.8);
                    double g = TitanProjectile.SHARD_GRAVITY;
                    Vec3 v = new Vec3(dx / ticks, (dy + 0.5 * g * ticks * ticks) / ticks, dz / ticks)
                            .add(random.nextGaussian() * 0.15, 0, random.nextGaussian() * 0.15);
                    TitanProjectile.shoot(this, TitanProjectile.Kind.SHARD, from, v);
                    TitanUtil.particles(sl, CRYSTAL, from, 10, 1, 1, 1, 0.1);
                }
                playAt(SoundEvents.AMETHYST_BLOCK_BREAK, 10f, 0.5f);
            }
            case "roar" -> { if (t == 20) roarWave(80); }
            default -> {}
        }
    }

    private Vec3 ground(Vec3 p) {
        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p.x), (int) Math.floor(p.z));
        return new Vec3(p.x, y, p.z);
    }

    private void ring(ServerLevel sl, Vec3 c, double radius) {
        BlockState g = sl.getBlockState(BlockPos.containing(c.x, c.y - 0.5, c.z));
        if (g.isAir()) g = Blocks.DIRT.defaultBlockState();
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, g);
        for (int i = 0; i < 48; i++) {
            double a = i / 48.0 * Math.PI * 2;
            for (double r = 6; r <= radius; r += 8) TitanUtil.particles(sl, dust, c.add(Math.cos(a) * r, 0.5, Math.sin(a) * r), 3, 0.5, 0.3, 0.5, 0.3);
        }
    }

    @Override
    protected boolean tickSpecial(LivingEntity target) {
        if (chargeCooldown > 0) chargeCooldown--;
        if (chargeTicks > 0) {
            chargeTicks--;
            if (target != null) turnToward(target.getX(), target.getZ(), 1.2f);
            walk(3.0f);
            if (tickCount % 3 == 0) {
                AABB box = TitanUtil.boxAt(local(0, 26, -50), 18, 26, 12);
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != this && !(e instanceof KaijuEntity))) {
                    if (chargeHits.add(e.getId())) {
                        e.hurt(damageSources().mobAttack(this), dmg(75));
                        TitanUtil.push(e, position(), 5.0, 1.2);
                        ModNetwork.shake((ServerLevel) level(), e.position(), 1.4f, 120);
                    }
                }
            }
            if (chargeTicks <= 0) setMode(0);
            return true;
        }
        if (target != null && edgeDistance(target) > 50 && chargeCooldown <= 0 && random.nextFloat() < 0.02f) {
            chargeTicks = 70; chargeCooldown = 320; chargeHits.clear(); setMode(1); roarSound();
            return true;
        }
        return false;
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.IRON_GOLEM_DAMAGE; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override public float getVoicePitch() { return 0.25f; }
}
