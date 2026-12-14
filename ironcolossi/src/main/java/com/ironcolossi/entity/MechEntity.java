package com.ironcolossi.entity;

import com.ironcolossi.Config;
import com.ironcolossi.client.ClientShake;
import com.ironcolossi.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.fml.DistExecutor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A pilotable war mech (~80 blocks tall). One class drives every mech; the {@link MechSpec} decides its stats and
 * model, while the weapon loadout and paint can be changed from the cockpit menu (the pilot sits in the head).
 */
public class MechEntity extends PathfinderMob implements GeoEntity, PlayerRideableJumping {
    public static final int SLOTS = 5;
    public static final String[] LIVERIES = {"Factory", "Ash Grey", "Crimson", "Cobalt", "Jungle", "Midnight", "Gold Leaf"};
    public static final float[][] LIVERY_TINT = {{1f, 1f, 1f}, {0.78f, 0.78f, 0.8f}, {1f, 0.68f, 0.66f}, {0.68f, 0.78f, 1f},
            {0.74f, 0.95f, 0.7f}, {0.5f, 0.52f, 0.64f}, {1f, 0.88f, 0.55f}};

    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<Integer>[] COOLDOWN = new EntityDataAccessor[SLOTS];
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<Integer>[] LOADOUT = new EntityDataAccessor[SLOTS];
    static {
        for (int i = 0; i < SLOTS; i++) COOLDOWN[i] = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
        for (int i = 0; i < SLOTS; i++) LOADOUT[i] = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    }
    private static final EntityDataAccessor<Integer> ACTIVE = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BLADE_OUT = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> FORTIFIED = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIVERY = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BOOSTING = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LOCK = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** True while an airlift formation is carrying this mech on its cables. */
    private static final EntityDataAccessor<Boolean> CARRIED = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
    /** Dodge charges left, and ticks of the current dodge (the mech can't be hit while it lasts). */
    private static final EntityDataAccessor<Integer> DODGES = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DODGE_TIME = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    public static final int MAX_DODGES = 2, DODGE_RECHARGE = 70, DODGE_IFRAMES = 12;
    private int dodgeRecharge;
    /** Client side, while this mech is piloted here: remaining dodge ticks and the dodge velocity. */
    public int dodgeTicks;
    public Vec3 dodgeVel = Vec3.ZERO;

    private final MechSpec spec;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final RawAnimation idle, walk, run, death, hang;

    private int weaponTick;
    private Vec3 aim;
    private final Set<Integer> hitThisMove = new HashSet<>();
    private double lastX, lastZ;

    // piloting state (lives on the controlling client; mirrored to the server where it matters)
    private Vec3 smoothInput = Vec3.ZERO;
    private float pendingJump;
    public boolean freeLook;
    public float boostEnergy = 100;

    // client-side visuals
    public double clientSpeed;
    private double stepAccum;
    private boolean leftStep;
    private double visualY = Double.NaN, visualYO = Double.NaN;

    public MechEntity(EntityType<? extends PathfinderMob> type, Level level, MechSpec spec) {
        super(type, level);
        this.spec = spec;
        this.idle = RawAnimation.begin().thenLoop(anim("idle"));
        this.walk = RawAnimation.begin().thenLoop(anim("walk"));
        this.run = RawAnimation.begin().thenLoop(anim("run"));
        this.death = RawAnimation.begin().thenPlayAndHold(anim("death"));
        this.hang = RawAnimation.begin().thenLoop(anim("hang"));
        for (int i = 0; i < SLOTS; i++) entityData.set(LOADOUT[i], spec.weapons().get(i).ordinal());
        setMaxUpStep(9f);
        setPersistenceRequired();
        this.noCulling = true;
        this.xpReward = 0;
    }

    private String anim(String name) { return "animation." + spec.id() + "." + name; }

    public MechSpec getSpec() { return spec; }

