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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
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

/**
 * The Bastion Warden: an ~81 block tall pilotable war mech.
 * Right-click to board, WASD to walk, look to steer, and Z/X/C/V/B (rebindable) for its five weapons.
 */
public class BastionWardenEntity extends PathfinderMob implements GeoEntity {

    public enum Weapon {
        //       anim        name                 duration fireTick cooldown
        PUNCH("punch", "Hammer Fist", 20, 9, 25),
        PLASMA("cannon", "Plasma Lance", 25, 15, 60),
        BLADE("blade", "Arc Blade", 30, 12, 80),
        MISSILES("missiles", "Hornet Missiles", 40, 10, 200),
        STOMP("stomp", "Quake Stomp", 30, 15, 100);

        public final String anim, displayName;
        public final int duration, fireTick, cooldown;

        Weapon(String anim, String displayName, int duration, int fireTick, int cooldown) {
            this.anim = anim; this.displayName = displayName;
            this.duration = duration; this.fireTick = fireTick; this.cooldown = cooldown;
        }
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.bastion_warden.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.bastion_warden.walk");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.bastion_warden.death");

    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<Integer>[] COOLDOWN = new EntityDataAccessor[Weapon.values().length];
    private static final EntityDataAccessor<Boolean> BLADE_OUT = SynchedEntityData.defineId(BastionWardenEntity.class, EntityDataSerializers.BOOLEAN);

    static {
        for (int i = 0; i < COOLDOWN.length; i++)
            COOLDOWN[i] = SynchedEntityData.defineId(BastionWardenEntity.class, EntityDataSerializers.INT);
    }

    /** Cockpit = centre of the head, in model pixels. */
    private static final double COCKPIT_Y = 67, COCKPIT_Z = -2;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private Weapon activeWeapon;
    private int weaponTick;
    private double lastX, lastZ;

    // client-side movement tracking (drives walk animation + footsteps for every viewer)
    public double clientSpeed;
    private double stepAccum;
    private boolean leftStep;

