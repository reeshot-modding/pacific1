package com.ironcolossi.entity;

import com.ironcolossi.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.UUID;

/**
 * A Skyhaul airlift: four heavy-lift crane helicopters flying as one formation. It either flies out to a mech,
 * lowers cables and lifts it ("pickup"), or arrives already carrying it from beyond the horizon ("carry-in"), then
 * crosses to the landing zone, sets the mech down gently, reels the cables in and flies away.
 * <p>
 * The formation keeps its own chunks loaded while it flies, and saves its flight plan, so a save and reload in the
 * middle of a delivery carries on where it left off.
 */
public class AirliftEntity extends Entity implements GeoEntity {
    /** Blocks between the bottom of the lifters and the top of the mech while it hangs on the cables. */
    public static final double GAP = 22;
    /** Lifter hubs (formation-local, blocks; same numbers as tools/gen_airlift.py). */
    public static final double[][] HUBS = {{-19, -20}, {19, -20}, {-19, 18}, {19, 18}};
    /** Cables grip the mech's shoulders: side (x sign), fore/aft offset in blocks, per lifter. */
    public static final double[][] ATTACH = {{-1, -3}, {1, -3}, {-1, 3}, {1, 3}};
    /** Shoulder height (blocks above the feet) and spread (fraction of the mech's width) for the cable grips. */
    public static final double SHOULDER_Y = 70, SHOULDER_SPREAD = 0.86;
    public static final double HOIST_Y = -5.5;
    public static final TicketType<ChunkPos> TICKET = TicketType.create("ironcolossi_airlift", Comparator.comparingLong(ChunkPos::toLong), 60);

    public enum Phase { APPROACH, HOOK, LIFT, CRUISE, DESCEND, RELEASE, DEPART }

