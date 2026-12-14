package com.ironcolossi.block;

import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.TitanUtil;
import com.ironcolossi.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class RepairStationBlockEntity extends BlockEntity {
    public RepairStationBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.REPAIR_STATION_BE.get(), pos, state); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RepairStationBlockEntity be) {
        if (level.getGameTime() % 20 != (pos.asLong() & 15)) return;
        if (!(level instanceof ServerLevel sl)) return;
        Vec3 from = Vec3.atCenterOf(pos).add(0, 0.6, 0);
        for (MechEntity mech : level.getEntitiesOfClass(MechEntity.class, new AABB(pos).inflate(40, 90, 40), m -> m.isAlive() && m.getHealth() < m.getMaxHealth())) {
            mech.heal(6);
            Vec3 to = mech.position().add(0, 30, 0);
            Vec3 d = to.subtract(from);
            for (int i = 0; i <= 12; i++) TitanUtil.particles(sl, ParticleTypes.ELECTRIC_SPARK, from.add(d.scale(i / 12.0)), 2, 0.2, 0.2, 0.2, 0.01);
            TitanUtil.particles(sl, ParticleTypes.HAPPY_VILLAGER, to, 12, 6, 10, 6, 0);
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4f, 1.6f);
        }
    }
}
