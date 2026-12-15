package com.ironcolossi.entity;

import com.ironcolossi.Config;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.registry.ModSounds;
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
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.joml.Vector3f;

/**
 * Shared brain and body for every kaiju: boss bar, emerging, target selection (mechs first), an attack
 * state machine driven by named attacks, footsteps, crushing terrain and the long death sequence.
 * Each attack name is also the name of its animation ("animation.&lt;id&gt;.&lt;attack&gt;").
 */
public abstract class KaijuEntity extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> EMERGING = SynchedEntityData.defineId(KaijuEntity.class, EntityDataSerializers.INT);
    /** 0 = normal, 1 = running / charging, 2 = special (diving etc.) */
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(KaijuEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ENRAGED = SynchedEntityData.defineId(KaijuEntity.class, EntityDataSerializers.BOOLEAN);
    /** Entity id of the mech holding this kaiju up, or -1; FLAIL is set while held or flying from a throw (struggle animation). */
    private static final EntityDataAccessor<Integer> HELD_BY = SynchedEntityData.defineId(KaijuEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FLAIL = SynchedEntityData.defineId(KaijuEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> STUNNED = SynchedEntityData.defineId(KaijuEntity.class, EntityDataSerializers.BOOLEAN);
    private static final UUID ENRAGE_SPEED = UUID.fromString("5b8e3c9a-1f2d-4c8e-9a1b-7e6d5c4b3a21");

    protected record Attack(String name, int duration, int cooldown) {}

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    protected final ServerBossEvent bossEvent;
    protected String currentAttack;
    protected int attackTick;
    private final Map<String, Integer> cooldowns = new HashMap<>();
    private Vec3 wanderTarget;
    private double lastX, lastZ;

    private int staggerTicks, lastFlinch = -100;
    private int thrownBy = -1, thrownTicks;
    private boolean thrownAirborne;
    protected int grappleMech = -1, grappleTicks;

    public double clientSpeed;
    private double stepAccum;
    private boolean leftStep;

    protected KaijuEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setMaxUpStep(10f);
        setPersistenceRequired();
        this.noCulling = true;
        this.xpReward = 500;
        this.moveControl = new MoveControl(this) { @Override public void tick() {} };
        this.bossEvent = (ServerBossEvent) new ServerBossEvent(getDisplayName(), barColor(), BossEvent.BossBarOverlay.NOTCHED_10).setDarkenScreen(true);
        cooldowns.put("roar", 200);
        cooldowns.put("seize", 220);
        cooldowns.put("charge", 260);
        cooldowns.put("quake", 340);
        cooldowns.put("frenzy", 120);
    }

    // ------------------------------------------------------------------ to implement
    public abstract String kaijuId();
    protected abstract BossEvent.BossBarColor barColor();
    protected abstract List<Attack> attacks();
    /** Pick an attack that is ready (use {@link #ready}), or null to keep moving. */
    protected abstract String chooseAttack(LivingEntity target, double edge);
    /** Called every tick an attack runs (t starts at 1). */
    protected abstract void attackTick(String name, int t, LivingEntity target);
    /** x offset (model pixels) of the left foot, for footstep effects. */
    protected double footX() { return 10; }
    protected double stride() { return 20; }
    protected float roarVolume() { return 10f; }

    // ------------------------------------------------------------------ common setup
    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this, KaijuEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, MechEntity.class, false));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(EMERGING, 0);
        entityData.define(MODE, 0);
        entityData.define(ENRAGED, false);
        entityData.define(HELD_BY, -1);
        entityData.define(FLAIL, false);
        entityData.define(STUNNED, false);
    }

    // ------------------------------------------------------------------ v0.9: held, thrown, staggered, grappling
    public int getHeldBy() { return entityData.get(HELD_BY); }
    public boolean isHeld() { return getHeldBy() >= 0; }
    public boolean isFlailing() { return entityData.get(FLAIL); }
    public boolean isStaggered() { return level().isClientSide ? entityData.get(STUNNED) : staggerTicks > 0; }
    /** Flying kaiju keep themselves aloft; everyone else falls when let go. */
    protected boolean flies() { return false; }

    public boolean canBeGrabbed() {
        return isAlive() && !isDeadOrDying() && getEmerging() <= 0 && !isHeld() && thrownBy < 0 && !isFlailing();
    }

    private void interrupt() {
        ripSide = -1;
        if (currentAttack != null) { String a = currentAttack; currentAttack = null; onAttackEnd(a); }
    }

    public void setHeldBy(MechEntity m) {
        entityData.set(HELD_BY, m == null ? -1 : m.getId());
        entityData.set(FLAIL, m != null);
        if (m != null) {
            interrupt();
            if (grappleMech >= 0) releaseGrapple();
            staggerTicks = 0;
            setNoGravity(true);
            setDeltaMovement(Vec3.ZERO);
            playAt(ModSounds.voice(kaijuId(), "pain"), 8f, 1f);
        } else {
            setNoGravity(flies());
            fallDistance = 0;
        }
    }

    /** A blow that rocks it back: the current attack is cancelled and it can't act for a moment. */
    public void stagger(int ticks) {
        if (!isAlive() || isDeadOrDying() || isHeld() || level().isClientSide) return;
        interrupt();
        if (grappleMech >= 0) { grappleMech = -1; }
        boolean fresh = staggerTicks <= 0;
        staggerTicks = Math.max(staggerTicks, ticks);
        entityData.set(STUNNED, true);
        if (fresh || ticks >= 70) triggerAnim("attack", ticks >= 70 ? "knockdown" : "stagger");
        playAt(ModSounds.voice(kaijuId(), "pain"), 8f, 1f * (0.9f + random.nextFloat() * 0.2f));
        if (level() instanceof ServerLevel sl)
            TitanUtil.particles(sl, new DustParticleOptions(ichorColor(), 3f), local(0, 40, -10), 60, 6, 10, 6, 0.4);
    }

    // ------------------------------------------------------------------ v0.13 finishers
    private int finisher = -1, finishTick;
    public static final int FINISH_HIT = 34, FINISH_KILL = 52;

    /** Low, reeling and in reach: a mech can finish it off (middle click). */
    public boolean canBeFinished() {
        return isAlive() && getEmerging() <= 0 && finisher < 0 && getHealth() < getMaxHealth() * 0.15f && (isStaggered() || isHeld());
    }

    public boolean isBeingFinished() { return finisher >= 0; }

    public void beginFinished(MechEntity m) {
        interrupt();
        if (grappleMech >= 0) releaseGrapple();
        finisher = m.getId();
        finishTick = 0;
        staggerTicks = 0;
        entityData.set(STUNNED, false);
        setDeltaMovement(Vec3.ZERO);
        triggerAnim("attack", "finished");
        playAt(ModSounds.voice(kaijuId(), "pain"), 10f, 0.9f);
    }

    private void tickFinished() {
        int t = ++finishTick;
        setDeltaMovement(0, getDeltaMovement().y, 0);
        Entity e = level().getEntity(finisher);
        if (!(e instanceof MechEntity m) || !m.isAlive()) { finisher = -1; return; }
        turnToward(m.getX(), m.getZ(), 6f);
        if (!(level() instanceof ServerLevel sl)) return;
        if (t == 14) playAt(ModSounds.voice(kaijuId(), "snarl"), 10f, 0.8f);
        if (t == FINISH_HIT) {
            Vec3 c = position().add(0, getBbHeight() * 0.45, 0);
            sl.playSound(null, c.x, c.y, c.z, ModSounds.FINISHER_CRUNCH.get(), SoundSource.HOSTILE, 12f, 1f);
            TitanUtil.particles(sl, new DustParticleOptions(ichorColor(), 4f), c, 240, 6, 6, 6, 0.8);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, c, 2, 2, 2, 2, 0);
            ModNetwork.shake(sl, c, 2.0f, 200);
        }
        if (t == FINISH_KILL) {
            finisher = -1;
            finishedOff = true;
            roarSound();
            hurt(damageSources().mobAttack(m), 1.0e7f);
            if (isAlive()) setHealth(0f);
        }
    }

    /** A light hit: a quick recoil if it isn't busy attacking (big attacks have super armour). */
    public void flinch() {
        if (!isAlive() || isHeld() || currentAttack != null || staggerTicks > 0 || tickCount - lastFlinch < 16 || level().isClientSide) return;
        lastFlinch = tickCount;
        triggerAnim("attack", "flinch");
    }

    /** Held too long: it wrenches free and rakes the mech. */
    public void breakHold(MechEntity m) {
        triggerAnim("attack", "flinch");
        playAt(ModSounds.voice(kaijuId(), "snarl"), 9f, 1f);
        m.hurt(damageSources().mobAttack(this), dmg(30));
        if (level() instanceof ServerLevel sl) ModNetwork.shake(sl, position(), 0.9f, 120);
    }

    /** Thrown by a mech: tumbles through the air and hits the ground hard. */
    public void thrownBy(MechEntity m, Vec3 velocity) {
        thrownBy = m.getId();
        thrownTicks = 0;
        thrownAirborne = false;
        entityData.set(FLAIL, true);
        setNoGravity(false);
        setDeltaMovement(velocity);
        hasImpulse = true;
        hurtMarked = true;
        playAt(ModSounds.voice(kaijuId(), "pain"), 9f, 1f * 0.85f);
    }

    /** Smashed straight down into the ground by a mech. */
    public void slammedBy(MechEntity m) {
        groundImpact(m, 160, 9);
    }

    private void groundImpact(Entity by, float damage, double crater) {
        thrownBy = -1;
        entityData.set(FLAIL, false);
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 c = position();
        com.ironcolossi.world.Destruction.crater(sl, c.add(0, -1.5, 0), crater, by, 0.6f, false, false);
        for (int i = 0; i < 4; i++) TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, c.add(random.nextGaussian() * 8, 2, random.nextGaussian() * 8), 1, 0, 0, 0, 0);
        TitanUtil.particles(sl, ParticleTypes.CLOUD, c, 160, getBbWidth() / 2, 2, getBbWidth() / 2, 0.3);
        level().playSound(null, c.x, c.y, c.z, ModSounds.KAIJU_SLAM.get(), SoundSource.HOSTILE, 10f, 0.9f);
        level().playSound(null, c.x, c.y, c.z, ModSounds.EXPLOSION.get(), SoundSource.HOSTILE, 8f, 0.7f);
        ModNetwork.shake(sl, c, 2.0f, 200);
        float dmg = (float) (damage * Config.MECH_DAMAGE_MULTIPLIER.get());
        hurt(by instanceof LivingEntity le ? damageSources().mobAttack(le) : damageSources().generic(), dmg);
        if (isAlive()) stagger(80);
    }

    /** Attacks that seize the mech instead of just hitting it (override per kaiju). */
    protected boolean isGrappleAttack(String name) { return false; }

    protected boolean startGrapple(MechEntity m) {
        if (!Config.KAIJU_GRAPPLES.get() || !m.pin(this, 110)) return false;
        grappleMech = m.getId();
        grappleTicks = 0;
        interrupt();
        triggerAnim("attack", "grapple");
        playAt(ModSounds.voice(kaijuId(), "snarl"), 9f, 1f * 0.9f);
        return true;
    }

    private void tickGrapple() {
        Entity e = level().getEntity(grappleMech);
        if (!(e instanceof MechEntity m) || !m.isAlive() || m.getPinned() <= 0) { releaseGrapple(); return; }
        turnToward(m.getX(), m.getZ(), 3f);
        if (++grappleTicks % 15 == 0) {
            m.hurt(damageSources().mobAttack(this), dmg(22));
            if (level() instanceof ServerLevel sl) {
                Vec3 c = m.position().add(0, 45, 0);
                TitanUtil.particles(sl, ParticleTypes.CRIT, c, 40, 6, 10, 6, 0.6);
                TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, c, 30, 6, 10, 6, 0.6);
                ModNetwork.shake(sl, c, 0.7f, 100);
            }
            if (random.nextInt(2) == 0) playAt(ModSounds.voice(kaijuId(), "snarl"), 8f, 1f);
        }
    }

    /** Called by the pinned mech: it broke out (the kaiju reels) or the hold ran its course. */
    public void endGrapple(boolean brokenOut) {
        grappleMech = -1;
        if (brokenOut) stagger(60);
        else triggerAnim("attack", "flinch");
    }

    private void releaseGrapple() {
        grappleMech = -1;
        triggerAnim("attack", "flinch");
    }

    /** Tick (from the start of an attack) on which its first blow lands; -1 for attacks with nothing to dodge. */
    protected int impactTick(String name) { return -1; }

    /** Attacks that fire something across the gap (the warning allows for the flight time). */
    protected boolean isProjectileAttack(String name) {
        return switch (name) { case "spit", "volley", "web" -> true; default -> false; };
    }

    /** Suggested answer shown to the pilot: 0 dodge left, 1 dodge right, 2 dodge back, 3 guard. */
    protected int dodgeHint(String name) {
        return switch (name) {
            case "seize" -> 4;
            case "frenzy" -> 3;
            case "quake" -> 2;
            case "roar", "gale", "pulse", "wave" -> 3;
            case "bite", "smash", "slam", "geyser", "coil", "pincer", "leap", "eruption" -> 2;
            default -> random.nextInt(2);
        };
    }

    /** Pitch of this kaiju's voice (all kaiju share the synthesised roars, pitched per species). */
    protected float roarPitch() { return 1.0f; }
    /** Pitch for the kaiju's own voice set (already tuned per kaiju): only a little variation. */
    protected float voicePitch() { return 1.0f; }

    public int getEmerging() { return entityData.get(EMERGING); }
    public void setEmerging(int t) { entityData.set(EMERGING, t); }
    public int getMode() { return entityData.get(MODE); }
    protected void setMode(int m) { entityData.set(MODE, m); }

    public boolean isEnraged() { return entityData.get(ENRAGED); }

    /** World position of the head: projectile hits near it count as weak-point hits. */
    public Vec3 headPoint() { return local(0, 62, -32); }

    /** Colour of the glowing ichor this kaiju bleeds. */
    protected Vector3f ichorColor() { return new Vector3f(0.78f, 1f, 0.23f); }

    protected boolean ready(String attack) { return cooldowns.getOrDefault(attack, 0) <= 0; }
    protected float dmg(float base) { return (float) (base * com.ironcolossi.Config.MONSTER_DAMAGE_MULTIPLIER.get()); }
    protected Vec3 local(double x, double y, double z) { return TitanUtil.local(this, x, y, z); }

    // ------------------------------------------------------------------ AI loop
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        setZza(0);
        cooldowns.replaceAll((k, v) -> Math.max(0, v - (isEnraged() ? 2 : 1)));
        if (!isEnraged() && getHealth() < getMaxHealth() * 0.4f && isAlive()) enrage();
        if (getEmerging() > 0) { tickEmerge(); return; }
        if (finisher >= 0) { tickFinished(); return; }
        if (calm > 0) { calm--; if (getTarget() != null) turnToward(getTarget().getX(), getTarget().getZ(), 3f); return; }
        if (isHeld() || thrownBy >= 0) return;               // dangling from a mech's hands or flying through the air
        if (staggerTicks > 0) {
            if (--staggerTicks == 0) {
                entityData.set(STUNNED, false);
                if (flies()) setNoGravity(true);
            }
            return;
        }
        if (grappleMech >= 0) { tickGrapple(); return; }

        LivingEntity target = getTarget();
        if (target != null && target.getVehicle() instanceof MechEntity mech) { setTarget(mech); target = mech; }
        if (target != null && (!target.isAlive() || distanceToSqr(target) > 260 * 260)) { setTarget(null); target = null; }

        if (currentAttack != null) {
            int t = ++attackTick;
            String name = currentAttack;
            if (name.equals("seize")) seizeTick(t, target);
            else if (isUniversal(name)) universalTick(name, t, target);
            else attackTick(name, t, target);
            if (currentAttack == null) return;              // interrupted from inside the attack
            if (t == impactTick(name) && isGrappleAttack(name) && target instanceof MechEntity m && edgeDistance(m) < 20
                    && Math.abs(angleTo(m.getX(), m.getZ())) < 50 && startGrapple(m)) return;
            Attack a = attack(name);
            if (a == null || t >= a.duration()) { currentAttack = null; onAttackEnd(name); }
            return;
        }
        if (tickSpecial(target)) return;
        if (target == null) { wander(); return; }
        double edge = edgeDistance(target);
        if (trySeize(target, edge)) return;
        if (tryUniversal(target, edge)) return;
        String choice = chooseAttack(target, edge);
        if (choice != null && canStartAttack(target, choice)) startAttack(choice);
        else approach(target, edge);
    }

    protected boolean canStartAttack(LivingEntity target, String name) {
        return Math.abs(angleTo(target.getX(), target.getZ())) < 40;
    }

    /** Hook for multi-tick behaviours such as charges or flight manoeuvres. Return true to skip the normal loop. */
    protected boolean tickSpecial(LivingEntity target) { return false; }
    protected void onAttackEnd(String name) {}

    protected void approach(LivingEntity target, double edge) {
        turnToward(target.getX(), target.getZ(), 5f);
        if (edge > 6) walk(1.0f);
    }

    private Attack attack(String name) {
        for (Attack a : allAttacks()) if (a.name().equals(name)) return a;
        return null;
    }

    /** v0.10: every kaiju also has "seize": it lunges to grab a mech. Counter it (middle click) or lose an arm. */
    public static final Attack SEIZE = new Attack("seize", 40, 300);
    public static final int SEIZE_IMPACT = 18;

    protected List<Attack> allAttacks() {
        List<Attack> list = new java.util.ArrayList<>(attacks());
        list.add(SEIZE);
        list.add(CHARGE);
        list.add(QUAKE);
        list.add(FRENZY);
        return list;
    }

    // ------------------------------------------------------------------ v0.12: attacks every kaiju has
    /** Bull rush from range: it lowers its head, roars, then thunders in a straight line (sidestep it). */
    public static final Attack CHARGE = new Attack("charge", 72, 520);
    /** Ground pound: a shockwave ring rolls outward across the ground (dodge as it reaches you). */
    public static final Attack QUAKE = new Attack("quake", 62, 420);
    /** Enraged only: a three-hit flurry at close range (guard it). */
    public static final Attack FRENZY = new Attack("frenzy", 54, 260);
    private static final int CHARGE_GO = 22, QUAKE_HIT = 24, QUAKE_SPEED = 3;
    private static final int[] FRENZY_HITS = {12, 26, 40};
    private Vec3 chargeDir;
    private boolean chargeHit;

    protected boolean isUniversal(String n) { return n.equals("charge") || n.equals("quake") || n.equals("frenzy"); }
    /** Kaiju that can't bull-rush (fliers) opt out. */
    protected boolean canCharge() { return !flies(); }
    protected boolean canQuake() { return !flies(); }
    /** Rough reach of the jaws/claws in front of the body. */
    protected double frontReach() { return getBbWidth() * 0.55 + 12; }

    private boolean tryUniversal(LivingEntity target, double edge) {
        if (getHeldBy() >= 0 || isStaggered()) return false;
        String pick = null;
        if (canCharge() && edge > 45 && edge < 170 && ready("charge") && random.nextInt(35) == 0) pick = "charge";
        else if (canQuake() && edge < 75 && ready("quake") && random.nextInt(isEnraged() ? 40 : 70) == 0) pick = "quake";
        else if (isEnraged() && edge < 22 && ready("frenzy") && random.nextInt(18) == 0) pick = "frenzy";
        if (pick == null || !canStartAttack(target, pick)) return false;
        startAttack(pick);
        return true;
    }

    /** Ticks until the attack lands on the given target (for the pilot's warning). */
    protected int universalImpact(String name, LivingEntity target) {
        double edge = target == null ? 0 : Math.max(0, edgeDistance(target));
        return switch (name) {
            case "charge" -> CHARGE_GO + (int) Math.min(45, edge / 1.9);
            case "quake" -> QUAKE_HIT + (int) Math.min(30, edge / QUAKE_SPEED);
            case "frenzy" -> FRENZY_HITS[0];
            default -> -1;
        };
    }

    private void universalTick(String name, int t, LivingEntity target) {
        ServerLevel sl = (ServerLevel) level();
        switch (name) {
            case "charge" -> {
                if (t < CHARGE_GO) {                                            // wind-up: head down, paw the ground
                    if (target != null) turnToward(target.getX(), target.getZ(), 6f);
                    if (t == 6) playAt(ModSounds.voice(kaijuId(), "roar"), roarVolume(), 1.05f);
                    if (t % 5 == 0) TitanUtil.particles(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE, local(0, 2, 10), 12, 8, 1, 8, 0.02);
                    return;
                }
                if (t == CHARGE_GO) {
                    chargeDir = Vec3.directionFromRotation(0, getYRot());
                    chargeHit = false;
                    playAt(ModSounds.KAIJU_CHARGE.get(), 10f, 1f);
                }
                if (chargeDir == null || t > CHARGE_GO + 42 || chargeHit) return;
                Vec3 v = chargeDir.scale(isEnraged() ? 2.1 : 1.7);
                setDeltaMovement(v.x, getDeltaMovement().y, v.z);
                if (t % 2 == 0) {
                    Vec3 front = local(0, 10, -frontReach() + 6);
                    com.ironcolossi.world.Destruction.crater(sl, front, 7, this, 0.3f, false, false);
                    TitanUtil.particles(sl, ParticleTypes.CLOUD, local(0, 2, 0), 20, 10, 1, 10, 0.05);
                    ModNetwork.shake(sl, position(), 0.6f, 120);
                }
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4, 0, 4).move(chargeDir.scale(6)),
                        e -> e != this && !(e instanceof KaijuEntity) && e.isAlive())) {
                    e.hurt(damageSources().mobAttack(this), dmg(e instanceof MechEntity ? 120 : 40));
                    e.push(chargeDir.x * 3, 0.6, chargeDir.z * 3);
                    if (e instanceof MechEntity) {
                        chargeHit = true;
                        playAt(ModSounds.MECH_IMPACT.get(), 10f, 0.6f);
                        ModNetwork.shake(sl, e.position(), 1.8f, 160);
                    }
                }
            }
            case "quake" -> {
                if (target != null && t < 12) turnToward(target.getX(), target.getZ(), 4f);
                if (t == QUAKE_HIT) {
                    playAt(ModSounds.KAIJU_QUAKE.get(), 12f, 1f);
                    TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, local(0, 0, -frontReach() * 0.5), 4, 8, 0, 8, 0);
                    ModNetwork.shake(sl, position(), 2.2f, 260);
                }
                if (t < QUAKE_HIT) return;
                double r = (t - QUAKE_HIT) * QUAKE_SPEED + 6;
                if (r > 100) return;
                Vec3 c = position();
                for (int i = 0; i < 48; i++) {                                  // the ring of churned ground
                    double a = i / 48.0 * Math.PI * 2 + t * 0.07;
                    Vec3 p = c.add(Math.cos(a) * r, 0.5, Math.sin(a) * r);
                    TitanUtil.particles(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 1, 0.5, 0.2, 0.5, 0.04);
                    if (i % 6 == 0) TitanUtil.particles(sl, ParticleTypes.EXPLOSION, p, 1, 0.5, 0, 0.5, 0);
                }
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r + 4, 6, r + 4),
                        e -> e != this && !(e instanceof KaijuEntity) && e.isAlive() && e.onGround())) {
                    double d = Math.sqrt(e.distanceToSqr(c.x, e.getY(), c.z));
                    if (Math.abs(d - r) > QUAKE_SPEED + 1.5) continue;
                    float falloff = (float) Math.max(0.35, 1 - r / 110);
                    e.hurt(damageSources().mobAttack(this), dmg(e instanceof MechEntity ? 75 : 20) * falloff);
                    e.push(0, 0.8, 0);
                }
                if ((t - QUAKE_HIT) % 6 == 0 && r < 60) com.ironcolossi.world.Destruction.crater(sl,
                        c.add(random.nextGaussian() * r * 0.5, 0, random.nextGaussian() * r * 0.5), 3, this, 0.25f, false, false);
            }
            case "frenzy" -> {
                if (target != null) turnToward(target.getX(), target.getZ(), 5f);
                for (int k = 0; k < FRENZY_HITS.length; k++) {
                    if (t == FRENZY_HITS[k]) {
                        Vec3 c = local(k == 1 ? -8 : 8, getBbHeight() * 0.4, -frontReach());
                        TitanUtil.hurtArea(this, TitanUtil.boxAt(c, 16, 22, 14), dmg(k == 2 ? 70 : 45), 2.5, 0.4);
                        TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, c, 6, 6, 6, 6, 0);
                        playAt(ModSounds.voice(kaijuId(), "snarl"), 8f, 1.05f + k * 0.05f);
                        ModNetwork.shake(sl, c, 0.8f, 100);
                    }
                    if (k + 1 < FRENZY_HITS.length && t == FRENZY_HITS[k] + 2 && target instanceof MechEntity m && m.isVehicle())
                        m.telegraph(this, FRENZY_HITS[k + 1] - t, 3);                 // warn for the next swing
                }
            }
        }
    }

    private boolean trySeize(LivingEntity target, double edge) {
        if (!com.ironcolossi.Config.KAIJU_SEIZE.get() || !(target instanceof MechEntity m) || !m.isAlive() || m.getPinned() > 0 || m.getHeldId() >= 0 || m.isCarried()) return false;
        if (edge > 26 || cooldowns.getOrDefault("seize", 0) > 0 || random.nextInt(isEnraged() ? 30 : 50) != 0) return false;
        if (!canStartAttack(target, "seize")) return false;
        startAttack("seize");
        return true;
    }

    private int ripSide = -1;
    private static final int RIP_TICKS = 16;

    private void seizeTick(int t, LivingEntity target) {
        if (target == null) return;
        if (ripSide >= 0) {                                             // wrenching the arm: it comes off at the end
            if (target instanceof MechEntity m) {
                turnToward(m.getX(), m.getZ(), 2f);
                if (t == SEIZE_IMPACT + RIP_TICKS) {
                    m.tearOffArm(this, ripSide);
                    roarSound();
                    if (level() instanceof ServerLevel sl) ModNetwork.shake(sl, m.position(), 1.4f, 150);
                    ripSide = -1;
                }
            } else ripSide = -1;
            return;
        }
        double edge = edgeDistance(target);
        turnToward(target.getX(), target.getZ(), t < SEIZE_IMPACT ? 8f : 2f);
        if (t > 8 && t < SEIZE_IMPACT && edge > 4) walk(1.8f);          // the lunge
        if (t != SEIZE_IMPACT) return;
        if (!(target instanceof MechEntity m) || edge > 22 || m.getPinned() > 0) return;
        if (m.counterGrabbed()) {                                       // countered: the mech has it in a clinch
            triggerAnim("attack", "caught");
            m.startClinch(this);
            return;
        }
        if (m.getDodgeTime() > 0) return;                               // dodged clean
        if (m.armsLeft() > 0) {                                         // got it: grip, wrench, rip (synced animations)
            ripSide = m.armLost(0) ? 1 : m.armLost(1) ? 0 : random.nextInt(2);
            m.beginArmTear(this, ripSide, RIP_TICKS + 4);
            triggerAnim("attack", "seize_rip");
            playAt(ModSounds.voice(kaijuId(), "snarl"), 9f, 1f * 0.8f);
        } else {
            m.hurt(damageSources().mobAttack(this), dmg(90));
            roarSound();
            if (level() instanceof ServerLevel sl) ModNetwork.shake(sl, m.position(), 1.4f, 150);
        }
    }

    protected void startAttack(String name) {
        Attack a = attack(name);
        if (a == null) return;
        currentAttack = name;
        attackTick = 0;
        cooldowns.put(name, a.cooldown());
        triggerAnim("attack", name);
        if (!name.equals("roar")) playAt(ModSounds.voice(kaijuId(), "snarl"), 7f, 1f * (0.9f + random.nextFloat() * 0.2f));
        onAttackStart(name);
        if (getTarget() instanceof MechEntity m && m.isVehicle() && distanceTo(m) < 180) {   // warn the pilot
            int it = name.equals("seize") ? SEIZE_IMPACT : isUniversal(name) ? universalImpact(name, m) : impactTick(name);
            if (it > 0) {
                if (isProjectileAttack(name)) it += (int) Math.min(40, Math.max(0, edgeDistance(m)) / 2.6);
                m.telegraph(this, it, dodgeHint(name));
            }
        }
    }

    protected void onAttackStart(String name) {}

    /** Below 40% health a kaiju enrages: faster, attacks twice as often, and it lets the world know. */
    /** Event modifier: start the fight already enraged. */
    public void forceEnrage() { if (!isEnraged()) enrage(); }

    protected void enrage() {
        entityData.set(ENRAGED, true);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(ENRAGE_SPEED) == null)
            speed.addPermanentModifier(new AttributeModifier(ENRAGE_SPEED, "Kaiju enrage", 0.3, AttributeModifier.Operation.MULTIPLY_BASE));
        roarSound();
        if (level() instanceof ServerLevel sl) {
            TitanUtil.particles(sl, new DustParticleOptions(ichorColor(), 4f), position().add(0, 40, 0), 200, 15, 25, 15, 0.2);
            ModNetwork.shake(sl, position(), 1.5f, 200);
            for (ServerPlayer p : sl.players())
                if (p.distanceToSqr(this) < 300 * 300)
                    p.displayClientMessage(Component.translatable("message.ironcolossi.enraged", getDisplayName()).withStyle(net.minecraft.ChatFormatting.DARK_RED), true);
        }
    }

    private int calm;
    private boolean finishedOff;

    protected void tickEmerge() {
        int t = getEmerging() - 1;
        setEmerging(t);
        if (t == 78 && level() instanceof ServerLevel s0) {                       // arrival cutscene for everyone close by
            float hp = getMaxHealth();
            String cat = hp >= 1100 ? "Category V" : hp >= 900 ? "Category IV" : hp >= 700 ? "Category III" : "Category II";
            com.ironcolossi.network.CinematicPacket.near(s0, position(), 260, new com.ironcolossi.network.CinematicPacket(
                    com.ironcolossi.network.CinematicPacket.KAIJU_ARRIVAL, getId(), -1, position(), getDisplayName().getString(), cat + "  -  kaiju sighted"));
        }
        if (t == 0) calm = 40;                                                    // let the cutscene finish before it strikes
        setDeltaMovement(0, getDeltaMovement().y, 0);
        ServerLevel sl = (ServerLevel) level();
        if (t % 4 == 0 && t > 20) {
            TitanUtil.particles(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE, position(), 20, 14, 1, 14, 0.05);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION, position(), 4, 12, 1, 12, 0);
            ModNetwork.shake(sl, position(), 0.6f, 200);
        }
        if (t == 20) roarSound();
    }

    protected void wander() {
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

    protected void walk(float speedMul) {
        setSpeed((float) getAttributeValue(Attributes.MOVEMENT_SPEED) * speedMul);
        setZza(1f);
    }

    protected double edgeDistance(Entity t) {
        return Math.hypot(t.getX() - getX(), t.getZ() - getZ()) - getBbWidth() / 2 - t.getBbWidth() / 2;
    }

    protected float angleTo(double x, double z) {
        float want = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90f;
        return Mth.wrapDegrees(want - getYRot());
    }

    protected void turnToward(double x, double z, float maxStep) {
        float want = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90f;
        float yaw = Mth.approachDegrees(getYRot(), want, maxStep);
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    // ------------------------------------------------------------------ shared attack effects
    protected void roarSound() {
        playAt(ModSounds.voice(kaijuId(), "roar"), roarVolume(), 1f);
    }

    protected void playAt(SoundEvent s, float vol, float pitch) {
        Vec3 p = local(0, 55, -30);
        level().playSound(null, p.x, p.y, p.z, s, SoundSource.HOSTILE, vol, pitch);
    }

    /** Roar shockwave: knockback, a little damage, slowness/weakness/darkness for players. */
    protected void roarWave(double radius) {
        ServerLevel sl = (ServerLevel) level();
        Vec3 c = position();
        for (LivingEntity t : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 40, radius),
                t -> t.isAlive() && t != this && !(t instanceof KaijuEntity))) {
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
                TitanUtil.particles(sl, ParticleTypes.SONIC_BOOM, c.add(Math.cos(a) * ring * radius / 5, 2, Math.sin(a) * ring * radius / 5), 1, 0, 0, 0, 0);
            }
        }
        ModNetwork.shake(sl, c, 1.8f, 220);
    }

    // ------------------------------------------------------------------ ticking
    @Override
    public void tick() {
        super.tick();
        yBodyRot = getYRot();
        if (!level().isClientSide) {
            if (isHeld() && !(level().getEntity(getHeldBy()) instanceof MechEntity m && m.isAlive() && m.getHeldId() == getId())) setHeldBy(null);
            if (thrownBy >= 0) {
                thrownTicks++;
                if (!onGround()) thrownAirborne = true;
                else if (thrownAirborne || thrownTicks > 12) groundImpact(level().getEntity(thrownBy), 140, 8);
                if (thrownTicks > 120) groundImpact(level().getEntity(thrownBy), 140, 8);
            }
            double dx = getX() - lastX, dz = getZ() - lastZ;
            if (tickCount % 4 == 0 && isAlive() && getEmerging() <= 0 && onGround()) TitanUtil.crush(this, dx, dz);
            lastX = getX(); lastZ = getZ();
        } else {
            if (isHeld() && level().getEntity(getHeldBy()) instanceof MechEntity m) {     // follow the holder's hands smoothly
                Vec3 p = m.holdPoint(this);
                setPos(p.x, p.y, p.z);
                setYRot(m.getYRot() + 180f);
                yBodyRot = yHeadRot = getYRot();
            }
            double moved = Math.hypot(getX() - xo, getZ() - zo);
            clientSpeed = clientSpeed * 0.7 + moved * 0.3;
            clientTick(moved);
        }
    }

    protected void clientTick(double moved) {
        if (isEnraged() && tickCount % 2 == 0 && !isDeadOrDying()) {
            Vec3 p = position().add((random.nextDouble() - 0.5) * getBbWidth(), random.nextDouble() * getBbHeight(), (random.nextDouble() - 0.5) * getBbWidth());
            level().addAlwaysVisibleParticle(new DustParticleOptions(ichorColor(), 2.5f), p.x, p.y, p.z, 0, 0.05, 0);
        }
        if (onGround() && !isDeadOrDying() && getEmerging() <= 0 && !isFlailing()) {
            stepAccum += moved;
            if (stepAccum > (getMode() == 1 ? stride() * 0.7 : stride())) {
                stepAccum = 0;
                leftStep = !leftStep;
                MechEntity.footstep(this, local(leftStep ? footX() : -footX(), 0, 0), getMode() == 1 ? 1.0f : 0.7f);
            }
        }
    }

    @Override
    protected float tickHeadTurn(float yRot, float amount) {
        return amount;
    }

    private float deathYawFrom, deathYawTo;

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (deathTime == 1) {
            if (isHeld()) setHeldBy(null);
            if (!finishedOff && level() instanceof ServerLevel s0)
                com.ironcolossi.network.CinematicPacket.near(s0, position(), 200, new com.ironcolossi.network.CinematicPacket(
                        com.ironcolossi.network.CinematicPacket.KAIJU_DOWN, getId(), -1, position(), getDisplayName().getString() + " down", "Threat neutralised"));
            deathYawFrom = getYRot();
            deathYawTo = KaijuCarcassEntity.snap(getYRot());
        }
        if (deathTime <= 40) {                    // settle onto a quarter turn as it falls, so the carcass lines up
            float t = deathTime / 40f;
            float yaw = Mth.rotLerp(t * t * (3 - 2 * t), deathYawFrom, deathYawTo);
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
        if (!(level() instanceof ServerLevel sl)) return;
        if (deathTime == 40) {
            ModNetwork.shake(sl, position(), 2.2f, 220);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, local(-40, 10, 0), 4, 10, 4, 20, 0);
            level().playSound(null, getX(), getY(), getZ(), ModSounds.KAIJU_SLAM.get(), SoundSource.HOSTILE, 10f, 0.8f);
        }
        if (deathTime % 5 == 0) TitanUtil.particles(sl, ParticleTypes.POOF, position().add(0, 20, 0), 20, 12, 12, 12, 0.05);
        if (deathTime >= 90 && !isRemoved()) {
            TitanUtil.particles(sl, ParticleTypes.POOF, position().add(0, 6, 0), 120, 20, 4, 30, 0.05);
            level().playSound(null, getX(), getY(), getZ(), ModSounds.KAIJU_GROWL.get(), SoundSource.HOSTILE, 4f, roarPitch() * 0.6f);
            KaijuCarcassEntity.spawn(sl, this, deathYawTo);       // the body stays until someone clears it
            remove(RemovalReason.KILLED);
        }
    }

    /** Kaiju drop nothing when they die: the loot is in the carcass they leave behind. */
    @Override
    protected void dropFromLootTable(DamageSource source, boolean byPlayer) {}

    // ------------------------------------------------------------------ damage, boss bar, misc
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (getEmerging() > 0) return false;
        if (source.getEntity() instanceof KaijuEntity) return false; // kaiju don't fight each other
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !TitanUtil.isTitanDamage(source)) amount *= 0.3f;
        boolean weak = false;
        Vec3 at = source.getSourcePosition();
        if (at != null && source.getDirectEntity() instanceof TitanProjectile && at.distanceTo(headPoint()) < 14) {
            amount *= 1.6f;                                  // head shots hurt more
            weak = true;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && level() instanceof ServerLevel sl) {
            Vec3 p = at != null ? at : position().add(0, getBbHeight() * 0.5, 0);
            TitanUtil.particles(sl, new DustParticleOptions(ichorColor(), 3f), p, (int) Math.min(80, 10 + amount), 2, 2, 2, 0.4);
            if (weak) {
                TitanUtil.particles(sl, ParticleTypes.CRIT, p, 40, 2, 2, 2, 0.8);
                if (source.getEntity() instanceof MechEntity m && m.getControllingPassenger() instanceof ServerPlayer pilot)
                    pilot.displayClientMessage(Component.translatable("message.ironcolossi.weak_point").withStyle(net.minecraft.ChatFormatting.GOLD), true);
            }
        }
        return hurt;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING) || s.is(DamageTypes.DROWN)
                || s.is(DamageTypes.CACTUS) || s.is(DamageTypes.SWEET_BERRY_BUSH) || s.is(DamageTypes.FALL) || super.isInvulnerableTo(s);
    }

    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); bossEvent.addPlayer(player); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossEvent.removePlayer(player); }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bossEvent.setName(getDisplayName());
    }

    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushable() { return false; }
    /** Walking into a kaiju (or crowding it) never moves it; it can still shove small things aside. */
    @Override public void push(Entity other) {
        if (other instanceof KaijuEntity || other instanceof MechEntity || isPassengerOfSameVehicle(other) || other.noPhysics) return;
        double dx = other.getX() - getX(), dz = other.getZ() - getZ(), d = Math.max(Math.abs(dx), Math.abs(dz));
        if (d < 0.01 || other.isVehicle() || !other.isPushable()) return;
        d = Math.sqrt(d);
        other.push(dx / d * 0.05 / d, 0, dz / d * 0.05 / d);
    }
    @Override public void push(double x, double y, double z) {}
    /** Giants step over carcasses instead of snagging on them; people and small mobs still bump into them. */
    @Override public boolean canCollideWith(Entity other) { return !(other instanceof CarcassPart) && super.canCollideWith(other); }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected void doPush(Entity e) {}
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(60, 20, 70); }
    @Override public int getAmbientSoundInterval() { return 220; }
    @Override protected float getSoundVolume() { return 8f; }
    @Override public float getVoicePitch() { return 0.94f + random.nextFloat() * 0.12f; }
    @Override protected SoundEvent getAmbientSound() { return ModSounds.KAIJU_GROWL.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return ModSounds.voice(kaijuId(), "pain"); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.KAIJU_DEATH.get(); }

    @Override
    public void travel(Vec3 input) {
        if (isHeld()) { setDeltaMovement(Vec3.ZERO); return; }
        super.travel(input);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        if (isHeld()) return;                                // placed from the holder's hands on this side
        super.lerpTo(x, y, z, yRot, xRot, steps, teleport);
    }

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

    // ------------------------------------------------------------------ GeckoLib
    protected String anim(String name) { return "animation." + kaijuId() + "." + name; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = RawAnimation.begin().thenLoop(anim("idle"));
        RawAnimation walk = RawAnimation.begin().thenLoop(anim("walk"));
        RawAnimation run = RawAnimation.begin().thenLoop(anim("run"));
        RawAnimation emerge = RawAnimation.begin().thenPlay(anim("emerge"));
        RawAnimation death = RawAnimation.begin().thenPlayAndHold(anim("death"));
        RawAnimation held = RawAnimation.begin().thenLoop(anim("held"));
        controllers.add(new AnimationController<>(this, "main", 6, state -> {
            if (isFlailing() && !isDeadOrDying()) { state.getController().setAnimationSpeed(1.0); return state.setAndContinue(held); }
            return mainAnim(state, idle, walk, run, emerge, death);
        }));
        AnimationController<KaijuEntity> attack = new AnimationController<>(this, "attack", 3, s -> PlayState.STOP);
        for (Attack a : allAttacks()) attack.triggerableAnim(a.name(), RawAnimation.begin().thenPlay(anim(a.name())));
        for (String r : new String[]{"flinch", "stagger", "knockdown", "seize_rip", "caught"}) attack.triggerableAnim(r, RawAnimation.begin().thenPlay(anim(r)));
        attack.triggerableAnim("grapple", RawAnimation.begin().thenLoop(anim("grapple")));
        controllers.add(attack);
    }

    protected PlayState mainAnim(AnimationState<KaijuEntity> state, RawAnimation idle, RawAnimation walk, RawAnimation run,
                                 RawAnimation emerge, RawAnimation death) {
        if (isDeadOrDying()) return state.setAndContinue(death);
        if (getEmerging() > 0) { state.getController().setAnimationSpeed(1.0); return state.setAndContinue(emerge); }
        if (getMode() >= 1) { state.getController().setAnimationSpeed(1.0); return state.setAndContinue(run); }
        if (clientSpeed > 0.04) {
            state.getController().setAnimationSpeed(Mth.clamp(clientSpeed * 1.2, 0.35, 2.0));
            return state.setAndContinue(walk);
        }
        state.getController().setAnimationSpeed(1.0);
        return state.setAndContinue(idle);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    /** Places this kaiju so it bursts out of the ground (or swoops down) about 70 blocks in front of the given entity. */
    public void arriveNear(ServerLevel level, Entity near) {
        Vec3 look = near.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : flat.normalize();
        double x = near.getX() + flat.x * 70, z = near.getZ() + flat.z * 70;
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        float yaw = (float) (Mth.atan2(near.getZ() - z, near.getX() - x) * Mth.RAD_TO_DEG) - 90f;
        moveTo(x, y + arrivalHeight(), z, yaw, 0);
        yBodyRot = yaw;
        yHeadRot = yaw;
        setEmerging(80);
        level.addFreshEntity(this);
    }

    protected double arrivalHeight() { return 0; }
}