    private static final EntityDataAccessor<Integer> MECH = SynchedEntityData.defineId(AirliftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> CABLE = SynchedEntityData.defineId(AirliftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(AirliftEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.airlift.fly");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private UUID mechId;
    @Nullable private UUID callerId;
    private boolean dropScene;
    private Vec3 target = Vec3.ZERO;
    private double groundY, cruiseY;
    private Phase phase = Phase.CRUISE;
    private int timer, lostTicks;
    private Vec3 vel = Vec3.ZERO;
    private float heading;
    private MechEntity mechCache;
    public Object clientSound;                       // client-only rotor sound handle

    public AirliftEntity(EntityType<? extends AirliftEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        setNoGravity(true);
    }

    /**
     * Start a delivery. {@code pickup}: the formation starts at {@code start} empty and flies to the mech first;
     * otherwise the mech is moved under the formation at {@code start} and arrives on the cables.
     */
    public static AirliftEntity launch(ServerLevel level, MechEntity mech, Vec3 start, Vec3 target, double groundY, double cruiseY,
                                       boolean pickup, @Nullable ServerPlayer caller) {
        AirliftEntity a = ModEntities.AIRLIFT.get().create(level);
        if (a == null) return null;
        a.mechId = mech.getUUID();
        a.callerId = caller == null ? null : caller.getUUID();
        a.target = target;
        a.groundY = groundY;
        a.cruiseY = cruiseY;
        Vec3 toTarget = target.subtract(start);
        a.heading = (float) (Mth.atan2(toTarget.z, toTarget.x) * Mth.RAD_TO_DEG) - 90f;
        a.moveTo(start.x, start.y, start.z, a.heading, 0);
        a.entityData.set(MECH, mech.getId());
        if (pickup) {
            a.setPhase(Phase.APPROACH);
        } else {
            mech.teleportTo(start.x, start.y - GAP - mech.getBbHeight(), start.z);
            mech.setCarried(true);
            a.carry(mech);
            a.entityData.set(CABLE, 1f);
            a.setPhase(Phase.CRUISE);
        }
        level.addFreshEntity(a);
        return a;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(MECH, -1);
        entityData.define(CABLE, 0f);
        entityData.define(PHASE, Phase.CRUISE.ordinal());
    }

    public int mechEntityId() { return entityData.get(MECH); }
    public float cable() { return entityData.get(CABLE); }
    public Phase phase() { return Phase.values()[Mth.clamp(entityData.get(PHASE), 0, Phase.values().length - 1)]; }

    private void setPhase(Phase p) {
        phase = p;
        timer = 0;
        entityData.set(PHASE, p.ordinal());
    }

    // ------------------------------------------------------------------ flight
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.ironcolossi.client.AirliftClient.tick(this));
            return;
        }
        ServerLevel sl = (ServerLevel) level();
        ChunkPos cp = new ChunkPos(blockPosition());
        sl.getChunkSource().addRegionTicket(TICKET, cp, 3, cp);
        timer++;
        MechEntity mech = findMech(sl);
        if (mech == null && phase != Phase.DEPART) {
            if (++lostTicks > 200) {
                tell("message.ironcolossi.airlift_lost");
                depart();
            }
        } else {
            lostTicks = 0;
        }
        float cable = cable();
        switch (phase) {
            case APPROACH -> {
                if (mech == null) break;
                double hookY = mech.getY() + mech.getBbHeight() + GAP;
                double horiz = horizontal(position(), mech.position());
                steer(new Vec3(mech.getX(), horiz > 50 ? Math.max(cruiseY, hookY) : hookY, mech.getZ()), 1.3, 0.04);
                turn(horiz > 40 ? velocityHeading() : mech.getYRot(), 2.5f);
                if (horiz < 1.5 && Math.abs(getY() - hookY) < 1.0 && Math.abs(Mth.degreesDifference(heading, mech.getYRot())) < 3) {
                    setPhase(Phase.HOOK);
                    tell("message.ironcolossi.airlift_hooking");
                }
            }
            case HOOK -> {
                if (mech == null) break;
                steer(new Vec3(mech.getX(), mech.getY() + mech.getBbHeight() + GAP, mech.getZ()), 0.3, 0.02);
                turn(mech.getYRot(), 1f);
                cable = Math.min(1f, timer / 40f);
                if (timer == 40) {
                    mech.setCarried(true);
                    level().playSound(null, mech.getX(), mech.getY() + mech.getBbHeight(), mech.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 6f, 0.5f);
                    level().playSound(null, mech.getX(), mech.getY() + mech.getBbHeight(), mech.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.NEUTRAL, 3f, 0.6f);
                }
                if (timer > 40) carry(mech);
                if (timer >= 55) setPhase(Phase.LIFT);
            }
            case LIFT -> {
                steer(new Vec3(getX(), cruiseY, getZ()), 0.6, 0.02);
                carry(mech);
                if (getY() > cruiseY - 2) {
                    setPhase(Phase.CRUISE);
                    tell("message.ironcolossi.airlift_enroute");
                }
            }
            case CRUISE -> {
                Vec3 goal = new Vec3(target.x, cruiseY, target.z);
                steer(goal, 1.4, 0.035);
                double horiz = horizontal(position(), goal);
                turn(horiz > 20 ? velocityHeading() : heading, 2f);
                carry(mech);
                if (horiz < 2 && vel.length() < 0.2) {
                    setPhase(Phase.DESCEND);
                    tell("message.ironcolossi.airlift_descending");
                }
            }
            case DESCEND -> {
                double h = mech == null ? 80 : mech.getBbHeight();
                double want = groundY + h + GAP;
                if (!dropScene && mech != null && getY() - want < 22 && callerId != null) {      // the caller gets the drop cutscene
                    dropScene = true;
                    ServerPlayer caller = sl.getServer().getPlayerList().getPlayer(callerId);
                    if (caller != null && caller.distanceToSqr(mech) < 300 * 300 && caller.getVehicle() == null)
                        com.ironcolossi.network.CinematicPacket.to(caller, new com.ironcolossi.network.CinematicPacket(
                                com.ironcolossi.network.CinematicPacket.MECH_DROP, mech.getId(), getId(), new Vec3(target.x, groundY, target.z),
                                mech.getSpec().displayName(), "Deployed"));
                }
                steer(new Vec3(target.x, want, target.z), getY() - want > 30 ? 0.7 : 0.22, 0.02);
                carry(mech);
                if (getY() - want < 0.35) {
                    if (mech != null) {
                        mech.teleportTo(mech.getX(), groundY, mech.getZ());
                        mech.setCarried(false);
                        mech.setDeltaMovement(Vec3.ZERO);
                        level().playSound(null, mech.getX(), groundY, mech.getZ(), SoundEvents.IRON_GOLEM_STEP, SoundSource.NEUTRAL, 6f, 0.4f);
                        TitanUtil.particles(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE, new Vec3(mech.getX(), groundY + 1, mech.getZ()), 60, 8, 0.5, 8, 0.05);
                    }
                    setPhase(Phase.RELEASE);
                    tell("message.ironcolossi.airlift_delivered");
                }
            }
            case RELEASE -> {
                steer(new Vec3(target.x, getY() + 0.05, target.z), 0.1, 0.01);
                cable = Math.max(0f, 1f - timer / 30f);
                if (timer >= 30) depart();
            }
            case DEPART -> {
                Vec3 fwd = new Vec3(-Mth.sin(heading * Mth.DEG_TO_RAD), 0, Mth.cos(heading * Mth.DEG_TO_RAD));
                steer(position().add(fwd.scale(60)).add(0, timer < 60 ? 25 : 8, 0), 1.6, 0.03);
                if (timer > 420 || horizontal(position(), target) > 280) discard();
            }
        }
        entityData.set(CABLE, cable);
        setYRot(heading);
        double fwdSpeed = vel.x * -Mth.sin(heading * Mth.DEG_TO_RAD) + vel.z * Mth.cos(heading * Mth.DEG_TO_RAD);
        setXRot(Mth.approach(getXRot(), (float) Mth.clamp(fwdSpeed * 7, -10, 10), 0.6f));
        if (phase.ordinal() < Phase.RELEASE.ordinal() && timer % 10 == 0) markLandingZone(sl);
    }

