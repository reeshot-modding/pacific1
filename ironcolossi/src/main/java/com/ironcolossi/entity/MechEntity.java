package com.ironcolossi.entity;

import com.ironcolossi.Config;
import com.ironcolossi.client.ClientShake;
import com.ironcolossi.network.FightPacket;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.registry.ModSounds;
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
    /** Guard up (right mouse held): hits from the front are mostly absorbed; raising it just before a blow parries. */
    private static final EntityDataAccessor<Boolean> BLOCKING = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
    /** Entity id of the kaiju this mech is holding up, or -1. */
    private static final EntityDataAccessor<Integer> HELD = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** Ticks left pinned in a kaiju's grip, and how far the pilot has got breaking free (0-100). */
    private static final EntityDataAccessor<Integer> PINNED = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MASH = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** Ticks left on the counter window opened by a perfect dodge, a parry or breaking free (next blow hits harder). */
    private static final EntityDataAccessor<Integer> COUNTER = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** How close the held kaiju is to wriggling free (0-100). */
    private static final EntityDataAccessor<Integer> STRAIN = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    public static final int PARRY_WINDOW = 7, PERFECT_WINDOW = 9, COUNTER_TICKS = 100, GRAB_COOLDOWN = 160;
    /** v0.10: the parts of a custom mech (MechParts.pack), and arms torn off by kaiju (bit 0 left, bit 1 right). */
    private static final EntityDataAccessor<Integer> PARTS = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** v0.12: back module + paint scheme (see MechParts). */
    private static final EntityDataAccessor<Integer> EXTRA = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOST = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** Clinch punches landed on the held kaiju (the finisher prompt appears after a few). */
    private static final EntityDataAccessor<Integer> CLINCH_HITS = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** Ticks left locked in a kaiju's grip while it wrenches an arm off (no control). */
    private static final EntityDataAccessor<Integer> SEIZED = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** Ticks left in a finisher (movement locked). */
    private static final EntityDataAccessor<Integer> FINISH = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private int clinchCooldown, lastPunchArm;
    private boolean lastGuardInput;
    private long counterGrabAt = Long.MIN_VALUE;
    private boolean incomingSeize;
    /** Melee combo: left jab, right cross, rising uppercut. Lengths and impact ticks per step. */
    private static final int[] COMBO_LEN = {0, 14, 15, 24}, COMBO_HIT = {0, 7, 7, 13};
    private int comboStep, comboTick, lastComboStep, comboEndTick = -100;
    private boolean comboQueued;
    private int blockStart = -100;
    private int grabTick = -1, grabTarget = -1, grabCooldown, holdTicks, holdLimit = 70, holdAction, holdActionTick;
    private int incomingKaiju = -1;
    private long incomingImpact = Long.MIN_VALUE;
    private int pinKaiju = -1, mashCount, mashNeeded = 12;
    private int lastStage = -1;
    /** Client side, while piloted here: boost ramp 0-1 (eases speed, camera and sound in and out), lock-out after running dry. */
    public float boostRamp, boostRampO;
    public boolean boostLocked, clientGuard;
    public int guardOffTicks = 99;
    private final RawAnimation blockAnim, blockEndAnim, holdAnim, pinnedAnim, limp;
    /** Client side, while this mech is piloted here: remaining dodge ticks and the dodge velocity. */
    public int dodgeTicks;
    public Vec3 dodgeVel = Vec3.ZERO;

    private MechSpec spec;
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
        this.blockAnim = RawAnimation.begin().thenLoop(anim("block"));
        this.blockEndAnim = RawAnimation.begin().thenPlay(anim("block_end"));
        this.holdAnim = RawAnimation.begin().thenLoop(anim("hold"));
        this.pinnedAnim = RawAnimation.begin().thenLoop(anim("pinned"));
        this.limp = RawAnimation.begin().thenLoop(anim("limp"));
        for (int i = 0; i < SLOTS; i++) entityData.set(LOADOUT[i], spec.weapons().get(i).ordinal());
        if (isCustom()) entityData.set(PARTS, MechParts.preset(0));
        setMaxUpStep(9f);
        setPersistenceRequired();
        this.noCulling = true;
        this.xpReward = 0;
    }

    private String anim(String name) { return "animation." + spec.id() + "." + name; }

    public MechSpec getSpec() { return spec; }

    // ------------------------------------------------------------------ v0.10 custom parts and lost arms
    public boolean isCustom() { return MechParts.CUSTOM_ID.equals(spec.id()); }
    public int getBuild() { return entityData.get(PARTS); }
    public int getExtra() { return entityData.get(EXTRA); }
    /** Any custom paint layer (any mech can be repainted from the cockpit). */
    public boolean isPainted() {
        for (int ch = 0; ch < 3; ch++) if (MechParts.paint(getExtra(), ch) < MechParts.PAINT_RGB.length) return true;
        return false;
    }
    /** Repaint (server): keeps the back module. */
    public void setPaintScheme(int extraWithPaint) {
        entityData.set(EXTRA, (getExtra() & 255) | (extraWithPaint & ~255));
    }

    public void setParts(int packed, int extra, String name) {
        entityData.set(EXTRA, extra);
        setParts(packed, name);
    }

    /** Fit a build (server): new spec, new hull size, full repair. */
    public void setParts(int packed, String name) {
        entityData.set(PARTS, packed);
        if (name != null && !name.isBlank()) setCustomName(net.minecraft.network.chat.Component.literal(name));
        refreshSpec();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(spec.maxHealth());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(spec.speed());
        setHealth(getMaxHealth());
        for (int i = 0; i < SLOTS; i++) entityData.set(LOADOUT[i], spec.weapons().get(i).ordinal());
    }

    private void refreshSpec() {
        if (isCustom()) spec = MechParts.spec(getBuild(), getExtra(), getCustomName() != null ? getCustomName().getString() : null);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PARTS.equals(key) || EXTRA.equals(key)) refreshSpec();
    }

    /** Station preview (client-side dummy): show a build without any server round trip. */
    public void previewParts(int packed) { if (getBuild() != packed) entityData.set(PARTS, packed); }
    public void previewParts(int packed, int extra) {
        if (getExtra() != extra) entityData.set(EXTRA, extra);
        previewParts(packed);
    }

    public float meleeMultiplier() { return isCustom() ? MechParts.melee(getBuild()) : 1f; }

    public int getLost() { return entityData.get(LOST); }
    public boolean armLost(int side) { return (getLost() & (1 << side)) != 0; }
    public int armsLeft() { return 2 - Integer.bitCount(getLost() & 3); }
    public int getClinchHits() { return entityData.get(CLINCH_HITS); }

    public int getSeized() { return entityData.get(SEIZED); }

    /** A kaiju's grab got through: locked in its grip while the arm is wrenched (the tear comes a moment later). */
    public void beginArmTear(KaijuEntity k, int side, int ticks) {
        entityData.set(SEIZED, ticks);
        entityData.set(BLOCKING, false);
        comboStep = 0;
        if (getActiveSlot() >= 0) { entityData.set(ACTIVE, -1); entityData.set(BLADE_OUT, false); }
        triggerAnim("attack", side == 0 ? "arm_torn_l" : "arm_torn_r");
        playAt(ModSounds.MECH_ALARM.get(), 50, 4f, 1.2f);
        playAt(ModSounds.MECH_SERVO.get(), spec.shoulderY(), 6f, 0.5f);
        fx(FightPacket.SEIZED, side, ticks, 0);
    }

    /** ...and it comes off at the shoulder. */
    public void tearOffArm(KaijuEntity k, int side) {
        if (!(level() instanceof ServerLevel sl) || armsLeft() <= 0) return;
        if (armLost(side)) side = 1 - side;
        entityData.set(LOST, getLost() | (1 << side));
        Vec3 at = TitanUtil.local(this, (side == 0 ? 1 : -1) * spec.armX(), spec.shoulderY() - 8, 0);
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0, 0, 0);
        TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, at, 200, 3, 6, 3, 1.0);
        TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, at, 60, 3, 4, 3, 0.1);
        if (Config.DEBRIS.get()) {
            for (int j = 0; j < 12; j++) {
                Vec3 v = new Vec3(random.nextGaussian() * 0.5, 0.4 + random.nextDouble() * 0.6, random.nextGaussian() * 0.5);
                DebrisEntity.launch(sl, BlockPos.containing(at), (j % 2 == 0 ? Blocks.IRON_BLOCK : Blocks.GRAY_CONCRETE).defaultBlockState(), v, 0f);
            }
        }
        sl.playSound(null, at.x, at.y, at.z, ModSounds.MECH_ARMOR_BREAK.get(), SoundSource.NEUTRAL, 9f, 0.7f);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.EXPLOSION.get(), SoundSource.NEUTRAL, 7f, 1.1f);
        ModNetwork.shake(sl, at, 1.6f, 160);
        hurt(damageSources().mobAttack(k), k.dmg(40));
        fx(FightPacket.ARM_LOST, side, 0, 0);
    }

    @Override
    public void heal(float amount) {
        super.heal(amount);
        if (!level().isClientSide && getLost() != 0 && getHealth() >= getMaxHealth() * 0.6f) {
            entityData.set(LOST, 0);                 // repairs rebuild torn-off arms once the hull is back above 60%
            playAt(ModSounds.MECH_POWER_UP.get(), spec.shoulderY(), 4f, 1.2f);
        }
    }

    /** Ticks either side of a kaiju's grab in which middle click counters it, by QTE difficulty. */
    public static int counterWindow() { return Config.qte(14, 10, 7, 5); }
    public static int perfectWindow() { return Config.qte(14, 9, 6, 4); }
    public static int parryWindow() { return Config.qte(10, 7, 5, 3); }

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
        entityData.define(BLOCKING, false);
        entityData.define(HELD, -1);
        entityData.define(PINNED, 0);
        entityData.define(MASH, 0);
        entityData.define(COUNTER, 0);
        entityData.define(STRAIN, 0);
        entityData.define(PARTS, 0);
        entityData.define(EXTRA, MechParts.defaultExtra());
        entityData.define(LOST, 0);
        entityData.define(CLINCH_HITS, 0);
        entityData.define(SEIZED, 0);
        entityData.define(FINISH, 0);
        entityData.define(NPC, false);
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
    public void setBoosting(boolean b) {
        if (b && !isBoosting() && !level().isClientSide) playAt(ModSounds.MECH_BOOST_START.get(), 40, 6f, 1.0f);
        entityData.set(BOOSTING, b);
    }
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
        if (!(level() instanceof ServerLevel sl) || getDodges() <= 0 || isCarried() || !isAlive() || getSeized() > 0) return;
        entityData.set(DODGES, getDodges() - 1);
        entityData.set(DODGE_TIME, DODGE_IFRAMES);
        entityData.set(BLOCKING, false);
        if (getControllingPassenger() == null) {             // NPC pilots: the server moves the mech itself
            Vec3 o = TitanUtil.local(this, 0, 0, 0);
            Vec3 dirv = switch (dir) {
                case 0 -> TitanUtil.local(this, 1, 0, 0).subtract(o);
                case 1 -> TitanUtil.local(this, -1, 0, 0).subtract(o);
                case 2 -> TitanUtil.local(this, 0, 0, 1).subtract(o);
                default -> TitanUtil.local(this, 0, 0, -1).subtract(o);
            };
            setDeltaMovement(getDeltaMovement().add(new Vec3(dirv.x, 0, dirv.z).normalize().scale(2.4)).add(0, 0.2, 0));
            hasImpulse = true;
        }
        comboStep = 0;
        long dt = incomingImpact - level().getGameTime();
        if (incomingKaiju >= 0 && !incomingSeize && dt >= -2 && dt <= perfectWindow()) {          // dodged right as the blow came in
            incomingKaiju = -1;
            entityData.set(DODGES, Math.min(MAX_DODGES, getDodges() + 1));      // charge refunded
            entityData.set(DODGE_TIME, DODGE_IFRAMES + 6);
            entityData.set(COUNTER, COUNTER_TICKS);
            TitanUtil.particles(sl, ParticleTypes.END_ROD, position().add(0, 40, 0), 80, 8, 25, 8, 0.25);
            playAt(ModSounds.UI_PERFECT.get(), 60, 4f, 1.0f);
            if (getControllingPassenger() instanceof ServerPlayer pilot) FightPacket.send(pilot, new FightPacket(FightPacket.PERFECT_DODGE, 0, 0, 0));
        }
        triggerAnim("attack", dir == 0 ? "dodge_left" : dir == 1 ? "dodge_right" : "dodge_back");
        Vec3 side = TitanUtil.local(this, dir == 0 ? -spec.width() / TitanUtil.K / 2 : dir == 1 ? spec.width() / TitanUtil.K / 2 : 0, 30, dir >= 2 ? 6 : 0);
        TitanUtil.particles(sl, ParticleTypes.FLAME, side, 40, 2, 4, 2, 0.15);
        TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, side, 30, 3, 5, 3, 0.08);
        TitanUtil.particles(sl, ParticleTypes.CLOUD, position().add(0, 1, 0), 60, 8, 0.5, 8, 0.25);
        playAt(ModSounds.MECH_DODGE.get(), 30, 6f, 0.9f + random.nextFloat() * 0.2f);
    }


    // ------------------------------------------------------------------ v0.10 NPC pilots
    private static final EntityDataAccessor<Boolean> NPC = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
    private static final String[] CALLSIGNS = {"Novak", "Ferro", "Halden", "Kestrel", "Marlowe", "Rook", "Sable", "Torvik", "Vance",
            "Ashby", "Juno", "Okafor", "Brandt", "Castellan", "Reyes", "Mirek", "Quill", "Thorne", "Yara", "Lindqvist"};
    private java.util.UUID npcOwner;
    private BlockPos npcHome;
    private String npcName;
    private int npcFireDelay = 40, npcMeleeDelay, npcPunches;
    private long npcActAt = Long.MIN_VALUE;
    private int npcAction, npcGuardTicks;

    public boolean isNpc() { return entityData.get(NPC); }
    public boolean npcPilot() { return isNpc() && getControllingPassenger() == null && !isCarried(); }
    public String npcName() { return npcName; }

    /** Seat an NPC pilot: it follows {@code owner} (if any) or guards {@code home}, and fights any kaiju nearby. */
    public void setNpc(boolean on, Player owner, BlockPos home) {
        entityData.set(NPC, on);
        npcOwner = on && owner != null ? owner.getUUID() : null;
        npcHome = on ? home : null;
        if (on && npcName == null) npcName = "Pilot " + CALLSIGNS[random.nextInt(CALLSIGNS.length)];
        if (!on) npcName = null;
    }

    private void saveNpc(CompoundTag tag) {
        if (!isNpc()) return;
        tag.putBoolean("Npc", true);
        if (npcName != null) tag.putString("NpcName", npcName);
        if (npcOwner != null) tag.putUUID("NpcOwner", npcOwner);
        if (npcHome != null) tag.putLong("NpcHome", npcHome.asLong());
    }

    private void loadNpc(CompoundTag tag) {
        if (!tag.getBoolean("Npc")) return;
        entityData.set(NPC, true);
        npcName = tag.contains("NpcName") ? tag.getString("NpcName") : "Pilot " + CALLSIGNS[random.nextInt(CALLSIGNS.length)];
        npcOwner = tag.hasUUID("NpcOwner") ? tag.getUUID("NpcOwner") : null;
        npcHome = tag.contains("NpcHome") ? BlockPos.of(tag.getLong("NpcHome")) : null;
    }

    private float npcSkill() { return Config.NPC_SKILL.get() / 10f; }

    /** An NPC sees an attack coming: maybe it dodges, guards or counters (better pilots do it more often). */
    private void npcReact(KaijuEntity k, int ticks, int hint) {
        float skill = npcSkill();
        if (random.nextFloat() > 0.25f + skill * 0.6f) return;
        npcAction = hint == 4 ? (random.nextFloat() < skill * 0.8f ? 4 : 0) : hint == 3 ? 3 : (random.nextFloat() < 0.35f && armsLeft() > 0 ? 3 : 0);
        int lead = hint == 4 ? 2 : npcAction == 3 ? 5 : 4;
        npcActAt = level().getGameTime() + Math.max(0, ticks - lead - random.nextInt(Math.max(1, (int) ((1 - skill) * 6) + 1)));
        if (npcAction == 0) npcAction = 1 + random.nextInt(3);    // 1 dodge left, 2 right, 3... see below
    }

    private void tickNpc(ServerLevel sl) {
        if (!npcPilot() || isDeadOrDying()) {
            npcDriving = false; if (isNpc() && npcGuardTicks > 0 && getControllingPassenger() == null) setGuard(false); return; }
        long now = level().getGameTime();
        // scheduled reaction to a telegraphed attack
        if (npcActAt != Long.MIN_VALUE && now >= npcActAt) {
            switch (npcAction) {
                case 4 -> serverGrab();                                         // counter-grab
                case 3 -> { npcGuardTicks = 14; entityData.set(BLOCKING, false); setGuard(true); }
                default -> serverDodge(random.nextInt(2) == 0 ? 0 : random.nextInt(2) == 0 ? 1 : 2);
            }
            npcActAt = Long.MIN_VALUE;
        }
        if (npcGuardTicks > 0 && --npcGuardTicks == 0) setGuard(false);
        if (getPinned() > 0 || getHeldId() >= 0 || getSeized() > 0) { npcDrive *= 0.5f; npcStrafe *= 0.5f; }
        if (getPinned() > 0) { if (random.nextFloat() < 0.25f + npcSkill() * 0.35f) serverMelee(); return; }
        KaijuEntity target = level().getEntitiesOfClass(KaijuEntity.class, getBoundingBox().inflate(220, 80, 220),
                        k -> k.isAlive() && !k.isDeadOrDying() && k.getEmerging() <= 0)
                .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (getHeldId() >= 0) {                                                  // clinch: punch a few times, then throw
            if (--npcMeleeDelay <= 0) {
                npcMeleeDelay = 5 + random.nextInt(3);
                if (++npcPunches >= 5 + random.nextInt(4)) { npcPunches = 0; serverGrab(); } else serverMelee();
            }
            return;
        }
        if (target == null) { npcIdle(sl); return; }
        Vec3 home = npcHome == null ? null : Vec3.atBottomCenterOf(npcHome);
        if (home != null && target.distanceToSqr(home) > 260 * 260) { npcIdle(sl); return; }   // only defends its own area
        setLockId(target.getId());
        setAim(target.headPoint());
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        // the fists land about 0.8 reach in front of the hull: stand so the kaiju's centre is right there
        double strike = spec.reach() * TitanUtil.K * 0.78;
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float off = Math.abs(Mth.wrapDegrees(want - getYRot()));
        // drive it like a pilot would: always facing the kaiju, walking in, holding the striking distance, or backing off
        // (the move control would turn the hull toward wherever it walks, so it is bypassed while fighting)
        if (!npcDriving) { getNavigation().stop(); getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0); }
        npcDriving = true;
        float wantDrive, wantStrafe = 0;
        if (dist > strike + 7) wantDrive = (float) Math.min(1.0, (dist - strike) / 18.0);
        else if (dist < strike - 9) wantDrive = -0.65f;                         // too close: step back out of the clinch
        else { wantDrive = 0; wantStrafe = Mth.sin(tickCount / 45f + getId()) * 0.35f; }
        if (off > 50) { wantDrive *= 0.25f; wantStrafe = 0; }                    // turn first, then walk
        npcDrive += (wantDrive - npcDrive) * 0.15f;
        npcStrafe += (wantStrafe - npcStrafe) * 0.1f;
        setYRot(Mth.approachDegrees(getYRot(), want, 4.5f));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        if (npcGuardTicks > 0) return;
        boolean inStrike = Math.abs(dist - strike) <= 11 && off < 22;
        if (inStrike) {
            if (finisherCandidate() != null && !isBusy()) { serverGrab(); return; }
            if (target.isStaggered() && grabCooldown <= 0 && random.nextInt(4) == 0) { serverGrab(); return; }
            if (--npcMeleeDelay <= 0) { npcMeleeDelay = 5 + random.nextInt(5); serverMelee(); }
        }
        if (--npcFireDelay <= 0 && getActiveSlot() < 0 && off < 30) {
            npcFireDelay = 30 + random.nextInt(50);
            for (int tries = 0; tries < 5; tries++) {
                int slot = random.nextInt(SLOTS);
                WeaponType w = getWeapon(slot);
                boolean ranged = w.impulse == WeaponType.Impulse.NONE && w != WeaponType.HAMMER_FIST && w != WeaponType.QUAKE_STOMP
                        && w != WeaponType.SEISMIC_SLAM && w != WeaponType.ARC_BLADE && w != WeaponType.TWIN_BLADES
                        && w != WeaponType.PILE_DRIVER && w != WeaponType.EMP_PULSE && w != WeaponType.FORTIFY;
                if (getCooldown(slot) == 0 && (ranged ? dist > strike + 4 : inStrike)) { tryFire(slot, null); break; }
            }
        }
    }

    /** No kaiju to fight: walk back to the post (where it was hired or landed) and stand guard. It doesn't tag along. */
    private boolean npcDriving;
    private float npcDrive, npcStrafe;

    private void npcIdle(ServerLevel sl) {
        npcDriving = false;
        setLockId(-1);
        if (npcHome != null && distanceToSqr(Vec3.atBottomCenterOf(npcHome)) > 30 * 30) {
            getMoveControl().setWantedPosition(npcHome.getX() + 0.5, npcHome.getY(), npcHome.getZ() + 0.5, 0.8);
        }
    }

    // ------------------------------------------------------------------ melee, guard, grab (v0.9)
    public boolean isBlocking() { return entityData.get(BLOCKING); }
    public int getHeldId() { return entityData.get(HELD); }
    public int getPinned() { return entityData.get(PINNED); }
    public int getMashProgress() { return entityData.get(MASH); }
    public int getCounter() { return entityData.get(COUNTER); }
    public int getStrain() { return entityData.get(STRAIN); }
    public boolean isBusy() { return comboStep > 0 || grabTick >= 0 || holdAction > 0 || getSeized() > 0 || isFinishing(); }

    /** Voltspine's discharge: weapons knocked offline for a while. */
    public void overload(int ticks) {
        for (int i = 0; i < SLOTS; i++) setCooldown(i, Math.max(getCooldown(i), ticks));
        if (getActiveSlot() >= 0) { entityData.set(ACTIVE, -1); entityData.set(BLADE_OUT, false); }
        playAt(ModSounds.EMP_BLAST.get(), 50, 6f, 1.4f);
        fx(FightPacket.OVERLOAD, ticks, 0, 0);
    }

    /** Hull damage stage: 0 intact, 1 dented (some plates gone), 2 battered, 3 critical. */
    public int damageStage() {
        float hp = getHealth() / getMaxHealth();
        return hp > 0.7f ? 0 : hp > 0.45f ? 1 : hp > 0.2f ? 2 : 3;
    }

    public KaijuEntity getHeld() {
        int id = getHeldId();
        return id >= 0 && level().getEntity(id) instanceof KaijuEntity k ? k : null;
    }

    /** Where a held kaiju hangs: lifted off the ground right in front of the chest. Same on both sides so it stays smooth. */
    public Vec3 holdPoint(KaijuEntity k) {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double d = spec.width() / 2 + k.getBbWidth() * 0.32 + 2;
        double lift = 11 + (holdAction == 2 ? 0 : Math.sin(tickCount * 0.3) * 0.5);
        return new Vec3(getX() + fx * d, getY() + lift, getZ() + fz * d);
    }

    private ServerPlayer pilot() { return getControllingPassenger() instanceof ServerPlayer p ? p : null; }

    private void fx(int kind, int a, int b, int c) {
        ServerPlayer p = pilot();
        if (p != null) FightPacket.send(p, new FightPacket(kind, a, b, c));
    }

    private void impulse(Vec3 v) {
        ServerPlayer p = pilot();
        if (p != null) FightPacket.send(p, new FightPacket(FightPacket.IMPULSE, 0, 0, 0, v));
    }

    /** Left click: jab, cross, uppercut. Pressing again during a swing queues the next blow. Also mashes free / slams. */
    public void serverMelee() {
        if (!(level() instanceof ServerLevel sl) || !isAlive() || isCarried()) return;
        if (getPinned() > 0) { mash(sl); return; }
        if (getSeized() > 0) return;
        if (getHeldId() >= 0) { clinchPunch(sl); return; }
        if (isBlocking() || getActiveSlot() >= 0 || grabTick >= 0 || armsLeft() == 0) return;
        if (comboStep > 0) {
            if (comboStep < 3 && comboTick >= COMBO_HIT[comboStep] - 5) comboQueued = true;
            return;
        }
        startCombo(tickCount - comboEndTick <= 10 && lastComboStep < 3 ? lastComboStep + 1 : 1);
    }

    /** Clinch: one hand holds the kaiju, the other hammers it. Mash left click; each press is one punch. */
    private void clinchPunch(ServerLevel sl) {
        KaijuEntity k = getHeld();
        if (k == null || holdAction > 0 || clinchCooldown > 0 || armsLeft() == 0) return;
        clinchCooldown = 4;
        lastPunchArm = armLost(1) ? 0 : 1;                   // the left hand keeps hold, the right does the hitting
        triggerAnim("attack", lastPunchArm == 0 ? "clinch_punch_l" : "clinch_punch_r");
        int hits = getClinchHits() + 1;
        entityData.set(CLINCH_HITS, hits);
        holdTicks = Math.max(0, holdTicks - 4);              // every landed punch keeps it dazed a little longer
        Vec3 c = k.position().add(0, k.getBbHeight() * 0.6, 0);
        k.hurt(damageSources().mobAttack(this), dmg(26 * meleeMultiplier() * (hits % 6 == 0 ? 1.8f : 1f)));
        TitanUtil.particles(sl, ParticleTypes.CRIT, c, 30, 4, 4, 4, 0.7);
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION, c, 1, 1, 1, 1, 0);
        sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_IMPACT.get(), SoundSource.NEUTRAL, 6f, 0.85f + random.nextFloat() * 0.3f);
        if (random.nextInt(3) == 0) k.playAt(ModSounds.voice(k.kaijuId(), "pain"), 6f, 1f);
        ModNetwork.shake(sl, c, 0.5f, 90);
        fx(FightPacket.COMBO, 1, 1, 0);
    }

    private void startCombo(int step) {
        comboStep = step;
        comboTick = 0;
        comboQueued = false;
        hitThisMove.clear();
        triggerAnim("attack", "combo" + step);
        playAt(ModSounds.MECH_SERVO.get(), spec.shoulderY(), 3f, 0.8f + random.nextFloat() * 0.25f);
    }

    private void tickCombo(ServerLevel sl) {
        if (comboStep == 0) return;
        int t = ++comboTick;
        LivingEntity lock = getLockTarget();
        if (lock != null && t < COMBO_HIT[comboStep]) faceSmoothly(lock, 6f);
        if (t == COMBO_HIT[comboStep] - 3) playAt(ModSounds.MECH_SWING.get(), spec.shoulderY() - 6, 5f, comboStep == 3 ? 0.75f : 0.95f);
        if (t == COMBO_HIT[comboStep]) comboHit(sl, comboStep);
        boolean chain = comboQueued && comboStep < 3 && t >= COMBO_HIT[comboStep] + 3;
        if (t >= COMBO_LEN[comboStep] || chain) {
            lastComboStep = comboStep;
            comboEndTick = tickCount;
            int next = chain ? comboStep + 1 : 0;
            comboStep = 0;
            if (next > 0) startCombo(next);
        }
    }

    private void faceSmoothly(Entity e, float step) {
        float want = (float) (Mth.atan2(e.getZ() - getZ(), e.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
        if (getControllingPassenger() == null) { setYRot(Mth.approachDegrees(getYRot(), want, step)); yBodyRot = getYRot(); }
    }

    private void comboHit(ServerLevel sl, int step) {
        boolean leftFist = step == 1 ? !armLost(0) : armLost(1);
        double side = leftFist ? spec.armX() * 0.45 : -spec.armX() * 0.45;
        double reach = spec.reach() * (step == 3 ? 0.8 : 0.9);
        Vec3 fist = TitanUtil.local(this, side, spec.shoulderY() - (step == 3 ? 2 : 8), -reach);
        AABB box = TitanUtil.boxAt(TitanUtil.local(this, side * 0.5, spec.shoulderY() - 14, -reach * 0.8), spec.width() * 0.5 + 6, 32, 18);
        boolean counter = getCounter() > 0;
        float base = (step == 3 ? 95 : step == 2 ? 58 : 46) * (counter ? 1.6f : 1f) * meleeMultiplier();
        float dealt = TitanUtil.hurtArea(this, box, dmg(base), step == 3 ? 3.0 : 0.8, step == 3 ? 0.9 : 0.1);
        boolean hit = dealt > 0;
        for (KaijuEntity k : level().getEntitiesOfClass(KaijuEntity.class, box, LivingEntity::isAlive)) {
            if (step == 3 || counter) k.stagger(step == 3 ? 36 : 26);
            else k.flinch();
            hit = true;
        }
        if (hit) {
            if (counter) entityData.set(COUNTER, 0);
            TitanUtil.particles(sl, step == 3 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, fist, step == 3 ? 1 : 3, 2, 2, 2, 0);
            TitanUtil.particles(sl, ParticleTypes.CRIT, fist, 60, 3, 3, 3, 0.9);
            TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, fist, 30, 2, 2, 2, 0.6);
            sl.playSound(null, fist.x, fist.y, fist.z, ModSounds.MECH_IMPACT.get(), SoundSource.NEUTRAL, step == 3 ? 8f : 6f,
                    (step == 3 ? 0.75f : 0.95f) + random.nextFloat() * 0.1f);
            ModNetwork.shake(sl, fist, step == 3 ? 1.1f : 0.6f, 100);
        } else {
            TitanUtil.particles(sl, ParticleTypes.CLOUD, fist, 12, 2, 2, 2, 0.15);
        }
        fx(FightPacket.COMBO, step, hit ? 1 : 0, counter ? 1 : 0);
    }

    /** Right mouse held (sent with the aim packet). */
    public void setGuard(boolean on) {
        if (getSeized() > 0) on = false;
        boolean pressed = on && !lastGuardInput;
        lastGuardInput = on;
        if (getHeldId() >= 0) {                       // while holding a kaiju, right click slams it down
            if (pressed) startHoldAction(2);
            on = false;
        }
        if (armsLeft() == 0) on = false;
        if (on && (getHeldId() >= 0 || getPinned() > 0 || getActiveSlot() >= 0 || comboStep > 0 || grabTick >= 0 || isCarried() || !isAlive())) on = false;
        if (on == isBlocking()) return;
        entityData.set(BLOCKING, on);
        if (on) {
            blockStart = tickCount;
            playAt(ModSounds.MECH_SERVO.get(), spec.shoulderY(), 2.5f, 0.7f);
        }
    }

    /** A kaiju has started an attack on this mech: remember when it lands (for perfect dodges) and warn the pilot. */
    public void telegraph(KaijuEntity k, int ticks, int hint) {
        incomingKaiju = k.getId();
        incomingImpact = level().getGameTime() + ticks;
        incomingSeize = hint == 4;
        int window = hint == 4 ? counterWindow() : hint == 3 ? parryWindow() : perfectWindow();
        ServerPlayer p = pilot();
        if (Config.QUICK_TIME_EVENTS.get() && p != null)
            FightPacket.send(p, new FightPacket(FightPacket.TELEGRAPH, k.getId(), ticks, hint, new Vec3(window, Config.qte(1, 1, 1, 0), 0)));
        if (npcPilot()) npcReact(k, ticks, hint);
    }

    /** Was the counter-grab pressed in time for a kaiju grab landing now? (asked by the kaiju) */
    public boolean counterGrabbed() {
        long now = level().getGameTime();
        return armsLeft() > 0 && counterGrabAt != Long.MIN_VALUE && Math.abs(now - counterGrabAt) <= counterWindow();
    }

    /** The counter worked: take the kaiju into a clinch. */
    public void startClinch(KaijuEntity k) {
        if (!(level() instanceof ServerLevel sl)) return;
        counterGrabAt = Long.MIN_VALUE;
        incomingKaiju = -1;
        incomingSeize = false;
        comboStep = 0;
        entityData.set(BLOCKING, false);
        entityData.set(HELD, k.getId());
        entityData.set(CLINCH_HITS, 0);
        k.setHeldBy(this);
        holdTicks = 0;
        holdLimit = (k.isEnraged() ? 60 : 80) + (isCustom() ? MechParts.grip(getBuild()) : 0);
        holdAction = 0;
        triggerAnim("attack", "counter_grab");
        clinchCooldown = 14;                              // let the catch play before the first punch
        entityData.set(COUNTER, COUNTER_TICKS);
        Vec3 c = TitanUtil.local(this, 0, spec.shoulderY() - 6, -spec.reach() * 0.7);
        sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_GRAB.get(), SoundSource.NEUTRAL, 8f, 0.85f);
        sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_PARRY.get(), SoundSource.NEUTRAL, 6f, 0.8f);
        TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, c, 120, 5, 5, 5, 1.0);
        ModNetwork.shake(sl, c, 1.2f, 140);
        fx(FightPacket.CLINCH, k.getId(), 0, 0);
    }

    private boolean inFront(Vec3 from) {
        Vec3 to = new Vec3(from.x - getX(), 0, from.z - getZ());
        return to.lengthSqr() < 1.0E-4 || to.normalize().dot(Vec3.directionFromRotation(0, getYRot())) > 0.2;
    }

    private void parry(ServerLevel sl, KaijuEntity k) {
        entityData.set(COUNTER, COUNTER_TICKS);
        incomingKaiju = -1;
        k.stagger(60);
        Vec3 c = TitanUtil.local(this, 0, spec.shoulderY() - 6, -spec.reach() * 0.5);
        TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, c, 160, 6, 6, 6, 1.2);
        TitanUtil.particles(sl, ParticleTypes.FLASH, c, 1, 0, 0, 0, 0);
        TitanUtil.particles(sl, ParticleTypes.END_ROD, c, 50, 4, 4, 4, 0.4);
        sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_PARRY.get(), SoundSource.NEUTRAL, 7f, 1.0f);
        ModNetwork.shake(sl, c, 0.9f, 120);
        fx(FightPacket.PARRY, k.getId(), 0, 0);
    }

    private void blocked(ServerLevel sl, float amount) {
        Vec3 c = TitanUtil.local(this, 0, spec.shoulderY() - 6, -spec.reach() * 0.5);
        TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, c, 70, 5, 5, 5, 0.8);
        TitanUtil.particles(sl, ParticleTypes.CRIT, c, 40, 4, 4, 4, 0.6);
        sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_BLOCK.get(), SoundSource.NEUTRAL, 6f, 0.85f + random.nextFloat() * 0.2f);
        ModNetwork.shake(sl, c, 0.5f, 90);
        impulse(Vec3.directionFromRotation(0, getYRot()).scale(-Math.min(1.4, 0.3 + amount / 120.0)));
        fx(FightPacket.BLOCKED, 0, (int) amount, 0);
    }

    /** Pinned by a grappling kaiju: no walking, no weapons; mash left click to break out before it crushes the hull. */
    public boolean pin(KaijuEntity k, int ticks) {
        if (getPinned() > 0 || getDodgeTime() > 0 || isBlocking() || !isAlive() || getHeldId() >= 0 || isCarried()) return false;
        entityData.set(PINNED, ticks);
        entityData.set(MASH, 0);
        pinKaiju = k.getId();
        mashCount = 0;
        mashNeeded = Math.round((k.isEnraged() ? 16 : 12) * Config.qteMash());
        comboStep = 0;
        if (getActiveSlot() >= 0) { entityData.set(ACTIVE, -1); entityData.set(BLADE_OUT, false); }
        playAt(ModSounds.MECH_HURT.get(), 50, 6f, 0.7f);
        fx(FightPacket.PINNED, k.getId(), ticks, mashNeeded);
        return true;
    }

    private void mash(ServerLevel sl) {
        mashCount++;
        entityData.set(MASH, Math.min(100, mashCount * 100 / mashNeeded));
        Vec3 c = TitanUtil.local(this, 0, spec.shoulderY(), -spec.reach() * 0.4);
        TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, c, 12, 4, 4, 4, 0.5);
        if (mashCount % 3 == 0) playAt(ModSounds.MECH_SERVO.get(), spec.shoulderY(), 3f, 0.9f + mashCount * 0.03f);
        if (mashCount >= mashNeeded) breakFree(sl, true);
    }

    private void breakFree(ServerLevel sl, boolean won) {
        KaijuEntity k = level().getEntity(pinKaiju) instanceof KaijuEntity kk ? kk : null;
        entityData.set(PINNED, 0);
        entityData.set(MASH, 0);
        pinKaiju = -1;
        if (k != null) k.endGrapple(won);
        if (won) {
            entityData.set(COUNTER, COUNTER_TICKS);
            triggerAnim("attack", "combo3");
            Vec3 c = TitanUtil.local(this, 0, spec.shoulderY() - 6, -spec.reach() * 0.6);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, c, 1, 0, 0, 0, 0);
            sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_IMPACT.get(), SoundSource.NEUTRAL, 8f, 0.7f);
            ModNetwork.shake(sl, c, 1.2f, 120);
        } else {
            impulse(Vec3.directionFromRotation(0, getYRot()).scale(-1.6).add(0, 0.3, 0));
        }
        fx(FightPacket.FREED, won ? 1 : 0, 0, 0);
    }

    /** The closest kaiju within arm's reach in front, if one can be picked up. Used by the server and the HUD prompt. */
    public KaijuEntity grabCandidate() {
        if (getHeldId() >= 0 || getPinned() > 0) return null;
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        if (armsLeft() == 0) return null;
        // grabs only work on a kaiju that's reeling: stagger it first (uppercut, parry, perfect-dodge counter)
        return level().getEntitiesOfClass(KaijuEntity.class, getBoundingBox().inflate(48, 30, 48), k -> k.canBeGrabbed() && k.isStaggered()).stream()
                .filter(k -> {
                    Vec3 to = new Vec3(k.getX() - getX(), 0, k.getZ() - getZ());
                    double edge = to.length() - k.getBbWidth() / 2 - getBbWidth() / 2;
                    return edge < 14 && k.getY() - getY() < 30 && (to.lengthSqr() < 1 || to.normalize().dot(fwd) > 0.55);
                })
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    public int getGrabCooldown() { return grabCooldown; }

    /** Middle click: grab the kaiju in front and lift it, or throw the one already held. */
    public void serverGrab() {
        if (!(level() instanceof ServerLevel) || !isAlive() || isCarried() || getPinned() > 0) return;
        if (getHeldId() >= 0) { startHoldAction(1); return; }
        if (armsLeft() == 0) return;
        if (incomingSeize && incomingKaiju >= 0) {            // countering a kaiju's grab: resolved when it lands
            counterGrabAt = level().getGameTime();
            return;
        }
        if (grabTick >= 0 || grabCooldown > 0 || getActiveSlot() >= 0 || comboStep > 0) return;
        KaijuEntity fin = finisherCandidate();
        if (fin != null) { startFinisher(fin); return; }
        KaijuEntity k = grabCandidate();
        if (k == null) { fx(FightPacket.GRAB_MISS, 0, 0, 0); return; }
        entityData.set(BLOCKING, false);
        grabTick = 0;
        grabTarget = k.getId();
        triggerAnim("attack", "grab");
        playAt(ModSounds.MECH_SERVO.get(), spec.shoulderY(), 4f, 0.75f);
    }

    // ------------------------------------------------------------------ v0.13 finishers
    private int finishTarget = -1, finishTick;

    /** A low, reeling kaiju in reach in front: the "MMB FINISH" prompt. */
    public KaijuEntity finisherCandidate() {
        if (armsLeft() < 2 || getSeized() > 0) return null;
        return level().getEntitiesOfClass(KaijuEntity.class, getBoundingBox().inflate(40, 30, 40), KaijuEntity::canBeFinished).stream()
                .filter(k -> Math.sqrt(k.distanceToSqr(getX(), k.getY(), getZ())) - k.getBbWidth() / 2 - getBbWidth() / 2 < 22)
                .filter(k -> {
                    Vec3 to = new Vec3(k.getX() - getX(), 0, k.getZ() - getZ()).normalize();
                    return to.dot(Vec3.directionFromRotation(0, getYRot())) > 0.5;
                })
                .findFirst().orElse(null);
    }

    public boolean isFinishing() { return finishTarget >= 0 || entityData.get(FINISH) > 0; }

    private void startFinisher(KaijuEntity k) {
        if (getHeldId() >= 0) {                                   // let go of the hold first: the finisher takes over
            KaijuEntity held = level().getEntity(getHeldId()) instanceof KaijuEntity kk ? kk : null;
            entityData.set(HELD, -1);
            if (held != null) held.setHeldBy(null);
        }
        entityData.set(BLOCKING, false);
        finishTarget = k.getId();
        finishTick = 0;
        entityData.set(FINISH, KaijuEntity.FINISH_KILL + 8);
        k.beginFinished(this);
        triggerAnim("attack", "finisher");
        if (level() instanceof ServerLevel s0)
            com.ironcolossi.network.CinematicPacket.near(s0, position(), 140, new com.ironcolossi.network.CinematicPacket(
                    com.ironcolossi.network.CinematicPacket.FINISHER, getId(), k.getId(), position(), "Finisher", k.getDisplayName().getString() + " down"));
        playAt(ModSounds.MECH_SERVO.get(), spec.shoulderY(), 6f, 0.7f);
        fx(FightPacket.FINISHER, k.getId(), 0, 0);
    }

    private void tickFinisher(ServerLevel sl) {
        if (finishTarget < 0) return;
        int t = ++finishTick;
        KaijuEntity k = sl.getEntity(finishTarget) instanceof KaijuEntity kk ? kk : null;
        if (k != null) {                                         // hold it at arm's length, facing it
            float want = (float) (Mth.atan2(k.getZ() - getZ(), k.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
            setYRot(Mth.approachDegrees(getYRot(), want, 8f));
            yBodyRot = getYRot();
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
        if (t == 6) playAt(ModSounds.MECH_GRAB.get(), spec.shoulderY(), 8f, 0.8f);
        if (t == KaijuEntity.FINISH_HIT) playAt(ModSounds.PILE_DRIVER.get(), spec.shoulderY(), 9f, 0.8f);
        if (t >= KaijuEntity.FINISH_KILL + 8 || k == null && t > 4) finishTarget = -1;
    }

    private void tickGrab(ServerLevel sl) {
        if (grabCooldown > 0 && getHeldId() < 0) grabCooldown--;
        if (grabTick < 0) return;
        int t = ++grabTick;
        if (t == 7) {
            KaijuEntity k = level().getEntity(grabTarget) instanceof KaijuEntity kk && kk.canBeGrabbed() ? kk : null;
            Vec3 to = k == null ? Vec3.ZERO : new Vec3(k.getX() - getX(), 0, k.getZ() - getZ());
            if (k != null && to.length() - k.getBbWidth() / 2 - getBbWidth() / 2 < 18) {
                entityData.set(HELD, k.getId());
                entityData.set(CLINCH_HITS, 0);
                k.setHeldBy(this);
                holdTicks = 0;
                holdLimit = (k.isEnraged() ? 50 : 70) + (isCustom() ? MechParts.grip(getBuild()) : 0);
                holdAction = 0;
                Vec3 c = TitanUtil.local(this, 0, spec.shoulderY() - 6, -spec.reach() * 0.7);
                sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_GRAB.get(), SoundSource.NEUTRAL, 7f, 0.9f);
                TitanUtil.particles(sl, ParticleTypes.CRIT, c, 50, 4, 4, 4, 0.6);
                ModNetwork.shake(sl, c, 0.8f, 110);
            } else {
                fx(FightPacket.GRAB_MISS, 0, 0, 0);
                grabCooldown = 30;
            }
        }
        if (t >= 12) grabTick = -1;
    }

    private void tickHold(ServerLevel sl) {
        if (getHeldId() < 0) return;
        KaijuEntity k = getHeld();
        if (k == null || !k.isAlive() || k.isDeadOrDying()) { release(null); return; }
        holdTicks++;
        entityData.set(STRAIN, Math.min(100, holdTicks * 100 / Math.max(1, holdLimit)));
        Vec3 p = holdPoint(k);
        k.moveTo(p.x, p.y, p.z, getYRot() + 180f, 0);
        k.yBodyRot = k.yHeadRot = getYRot() + 180f;
        if (holdTicks % 12 == 0) {
            TitanUtil.particles(sl, ParticleTypes.CRIT, p.add(0, 20, 0), 20, 6, 10, 6, 0.4);
            if (random.nextInt(2) == 0) k.playAt(ModSounds.voice(k.kaijuId(), "snarl"), 7f, 0.95f + random.nextFloat() * 0.1f);
            ModNetwork.shake(sl, p, 0.4f, 80);
        }
        if (holdAction > 0) { tickHoldAction(sl, k); return; }
        if (holdTicks >= holdLimit) {                       // it wriggles free and shoves the mech back
            release(k);
            k.breakHold(this);
            impulse(Vec3.directionFromRotation(0, getYRot()).scale(-1.3).add(0, 0.2, 0));
            fx(FightPacket.HOLD_BROKEN, k.getId(), 0, 0);
        }
    }

    private void startHoldAction(int action) {
        if (holdAction > 0 || getHeldId() < 0) return;
        holdAction = action;
        holdActionTick = 0;
        triggerAnim("attack", action == 1 ? "throw" : "slam_held");
        playAt(ModSounds.MECH_SERVO.get(), spec.shoulderY(), 4f, 0.65f);
    }

    private void tickHoldAction(ServerLevel sl, KaijuEntity k) {
        int t = ++holdActionTick;
        if (holdAction == 1) {                                // throw: heave it forward and up
            if (t == 6) playAt(ModSounds.MECH_THROW.get(), spec.shoulderY(), 7f, 0.9f);
            if (t == 9) {
                Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
                release(k);
                k.thrownBy(this, fwd.scale(3.8).add(0, 1.35, 0));
                ModNetwork.shake(sl, position(), 0.8f, 120);
            }
        } else {                                              // slam: overhead, then straight down into the ground
            if (t == 8) playAt(ModSounds.MECH_SWING.get(), spec.shoulderY(), 6f, 0.6f);
            if (t == 11) {
                Vec3 p = holdPoint(k);
                int gy = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
                release(k);
                k.moveTo(p.x, Math.min(getY() + 2, Math.max(gy, getY() - 6)), p.z, k.getYRot(), 0);
                k.slammedBy(this);
            }
        }
    }

    /** Let go of the held kaiju (dropped where it hangs unless thrown / slammed afterwards). */
    private void release(KaijuEntity k) {
        if (k == null) k = getHeld();
        entityData.set(HELD, -1);
        entityData.set(STRAIN, 0);
        holdAction = 0;
        holdTicks = 0;
        grabCooldown = GRAB_COOLDOWN;
        if (k != null && k.getHeldBy() == getId()) k.setHeldBy(null);
    }

    private void tickPinned(ServerLevel sl) {
        int p = getPinned();
        if (p <= 0) return;
        Entity k = level().getEntity(pinKaiju);
        if (!(k instanceof KaijuEntity kk) || !kk.isAlive() || kk.isDeadOrDying()) {
            entityData.set(PINNED, 0); entityData.set(MASH, 0); pinKaiju = -1;
            fx(FightPacket.FREED, 1, 0, 0);
            return;
        }
        entityData.set(PINNED, p - 1);
        if (p - 1 <= 0) breakFree(sl, false);
    }

    /** Armour plates blow off as the hull drops through each damage stage (the model hides them client side). */
    private void tickDamageStage(ServerLevel sl) {
        int st = damageStage();
        if (lastStage < 0) lastStage = st;
        if (st > lastStage && isAlive()) {
            double[][] spots = {{spec.armX() * 0.9, spec.shoulderY() + 4, 0}, {-spec.footX(), 26, -3}, {-spec.armX(), spec.shoulderY() - 10, 0},
                    {spec.footX(), 12, -4}, {6, spec.shoulderY() - 12, -8}, {spec.armX(), spec.shoulderY() - 10, 0}, {-spec.footX(), 12, -4},
                    {spec.footX(), 26, -3}, {-spec.armX() * 0.9, spec.shoulderY() + 4, 0}, {-6, spec.shoulderY() - 12, -8}};
            int from = st == 1 ? 0 : st == 2 ? 2 : 5, to = st == 1 ? 2 : st == 2 ? 5 : 10;
            for (int i = from; i < to; i++) {
                Vec3 at = TitanUtil.local(this, spots[i][0], spots[i][1], spots[i][2]);
                TitanUtil.particles(sl, ParticleTypes.EXPLOSION, at, 3, 2, 2, 2, 0);
                TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, at, 30, 2, 2, 2, 0.08);
                TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, at, 60, 2, 2, 2, 0.7);
                if (Config.DEBRIS.get()) {
                    for (int j = 0; j < 5; j++) {
                        Vec3 out = at.subtract(position().add(0, at.y - getY(), 0)).normalize();
                        Vec3 v = out.scale(0.5 + random.nextDouble() * 0.6).add(random.nextGaussian() * 0.25, 0.4 + random.nextDouble() * 0.5, random.nextGaussian() * 0.25);
                        BlockState plate = j % 3 == 0 ? Blocks.IRON_BLOCK.defaultBlockState() : j % 3 == 1 ? Blocks.GRAY_CONCRETE.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
                        DebrisEntity.launch(sl, BlockPos.containing(at), plate, v, 0f);
                    }
                }
                sl.playSound(null, at.x, at.y, at.z, ModSounds.MECH_ARMOR_BREAK.get(), SoundSource.NEUTRAL, 6f, 0.8f + random.nextFloat() * 0.3f);
            }
            ModNetwork.shake(sl, position(), 0.9f, 140);
            fx(FightPacket.ARMOR_BREACH, st, 0, 0);
        }
        lastStage = st;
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
        if (npcDriving && getControllingPassenger() == null && npcPilot()) {
            setSpeed((float) (getAttributeValue(Attributes.MOVEMENT_SPEED) * Config.MECH_SPEED_MULTIPLIER.get()));
            input = new Vec3(npcStrafe, input.y, npcDrive);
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
        level().playSound(null, c.x, c.y, c.z, ModSounds.MECH_POWER_UP.get(), SoundSource.NEUTRAL, 3f, 1.0f);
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
        if (stack.is(com.ironcolossi.registry.ModItems.PILOT_CONTRACT.get()) && !isVehicle()) {      // hire an NPC pilot
            if (!level().isClientSide) {
                setNpc(true, player, blockPosition());
                if (!player.getAbilities().instabuild) stack.shrink(1);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.ironcolossi.npc_hired", npcName(), spec.displayName()), true);
                playAt(ModSounds.MECH_POWER_UP.get(), 40, 3f, 1.1f);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (isNpc() && player.isShiftKeyDown() && stack.isEmpty() && !isVehicle()) {             // send the NPC pilot home
            if (!level().isClientSide) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.ironcolossi.npc_dismissed", npcName()), true);
                setNpc(false, null, null);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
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
            if (entityData.get(FINISH) > 0 || getSeized() > 0) { want = getYRot(); lock = null; }
            if (lock != null) want = (float) (Mth.atan2(lock.getZ() - getZ(), lock.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
            // turning has momentum: the hull eases into a turn and settles out of it instead of snapping at a fixed rate
            // (and yRotO is left alone, so the turn is interpolated smoothly between ticks)
            float maxRate = 2.2f + (float) spec.speed() * 7f;
            float diff = (!freeLook || lock != null) ? Mth.wrapDegrees(want - getYRot()) : 0f;
            float targetVel = Mth.clamp(diff * 0.22f, -maxRate, maxRate);
            turnVel += (targetVel - turnVel) * 0.3f;
            if (Math.abs(turnVel) > 1.0E-3f) {
                float yaw = getYRot() + turnVel;
                setYRot(yaw);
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
        if (!isDeadOrDying() && getPinned() <= 0 && getSeized() <= 0 && entityData.get(FINISH) <= 0 && w != WeaponType.QUAKE_STOMP && w != WeaponType.FORTIFY && w != WeaponType.SEISMIC_SLAM) {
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

    private float turnVel, speedFactor = 1f;

    @Override
    protected float getRiddenSpeed(Player player) {
        double s = getAttributeValue(Attributes.MOVEMENT_SPEED) * Config.MECH_SPEED_MULTIPLIER.get();
        float boost = level().isClientSide ? boostRamp : isBoosting() ? 1f : 0f;
        s *= 1 + 0.8 * boost;                                // eases in and out instead of snapping to full speed
        float want = 1f;                                     // guard / weapons / holding slow the mech gradually, not in one step
        if (getActiveSlot() >= 0) want *= 0.5f;
        if (clientGuard || isBlocking()) want *= 0.4f;
        if (getHeldId() >= 0) want *= 0.45f;
        speedFactor = Mth.approach(speedFactor, want, 0.06f);
        return (float) (s * speedFactor);
    }

    // jump jets (hold and release jump while piloting)
    @Override public void onPlayerJump(int power) { if (power > 0) pendingJump = Math.min(1f, power / 90f); }
    @Override public boolean canJump() { return isAlive() && getActiveSlot() < 0 && onGround() && getPinned() <= 0 && getHeldId() < 0; }
    @Override public void handleStopJump() {}
    @Override
    public void handleStartJump(int power) {
        if (level() instanceof ServerLevel sl) {
            playAt(ModSounds.MECH_BOOST_START.get(), 30, 7f, 0.8f);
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
        if (!level().isClientSide) {
            entityData.set(BLOCKING, false);
            if (getHeldId() >= 0) release(null);
            if (getPinned() > 0 && level() instanceof ServerLevel sl) breakFree(sl, false);
        }
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return hasPassenger(attacker);
    }

    // ------------------------------------------------------------------ weapons
    public void tryFire(int slot, Player pilot) {
        if (slot < 0 || slot >= SLOTS) return;
        if (getActiveSlot() >= 0 || getCooldown(slot) > 0 || isDeadOrDying()) return;
        if (isBlocking() || getHeldId() >= 0 || getPinned() > 0 || isBusy()) return;
        WeaponType w = getWeapon(slot);
        entityData.set(ACTIVE, slot);
        weaponTick = 0;
        hitThisMove.clear();
        setCooldown(slot, Math.round(w.cooldown * (isCustom() ? MechParts.cooldown(getExtra()) : 1f)));
        triggerAnim("attack", w.anim);
        switch (w) {
            case PLASMA_LANCE, LANCE_BURST -> playAt(ModSounds.PLASMA_CHARGE.get(), spec.shoulderY(), 5f, w == WeaponType.LANCE_BURST ? 1.3f : 1.0f);
            case RAILGUN -> playAt(ModSounds.RAILGUN_CHARGE.get(), spec.shoulderY(), 6f, 1.0f);
            case ROTARY_CANNON -> playAt(ModSounds.ROTARY_SPIN.get(), spec.shoulderY(), 5f, 1.0f);
            case EMP_PULSE -> playAt(ModSounds.EMP_CHARGE.get(), 50, 6f, 1.0f);
            case CLUSTER_SALVO -> playAt(ModSounds.MECH_SERVO.get(), spec.podY(), 4f, 1.4f);
            case ARC_BLADE, TWIN_BLADES -> { entityData.set(BLADE_OUT, true); playAt(ModSounds.BLADE_SWING.get(), 40, 5f, 0.8f); }
            case HORNET_MISSILES, FLAK_BARRAGE -> playAt(ModSounds.MECH_SERVO.get(), spec.podY(), 4f, 1.2f);
            case JET_DASH, SKY_LEAP -> playAt(ModSounds.MECH_BOOST_START.get(), 40, 7f, 0.9f);
            case FLAMETHROWER, INFERNO_BURST, MAGMA_MORTAR -> playAt(ModSounds.MECH_SERVO.get(), spec.shoulderY(), 4f, 0.7f);
            default -> playAt(ModSounds.MECH_SERVO.get(), 50, 4f, 0.8f);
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
            case PLASMA_LANCE -> { if (t == 15) shoot(TitanProjectile.Kind.PLASMA, muzzle(), 3.4, 0, ModSounds.PLASMA_FIRE.get(), 1.0f); }
            case ARC_BLADE -> { if (t == 12) bladeSweep(sl, 110, 26); }
            case TWIN_BLADES -> { if (t == 11) bladeSweep(sl, 150, 34); }
            case HORNET_MISSILES -> { if (t >= 10 && t <= 30 && (t - 10) % 4 == 0) missiles(sl, pilot); }
            case QUAKE_STOMP -> { if (t == 15) stomp(sl, TitanUtil.local(this, spec.footX(), 0, -4), 30, 45); }
            case SEISMIC_SLAM -> { if (t == 15) slam(sl); }
            case FLAK_BARRAGE -> {
                if (t >= 6 && t <= 34 && t % 2 == 0) {
                    Vec3 pod = TitanUtil.local(this, (t % 4 == 0 ? 1 : -1) * spec.podX(), spec.podY(), spec.podZ() - 8);
                    shoot(TitanProjectile.Kind.FLAK, pod, 4.0, 0.05, ModSounds.FLAK_FIRE.get(), 0.9f + random.nextFloat() * 0.2f);
                }
            }
            case FORTIFY -> { if (t == 7) fortify(sl); }
            case LANCE_BURST -> { if (t >= 6 && t <= 27 && (t - 6) % 3 == 0) shoot(TitanProjectile.Kind.BEAM, muzzle(), 5.0, 0.02, ModSounds.BEAM_FIRE.get(), 0.95f + random.nextFloat() * 0.1f); }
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
            case RAILGUN -> { if (t == 20) railgun(sl); }
            case ROTARY_CANNON -> {
                if (t >= 8 && t <= 40) {
                    int side = t % 2 == 0 ? 1 : -1;
                    Vec3 from = TitanUtil.local(this, side * spec.armX(), spec.shoulderY() - 6, -(spec.reach() + 2));
                    shoot(TitanProjectile.Kind.FLAK, from, 6.5, 0.025, ModSounds.ROTARY_FIRE.get(), 0.9f + random.nextFloat() * 0.2f);
                }
            }
            case PILE_DRIVER -> { if (t == 9) pileDriver(sl); }
            case EMP_PULSE -> { if (t == 14) emp(sl); }
            case CLUSTER_SALVO -> { if (t >= 10 && t <= 34 && t % 2 == 0) cluster(sl, pilot); }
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

    /** Railgun: a hitscan slug that punches straight through everything on its line. */
    private void railgun(ServerLevel sl) {
        Vec3 from = muzzle();
        Vec3 dir = aimPoint().subtract(from).normalize();
        double len = 260;
        Vec3 to = from.add(dir.scale(len));
        java.util.Set<LivingEntity> hit = new java.util.HashSet<>();
        for (double d = 0; d < len; d += 4) {
            Vec3 p = from.add(dir.scale(d));
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(3.5),
                    e -> e != this && !hasPassenger(e) && !TitanUtil.isFriendly(this, e)))
                if (hit.add(e)) e.hurt(damageSources().mobAttack(this), dmg(170) * rangedMultiplier());
            if (d % 8 == 0) TitanUtil.particles(sl, ParticleTypes.END_ROD, p, 3, 0.3, 0.3, 0.3, 0.02);
            if (d % 16 == 0) TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, p, 6, 0.6, 0.6, 0.6, 0.2);
        }
        for (LivingEntity e : hit) if (e instanceof KaijuEntity k) k.flinch();
        com.ironcolossi.world.Destruction.crater(sl, to, 3.0, this, 0.4f, false, false);
        sl.playSound(null, from.x, from.y, from.z, ModSounds.RAILGUN_FIRE.get(), SoundSource.NEUTRAL, 9f, 1.0f);
        TitanUtil.particles(sl, ParticleTypes.FLASH, from, 1, 0, 0, 0, 0);
        ModNetwork.shake(sl, from, 1.0f, 90);
        setDeltaMovement(getDeltaMovement().add(getLookAngle().scale(-0.6)));          // recoil
    }

    /** Pile driver: a punch that fires the forearm spike into the target for a heavy hit and a stagger. */
    private void pileDriver(ServerLevel sl) {
        Vec3 fist = TitanUtil.local(this, spec.armX(), spec.shoulderY() - 8, -spec.reach());
        AABB box = TitanUtil.boxAt(TitanUtil.local(this, spec.armX() * 0.6, spec.shoulderY() - 12, -(spec.reach() - 8)), 14, 30, 18);
        TitanUtil.hurtArea(this, box, dmg(150) * meleeMultiplier(), 4.0, 0.5);
        for (KaijuEntity k : sl.getEntitiesOfClass(KaijuEntity.class, box)) k.stagger(40);
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, fist, 2, 1, 1, 1, 0);
        TitanUtil.particles(sl, ParticleTypes.CRIT, fist, 120, 3, 3, 3, 1.0);
        sl.playSound(null, fist.x, fist.y, fist.z, ModSounds.PILE_DRIVER.get(), SoundSource.NEUTRAL, 9f, 1.0f);
        sl.playSound(null, fist.x, fist.y, fist.z, ModSounds.MECH_IMPACT.get(), SoundSource.NEUTRAL, 7f, 0.7f);
        ModNetwork.shake(sl, fist, 1.2f, 120);
    }

    /** EMP pulse: an expanding shock ring that interrupts and stuns every kaiju close by. */
    private void emp(ServerLevel sl) {
        Vec3 c = position().add(0, 40, 0);
        for (KaijuEntity k : sl.getEntitiesOfClass(KaijuEntity.class, getBoundingBox().inflate(70, 50, 70))) {
            k.stagger(70);
            k.hurt(damageSources().mobAttack(this), dmg(30));
        }
        for (int i = 0; i < 90; i++) {
            double a = i / 90.0 * Math.PI * 2;
            for (ServerPlayer pl : sl.players())
                if (pl.distanceToSqr(c) < 400 * 400)
                    sl.sendParticles(pl, ParticleTypes.ELECTRIC_SPARK, true, getX() + Math.cos(a) * 6, getY() + 30, getZ() + Math.sin(a) * 6,
                            0, Math.cos(a) * 3, 0, Math.sin(a) * 3, 1.0);
        }
        TitanUtil.particles(sl, ParticleTypes.FLASH, c, 3, 4, 4, 4, 0);
        sl.playSound(null, c.x, c.y, c.z, ModSounds.EMP_BLAST.get(), SoundSource.NEUTRAL, 10f, 1.0f);
        ModNetwork.shake(sl, c, 0.7f, 120);
    }

    /** Cluster salvo: micro-missiles from the shoulder pods that spread out over the target. */
    private void cluster(ServerLevel sl, Player pilot) {
        Entity homing = missileTarget(pilot);
        Vec3 target = aimPoint();
        for (int side : new int[]{-1, 1}) {
            Vec3 pod = TitanUtil.local(this, side * spec.podX(), spec.podY() + 2, spec.podZ() + 2);
            Vec3 launch = new Vec3(random.nextGaussian() * 0.5, 1.0 + random.nextFloat() * 0.4, random.nextGaussian() * 0.5);
            Vec3 scatter = target.add(random.nextGaussian() * 9, random.nextGaussian() * 6, random.nextGaussian() * 9);
            TitanProjectile.shoot(this, TitanProjectile.Kind.MISSILE, pod, launch).homeOn(random.nextBoolean() ? homing : null, scatter);
        }
        playAt(ModSounds.MISSILE_LAUNCH.get(), spec.podY(), 5f, 1.3f + random.nextFloat() * 0.2f);
    }

    /** Lock-on range in blocks (custom builds: head sensors and radar). */
    public double lockRange() { return isCustom() ? 330 * MechParts.sensors(getBuild(), getExtra()) : 450; }

    public float rangedMultiplier() { return isCustom() ? MechParts.ranged(getExtra()) : 1f; }

    private void punch(ServerLevel sl) {
        Vec3 fist = TitanUtil.local(this, spec.armX(), spec.shoulderY(), -spec.reach());
        TitanUtil.hurtArea(this, TitanUtil.boxAt(TitanUtil.local(this, spec.armX() * 0.6, spec.shoulderY() - 12, -(spec.reach() - 10)), 16, 34, 16), dmg(75), 3.0, 0.6);
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, fist, 1, 0, 0, 0, 0);
        TitanUtil.particles(sl, ParticleTypes.CRIT, fist, 80, 3, 3, 3, 0.8);
        sl.playSound(null, fist.x, fist.y, fist.z, ModSounds.MECH_IMPACT.get(), SoundSource.NEUTRAL, 7f, 0.8f);
        sl.playSound(null, fist.x, fist.y, fist.z, ModSounds.EXPLOSION.get(), SoundSource.NEUTRAL, 4f, 1.3f);
        ModNetwork.shake(sl, fist, 0.8f, 100);
    }

    private void bladeSweep(ServerLevel sl, float damage, double halfWidth) {
        TitanUtil.hurtArea(this, TitanUtil.boxAt(TitanUtil.local(this, 0, 40, -30), halfWidth, 40, 20), dmg(damage), 2.5, 0.3);
        for (int i = -4; i <= 4; i++) {
            Vec3 p = TitanUtil.local(this, i * 6, 42 - Math.abs(i), -32 + Math.abs(i) * 2);
            TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, p, 2, 1, 1, 1, 0);
            TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, p, 10, 2, 2, 2, 0.3);
        }
        playAt(ModSounds.BLADE_SWING.get(), 40, 7f, 1.0f);
        playAt(ModSounds.MECH_SWING.get(), 40, 5f, 0.8f);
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
        playAt(ModSounds.MISSILE_LAUNCH.get(), spec.podY(), 6f, 0.9f + random.nextFloat() * 0.2f);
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
        sl.playSound(null, foot.x, foot.y, foot.z, ModSounds.EXPLOSION.get(), SoundSource.NEUTRAL, 9f, 0.7f);
        sl.playSound(null, foot.x, foot.y, foot.z, ModSounds.MECH_IMPACT.get(), SoundSource.NEUTRAL, 8f, 0.6f);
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
        playAt(ModSounds.MECH_POWER_UP.get(), 40, 6f, 0.8f);
        playAt(ModSounds.MECH_BLOCK.get(), 40, 5f, 0.7f);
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
        if (t % 10 == 8) sl.playSound(null, from.x, from.y, from.z, ModSounds.FLAMETHROWER.get(), SoundSource.NEUTRAL, 6f, 0.9f + random.nextFloat() * 0.15f);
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
        sl.playSound(null, from.x, from.y, from.z, ModSounds.FLAK_FIRE.get(), SoundSource.NEUTRAL, 5f, 0.6f);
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
        playAt(ModSounds.EXPLOSION.get(), 40, 9f, 0.7f);
        playAt(ModSounds.FLAMETHROWER.get(), 40, 8f, 0.7f);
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
            if (getDodges() < MAX_DODGES && ++dodgeRecharge >= (isCustom() ? MechParts.dodgeRecharge(getExtra()) : DODGE_RECHARGE)) {
                dodgeRecharge = 0;
                entityData.set(DODGES, getDodges() + 1);
            }
            if (getLockTarget() == null && getLockId() >= 0) setLockId(-1);
            ServerLevel slv = (ServerLevel) level();
            if (isAlive()) {
                tickCombo(slv);
                tickGrab(slv);
                tickFinisher(slv);
                tickHold(slv);
                tickPinned(slv);
                tickDamageStage(slv);
            }
            if (getCounter() > 0) entityData.set(COUNTER, getCounter() - 1);
            if (clinchCooldown > 0) clinchCooldown--;
            if (getSeized() > 0) entityData.set(SEIZED, getSeized() - 1);
            if (entityData.get(FINISH) > 0) entityData.set(FINISH, entityData.get(FINISH) - 1);
            if (isAlive()) tickNpc(slv);
            if (incomingKaiju >= 0 && level().getGameTime() > incomingImpact + 4) { incomingKaiju = -1; incomingSeize = false; }
            if (isBlocking() && getControllingPassenger() == null) entityData.set(BLOCKING, false);
            if (isBoosting() && tickCount % 3 == 0) {
                ServerLevel sl = (ServerLevel) level();
                TitanUtil.particles(sl, ParticleTypes.FLAME, TitanUtil.local(this, 0, 48, 14), 10, 3, 4, 2, 0.05);
                TitanUtil.particles(sl, ParticleTypes.SMOKE, TitanUtil.local(this, 0, 48, 16), 6, 3, 4, 2, 0.05);
            }
        } else {
            guardOffTicks = isBlocking() ? 0 : guardOffTicks + 1;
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
        if (hp < 0.7f && isAlive() && tickCount % (hp < 0.2f ? 1 : hp < 0.45f ? 3 : 6) == 0) {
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
                if (damageStage() >= 2 && random.nextInt(3) == 0)
                    level().playLocalSound(getX(), getY() + 30, getZ(), ModSounds.MECH_SERVO.get(), SoundSource.NEUTRAL, 3f, 0.5f, false);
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
        boolean mech = e instanceof MechEntity;
        l.playLocalSound(foot.x, foot.y, foot.z, mech ? ModSounds.MECH_STEP.get() : ModSounds.KAIJU_STEP.get(), mech ? SoundSource.NEUTRAL : SoundSource.HOSTILE,
                6f * Math.max(0.6f, shake), 0.85f + l.getRandom().nextFloat() * 0.25f, false);
        if (mech && l.getRandom().nextInt(3) == 0)                                // knee and ankle hydraulics venting
            l.playLocalSound(foot.x, foot.y + 18, foot.z, ModSounds.MECH_HYDRAULIC.get(), SoundSource.NEUTRAL, 2.5f,
                    0.85f + l.getRandom().nextFloat() * 0.3f, false);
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
        if (deathTime == 1) { if (getHeldId() >= 0) release(null); ejectPassengers(); }
        if (deathTime % 8 == 0 && deathTime < 50) {
            Vec3 p = TitanUtil.local(this, random.nextInt(30) - 15, 20 + random.nextInt(45), random.nextInt(14) - 7);
            TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, p, 1, 0, 0, 0, 0);
            TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, p, 40, 3, 3, 3, 0.1);
            sl.playSound(null, p.x, p.y, p.z, ModSounds.EXPLOSION.get(), SoundSource.NEUTRAL, 7f, 0.8f);
            if (deathTime % 16 == 0) sl.playSound(null, p.x, p.y, p.z, ModSounds.MECH_ARMOR_BREAK.get(), SoundSource.NEUTRAL, 6f, 0.7f);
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
            Vec3 from = source.getSourcePosition() != null ? source.getSourcePosition() : source.getEntity() != null ? source.getEntity().position() : null;
            if (isBlocking() && from != null && inFront(from) && level() instanceof ServerLevel sl) {
                if (source.getEntity() instanceof KaijuEntity k && source.getDirectEntity() == k && tickCount - blockStart <= parryWindow() && !incomingSeize) {
                    parry(sl, k);                            // guard snapped up right as the blow landed
                    return false;
                }
                float through = isCustom() ? MechParts.guard(getBuild()) : 0.3f;
                amount *= armsLeft() == 2 ? through : Math.min(1f, through * 2f);
                blocked(sl, amount);
            }
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && level() instanceof ServerLevel && TitanUtil.isTitanDamage(source) && !isBlocking()) {
            if (amount >= 35 && !isBusy() && getActiveSlot() < 0 && getHeldId() < 0 && getPinned() <= 0) triggerAnim("attack", "hit_react");
            if (amount >= 20) fx(FightPacket.HIT, 0, (int) amount, 0);
        }
        return hurt;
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
            sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_IMPACT.get(), SoundSource.NEUTRAL, 8f, 0.6f);
            sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_STEP.get(), SoundSource.NEUTRAL, 8f, 0.7f);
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

    @Override protected SoundEvent getHurtSound(DamageSource s) { return ModSounds.MECH_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.MECH_ARMOR_BREAK.get(); }
    @Override protected float getSoundVolume() { return 5f; }
    @Override public float getVoicePitch() { return 0.4f; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Livery", getLivery());
        int[] lo = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) lo[i] = getWeapon(i).ordinal();
        tag.putIntArray("Loadout", lo);
        tag.putInt("DamageStage", lastStage);
        tag.putInt("Parts", getBuild());
        tag.putInt("Extra", getExtra());
        tag.putInt("LostArms", getLost());
        saveNpc(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setLivery(tag.getInt("Livery"));
        int[] lo = tag.getIntArray("Loadout");
        if (lo.length == SLOTS) for (int i = 0; i < SLOTS; i++) entityData.set(LOADOUT[i], lo[i]);
        lastStage = tag.contains("DamageStage") ? tag.getInt("DamageStage") : -1;
        if (tag.contains("Extra")) entityData.set(EXTRA, tag.getInt("Extra"));
        if (isCustom() && tag.contains("Parts")) { entityData.set(PARTS, tag.getInt("Parts")); refreshSpec(); }
        entityData.set(LOST, tag.getInt("LostArms"));
        loadNpc(tag);
    }

    // ------------------------------------------------------------------ GeckoLib
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 6, this::mainAnim));
        controllers.add(new AnimationController<>(this, "guard", 4, this::guardAnim));   // upper body layer: guard / hold / pinned
        AnimationController<MechEntity> attack = new AnimationController<>(this, "attack", 3, s -> PlayState.STOP);
        for (WeaponType w : WeaponType.values())
            attack.triggerableAnim(w.anim, RawAnimation.begin().thenPlay(anim(w.anim)));
        attack.triggerableAnim("jump", RawAnimation.begin().thenPlay(anim("jump")));
        for (String d : new String[]{"dodge_left", "dodge_right", "dodge_back", "combo1", "combo2", "combo3", "grab", "throw", "slam_held", "hit_react",
                "clinch_punch_l", "clinch_punch_r", "counter_grab", "arm_torn_l", "arm_torn_r", "finisher"})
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
            if (damageStage() >= 3) {                       // critical: a dragging, uneven gait
                state.getController().setAnimationSpeed(Mth.clamp(clientSpeed * 1.1, 0.35, 1.6));
                return state.setAndContinue(limp);
            }
            state.getController().setAnimationSpeed(Mth.clamp(clientSpeed, 0.35, 2.0));
            return state.setAndContinue(walk);
        }
        state.getController().setAnimationSpeed(1.0);
        return state.setAndContinue(idle);
    }

    private PlayState guardAnim(AnimationState<MechEntity> state) {
        if (isDeadOrDying() || isCarried()) return PlayState.STOP;
        if (getPinned() > 0) return state.setAndContinue(pinnedAnim);
        if (getHeldId() >= 0) return state.setAndContinue(holdAnim);
        if (isBlocking()) return state.setAndContinue(blockAnim);
        if (guardOffTicks < 6) return state.setAndContinue(blockEndAnim);
        return PlayState.STOP;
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