    public static AttributeSupplier.Builder createAttributes(MechSpec spec) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, spec.maxHealth())
                .add(Attributes.MOVEMENT_SPEED, spec.speed())
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 20)
                .add(Attributes.ARMOR_TOUGHNESS, 12)
                .add(Attributes.FOLLOW_RANGE, 64)
                .add(ForgeMod.SWIM_SPEED.get(), 6.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        for (EntityDataAccessor<Integer> a : COOLDOWN) entityData.define(a, 0);
        for (int i = 0; i < SLOTS; i++) entityData.define(LOADOUT[i], i);
        entityData.define(ACTIVE, -1);
        entityData.define(BLADE_OUT, false);
        entityData.define(FORTIFIED, 0);
        entityData.define(LIVERY, 0);
        entityData.define(BOOSTING, false);
        entityData.define(LOCK, -1);
        entityData.define(CARRIED, false);
        entityData.define(DODGES, MAX_DODGES);
        entityData.define(DODGE_TIME, 0);
    }

    public int getCooldown(int slot) { return entityData.get(COOLDOWN[slot]); }
    private void setCooldown(int slot, int v) { entityData.set(COOLDOWN[slot], v); }
    public int getActiveSlot() { return entityData.get(ACTIVE); }
    public WeaponType getWeapon(int slot) {
        WeaponType[] all = WeaponType.values();
        return all[Math.floorMod(entityData.get(LOADOUT[slot]), all.length)];
    }
    public void setWeapon(int slot, WeaponType w) {
        if (slot < 0 || slot >= SLOTS || getActiveSlot() >= 0) return;
        entityData.set(LOADOUT[slot], w.ordinal());
        setCooldown(slot, 40);
    }
    public WeaponType getActiveWeapon() { int s = getActiveSlot(); return s >= 0 && s < SLOTS ? getWeapon(s) : null; }
    public boolean isBladeOut() { return entityData.get(BLADE_OUT); }
    public int getFortified() { return entityData.get(FORTIFIED); }
    public int getLivery() { return Math.floorMod(entityData.get(LIVERY), LIVERIES.length); }
    public void setLivery(int l) { entityData.set(LIVERY, Math.floorMod(l, LIVERIES.length)); }
    public boolean isBoosting() { return entityData.get(BOOSTING); }
    public void setBoosting(boolean b) { entityData.set(BOOSTING, b); }
    public void setAim(Vec3 aim) { this.aim = aim; }
    public int getLockId() { return entityData.get(LOCK); }
    public void setLockId(int id) { entityData.set(LOCK, id); }

    /** The locked-on target, if it is still valid. */
    public LivingEntity getLockTarget() {
        int id = getLockId();
        if (id < 0) return null;
        Entity e = level().getEntity(id);
        if (e instanceof LivingEntity le && le.isAlive() && le.distanceToSqr(this) < 500 * 500) return le;
        return null;
    }

    public int getDodges() { return entityData.get(DODGES); }
    public int getDodgeTime() { return entityData.get(DODGE_TIME); }

    /**
     * Server side of a dodge (dir: 0 left, 1 right, 2 back, 3 forward). The pilot's client has already moved the mech;
     * here a charge is spent and the mech becomes untouchable for a moment.
     */
    public void serverDodge(int dir) {
        if (!(level() instanceof ServerLevel sl) || getDodges() <= 0 || isCarried() || !isAlive()) return;
        entityData.set(DODGES, getDodges() - 1);
        entityData.set(DODGE_TIME, DODGE_IFRAMES);
        triggerAnim("attack", dir == 0 ? "dodge_left" : dir == 1 ? "dodge_right" : "dodge_back");
        Vec3 side = TitanUtil.local(this, dir == 0 ? -spec.width() / TitanUtil.K / 2 : dir == 1 ? spec.width() / TitanUtil.K / 2 : 0, 30, dir >= 2 ? 6 : 0);
        TitanUtil.particles(sl, ParticleTypes.FLAME, side, 40, 2, 4, 2, 0.15);
        TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, side, 30, 3, 5, 3, 0.08);
        TitanUtil.particles(sl, ParticleTypes.CLOUD, position().add(0, 1, 0), 60, 8, 0.5, 8, 0.25);
        playAt(SoundEvents.FIREWORK_ROCKET_LAUNCH, 30, 6f, 0.5f);
        playAt(SoundEvents.PISTON_EXTEND, 10, 5f, 0.4f);
    }

    // ------------------------------------------------------------------ piloting
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
    }

    public boolean isCarried() { return entityData.get(CARRIED); }

    /** Hooked onto (or released from) an airlift: no gravity, no walking, no boarding while it hangs. */
    public void setCarried(boolean carried) {
        if (carried != isCarried()) entityData.set(CARRIED, carried);
        setNoGravity(carried);
        if (carried) {
            setDeltaMovement(Vec3.ZERO);
            fallDistance = 0;
        }
    }

    @Override
    public void travel(Vec3 input) {
        if (isCarried()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.travel(input);
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) com.ironcolossi.world.MechDirectory.get(sl.getServer()).remove(getUUID());
    }

    public void board(Player player) {
        if (isVehicle() || !isAlive() || level().isClientSide || isCarried()) return;
        player.startRiding(this);
        com.ironcolossi.world.MechDirectory.get(((ServerLevel) level()).getServer()).recordPilot(this, player);
        Vec3 c = cockpit();
        level().playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 3f, 0.6f);
        level().playSound(null, c.x, c.y, c.z, SoundEvents.PISTON_CONTRACT, SoundSource.NEUTRAL, 3f, 0.5f);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.IRON_BLOCK) || stack.is(Items.NETHERITE_INGOT)) {
            if (getHealth() >= getMaxHealth()) return InteractionResult.PASS;
            if (!level().isClientSide) {
                heal(stack.is(Items.NETHERITE_INGOT) ? getMaxHealth() : 80);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level().playSound(null, getX(), getY() + 30, getZ(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 4f, 0.5f);
                TitanUtil.particles((ServerLevel) level(), ParticleTypes.ELECTRIC_SPARK, position().add(0, 40, 0), 120, 6, 25, 6, 0.4);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!isAlive()) return InteractionResult.PASS;
        if (isCarried()) {                                   // can't climb aboard a mech hanging from an airlift
            if (!level().isClientSide) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.ironcolossi.mech_in_transit"), true);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!isVehicle()) {                                  // climb into the cockpit in the head
            board(player);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        if (isControlledByLocalInstance()) {
            float want = player.getYRot();
            LivingEntity lock = getLockTarget();
            if (lock != null) want = (float) (Mth.atan2(lock.getZ() - getZ(), lock.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
            float rate = spec == MechSpec.SKYLANCE ? 5f : spec == MechSpec.IRONROOT_GOLIATH ? 2.6f : 3.6f;
            if (!freeLook || lock != null) {
                float yaw = Mth.approachDegrees(getYRot(), want, rate);
                setYRot(yaw);
                yRotO = yaw;
                yBodyRot = yaw;
            }
            if (pendingJump > 0 && onGround()) {
                Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
                double power = (spec == MechSpec.SKYLANCE ? 1.4 : 1.0) * (0.6 + 0.6 * pendingJump);
                setDeltaMovement(getDeltaMovement().add(fwd.scale(0.6 * pendingJump)).add(0, power, 0));
                hasImpulse = true;
            }
            pendingJump = 0;
        }
        yHeadRot = getYRot() + Mth.clamp(Mth.wrapDegrees(player.getYRot() - getYRot()), -60f, 60f);
        setXRot(player.getXRot() * 0.5f);
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 input) {
        WeaponType w = getActiveWeapon();
        Vec3 raw = Vec3.ZERO;
        if (!isDeadOrDying() && w != WeaponType.QUAKE_STOMP && w != WeaponType.FORTIFY && w != WeaponType.SEISMIC_SLAM) {
            float forward = player.zza;
            if (forward < 0) forward *= 0.55f;
            raw = new Vec3(player.xxa * 0.7f, 0, forward);
        }
        // heavy machines ramp up and coast down instead of starting and stopping instantly
        double k = raw.lengthSqr() > smoothInput.lengthSqr() ? 0.12 : 0.08;
        smoothInput = smoothInput.add(raw.subtract(smoothInput).scale(k));
        if (smoothInput.lengthSqr() < 1.0E-4) smoothInput = Vec3.ZERO;
        return smoothInput;
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        double s = getAttributeValue(Attributes.MOVEMENT_SPEED) * Config.MECH_SPEED_MULTIPLIER.get();
        if (isBoosting()) s *= 1.75;
        if (getActiveSlot() >= 0) s *= 0.5;
        return (float) s;
    }

    // jump jets (hold and release jump while piloting)
    @Override public void onPlayerJump(int power) { if (power > 0) pendingJump = Math.min(1f, power / 90f); }
    @Override public boolean canJump() { return isAlive() && getActiveSlot() < 0 && onGround(); }
    @Override public void handleStopJump() {}
    @Override
    public void handleStartJump(int power) {
        if (level() instanceof ServerLevel sl) {
            playAt(SoundEvents.FIREWORK_ROCKET_LAUNCH, 30, 6f, 0.4f);
            playAt(SoundEvents.BLAZE_SHOOT, 30, 5f, 0.5f);
            TitanUtil.particles(sl, ParticleTypes.FLAME, position().add(0, 2, 0), 80, spec.width() / 3, 1, spec.width() / 3, 0.1);
            TitanUtil.particles(sl, ParticleTypes.CLOUD, position().add(0, 1, 0), 60, spec.width() / 2, 0.5, spec.width() / 2, 0.2);
            triggerAnim("attack", "jump");
        }
    }

    public Vec3 cockpit() { return TitanUtil.local(this, 0, spec.cockpitY(), spec.cockpitZ()); }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        Vec3 c = cockpit();
        move.accept(passenger, c.x, c.y - passenger.getEyeHeight(), c.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return groundInFront();
    }

    public Vec3 groundInFront() {
        Vec3 front = TitanUtil.local(this, 0, 0, -(spec.width() / TitanUtil.K / 2 + 8));
        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(front.x), Mth.floor(front.z));
        return new Vec3(front.x, Math.max(y, getY()), front.z);
    }

    @Override
    public void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (passenger instanceof LivingEntity le && !level().isClientSide)
            le.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
        setBoosting(false);
        setLockId(-1);
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return hasPassenger(attacker);
    }

    // ------------------------------------------------------------------ weapons
    public void tryFire(int slot, Player pilot) {
        if (slot < 0 || slot >= SLOTS) return;
        if (getActiveSlot() >= 0 || getCooldown(slot) > 0 || isDeadOrDying()) return;
        WeaponType w = getWeapon(slot);
        entityData.set(ACTIVE, slot);
        weaponTick = 0;
        hitThisMove.clear();
        setCooldown(slot, w.cooldown);
        triggerAnim("attack", w.anim);
        switch (w) {
            case PLASMA_LANCE, LANCE_BURST -> playAt(SoundEvents.BEACON_POWER_SELECT, spec.shoulderY(), 5f, 0.5f);
            case ARC_BLADE, TWIN_BLADES -> { entityData.set(BLADE_OUT, true); playAt(SoundEvents.ARMOR_EQUIP_NETHERITE, 40, 5f, 0.5f); }
            case HORNET_MISSILES, FLAK_BARRAGE -> playAt(SoundEvents.PISTON_EXTEND, spec.podY(), 5f, 0.5f);
            case JET_DASH, SKY_LEAP -> { playAt(SoundEvents.FIREWORK_ROCKET_LAUNCH, 40, 6f, 0.4f); playAt(SoundEvents.BLAZE_SHOOT, 40, 5f, 0.5f); }
            case FLAMETHROWER, INFERNO_BURST, MAGMA_MORTAR -> playAt(SoundEvents.FIRECHARGE_USE, spec.shoulderY(), 6f, 0.5f);
            default -> playAt(SoundEvents.IRON_GOLEM_ATTACK, 50, 5f, 0.4f);
        }
    }

    private void tickWeapon() {
        WeaponType w = getActiveWeapon();
        if (w == null) return;
        int t = ++weaponTick;
        Player pilot = getControllingPassenger() instanceof Player p ? p : null;
        ServerLevel sl = (ServerLevel) level();
        boolean done = t >= w.duration;
        switch (w) {
            case HAMMER_FIST -> { if (t == 9) punch(sl); }
            case PLASMA_LANCE -> { if (t == 15) shoot(TitanProjectile.Kind.PLASMA, muzzle(), 3.4, 0, SoundEvents.WARDEN_SONIC_BOOM, 1.4f); }
            case ARC_BLADE -> { if (t == 12) bladeSweep(sl, 110, 26); }
            case TWIN_BLADES -> { if (t == 11) bladeSweep(sl, 150, 34); }
            case HORNET_MISSILES -> { if (t >= 10 && t <= 30 && (t - 10) % 4 == 0) missiles(sl, pilot); }
            case QUAKE_STOMP -> { if (t == 15) stomp(sl, TitanUtil.local(this, spec.footX(), 0, -4), 30, 45); }
            case SEISMIC_SLAM -> { if (t == 15) slam(sl); }
            case FLAK_BARRAGE -> {
                if (t >= 6 && t <= 34 && t % 2 == 0) {
                    Vec3 pod = TitanUtil.local(this, (t % 4 == 0 ? 1 : -1) * spec.podX(), spec.podY(), spec.podZ() - 8);
                    shoot(TitanProjectile.Kind.FLAK, pod, 4.0, 0.05, SoundEvents.GENERIC_EXPLODE, 1.8f);
                }
            }
            case FORTIFY -> { if (t == 7) fortify(sl); }
            case LANCE_BURST -> { if (t >= 6 && t <= 27 && (t - 6) % 3 == 0) shoot(TitanProjectile.Kind.BEAM, muzzle(), 5.0, 0.02, SoundEvents.BEACON_DEACTIVATE, 1.8f); }
            case JET_DASH -> {
                if (t % 2 == 0 && t <= 16) {
                    contactHit(sl, 80);
                    TitanUtil.particles(sl, ParticleTypes.FLAME, TitanUtil.local(this, 0, 50, 10), 20, 3, 6, 3, 0.1);
                }
            }
            case SKY_LEAP -> {
                if (!onGround()) TitanUtil.particles(sl, ParticleTypes.FLAME, TitanUtil.local(this, 0, 40, 8), 12, 4, 8, 4, 0.05);
                if (t > 10 && onGround()) { stomp(sl, position(), 34, 80); done = true; }
            }
            case FLAMETHROWER -> { if (t >= 8 && t <= 44 && t % 2 == 0) flame(sl, t); }
            case MAGMA_MORTAR -> { if (t == 16 || t == 20 || t == 24) mortar(sl); }
            case INFERNO_BURST -> { if (t == 16) inferno(sl); }
        }
        if (done) {
            entityData.set(ACTIVE, -1);
            entityData.set(BLADE_OUT, false);
        }
    }

    private float dmg(float base) { return (float) (base * Config.MECH_DAMAGE_MULTIPLIER.get()); }

    /** Right-hand weapon muzzle with the arm raised and pointing forward. */
    public Vec3 muzzle() { return TitanUtil.local(this, -spec.armX(), spec.shoulderY() - 2, -(spec.reach() + 4)); }

    public Vec3 aimPoint() {
        LivingEntity lock = getLockTarget();
        if (lock instanceof KaijuEntity k) return k.headPoint();          // locked: go for the weak point
        if (lock != null) return lock.getBoundingBox().getCenter();
        if (aim != null && aim.distanceToSqr(position()) < 600 * 600) return aim;
        return TitanUtil.local(this, 0, 30, -200);
    }

    /** Aim point with target leading for a projectile of the given speed. */
    private Vec3 leadAim(Vec3 from, double speed) {
        LivingEntity lock = getLockTarget();
        Vec3 p = aimPoint();
        if (lock == null) return p;
        double t = from.distanceTo(p) / Math.max(0.5, speed);
        Vec3 v = new Vec3(lock.getX() - lock.xo, lock.getY() - lock.yo, lock.getZ() - lock.zo);
        return p.add(v.scale(t));
    }

    private void shoot(TitanProjectile.Kind kind, Vec3 from, double speed, double spread, SoundEvent sound, float pitch) {
        Vec3 dir = leadAim(from, speed).subtract(from).normalize()
                .add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread).normalize();
        TitanProjectile.shoot(this, kind, from, dir.scale(speed));
        ServerLevel sl = (ServerLevel) level();
        TitanUtil.particles(sl, kind == TitanProjectile.Kind.FLAK ? ParticleTypes.SMOKE : ParticleTypes.END_ROD, from, 25, 1, 1, 1, 0.3);
        sl.playSound(null, from.x, from.y, from.z, sound, SoundSource.NEUTRAL, kind == TitanProjectile.Kind.PLASMA ? 7f : 4f, pitch);
        if (kind == TitanProjectile.Kind.PLASMA) ModNetwork.shake(sl, from, 0.5f, 60);
    }

    private void punch(ServerLevel sl) {
        Vec3 fist = TitanUtil.local(this, spec.armX(), spec.shoulderY(), -spec.reach());
        TitanUtil.hurtArea(this, TitanUtil.boxAt(TitanUtil.local(this, spec.armX() * 0.6, spec.shoulderY() - 12, -(spec.reach() - 10)), 16, 34, 16), dmg(75), 3.0, 0.6);
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, fist, 1, 0, 0, 0, 0);
        TitanUtil.particles(sl, ParticleTypes.CRIT, fist, 80, 3, 3, 3, 0.8);
        sl.playSound(null, fist.x, fist.y, fist.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 6f, 0.6f);
        sl.playSound(null, fist.x, fist.y, fist.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 6f, 0.4f);
        ModNetwork.shake(sl, fist, 0.8f, 100);
    }

    private void bladeSweep(ServerLevel sl, float damage, double halfWidth) {
        TitanUtil.hurtArea(this, TitanUtil.boxAt(TitanUtil.local(this, 0, 40, -30), halfWidth, 40, 20), dmg(damage), 2.5, 0.3);
        for (int i = -4; i <= 4; i++) {
            Vec3 p = TitanUtil.local(this, i * 6, 42 - Math.abs(i), -32 + Math.abs(i) * 2);
            TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, p, 2, 1, 1, 1, 0);
            TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, p, 10, 2, 2, 2, 0.3);
        }
        playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 40, 8f, 0.4f);
        playAt(SoundEvents.TRIDENT_RIPTIDE_3, 40, 5f, 0.6f);
        ModNetwork.shake(sl, position(), 0.5f, 80);
    }

    private void missiles(ServerLevel sl, Player pilot) {
        Vec3 target = aimPoint();
        Entity homing = missileTarget(pilot);
        for (int side : new int[]{-1, 1}) {
            Vec3 pod = TitanUtil.local(this, side * spec.podX(), spec.podY(), spec.podZ());
            Vec3 launch = new Vec3(random.nextGaussian() * 0.15, 1.2, random.nextGaussian() * 0.15).add(getLookAngle().scale(0.3));
            TitanProjectile.shoot(this, TitanProjectile.Kind.MISSILE, pod, launch).homeOn(homing, target);
            TitanUtil.particles(sl, ParticleTypes.CLOUD, pod, 10, 1, 1, 1, 0.1);
        }
        playAt(SoundEvents.FIREWORK_ROCKET_LAUNCH, spec.podY(), 6f, 0.6f);
    }

    private Entity missileTarget(Player pilot) {
        LivingEntity lock = getLockTarget();
        if (lock != null) return lock;
        Vec3 target = aimPoint();
        Vec3 eye = cockpit();
        Vec3 look = target.subtract(eye).normalize();
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(250),
                        e -> e.isAlive() && e != this && !hasPassenger(e) && (e instanceof Enemy || e instanceof KaijuEntity))
                .stream()
                .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > 0.85)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(target)))
                .orElse(null);
    }

    private void stomp(ServerLevel sl, Vec3 foot, double radius, float damage) {
        TitanUtil.shockwave(this, foot, radius, 25, dmg(damage), 2.5, 1.2);
        groundRing(sl, foot, radius);
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, foot, 2, 4, 0, 4, 0);
        TitanUtil.particles(sl, ParticleTypes.CLOUD, foot, 120, radius / 2, 1, radius / 2, 0.25);
        sl.playSound(null, foot.x, foot.y, foot.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 9f, 0.5f);
        sl.playSound(null, foot.x, foot.y, foot.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 8f, 0.3f);
        ModNetwork.shake(sl, foot, 1.6f, 160);
    }

    private void groundRing(ServerLevel sl, Vec3 c, double radius) {
        BlockState ground = sl.getBlockState(BlockPos.containing(c.x, c.y - 0.5, c.z));
        if (ground.isAir()) ground = Blocks.DIRT.defaultBlockState();
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        for (int i = 0; i < 48; i++) {
            double a = i / 48.0 * Math.PI * 2;
            for (double r = 6; r <= radius; r += 7) {
                TitanUtil.particles(sl, dust, c.add(Math.cos(a) * r, 0.5, Math.sin(a) * r), 3, 0.5, 0.3, 0.5, 0.3);
            }
        }
    }

    private void slam(ServerLevel sl) {
        Vec3 c = TitanUtil.local(this, 0, 0, -(spec.reach() + 6));
        stomp(sl, c, 36, 90);
        // a fissure that runs forward along the ground
        for (int k = 1; k <= 8; k++) {
            Vec3 p = TitanUtil.local(this, 0, 0, -(spec.reach() + 6 + k * 8));
            TitanUtil.hurtArea(this, TitanUtil.boxAt(p.add(0, 4, 0), 7, 8, 7), dmg(40), 0.5, 1.4);
            groundRing(sl, p, 6);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION, p, 2, 2, 0.5, 2, 0);
        }
    }

    private void fortify(ServerLevel sl) {
        entityData.set(FORTIFIED, 200);
        TitanUtil.particles(sl, ParticleTypes.TOTEM_OF_UNDYING, position().add(0, 40, 0), 300, 10, 25, 10, 0.5);
        playAt(SoundEvents.BEACON_ACTIVATE, 40, 6f, 0.4f);
        playAt(SoundEvents.ANVIL_PLACE, 40, 6f, 0.4f);
    }

    private void contactHit(ServerLevel sl, float damage) {
        AABB box = TitanUtil.boxAt(TitanUtil.local(this, 0, 35, -(spec.width() / TitanUtil.K / 2 + 6)), spec.width() / 2 + 4, 35, 10);
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !TitanUtil.isFriendly(this, e))) {
            if (hitThisMove.add(e.getId())) {
                e.hurt(damageSources().mobAttack(this), dmg(damage));
                TitanUtil.push(e, position(), 4.0, 1.0);
                ModNetwork.shake(sl, e.position(), 1.0f, 100);
            }
        }
    }

    private void flame(ServerLevel sl, int t) {
        Vec3 from = muzzle();
        Vec3 dir = aimPoint().subtract(from).normalize();
        for (int k = 1; k <= 7; k++) {
            Vec3 p = from.add(dir.scale(k * 8));
            double r = 3 + k * 1.6;
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(r),
                    e -> e.isAlive() && !TitanUtil.isFriendly(this, e))) {
                e.hurt(damageSources().mobAttack(this), dmg(9));
                e.setSecondsOnFire(6);
            }
            TitanUtil.particles(sl, ParticleTypes.FLAME, p, 8, r * 0.4, r * 0.4, r * 0.4, 0.06);
            if (k % 2 == 0) TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, p, 2, r * 0.3, r * 0.3, r * 0.3, 0.02);
            if (k == 7 && random.nextFloat() < 0.3f) igniteNear(sl, p);
        }
        TitanUtil.particles(sl, ParticleTypes.LAVA, from, 2, 1, 1, 1, 0);
        if (t % 4 == 0) sl.playSound(null, from.x, from.y, from.z, SoundEvents.BLAZE_SHOOT, SoundSource.NEUTRAL, 5f, 0.5f);
    }

    private void igniteNear(ServerLevel sl, Vec3 p) {
        if (!sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || !Config.TITANS_CRUSH_BLOCKS.get()) return;
        BlockPos pos = BlockPos.containing(p);
        for (int i = 0; i < 12 && pos.getY() > sl.getMinBuildHeight(); i++) {
            if (!sl.getBlockState(pos.below()).isAir()) break;
            pos = pos.below();
        }
        if (sl.getBlockState(pos).isAir()) sl.setBlockAndUpdate(pos, BaseFireBlock.getState(sl, pos));
    }

    private void mortar(ServerLevel sl) {
        Vec3 from = TitanUtil.local(this, -spec.armX(), spec.shoulderY() + 10, -(spec.reach() - 10));
        Vec3 to = aimPoint();
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        double flat = Math.hypot(dx, dz);
        double ticks = Mth.clamp(flat / 2.0, 12, 70);
        double g = TitanProjectile.MAGMA_GRAVITY;
        Vec3 v = new Vec3(dx / ticks, (dy + 0.5 * g * ticks * ticks) / ticks, dz / ticks)
                .add(random.nextGaussian() * 0.05, 0, random.nextGaussian() * 0.05);
        TitanProjectile.shoot(this, TitanProjectile.Kind.MAGMA, from, v);
        TitanUtil.particles(sl, ParticleTypes.LAVA, from, 10, 1.5, 1.5, 1.5, 0);
        sl.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 5f, 1.2f);
        ModNetwork.shake(sl, from, 0.4f, 60);
    }

    private void inferno(ServerLevel sl) {
        Vec3 c = position();
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(36, 10, 36),
                e -> e.isAlive() && !TitanUtil.isFriendly(this, e))) e.setSecondsOnFire(8);
        TitanUtil.shockwave(this, c, 36, 40, dmg(60), 3.0, 0.8);
        for (int ring = 1; ring <= 3; ring++) {
            for (int i = 0; i < 40; i++) {
                double a = i / 40.0 * Math.PI * 2, r = ring * 11;
                TitanUtil.particles(sl, ParticleTypes.FLAME, c.add(Math.cos(a) * r, 2 + ring * 6, Math.sin(a) * r), 6, 1, 1, 1, 0.08);
            }
        }
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, c.add(0, 40, 0), 3, 6, 10, 6, 0);
        playAt(SoundEvents.GENERIC_EXPLODE, 40, 9f, 0.5f);
        playAt(SoundEvents.BLAZE_SHOOT, 40, 8f, 0.4f);
        ModNetwork.shake(sl, c, 1.4f, 150);
    }

    private void playAt(SoundEvent s, double heightPx, float vol, float pitch) {
        Vec3 p = TitanUtil.local(this, 0, heightPx, 0);
        level().playSound(null, p.x, p.y, p.z, s, SoundSource.NEUTRAL, vol, pitch);
    }

    // ------------------------------------------------------------------ ticking
    @Override
    public void tick() {
        super.tick();
        yBodyRot = getYRot();
        if (!level().isClientSide) {
            for (int i = 0; i < SLOTS; i++) if (getCooldown(i) > 0) setCooldown(i, getCooldown(i) - 1);
            if (getFortified() > 0) entityData.set(FORTIFIED, getFortified() - 1);
            tickWeapon();
            double dx = getX() - lastX, dz = getZ() - lastZ;
            if (tickCount % 4 == 0 && isAlive() && !isCarried()) TitanUtil.crush(this, dx, dz);
            if (tickCount % 100 == 0) com.ironcolossi.world.MechDirectory.get(((ServerLevel) level()).getServer()).update(this);
            lastX = getX(); lastZ = getZ();
            if (getDodgeTime() > 0) entityData.set(DODGE_TIME, getDodgeTime() - 1);
            if (getDodges() < MAX_DODGES && ++dodgeRecharge >= DODGE_RECHARGE) {
                dodgeRecharge = 0;
                entityData.set(DODGES, getDodges() + 1);
            }
            if (getLockTarget() == null && getLockId() >= 0) setLockId(-1);
            if (isBoosting() && tickCount % 3 == 0) {
                ServerLevel sl = (ServerLevel) level();
                TitanUtil.particles(sl, ParticleTypes.FLAME, TitanUtil.local(this, 0, 48, 14), 10, 3, 4, 2, 0.05);
                TitanUtil.particles(sl, ParticleTypes.SMOKE, TitanUtil.local(this, 0, 48, 16), 6, 3, 4, 2, 0.05);
            }
        } else {
            if (dodgeTicks > 0 && isControlledByLocalInstance()) {      // keep the dodge going for a few ticks
                dodgeTicks--;
                setDeltaMovement(dodgeVel.x, getDeltaMovement().y, dodgeVel.z);
            }
            clientTick();
        }
    }

    private void clientTick() {
        double moved = Math.hypot(getX() - xo, getZ() - zo);
        clientSpeed = clientSpeed * 0.7 + moved * 0.3;
        // smooth out the instant step-ups that a 9-block step height would otherwise cause
        visualYO = Double.isNaN(visualY) ? getY() : visualY;
        if (Double.isNaN(visualY) || Math.abs(getY() - visualY) > 14 || isCarried()) visualY = getY();
        else visualY += (getY() - visualY) * 0.3;
        float hp = getHealth() / getMaxHealth();
        if (hp < 0.6f && isAlive() && tickCount % (hp < 0.3f ? 2 : 5) == 0) {
            Vec3 p = TitanUtil.local(this, (random.nextDouble() - 0.5) * 30, 20 + random.nextDouble() * 50, (random.nextDouble() - 0.5) * 14);
            level().addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 0, 0.12, 0);
            if (hp < 0.4f) level().addAlwaysVisibleParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, random.nextGaussian() * 0.3, 0.2, random.nextGaussian() * 0.3);
            if (hp < 0.25f) {
                level().addAlwaysVisibleParticle(ParticleTypes.FLAME, p.x, p.y, p.z, 0, 0.05, 0);
                if (random.nextInt(30) == 0) {
                    level().addAlwaysVisibleParticle(ParticleTypes.EXPLOSION, p.x, p.y, p.z, 0, 0, 0);
                    level().playLocalSound(p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 2f, 1.4f, false);
                }
            }
        }
        if (getFortified() > 0 && tickCount % 3 == 0) {
            Vec3 p = position().add((random.nextDouble() - 0.5) * spec.width(), random.nextDouble() * 70, (random.nextDouble() - 0.5) * spec.width());
            level().addAlwaysVisibleParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 0, 0, 0);
        }
        if (onGround() && !isDeadOrDying()) {
            stepAccum += moved;
            if (stepAccum > (isBoosting() ? 30 : 24)) {
                stepAccum = 0;
                leftStep = !leftStep;
                footstep(this, TitanUtil.local(this, (leftStep ? 1 : -1) * spec.footX(), 0, -2), isBoosting() ? 0.9f : 0.7f);
            }
        }
    }

    /** Extra vertical render offset that eases the model up and down steps instead of snapping. */
    public double visualYOffset(float partialTick) {
        if (Double.isNaN(visualY) || Double.isNaN(visualYO)) return 0;
        double smooth = Mth.lerp(partialTick, visualYO, visualY);
        double actual = Mth.lerp(partialTick, yo, getY());
        return smooth - actual;
    }

    /** Client-side footstep: dust ring, sound and camera shake. Shared with the kaiju. */
    public static void footstep(Entity e, Vec3 foot, float shake) {
        Level l = e.level();
        BlockState ground = l.getBlockState(BlockPos.containing(foot.x, foot.y - 0.5, foot.z));
        if (ground.isAir()) ground = l.getBlockState(BlockPos.containing(foot.x, foot.y - 1.5, foot.z));
        if (!ground.isAir()) {
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
            for (int i = 0; i < 60; i++) {
                double a = l.getRandom().nextDouble() * Math.PI * 2, r = 3 + l.getRandom().nextDouble() * 6;
                l.addAlwaysVisibleParticle(dust, foot.x + Math.cos(a) * r, foot.y + 0.3, foot.z + Math.sin(a) * r,
                        Math.cos(a) * 0.3, 0.25, Math.sin(a) * 0.3);
            }
        }
        for (int i = 0; i < 14; i++) {
            double a = l.getRandom().nextDouble() * Math.PI * 2;
            l.addAlwaysVisibleParticle(ParticleTypes.CLOUD, foot.x + Math.cos(a) * 6, foot.y + 0.5, foot.z + Math.sin(a) * 6,
                    Math.cos(a) * 0.2, 0.05, Math.sin(a) * 0.2);
        }
        l.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.IRON_GOLEM_STEP, SoundSource.NEUTRAL, 5f, 0.35f, false);
        l.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 5f, 0.4f, false);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientShake.addFrom(e, foot, shake, 110));
    }

    @Override
    protected float tickHeadTurn(float yRot, float amount) {
        return amount;
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (!(level() instanceof ServerLevel sl)) return;
        if (deathTime == 1) ejectPassengers();
        if (deathTime % 8 == 0 && deathTime < 50) {
            Vec3 p = TitanUtil.local(this, random.nextInt(30) - 15, 20 + random.nextInt(45), random.nextInt(14) - 7);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, p, 1, 0, 0, 0, 0);
            TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, p, 40, 3, 3, 3, 0.1);
            sl.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 7f, 0.6f);
        }
        if (deathTime == 44) ModNetwork.shake(sl, position(), 2f, 180);
        if (deathTime >= 70 && !isRemoved()) {
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, position().add(0, 10, 0), 6, 8, 6, 8, 0);
            remove(RemovalReason.KILLED);
        }
    }

    // ------------------------------------------------------------------ damage rules
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() != null && hasPassenger(source.getEntity())) return false;
        if (getDodgeTime() > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {   // dodged it
            if (level() instanceof ServerLevel sl) TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, position().add(0, 40, 0), 20, 6, 20, 6, 0.3);
            return false;
        }
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (!TitanUtil.isTitanDamage(source)) amount *= 0.3f;
            if (getFortified() > 0) amount *= 0.4f;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING) || s.is(DamageTypes.DROWN) || s.is(DamageTypes.IN_FIRE)
                || s.is(DamageTypes.ON_FIRE) || s.is(DamageTypes.CACTUS) || s.is(DamageTypes.SWEET_BERRY_BUSH) || super.isInvulnerableTo(s);
    }

    /** Landing after a jump or a fall slams the ground instead of hurting the mech. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        if (distance > 6 && level() instanceof ServerLevel sl && isAlive()) {
            double r = Math.min(12 + distance, 32);
            TitanUtil.shockwave(this, position(), r, 12, dmg(Math.min(10 + distance * 2.5f, 70)), 1.5, 0.8);
            Vec3 c = position();
            TitanUtil.particles(sl, ParticleTypes.CLOUD, c, 100, r / 2, 1, r / 2, 0.25);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION, c, 6, r / 3, 0.5, r / 3, 0);
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 8f, 0.5f);
            sl.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 8f, 0.3f);
            ModNetwork.shake(sl, c, Math.min(2f, distance / 10f), 140);
        }
        return false;
    }

    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushable() { return false; }
    /** Nothing shoves a mech around: walking into it, crowding it or being bumped never moves it. */
    @Override public void push(Entity other) {
        if (other instanceof MechEntity || other instanceof KaijuEntity || isPassengerOfSameVehicle(other) || other.noPhysics) return;
        double dx = other.getX() - getX(), dz = other.getZ() - getZ(), d = Math.max(Math.abs(dx), Math.abs(dz));
        if (d < 0.01 || other.isVehicle() || !other.isPushable()) return;
        d = Math.sqrt(d);
        other.push(dx / d * 0.05 / d, 0, dz / d * 0.05 / d);
    }
    @Override public void push(double x, double y, double z) {}
    /** Mechs wade through kaiju carcasses (and carve them with their weapons) rather than getting stuck on them. */
    @Override public boolean canCollideWith(Entity other) { return !(other instanceof CarcassPart) && super.canCollideWith(other); }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected void doPush(Entity e) {}
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(32, 8, 32); }

    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.IRON_GOLEM_DAMAGE; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
    @Override protected float getSoundVolume() { return 5f; }
    @Override public float getVoicePitch() { return 0.4f; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Livery", getLivery());
        int[] lo = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) lo[i] = getWeapon(i).ordinal();
        tag.putIntArray("Loadout", lo);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setLivery(tag.getInt("Livery"));
        int[] lo = tag.getIntArray("Loadout");
        if (lo.length == SLOTS) for (int i = 0; i < SLOTS; i++) entityData.set(LOADOUT[i], lo[i]);
    }

    // ------------------------------------------------------------------ GeckoLib
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 6, this::mainAnim));
        AnimationController<MechEntity> attack = new AnimationController<>(this, "attack", 3, s -> PlayState.STOP);
        for (WeaponType w : WeaponType.values())
            attack.triggerableAnim(w.anim, RawAnimation.begin().thenPlay(anim(w.anim)));
        attack.triggerableAnim("jump", RawAnimation.begin().thenPlay(anim("jump")));
        for (String d : new String[]{"dodge_left", "dodge_right", "dodge_back"})
            attack.triggerableAnim(d, RawAnimation.begin().thenPlay(anim(d)));
        controllers.add(attack);
    }

    private PlayState mainAnim(AnimationState<MechEntity> state) {
        if (isDeadOrDying()) return state.setAndContinue(death);
        if (isCarried()) {                                   // hanging from an airlift: limp, swaying, no walk cycle
            state.getController().setAnimationSpeed(1.0);
            return state.setAndContinue(hang);
        }
        if (clientSpeed > 0.04 && onGround()) {
            if (isBoosting()) {
                state.getController().setAnimationSpeed(Mth.clamp(clientSpeed * 0.8, 0.6, 2.0));
                return state.setAndContinue(run);
            }
            state.getController().setAnimationSpeed(Mth.clamp(clientSpeed, 0.35, 2.0));
            return state.setAndContinue(walk);
        }
        state.getController().setAnimationSpeed(1.0);
        return state.setAndContinue(idle);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Nearest empty mech within range of the player (for the Board key). */
    public static MechEntity nearestEmpty(Player player, double range) {
        List<MechEntity> list = player.level().getEntitiesOfClass(MechEntity.class, player.getBoundingBox().inflate(range),
                m -> m.isAlive() && !m.isVehicle());
        return list.stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    /** Nearest mech of any kind (for the Interior key). */
    public static MechEntity nearest(Player player, double range) {
        List<MechEntity> list = player.level().getEntitiesOfClass(MechEntity.class, player.getBoundingBox().inflate(range), Entity::isAlive);
        return list.stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }
}
