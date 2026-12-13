package com.ironcolossi.entity;

import com.ironcolossi.Config;
import com.ironcolossi.network.ModNetwork;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;

/**
 * The Gravemaw: an ~85 block tall crystal-backed monster. Hunts Bastion Wardens and players with
 * claw swipes, a crushing bite, a spinning tail sweep, acid barrages, a shockwave roar and a charge.
 */
public class GravemawEntity extends Monster implements GeoEntity {

    enum Attack {
        CLAW("claw", 24, 12, 40), BITE("bite", 20, 10, 70), TAIL("tail", 32, 14, 120),
        SPIT("spit", 28, 15, 140), ROAR("roar", 50, 20, 600);
        final String anim; final int duration, hitTick, cooldown;
        Attack(String anim, int duration, int hitTick, int cooldown) {
            this.anim = anim; this.duration = duration; this.hitTick = hitTick; this.cooldown = cooldown;
        }
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.gravemaw.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.gravemaw.walk");
    private static final RawAnimation CHARGE = RawAnimation.begin().thenLoop("animation.gravemaw.charge");
    private static final RawAnimation EMERGE = RawAnimation.begin().thenPlay("animation.gravemaw.emerge");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.gravemaw.death");

    private static final EntityDataAccessor<Integer> EMERGING = SynchedEntityData.defineId(GravemawEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CHARGING = SynchedEntityData.defineId(GravemawEntity.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions ACID = new DustParticleOptions(new Vector3f(0.78f, 1f, 0.23f), 3f);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(getDisplayName(),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10).setDarkenScreen(true);

    private Attack current;
    private int attackTick;
    private final int[] cooldowns = new int[Attack.values().length];
    private int chargeTicks, chargeCooldown = 200;
    private final Set<Integer> chargeHits = new HashSet<>();
    private Vec3 wanderTarget;
    private double lastX, lastZ;

    public double clientSpeed;
    private double stepAccum;
    private boolean leftStep;

    public GravemawEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setMaxUpStep(10f);
        setPersistenceRequired();
        this.noCulling = true;
        this.xpReward = 500;
        this.moveControl = new MoveControl(this) { @Override public void tick() {} }; // movement is hand-driven
        cooldowns[Attack.ROAR.ordinal()] = 200;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1024)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 16)
                .add(Attributes.ARMOR_TOUGHNESS, 10)
                .add(Attributes.ATTACK_DAMAGE, 40)
                .add(Attributes.FOLLOW_RANGE, 160)
                .add(ForgeMod.SWIM_SPEED.get(), 6.0);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, BastionWardenEntity.class, false));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(EMERGING, 0);
        entityData.define(CHARGING, false);
    }

    public int getEmerging() { return entityData.get(EMERGING); }
    public void setEmerging(int t) { entityData.set(EMERGING, t); }
    public boolean isCharging() { return entityData.get(CHARGING); }

    // ------------------------------------------------------------------ AI
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        setZza(0);
        for (int i = 0; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (chargeCooldown > 0) chargeCooldown--;

        if (getEmerging() > 0) { tickEmerge(); return; }

        LivingEntity target = getTarget();
        if (target != null && target.getVehicle() instanceof BastionWardenEntity mech) {
            setTarget(mech); // fight the machine, not the pilot inside it
            target = mech;
        }
        if (target != null && (!target.isAlive() || distanceToSqr(target) > 220 * 220)) { setTarget(null); target = null; }

        if (current != null) { tickAttack(target); return; }
        if (chargeTicks > 0) { tickCharge(); return; }
        if (target == null) { wander(); return; }

        double edge = edgeDistance(target);
        turnToward(target.getX(), target.getZ(), 5f);
        Attack choice = chooseAttack(edge);
        if (choice != null && Math.abs(angleTo(target.getX(), target.getZ())) < 35) {
            startAttack(choice);
        } else if (edge > 55 && chargeCooldown <= 0 && random.nextFloat() < 0.02f) {
            startCharge();
        } else if (edge > 6) {
            walk(1.0f);
        }
    }

    private Attack chooseAttack(double edge) {
        if (ready(Attack.ROAR) && random.nextFloat() < 0.01f) return Attack.ROAR;
        if (edge < 16) {
            if (ready(Attack.TAIL) && random.nextFloat() < 0.15f) return Attack.TAIL;
            if (ready(Attack.BITE) && random.nextFloat() < 0.35f) return Attack.BITE;
            if (ready(Attack.CLAW)) return Attack.CLAW;
        } else if (edge < 110 && ready(Attack.SPIT) && random.nextFloat() < 0.03f) {
            return Attack.SPIT;
        }
        return null;
    }

    private boolean ready(Attack a) { return cooldowns[a.ordinal()] <= 0; }

    private void startAttack(Attack a) {
        current = a;
        attackTick = 0;
        cooldowns[a.ordinal()] = a.cooldown;
        triggerAnim("attack", a.anim);
        if (a == Attack.ROAR) roarSound();
        else playAt(SoundEvents.RAVAGER_ATTACK, 6f, 0.4f);
    }

    private void tickAttack(LivingEntity target) {
        attackTick++;
        if (target != null && attackTick < current.hitTick) turnToward(target.getX(), target.getZ(), 4f);
        if (attackTick == current.hitTick) {
            ServerLevel sl = (ServerLevel) level();
            float m = (float) (double) Config.MONSTER_DAMAGE_MULTIPLIER.get();
            switch (current) {
                case CLAW -> {
                    Vec3 c = TitanUtil.local(this, -6, 32, -38);
                    TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 18, 32, 16), 85 * m, 2.5, 0.5);
                    TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, c, 12, 8, 10, 4, 0);
                    TitanUtil.particles(sl, ParticleTypes.CRIT, c, 60, 8, 12, 6, 0.6);
                    playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 8f, 0.35f);
                    ModNetwork.shake(sl, c, 0.8f, 100);
                }
                case BITE -> {
                    Vec3 c = TitanUtil.local(this, 0, 52, -46);
                    float dealt = TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 12, 16, 12), 130 * m, 1.5, 0.2);
                    if (dealt > 0) heal(dealt * 0.1f);
                    TitanUtil.particles(sl, ParticleTypes.DAMAGE_INDICATOR, c, 40, 4, 4, 4, 0.3);
                    playAt(SoundEvents.EVOKER_FANGS_ATTACK, 8f, 0.4f);
                    ModNetwork.shake(sl, c, 1.0f, 100);
                }
                case TAIL -> {
                    TitanUtil.shockwave(this, position(), 46, 40, 70 * m, 4.0, 0.8);
                    for (int i = 0; i < 36; i++) {
                        double a = i / 36.0 * Math.PI * 2;
                        TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, position().add(Math.cos(a) * 40, 20, Math.sin(a) * 40), 1, 1, 1, 1, 0);
                    }
                    playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 9f, 0.3f);
                    ModNetwork.shake(sl, position(), 1.0f, 120);
                }
                case SPIT -> {
                    Vec3 mouth = TitanUtil.local(this, 0, 54, -40);
                    Vec3 aim = target != null ? target.getBoundingBox().getCenter() : TitanUtil.local(this, 0, 0, -80);
                    Vec3 dir = aim.subtract(mouth);
                    double flat = Math.hypot(dir.x, dir.z);
                    for (int i = 0; i < 5; i++) {
                        Vec3 v = dir.normalize().scale(2.4)
                                .add(random.nextGaussian() * 0.25, flat * 0.0035 + random.nextGaussian() * 0.1, random.nextGaussian() * 0.25);
                        TitanProjectile.shoot(this, TitanProjectile.Kind.ACID, mouth, v);
                    }
                    TitanUtil.particles(sl, ACID, mouth, 60, 3, 3, 3, 0.2);
                    playAt(SoundEvents.LLAMA_SPIT, 8f, 0.3f);
                }
                case ROAR -> roar(sl);
            }
        }
        if (attackTick >= current.duration) current = null;
    }

    private void roar(ServerLevel sl) {
        Vec3 c = position();
        for (LivingEntity t : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(70, 40, 70),
                t -> t.isAlive() && t != this)) {
            if (t instanceof Player p) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0));
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
            }
            t.hurt(damageSources().mobAttack(this), 10);
            TitanUtil.push(t, c, 2.0, 0.5);
        }
        for (int ring = 1; ring <= 4; ring++) {
            for (int i = 0; i < 40; i++) {
                double a = i / 40.0 * Math.PI * 2;
                TitanUtil.particles(sl, ParticleTypes.SONIC_BOOM, c.add(Math.cos(a) * ring * 14, 2, Math.sin(a) * ring * 14), 1, 0, 0, 0, 0);
            }
        }
        ModNetwork.shake(sl, c, 1.8f, 220);
    }

    private void startCharge() {
        chargeTicks = 60;
        chargeCooldown = 300;
        chargeHits.clear();
        entityData.set(CHARGING, true);
        roarSound();
    }

    private void tickCharge() {
        chargeTicks--;
        LivingEntity t = getTarget();
        if (t != null) turnToward(t.getX(), t.getZ(), 1.5f);
        walk(2.6f);
        if (tickCount % 3 == 0) {
            AABB box = TitanUtil.boxAt(TitanUtil.local(this, 0, 30, -16), 14, 32, 10);
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != this)) {
                if (chargeHits.add(e.getId())) {
                    e.hurt(damageSources().mobAttack(this), 60 * (float) (double) Config.MONSTER_DAMAGE_MULTIPLIER.get());
                    TitanUtil.push(e, position(), 4.0, 1.0);
                    ModNetwork.shake((ServerLevel) level(), e.position(), 1.2f, 120);
                }
            }
        }
        if (chargeTicks <= 0) entityData.set(CHARGING, false);
    }

    private void tickEmerge() {
        int t = getEmerging() - 1;
        setEmerging(t);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        ServerLevel sl = (ServerLevel) level();
        if (t % 4 == 0 && t > 20) {
            TitanUtil.particles(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE, position(), 20, 14, 1, 14, 0.05);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION, position(), 4, 12, 1, 12, 0);
            ModNetwork.shake(sl, position(), 0.6f, 200);
        }
        if (t == 20) roarSound();
    }

    private void wander() {
        if (wanderTarget == null || random.nextInt(300) == 0 || position().distanceToSqr(wanderTarget.x, getY(), wanderTarget.z) < 100) {
            if (random.nextInt(4) == 0) { wanderTarget = null; return; }
            double a = random.nextDouble() * Math.PI * 2, r = 40 + random.nextDouble() * 60;
            wanderTarget = new Vec3(getX() + Math.cos(a) * r, getY(), getZ() + Math.sin(a) * r);
        }
        if (wanderTarget != null) {
            turnToward(wanderTarget.x, wanderTarget.z, 2f);
            if (Math.abs(angleTo(wanderTarget.x, wanderTarget.z)) < 30) walk(0.6f);
        }
    }

    private void walk(float speedMul) {
        setSpeed((float) getAttributeValue(Attributes.MOVEMENT_SPEED) * speedMul);
        setZza(1f);
    }

    private double edgeDistance(Entity t) {
        double d = Math.hypot(t.getX() - getX(), t.getZ() - getZ());
        return d - getBbWidth() / 2 - t.getBbWidth() / 2;
    }

    private float angleTo(double x, double z) {
        float want = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90f;
        return Mth.wrapDegrees(want - getYRot());
    }

    private void turnToward(double x, double z, float maxStep) {
        float want = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90f;
        float yaw = Mth.approachDegrees(getYRot(), want, maxStep);
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    private void roarSound() {
        playAt(SoundEvents.RAVAGER_ROAR, 10f, 0.35f);
        playAt(SoundEvents.ENDER_DRAGON_GROWL, 10f, 0.5f);
    }

    private void playAt(SoundEvent s, float vol, float pitch) {
        Vec3 p = TitanUtil.local(this, 0, 55, -30);
        level().playSound(null, p.x, p.y, p.z, s, SoundSource.HOSTILE, vol, pitch);
    }

    // ------------------------------------------------------------------ ticking
    @Override
    public void tick() {
        super.tick();
        yBodyRot = getYRot();
        if (!level().isClientSide) {
            double dx = getX() - lastX, dz = getZ() - lastZ;
            if (tickCount % 4 == 0 && isAlive() && getEmerging() <= 0) TitanUtil.crush(this, dx, dz);
            lastX = getX(); lastZ = getZ();
        } else {
            double moved = Math.hypot(getX() - xo, getZ() - zo);
            clientSpeed = clientSpeed * 0.7 + moved * 0.3;
            if (onGround() && !isDeadOrDying() && getEmerging() <= 0) {
                stepAccum += moved;
                if (stepAccum > (isCharging() ? 14 : 20)) {
                    stepAccum = 0;
                    leftStep = !leftStep;
                    BastionWardenEntity.footstep(this, TitanUtil.local(this, leftStep ? 10 : -10, 0, 0), isCharging() ? 1.0f : 0.7f);
                }
            }
        }
    }

    @Override
    protected float tickHeadTurn(float yRot, float amount) {
        return amount;
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (!(level() instanceof ServerLevel sl)) return;
        if (deathTime == 40) {
            ModNetwork.shake(sl, position(), 2.2f, 220);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, TitanUtil.local(this, -40, 10, 0), 4, 10, 4, 20, 0);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 10f, 0.4f);
        }
        if (deathTime % 5 == 0) TitanUtil.particles(sl, ACID, position().add(0, 20, 0), 40, 12, 12, 12, 0.05);
        if (deathTime >= 90 && !isRemoved()) {
            TitanUtil.particles(sl, ParticleTypes.POOF, position().add(0, 15, 0), 400, 20, 12, 30, 0.1);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_DEATH, SoundSource.HOSTILE, 6f, 0.6f);
            remove(RemovalReason.KILLED);
        }
    }

    // ------------------------------------------------------------------ damage, boss bar, misc
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (getEmerging() > 0) return false;
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !TitanUtil.isTitanDamage(source)) amount *= 0.3f;
        return super.hurt(source, amount);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING) || s.is(DamageTypes.DROWN)
                || s.is(DamageTypes.CACTUS) || s.is(DamageTypes.SWEET_BERRY_BUSH) || super.isInvulnerableTo(s);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bossEvent.setName(getDisplayName());
    }

    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected void doPush(Entity e) {}
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(40, 10, 60); }
    @Override public int getAmbientSoundInterval() { return 220; }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override protected float getSoundVolume() { return 8f; }
    @Override public float getVoicePitch() { return 0.35f; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Emerging", getEmerging());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setEmerging(tag.getInt("Emerging"));
        if (hasCustomName()) bossEvent.setName(getDisplayName());
    }

    /** Places a Gravemaw that bursts out of the ground about 70 blocks in front of the given entity. */
    public static GravemawEntity summonNear(ServerLevel level, Entity near, GravemawEntity g) {
        Vec3 look = near.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        if (flat.lengthSqr() < 0.01) flat = new Vec3(0, 0, 1);
        double x = near.getX() + flat.x * 70, z = near.getZ() + flat.z * 70;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        float yaw = (float) (Mth.atan2(near.getZ() - z, near.getX() - x) * Mth.RAD_TO_DEG) - 90f;
        g.moveTo(x, y, z, yaw, 0);
        g.yBodyRot = yaw;
        g.yHeadRot = yaw;
        g.setEmerging(80);
        level.addFreshEntity(g);
        return g;
    }

    // ------------------------------------------------------------------ GeckoLib
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 6, this::mainAnim));
        AnimationController<GravemawEntity> attack = new AnimationController<>(this, "attack", 3, s -> PlayState.STOP);
        for (Attack a : Attack.values())
            attack.triggerableAnim(a.anim, RawAnimation.begin().thenPlay("animation.gravemaw." + a.anim));
        controllers.add(attack);
    }

    private PlayState mainAnim(AnimationState<GravemawEntity> state) {
        if (isDeadOrDying()) return state.setAndContinue(DEATH);
        if (getEmerging() > 0) { state.getController().setAnimationSpeed(1.0); return state.setAndContinue(EMERGE); }
        if (isCharging()) { state.getController().setAnimationSpeed(1.0); return state.setAndContinue(CHARGE); }
        if (clientSpeed > 0.04) {
            state.getController().setAnimationSpeed(Mth.clamp(clientSpeed * 1.2, 0.35, 2.0));
            return state.setAndContinue(WALK);
        }
        state.getController().setAnimationSpeed(1.0);
        return state.setAndContinue(IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