    public BastionWardenEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setMaxUpStep(9f);
        setPersistenceRequired();
        this.noCulling = true;
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 800)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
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
        entityData.define(BLADE_OUT, false);
    }

    public int getCooldown(Weapon w) { return entityData.get(COOLDOWN[w.ordinal()]); }
    private void setCooldown(Weapon w, int v) { entityData.set(COOLDOWN[w.ordinal()], v); }
    public boolean isBladeOut() { return entityData.get(BLADE_OUT); }

    // ------------------------------------------------------------------ piloting
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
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
        if (!isVehicle() && !player.isSecondaryUseActive() && isAlive()) {
            if (!level().isClientSide) {
                player.startRiding(this);
                level().playSound(null, getX(), getY() + 70, getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 3f, 0.6f);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        // heavy machine: the hull turns toward where the pilot looks, but slowly
        float yaw = Mth.approachDegrees(getYRot(), player.getYRot(), 3.0f);
        setYRot(yaw);
        yRotO = yaw;
        yBodyRot = yaw;
        yHeadRot = yaw + Mth.clamp(Mth.wrapDegrees(player.getYRot() - yaw), -60f, 60f);
        setXRot(player.getXRot() * 0.5f);
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 input) {
        if (activeWeapon == Weapon.STOMP || isDeadOrDying()) return Vec3.ZERO;
        float forward = player.zza;
        if (forward < 0) forward *= 0.5f;
        return new Vec3(player.xxa * 0.4f, 0, forward);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) (Config.MECH_SPEED.get() * (activeWeapon != null ? 0.5 : 1.0));
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        Vec3 c = TitanUtil.local(this, 0, COCKPIT_Y, COCKPIT_Z);
        move.accept(passenger, c.x, c.y - passenger.getEyeHeight(), c.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 front = TitanUtil.local(this, 0, 0, -16);
        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(front.x), Mth.floor(front.z));
        passenger.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
        return new Vec3(front.x, Math.max(y, getY()), front.z);
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return hasPassenger(attacker);
    }

    // ------------------------------------------------------------------ weapons
    public void tryFire(Weapon w, Player pilot) {
        if (activeWeapon != null || getCooldown(w) > 0 || isDeadOrDying()) return;
        activeWeapon = w;
        weaponTick = 0;
        setCooldown(w, w.cooldown);
        triggerAnim("attack", w.anim);
        switch (w) {
            case PLASMA -> playAt(SoundEvents.BEACON_POWER_SELECT, 40, 5f, 0.5f);
            case BLADE -> { entityData.set(BLADE_OUT, true); playAt(SoundEvents.ARMOR_EQUIP_NETHERITE, 40, 5f, 0.5f); }
            case MISSILES -> playAt(SoundEvents.PISTON_EXTEND, 65, 5f, 0.5f);
            case STOMP, PUNCH -> playAt(SoundEvents.IRON_GOLEM_ATTACK, 50, 5f, 0.4f);
        }
    }

    private void tickWeapon() {
        if (activeWeapon == null) return;
        weaponTick++;
        Player pilot = getControllingPassenger() instanceof Player p ? p : null;
        Weapon w = activeWeapon;
        if (w == Weapon.MISSILES) {
            if (weaponTick >= 10 && weaponTick <= 30 && (weaponTick - 10) % 4 == 0) fireMissiles(pilot);
        } else if (weaponTick == w.fireTick) {
            switch (w) {
                case PUNCH -> firePunch();
                case PLASMA -> firePlasma(pilot);
                case BLADE -> fireBlade();
                case STOMP -> fireStomp();
                default -> {}
            }
        }
        if (weaponTick >= w.duration) {
            activeWeapon = null;
            entityData.set(BLADE_OUT, false);
        }
    }

    private float dmg(float base) { return (float) (base * Config.MECH_DAMAGE_MULTIPLIER.get()); }

    private void firePunch() {
        ServerLevel sl = (ServerLevel) level();
        Vec3 fist = TitanUtil.local(this, 16, 57, -40);
        TitanUtil.hurtArea(this, TitanUtil.boxAt(TitanUtil.local(this, 10, 45, -30), 16, 34, 16), dmg(75), 3.0, 0.6);
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, fist, 1, 0, 0, 0, 0);
        TitanUtil.particles(sl, ParticleTypes.CRIT, fist, 80, 3, 3, 3, 0.8);
        sl.playSound(null, fist.x, fist.y, fist.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 6f, 0.6f);
        sl.playSound(null, fist.x, fist.y, fist.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 6f, 0.4f);
        ModNetwork.shake(sl, fist, 0.8f, 100);
    }

    private void firePlasma(Player pilot) {
        Vec3 muzzle = TitanUtil.local(this, -20, 35, -18);
        Vec3 dir = aimPoint(pilot).subtract(muzzle).normalize();
        TitanProjectile.shoot(this, TitanProjectile.Kind.PLASMA, muzzle, dir.scale(3.4));
        ServerLevel sl = (ServerLevel) level();
        TitanUtil.particles(sl, ParticleTypes.END_ROD, muzzle, 60, 1.5, 1.5, 1.5, 0.4);
        sl.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.NEUTRAL, 7f, 1.4f);
        ModNetwork.shake(sl, muzzle, 0.5f, 60);
    }

    private void fireBlade() {
        ServerLevel sl = (ServerLevel) level();
        TitanUtil.hurtArea(this, TitanUtil.boxAt(TitanUtil.local(this, 0, 40, -30), 26, 40, 20), dmg(110), 2.5, 0.3);
        for (int i = -4; i <= 4; i++) {
            Vec3 p = TitanUtil.local(this, i * 6, 42 - Math.abs(i), -32 + Math.abs(i) * 2);
            TitanUtil.particles(sl, ParticleTypes.SWEEP_ATTACK, p, 2, 1, 1, 1, 0);
            TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, p, 10, 2, 2, 2, 0.3);
        }
        playAt(SoundEvents.PLAYER_ATTACK_SWEEP, 40, 8f, 0.4f);
        playAt(SoundEvents.TRIDENT_RIPTIDE_3, 40, 5f, 0.6f);
        ModNetwork.shake(sl, position(), 0.5f, 80);
    }

    private void fireMissiles(Player pilot) {
        Vec3 aim = aimPoint(pilot);
        Entity target = missileTarget(pilot);
        for (int side : new int[]{-1, 1}) {
            Vec3 pod = TitanUtil.local(this, side * 16, 70, 0);
            Vec3 launch = new Vec3(random.nextGaussian() * 0.15, 1.2, random.nextGaussian() * 0.15)
                    .add(getLookAngle().scale(0.3));
            TitanProjectile.shoot(this, TitanProjectile.Kind.MISSILE, pod, launch).homeOn(target, aim);
            TitanUtil.particles((ServerLevel) level(), ParticleTypes.CLOUD, pod, 10, 1, 1, 1, 0.1);
        }
        playAt(SoundEvents.FIREWORK_ROCKET_LAUNCH, 70, 6f, 0.6f);
    }

    private void fireStomp() {
        ServerLevel sl = (ServerLevel) level();
        Vec3 foot = TitanUtil.local(this, 6, 0, -4);
        TitanUtil.shockwave(this, foot, 30, 25, dmg(45), 2.5, 1.2);
        BlockState ground = sl.getBlockState(BlockPos.containing(foot.x, foot.y - 0.5, foot.z));
        if (ground.isAir()) ground = Blocks.DIRT.defaultBlockState();
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        for (int i = 0; i < 48; i++) {
            double a = i / 48.0 * Math.PI * 2;
            for (double r = 6; r <= 28; r += 7) {
                Vec3 p = foot.add(Math.cos(a) * r, 0.5, Math.sin(a) * r);
                TitanUtil.particles(sl, dust, p, 3, 0.5, 0.3, 0.5, 0.3);
            }
        }
        TitanUtil.particles(sl, ParticleTypes.EXPLOSION_EMITTER, foot, 2, 4, 0, 4, 0);
        TitanUtil.particles(sl, ParticleTypes.CLOUD, foot, 120, 14, 1, 14, 0.25);
        sl.playSound(null, foot.x, foot.y, foot.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 9f, 0.5f);
        sl.playSound(null, foot.x, foot.y, foot.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 8f, 0.3f);
        ModNetwork.shake(sl, foot, 1.6f, 160);
    }

    /** What the pilot's crosshair is on, up to 320 blocks away. */
    public Vec3 aimPoint(Player pilot) {
        Vec3 eye = pilot != null ? pilot.getEyePosition() : getEyePosition();
        Vec3 look = pilot != null ? pilot.getLookAngle() : getLookAngle();
        Vec3 end = eye.add(look.scale(320));
        var block = level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pilot != null ? pilot : this));
        Vec3 blockHit = block.getLocation();
        EntityHitResult ent = ProjectileUtil.getEntityHitResult(level(), pilot != null ? pilot : this, eye, blockHit,
                new AABB(eye, blockHit).inflate(2), e -> e.isAlive() && e != this && !hasPassenger(e) && e.isPickable());
        return ent != null ? ent.getEntity().getBoundingBox().getCenter() : blockHit;
    }

    private Entity missileTarget(Player pilot) {
        Vec3 eye = pilot != null ? pilot.getEyePosition() : getEyePosition();
        Vec3 look = pilot != null ? pilot.getLookAngle() : getLookAngle();
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(250),
                        e -> e.isAlive() && e != this && !hasPassenger(e) && (e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof GravemawEntity))
                .stream()
                .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > 0.85)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(eye)))
                .orElse(null);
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
            for (Weapon w : Weapon.values()) if (getCooldown(w) > 0) setCooldown(w, getCooldown(w) - 1);
            tickWeapon();
            double dx = getX() - lastX, dz = getZ() - lastZ;
            if (tickCount % 4 == 0 && isAlive()) TitanUtil.crush(this, dx, dz);
            lastX = getX(); lastZ = getZ();
        } else {
            clientTick();
        }
    }

    private void clientTick() {
        double moved = Math.hypot(getX() - xo, getZ() - zo);
        clientSpeed = clientSpeed * 0.7 + moved * 0.3;
        if (!onGround() || isDeadOrDying()) return;
        stepAccum += moved;
        if (stepAccum > 24) {
            stepAccum = 0;
            leftStep = !leftStep;
            Vec3 foot = TitanUtil.local(this, leftStep ? 6 : -6, 0, -2);
            footstep(this, foot, 0.7f);
        }
    }

    /** Client-side footstep: dust ring, sound and camera shake. Shared with the Gravemaw. */
    public static void footstep(Entity e, Vec3 foot, float shake) {
        Level l = e.level();
        BlockState ground = l.getBlockState(BlockPos.containing(foot.x, foot.y - 0.5, foot.z));
        if (ground.isAir()) ground = l.getBlockState(BlockPos.containing(foot.x, foot.y - 1.5, foot.z));
        if (!ground.isAir()) {
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
            for (int i = 0; i < 60; i++) {
                double a = e.level().getRandom().nextDouble() * Math.PI * 2, r = 3 + e.level().getRandom().nextDouble() * 6;
                l.addAlwaysVisibleParticle(dust, foot.x + Math.cos(a) * r, foot.y + 0.3, foot.z + Math.sin(a) * r,
                        Math.cos(a) * 0.3, 0.25, Math.sin(a) * 0.3);
            }
        }
        for (int i = 0; i < 14; i++) {
            double a = e.level().getRandom().nextDouble() * Math.PI * 2;
            l.addAlwaysVisibleParticle(ParticleTypes.CLOUD, foot.x + Math.cos(a) * 6, foot.y + 0.5, foot.z + Math.sin(a) * 6,
                    Math.cos(a) * 0.2, 0.05, Math.sin(a) * 0.2);
        }
        l.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.IRON_GOLEM_STEP, SoundSource.NEUTRAL, 5f, 0.35f, false);
        l.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 5f, 0.4f, false);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientShake.addFrom(e, foot, shake, 110));
    }

    @Override
    protected float tickHeadTurn(float yRot, float amount) {
        return amount; // rotation is driven entirely by the pilot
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
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !TitanUtil.isTitanDamage(source)) amount *= 0.3f;
        return super.hurt(source, amount);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING) || s.is(DamageTypes.DROWN)
                || s.is(DamageTypes.CACTUS) || s.is(DamageTypes.SWEET_BERRY_BUSH) || super.isInvulnerableTo(s);
    }

    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushable() { return false; }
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
    }

    // ------------------------------------------------------------------ GeckoLib
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 6, this::mainAnim));
        AnimationController<BastionWardenEntity> attack = new AnimationController<>(this, "attack", 3, s -> PlayState.STOP);
        for (Weapon w : Weapon.values())
            attack.triggerableAnim(w.anim, RawAnimation.begin().thenPlay("animation.bastion_warden." + w.anim));
        controllers.add(attack);
    }

    private PlayState mainAnim(AnimationState<BastionWardenEntity> state) {
        if (isDeadOrDying()) return state.setAndContinue(DEATH);
        if (clientSpeed > 0.04) {
            state.getController().setAnimationSpeed(Mth.clamp(clientSpeed, 0.35, 2.0));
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