    private MechEntity findMech(ServerLevel sl) {
        if (mechCache != null && !mechCache.isRemoved() && mechCache.isAlive()) return mechCache;
        mechCache = mechId != null && sl.getEntity(mechId) instanceof MechEntity m && m.isAlive() ? m : null;
        if (mechCache != null) entityData.set(MECH, mechCache.getId());
        return mechCache;
    }

    /** Hang the mech under the formation, facing the way we fly. */
    private void carry(@Nullable MechEntity mech) {
        if (mech == null) return;
        mech.setCarried(true);
        mech.setPos(getX(), getY() - GAP - mech.getBbHeight(), getZ());
        mech.setYRot(heading);
        mech.yBodyRot = heading;
        mech.yHeadRot = heading;
        mech.setDeltaMovement(Vec3.ZERO);
        mech.fallDistance = 0;
        mech.setOnGround(false);
    }

    private void depart() {
        MechEntity mech = mechCache;
        if (mech != null && mech.isCarried()) mech.setCarried(false);
        entityData.set(MECH, -1);
        entityData.set(CABLE, 0f);
        setPhase(Phase.DEPART);
    }

    /** Ease the formation's velocity toward the goal, slowing down on arrival. */
    private void steer(Vec3 goal, double maxSpeed, double accel) {
        Vec3 d = goal.subtract(position());
        double dist = d.length();
        Vec3 want = dist < 1e-4 ? Vec3.ZERO : d.scale(Math.min(maxSpeed, dist * 0.06) / dist);
        Vec3 dv = want.subtract(vel);
        if (dv.length() > accel) dv = dv.normalize().scale(accel);
        vel = vel.add(dv);
        setPos(position().add(vel));
    }

    private float velocityHeading() {
        if (vel.horizontalDistanceSqr() < 0.04) return heading;
        return (float) (Mth.atan2(vel.z, vel.x) * Mth.RAD_TO_DEG) - 90f;
    }

    private void turn(float want, float rate) {
        heading = Mth.approachDegrees(heading, want, rate);
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private void markLandingZone(ServerLevel sl) {
        Vec3 lz = new Vec3(target.x, groundY + 0.5, target.z);
        TitanUtil.particles(sl, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, lz, 3, 0.3, 0.2, 0.3, 0.01);
        DustParticleOptions red = new DustParticleOptions(new Vector3f(1f, 0.25f, 0.15f), 3f);
        for (int i = 0; i < 16; i++) {
            double a = i / 16.0 * Math.PI * 2;
            TitanUtil.particles(sl, red, lz.add(Math.cos(a) * 12, 0.2, Math.sin(a) * 12), 1, 0, 0, 0, 0);
        }
    }

    private void tell(String key) {
        if (callerId == null || !(level() instanceof ServerLevel sl)) return;
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(callerId);
        if (p != null) p.displayClientMessage(Component.translatable(key), true);
    }

    // ------------------------------------------------------------------ entity plumbing
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 512 * 512; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(40, 12, 40).expandTowards(0, -110, 0); }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return new ClientboundAddEntityPacket(this); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Mech")) mechId = tag.getUUID("Mech");
        callerId = tag.hasUUID("Caller") ? tag.getUUID("Caller") : null;
        target = new Vec3(tag.getDouble("TX"), tag.getDouble("TY"), tag.getDouble("TZ"));
        groundY = tag.getDouble("Ground");
        cruiseY = tag.getDouble("Cruise");
        heading = tag.getFloat("Heading");
        vel = new Vec3(tag.getDouble("VX"), tag.getDouble("VY"), tag.getDouble("VZ"));
        setPhase(Phase.values()[Mth.clamp(tag.getInt("Phase"), 0, Phase.values().length - 1)]);
        timer = tag.getInt("Timer");
        entityData.set(CABLE, tag.getFloat("Cable"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (mechId != null) tag.putUUID("Mech", mechId);
        if (callerId != null) tag.putUUID("Caller", callerId);
        tag.putDouble("TX", target.x); tag.putDouble("TY", target.y); tag.putDouble("TZ", target.z);
        tag.putDouble("Ground", groundY);
        tag.putDouble("Cruise", cruiseY);
        tag.putFloat("Heading", heading);
        tag.putDouble("VX", vel.x); tag.putDouble("VY", vel.y); tag.putDouble("VZ", vel.z);
        tag.putInt("Phase", phase.ordinal());
        tag.putInt("Timer", timer);
        tag.putFloat("Cable", cable());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "rotors", 0, state -> state.setAndContinue(FLY)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
