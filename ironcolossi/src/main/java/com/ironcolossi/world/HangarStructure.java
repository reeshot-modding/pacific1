package com.ironcolossi.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** World-generated mech hangar (one big code-built piece). Placement is controlled by data/ironcolossi/worldgen. */
public class HangarStructure extends Structure {
    public static final Codec<HangarStructure> CODEC = simpleCodec(HangarStructure::new);

    public HangarStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos cp = ctx.chunkPos();
        int x = cp.getMiddleBlockX(), z = cp.getMiddleBlockZ();
        int y = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        if (y < ctx.chunkGenerator().getSeaLevel()) return Optional.empty();
        Direction facing = Direction.from2DDataValue(ctx.random().nextInt(4));
        BoundingBox box = HangarPiece.box(x - HangarPiece.W / 2, y, z - HangarPiece.D / 2, facing);
        long seed = ctx.random().nextLong();
        return Optional.of(new GenerationStub(new BlockPos(x, y, z), b -> b.addPiece(new HangarPiece(box, facing, seed, true))));
    }

    @Override
    public StructureType<?> type() { return ModStructures.HANGAR.get(); }
}
