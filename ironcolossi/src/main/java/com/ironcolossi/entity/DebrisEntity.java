package com.ironcolossi.entity;

import com.ironcolossi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A chunk of a destroyed block flying through the air: it tumbles, falls, can clip whatever it hits, and when it
 * lands it either settles as rubble (becomes the block again) or breaks apart. Clients simulate the same flight,
 * so it moves smoothly without a stream of position updates.
 */
public class DebrisEntity extends Entity {
    private static final EntityDataAccessor<BlockState> STATE = SynchedEntityData.defineId(DebrisEntity.class, EntityDataSerializers.BLOCK_STATE);
    private float settleChance;
    private int life;
    public float spin, spinO, spinSpeed;
    public final float axisX, axisZ;

    public DebrisEntity(EntityType<? extends DebrisEntity> type, Level level) {
        super(type, level);
        this.axisX = random.nextFloat() - 0.5f;
        this.axisZ = random.nextFloat() - 0.5f;
        this.spinSpeed = 8 + random.nextFloat() * 22;
    }

    /** Launch a piece of debris. settleChance: how likely it is to become a block again where it lands. */
    public static void launch(ServerLevel level, BlockPos from, BlockState state, Vec3 velocity, float settleChance) {
        DebrisEntity d = ModEntities.DEBRIS.get().create(level);
        if (d == null) return;
        d.entityData.set(STATE, state);
        d.settleChance = settleChance;
        d.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5, 0, 0);
        d.setDeltaMovement(velocity);
        level.addFreshEntity(d);
    }

    public BlockState state() { return entityData.get(STATE); }

    @Override protected void defineSynchedData() { entityData.define(STATE, Blocks.STONE.defaultBlockState()); }

    @Override
    public void tick() {
        super.tick();
        spinO = spin;
        spin += spinSpeed;
        Vec3 v = getDeltaMovement().add(0, -0.06, 0).scale(0.985);
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        if (level().isClientSide) return;
        life++;
        if (v.lengthSqr() > 0.25) {                                       // falling rubble hurts
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3),
                    e -> !TitanUtil.isTitan(e))) {
                e.hurt(damageSources().fallingBlock(this), 3f);
            }
        }
        if (onGround() || horizontalCollision || life > 240) land();
    }

    private void land() {
        ServerLevel sl = (ServerLevel) level();
        BlockPos p = blockPosition();
        BlockState s = state();
        if (random.nextFloat() < settleChance && sl.getBlockState(p).canBeReplaced() && s.canSurvive(sl, p)) {
            sl.setBlock(p, s, 3);
        } else {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), getX(), getY() + 0.3, getZ(), 6, 0.3, 0.2, 0.3, 0.1);
        }
        if (random.nextInt(3) == 0) sl.playSound(null, getX(), getY(), getZ(), s.getSoundType().getBreakSound(), SoundSource.BLOCKS, 0.8f, 0.7f);
        discard();
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return new ClientboundAddEntityPacket(this, Block.getId(state())); }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        entityData.set(STATE, Block.stateById(packet.getData()));
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(STATE, NbtUtils.readBlockState(level().holderLookup(net.minecraft.core.registries.Registries.BLOCK), tag.getCompound("State")));
        settleChance = tag.getFloat("Settle");
        life = tag.getInt("Life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("State", NbtUtils.writeBlockState(state()));
        tag.putFloat("Settle", settleChance);
        tag.putInt("Life", life);
    }
}
