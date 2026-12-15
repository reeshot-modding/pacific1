package com.ironcolossi.entity;

import com.ironcolossi.IronColossi;
import com.ironcolossi.registry.ModEntities;
import com.ironcolossi.registry.ModItems;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Map;

/**
 * The body a kaiju leaves behind. It stays until someone clears it: every hit carves material off and drops loot
 * (rolled from loot_tables/carcass/&lt;kaiju&gt;.json every {@link #LOOT_CHUNK} points carved), the skin tears open,
 * then the gutted body is stripped to bones, and the last blow breaks the remains apart for the big prizes
 * (loot_tables/carcass/&lt;kaiju&gt;_remains.json).
 * <p>
 * The body is solid: it is made of up to {@link #MAX_PARTS} {@link CarcassPart}s laid out from the collapsed pose.
 * Its yaw is snapped to a quarter turn so those parts line up exactly with the model.
 */
public class KaijuCarcassEntity extends Entity implements GeoEntity {
    public static final int MAX_PARTS = 64;
    public static final float LOOT_CHUNK = 20f;

    /** How a hit carves the carcass: how much material it removes per point of damage, and the chance each chunk drops loot. */
    public enum Harvest {
        HAND(1.0f, 1.0f), MECH(1.0f, 0.6f), RANGED(0.6f, 0.35f), BLAST(0.8f, 0.35f), FIRE(1.5f, 0f);
        final float mass, loot;
        Harvest(float mass, float loot) { this.mass = mass; this.loot = loot; }
    }

    private static final Map<String, Vector3f> ICHOR = Map.of(
            "gravemaw", new Vector3f(0.78f, 1f, 0.23f), "cragback", new Vector3f(0.35f, 0.93f, 1f),
            "skyreaver", new Vector3f(0.44f, 0.91f, 1f), "tidewrath", new Vector3f(0.27f, 1f, 0.85f),
            "magmaroth", new Vector3f(1f, 0.49f, 0.12f), "broodmother", new Vector3f(0.81f, 0.42f, 1f),
            "voltspine", new Vector3f(0.4f, 0.85f, 1f));
    private static final Vector3f BLOOD = new Vector3f(0.42f, 0.05f, 0.06f);

    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(KaijuCarcassEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> MASS = SynchedEntityData.defineId(KaijuCarcassEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> MAX_MASS = SynchedEntityData.defineId(KaijuCarcassEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(KaijuCarcassEntity.class, EntityDataSerializers.INT);

    private final CarcassPart[] parts;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private RawAnimation pose;
    private String poseKind = "";
    private float lootProgress;
    private int age;
    private int clientAge;
    private String placedKind;
    private double placedX, placedY, placedZ;
    private float placedYaw;
    private AABB cullBox;
    private int lastSplashTick = -1;
    private Harvest lastSplashKind;

    public KaijuCarcassEntity(EntityType<? extends KaijuCarcassEntity> type, Level level) {
        super(type, level);
        parts = new CarcassPart[MAX_PARTS];
        for (int i = 0; i < MAX_PARTS; i++) parts[i] = new CarcassPart(this, i);
        setId(ENTITY_COUNTER.getAndAdd(MAX_PARTS + 1) + 1);   // parts take the ids right after ours, on both sides
        this.noCulling = true;
    }

    public static KaijuCarcassEntity spawn(ServerLevel level, KaijuEntity kaiju, float yaw) {
        KaijuCarcassEntity c = ModEntities.KAIJU_CARCASS.get().create(level);
        if (c == null) return null;
        String kind = kaiju.kaijuId();
        float mass = CarcassShapes.get(kind).mass();
        c.entityData.set(KIND, kind);
        c.entityData.set(MAX_MASS, mass);
        c.entityData.set(MASS, mass);
        c.moveTo(kaiju.getX(), kaiju.getY(), kaiju.getZ(), snap(yaw), 0);
        if (kaiju.hasCustomName()) c.setCustomName(kaiju.getCustomName());
        level.addFreshEntity(c);
        return c;
    }

    /** Carcass yaw is always a quarter turn, so its solid parts line up with the body exactly. */
    public static float snap(float yaw) { return Math.round(yaw / 90f) * 90f; }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(KIND, "");
        entityData.define(MASS, 1f);
        entityData.define(MAX_MASS, 1f);
        entityData.define(AGE, 0);
    }

    public String kind() { return entityData.get(KIND); }

    public float massFraction() {
        float max = entityData.get(MAX_MASS);
        return max <= 0 ? 0 : Mth.clamp(entityData.get(MASS) / max, 0, 1);
    }

    /** 0 fresh, 1 torn open, 2 gutted, 3 bones. */
    public int stage() {
        float f = massFraction();
        return f > 0.75f ? 0 : f > 0.45f ? 1 : f > 0.18f ? 2 : 3;
    }

    /** Ticks since death (synced roughly; smooth on the client). */
    public int age() { return level().isClientSide ? clientAge : age; }

    public Component kaijuName() { return Component.translatable("entity." + IronColossi.MODID + "." + kind()); }

    // ------------------------------------------------------------------ ticking
    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            age++;
            if (age % 40 == 0) entityData.set(AGE, age);
            if (!onGround() || getDeltaMovement().y > 0) {           // a body that dies in the air falls
                double g = isInWater() ? 0.02 : 0.08;
                Vec3 v = getDeltaMovement();
                setDeltaMovement(0, Math.max(-3.0, (v.y - g) * (isInWater() ? 0.85 : 0.98)), 0);
                move(MoverType.SELF, getDeltaMovement());
                if (onGround()) setDeltaMovement(Vec3.ZERO);
            }
        } else {
            clientAge = Math.max(clientAge + 1, entityData.get(AGE));
            clientEffects();
        }
        placeParts();
    }

