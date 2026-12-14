package com.ironcolossi.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Arrays;
import java.util.Optional;

/** A world-generated city (one big code-built piece). Only placed on fairly flat dry land. */
public class CityStructure extends Structure {
    public static final Codec<CityStructure> CODEC = simpleCodec(CityStructure::new);

    public CityStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos cp = ctx.chunkPos();
        int x0 = cp.getMiddleBlockX() - CityPiece.S / 2, z0 = cp.getMiddleBlockZ() - CityPiece.S / 2;
        int sea = ctx.chunkGenerator().getSeaLevel();
        int[] hs = new int[9];
        int i = 0;
        for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) {
            int x = x0 + 20 + a * (CityPiece.S - 40) / 2, z = z0 + 20 + b * (CityPiece.S - 40) / 2;
            hs[i++] = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
        }
        Arrays.sort(hs);
        if (hs[0] < sea) return Optional.empty();                 // water somewhere in the footprint
        if (hs[8] - hs[0] > 18) return Optional.empty();          // too hilly
        int y = hs[4];
        long seed = ctx.random().nextLong();
        return Optional.of(new GenerationStub(new BlockPos(cp.getMiddleBlockX(), y, cp.getMiddleBlockZ()),
                b -> b.addPiece(new CityPiece(x0, y, z0, seed))));
    }

    @Override
    public StructureType<?> type() { return ModStructures.CITY.get(); }
}