    private void placeParts() {
        String k = kind();
        if (k.equals(placedKind) && getX() == placedX && getY() == placedY && getZ() == placedZ && getYRot() == placedYaw) return;
        placedKind = k; placedX = getX(); placedY = getY(); placedZ = getZ(); placedYaw = getYRot();
        double[][] boxes = CarcassShapes.get(k).boxes();
        AABB all = null;
        for (int i = 0; i < MAX_PARTS; i++) {
            if (i < boxes.length) {
                double[] b = boxes[i];
                AABB box = new AABB(TitanUtil.local(this, b[0], b[1], b[2]), TitanUtil.local(this, b[3], b[4], b[5]));
                parts[i].place(box, true);
                all = all == null ? box : all.minmax(box);
            } else {
                parts[i].place(new AABB(getX(), getY() - 1, getZ(), getX(), getY() - 1, getZ()), false);
            }
        }
        cullBox = all == null ? null : all.inflate(6);
    }

    private void clientEffects() {
        if (cullBox == null) return;
        String k = kind();
        CarcassPart p = parts[random.nextInt(MAX_PARTS)];
        if (!p.isActive()) return;
        AABB b = p.getBoundingBox();
        double x = Mth.lerp(random.nextDouble(), b.minX, b.maxX), z = Mth.lerp(random.nextDouble(), b.minZ, b.maxZ);
        int a = age();
        if (a < 600 && tickCount % 2 == 0) {                          // fresh ichor dripping off the body
            Vector3f c = ICHOR.getOrDefault(k, BLOOD);
            level().addAlwaysVisibleParticle(new DustParticleOptions(c, 2f), x, b.minY + random.nextDouble() * b.getYsize(), z, 0, -0.2, 0);
        }
        if ("magmaroth".equals(k) && a < 6000 && tickCount % 3 == 0)    // the rock body smoulders for a few minutes
            level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, b.maxY, z, 0, 0.08, 0);
        if (stage() < 3 && a > 1200 && tickCount % 4 == 0) {           // flies, once it's been lying a while
            for (int i = 0; i < 3; i++)
                level().addParticle(new DustParticleOptions(new Vector3f(0.06f, 0.06f, 0.05f), 0.5f),
                        x + random.nextGaussian(), b.maxY + 0.5 + random.nextDouble() * 1.5, z + random.nextGaussian(), 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ harvesting
    /** Damage that reached one of the parts. Players hit by hand; projectiles, blasts and fire carve too. */
    boolean hurtPart(CarcassPart part, DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        Entity cause = source.getEntity();
        if (cause instanceof KaijuEntity) return false;
        Harvest kind;
        if (cause instanceof Player p && source.getDirectEntity() == p) kind = Harvest.HAND;
        else if (source.is(DamageTypeTags.IS_FIRE)) kind = Harvest.FIRE;
        else if (source.is(DamageTypeTags.IS_EXPLOSION)) kind = Harvest.BLAST;
        else if (cause instanceof Player || cause instanceof MechEntity) kind = Harvest.RANGED;
        else return false;
        if (kind != Harvest.HAND) {                                   // one blast touching many parts counts once
            if (lastSplashTick == tickCount && lastSplashKind == kind) return true;
            lastSplashTick = tickCount;
            lastSplashKind = kind;
        }
        AABB box = part.getBoundingBox();
        Vec3 drop;
        if (kind == Harvest.HAND) {                                    // where the swing landed, nudged out toward the player
            Vec3 eye = cause.getEyePosition();
            Vec3 hit = box.clip(eye, eye.add(cause.getLookAngle().scale(8))).orElse(box.getCenter());
            drop = hit.add(eye.subtract(hit).normalize().scale(0.7));
        } else {
            Vec3 at = source.getSourcePosition() != null ? source.getSourcePosition() : box.getCenter();
            drop = new Vec3(Mth.clamp(at.x, box.minX, box.maxX), box.maxY + 0.5, Mth.clamp(at.z, box.minZ, box.maxZ));
        }
        harvest(cause, amount, kind, drop);
        return true;
    }

    /** Carve {@code amount} (scaled by tool and kind) off the carcass and drop what comes loose at {@code drop}. */
    public void harvest(@Nullable Entity cause, float amount, Harvest kind, Vec3 drop) {
        if (!(level() instanceof ServerLevel sl) || isRemoved()) return;
        ServerPlayer player = cause instanceof ServerPlayer sp ? sp
                : cause instanceof MechEntity m && m.getControllingPassenger() instanceof ServerPlayer pilot ? pilot : null;
        if (kind == Harvest.HAND && player != null && player.isCreative() && player.isShiftKeyDown()) {
            breakApart(sl, false);
            player.displayClientMessage(Component.translatable("message.ironcolossi.carcass_cleared", kaijuName()), true);
            return;
        }
        float mult = kind.mass;
        if (kind == Harvest.HAND && player != null) {
            ItemStack held = player.getMainHandItem();
            if (held.is(ModItems.CARCASS_CLEAVER.get())) mult *= 3f;
            else if (held.getItem() instanceof AxeItem) mult *= 1.7f;
            else if (held.getItem() instanceof SwordItem) mult *= 1.3f;
            if (held.isDamageableItem()) held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        }
        float mass = entityData.get(MASS);
        float take = Math.min(mass, Math.max(0.5f, amount * mult));
        int before = stage();
        entityData.set(MASS, mass - take);
        if (kind.loot > 0) {
            lootProgress += take;
            while (lootProgress >= LOOT_CHUNK) {
                lootProgress -= LOOT_CHUNK;
                if (random.nextFloat() < kind.loot) dropLoot(sl, "carcass/" + kind(), drop, cause);
                if ("broodmother".equals(kind()) && massFraction() > 0.3f && random.nextFloat() < 0.12f) {
                    ParasiteEntity hatchling = ModEntities.PARASITE.get().create(sl);   // the egg sac isn't quite dead
                    if (hatchling != null) {
                        hatchling.moveTo(drop.x, drop.y, drop.z, random.nextFloat() * 360f, 0);
                        hatchling.finalizeSpawn(sl, sl.getCurrentDifficultyAt(hatchling.blockPosition()), MobSpawnType.EVENT, null, null);
                        sl.addFreshEntity(hatchling);
                    }
                }
            }
        }
        carveEffects(sl, drop, take, kind);
        if (stage() != before) {
            level().playSound(null, drop.x, drop.y, drop.z, stage() == 3 ? SoundEvents.BONE_BLOCK_BREAK : SoundEvents.SLIME_BLOCK_BREAK,
                    SoundSource.NEUTRAL, 4f, 0.5f);
            TitanUtil.particles(sl, new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(stage() == 3 ? ModItems.KAIJU_BONE.get() : ModItems.KAIJU_MEAT.get())),
                    drop, 60, 2, 2, 2, 0.25);
        }
        if (entityData.get(MASS) <= 0.01f) {
            breakApart(sl, true);
            if (player != null) player.displayClientMessage(Component.translatable("message.ironcolossi.carcass_cleared", kaijuName()), true);
        } else if (player != null) {
            int pct = Math.max(1, Math.round(massFraction() * 100));
            player.displayClientMessage(Component.translatable("message.ironcolossi.carcass_left", kaijuName(), pct), true);
        }
    }

    private void carveEffects(ServerLevel sl, Vec3 at, float take, Harvest kind) {
        int n = (int) Mth.clamp(4 + take, 4, 40);
        if (kind == Harvest.FIRE) {
            TitanUtil.particles(sl, ParticleTypes.LARGE_SMOKE, at, n, 1, 1, 1, 0.05);
            return;
        }
        boolean bones = stage() == 3;
        TitanUtil.particles(sl, new DustParticleOptions(bones ? new Vector3f(0.85f, 0.82f, 0.74f) : BLOOD, 2f), at, n, 0.6, 0.6, 0.6, 0.2);
        TitanUtil.particles(sl, bones ? new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState())
                : new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.KAIJU_MEAT.get())), at, n / 2, 0.4, 0.4, 0.4, 0.15);
        level().playSound(null, at.x, at.y, at.z, bones ? SoundEvents.BONE_BLOCK_HIT : SoundEvents.HONEY_BLOCK_BREAK,
                SoundSource.NEUTRAL, 1f, 0.6f + random.nextFloat() * 0.3f);
    }

    private void dropLoot(ServerLevel sl, String table, Vec3 at, @Nullable Entity who) {
        LootTable lt = sl.getServer().getLootData().getLootTable(new ResourceLocation(IronColossi.MODID, table));
        LootParams params = new LootParams.Builder(sl)
                .withParameter(LootContextParams.ORIGIN, at)
                .withOptionalParameter(LootContextParams.THIS_ENTITY, who)
                .create(LootContextParamSets.CHEST);
        for (ItemStack stack : lt.getRandomItems(params)) {
            ItemEntity item = new ItemEntity(sl, at.x, at.y, at.z, stack,
                    (random.nextDouble() - 0.5) * 0.2, 0.2, (random.nextDouble() - 0.5) * 0.2);
            item.setDefaultPickUpDelay();
            sl.addFreshEntity(item);
        }
    }

    /** The last of it: the remains break apart (with the big prizes when it was cleared by harvesting). */
    private void breakApart(ServerLevel sl, boolean withRemains) {
        AABB b = cullBox != null ? cullBox.deflate(6) : getBoundingBox();
        Vec3 c = new Vec3(b.getCenter().x, b.minY + 2, b.getCenter().z);
        if (withRemains) dropLoot(sl, "carcass/" + kind() + "_remains", c, null);
        for (CarcassPart p : parts) {
            if (!p.isActive()) continue;
            AABB pb = p.getBoundingBox();
            TitanUtil.particles(sl, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                    pb.getCenter(), 30, pb.getXsize() / 3, pb.getYsize() / 3, pb.getZsize() / 3, 0.2);
        }
        TitanUtil.particles(sl, ParticleTypes.POOF, c, 200, b.getXsize() / 4, 4, b.getZsize() / 4, 0.08);
        level().playSound(null, c.x, c.y, c.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.NEUTRAL, 6f, 0.4f);
        level().playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 2f, 0.5f);
        discard();
    }

    // ------------------------------------------------------------------ entity plumbing
    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return parts; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean displayFireAnimation() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 400 * 400; }
    @Override public AABB getBoundingBoxForCulling() { return cullBox != null ? cullBox : super.getBoundingBoxForCulling(); }

    @Override
    public boolean canCollideWith(Entity other) {
        return !(other instanceof CarcassPart p && p.getParent() == this) && super.canCollideWith(other);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return new ClientboundAddEntityPacket(this); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(KIND, tag.getString("Kind"));
        entityData.set(MAX_MASS, tag.getFloat("MaxMass"));
        entityData.set(MASS, tag.getFloat("Mass"));
        lootProgress = tag.getFloat("LootProgress");
        age = tag.getInt("Age");
        entityData.set(AGE, age);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Kind", kind());
        tag.putFloat("MaxMass", entityData.get(MAX_MASS));
        tag.putFloat("Mass", entityData.get(MASS));
        tag.putFloat("LootProgress", lootProgress);
        tag.putInt("Age", age);
    }

    // ------------------------------------------------------------------ GeckoLib: the body holds the last frame of its death
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            String k = kind();
            if (k.isEmpty()) return PlayState.STOP;
            if (!k.equals(poseKind)) {
                poseKind = k;
                pose = RawAnimation.begin().thenLoop("animation." + k + ".carcass");
            }
            return state.setAndContinue(pose);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
