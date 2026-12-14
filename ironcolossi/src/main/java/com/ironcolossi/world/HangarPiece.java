package com.ironcolossi.world;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.MechSpec;
import com.ironcolossi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A huge two-bay mech hangar, built block by block from code so it works both as a world-generated
 * structure and from the Hangar Kit. Local coordinates: x 0..149 (width), y 0..103, z 0..63; the open
 * front faces local z = 0. Each bay has gantries at four heights, a boarding bridge at cockpit height,
 * an overhead crane, and (when generated) a parked mech.
 */
public class HangarPiece extends StructurePiece {
    public static final int W = 150, H = 104, D = 64;
    private static final ResourceLocation LOOT = new ResourceLocation(IronColossi.MODID, "chests/hangar");
    private static final int[] BAYS = {37, 112};
    private static final int[] DECKS = {20, 40, 58, 74};

    private final long seed;
    private final boolean mechs;

    public HangarPiece(BoundingBox box, Direction facing, long seed, boolean mechs) {
        super(ModStructures.HANGAR_PIECE.get(), 0, box);
        setOrientation(facing);
        this.seed = seed;
        this.mechs = mechs;
    }

    public HangarPiece(CompoundTag tag) {
        super(ModStructures.HANGAR_PIECE.get(), tag);
        this.seed = tag.getLong("Seed");
        this.mechs = tag.getBoolean("Mechs");
    }

    /** Bounding box with the open front facing the given direction's opposite (towards whoever stands in front). */
    public static BoundingBox box(int x, int y, int z, Direction facing) {
        return makeBoundingBox(x, y, z, facing, W, H, D);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("Seed", seed);
        tag.putBoolean("Mechs", mechs);
    }

    private static BlockState s(net.minecraft.world.level.block.Block b) { return b.defaultBlockState(); }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator gen, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        RandomSource r = RandomSource.create(seed);
        BlockState concrete = s(Blocks.LIGHT_GRAY_CONCRETE), dark = s(Blocks.GRAY_CONCRETE), steel = s(Blocks.IRON_BLOCK);
        BlockState pillar = s(Blocks.POLISHED_ANDESITE), floor = s(Blocks.SMOOTH_STONE), glass = s(Blocks.GLASS);
        BlockState light = s(Blocks.SEA_LANTERN), bars = s(Blocks.IRON_BARS);
        BlockState slab = Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState yellow = s(Blocks.YELLOW_CONCRETE), black = s(Blocks.BLACK_CONCRETE);

        // ---- foundation and floor
        for (int x = 0; x < W; x++)
            for (int z = 0; z < D; z++) fillColumnDown(level, s(Blocks.STONE), x, -1, z, chunk);
        generateBox(level, chunk, 0, 0, 0, W - 1, 0, D - 1, floor, floor, false);
        generateAirBox(level, chunk, 1, 1, 0, W - 2, H - 2, D - 2);
        for (int c : BAYS) {                                     // bay pads with hazard borders
            generateBox(level, chunk, c - 28, 0, 8, c + 28, 0, 58, dark, dark, false);
            for (int x = c - 29; x <= c + 29; x++) {
                placeBlock(level, ((x / 2) & 1) == 0 ? yellow : black, x, 0, 7, chunk);
                placeBlock(level, ((x / 2) & 1) == 0 ? yellow : black, x, 0, 59, chunk);
            }
            for (int z = 7; z <= 59; z++) {
                placeBlock(level, ((z / 2) & 1) == 0 ? yellow : black, c - 29, 0, z, chunk);
                placeBlock(level, ((z / 2) & 1) == 0 ? yellow : black, c + 29, 0, z, chunk);
            }
            generateBox(level, chunk, c - 1, 0, 1, c + 1, 0, 6, yellow, yellow, false);   // centre line to the door
            for (int side : new int[]{-1, 1}) {                  // repair stations at the back corners of each bay
                placeBlock(level, com.ironcolossi.registry.ModBlocks.REPAIR_STATION.get().defaultBlockState(), c + side * 26, 1, 56, chunk);
                placeBlock(level, light, c + side * 26, 2, 56, chunk);
            }
        }

        // ---- walls, bands, windows
        generateBox(level, chunk, 0, 1, 0, 0, H - 2, D - 1, concrete, concrete, false);
        generateBox(level, chunk, W - 1, 1, 0, W - 1, H - 2, D - 1, concrete, concrete, false);
        generateBox(level, chunk, 0, 1, D - 1, W - 1, H - 2, D - 1, concrete, concrete, false);
        for (int y : new int[]{30, 60, 90}) {
            generateBox(level, chunk, 0, y, 0, 0, y, D - 1, dark, dark, false);
            generateBox(level, chunk, W - 1, y, 0, W - 1, y, D - 1, dark, dark, false);
            generateBox(level, chunk, 0, y, D - 1, W - 1, y, D - 1, dark, dark, false);
        }
        for (int y = 70; y <= 78; y++) {
            for (int z = 4; z < D - 4; z++) if (z % 4 != 0) { placeBlock(level, glass, 0, y, z, chunk); placeBlock(level, glass, W - 1, y, z, chunk); }
            for (int x = 4; x < W - 4; x++) if (x % 4 != 0) placeBlock(level, glass, x, y, D - 1, chunk);
        }
        for (int z = 0; z < D; z += 12) {                       // pillars on the side walls
            generateBox(level, chunk, 1, 1, z, 2, H - 2, Math.min(D - 2, z + 1), pillar, pillar, false);
            generateBox(level, chunk, W - 3, 1, z, W - 2, H - 2, Math.min(D - 2, z + 1), pillar, pillar, false);
        }
        for (int x = 0; x < W; x += 12) generateBox(level, chunk, x, 1, D - 3, Math.min(W - 1, x + 1), H - 2, D - 2, pillar, pillar, false);

        // ---- front: door frame, centre divider, header, rolled-up doors
        generateBox(level, chunk, 0, 1, 0, 3, H - 2, 2, steel, steel, false);
        generateBox(level, chunk, W - 4, 1, 0, W - 1, H - 2, 2, steel, steel, false);
        generateBox(level, chunk, 73, 1, 0, 76, H - 2, 2, steel, steel, false);
        generateBox(level, chunk, 0, 92, 0, W - 1, H - 2, 1, concrete, concrete, false);
        for (int x = 0; x < W; x++) placeBlock(level, ((x / 3) & 1) == 0 ? yellow : black, x, 92, 0, chunk);
        generateBox(level, chunk, 4, 88, 1, 72, 91, 2, steel, steel, false);
        generateBox(level, chunk, 77, 88, 1, W - 5, 91, 2, steel, steel, false);

        // ---- roof with skylights and trusses
        generateBox(level, chunk, 0, H - 1, 0, W - 1, H - 1, D - 1, concrete, concrete, false);
        for (int c : BAYS) {
            generateBox(level, chunk, c - 20, H - 1, 16, c + 20, H - 1, 20, glass, glass, false);
            generateBox(level, chunk, c - 20, H - 1, 40, c + 20, H - 1, 44, glass, glass, false);
        }
        for (int z = 12; z < D; z += 12) {
            generateBox(level, chunk, 1, H - 3, z, W - 2, H - 3, z, steel, steel, false);
            for (int x = 8; x < W - 4; x += 16) {
                generateBox(level, chunk, x, H - 9, z, x, H - 4, z, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y),
                        Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y), false);
                placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), x, H - 10, z, chunk);
            }
        }
        for (int x = 6; x < W - 4; x += 8)
            for (int z = 6; z < D - 4; z += 8) placeBlock(level, light, x, H - 2, z, chunk);

        // ---- per bay: crane, gantries, boarding bridges, ladders
        for (int c : BAYS) {
            generateBox(level, chunk, c - 34, 94, 2, c - 34, 94, D - 3, steel, steel, false);
            generateBox(level, chunk, c + 34, 94, 2, c + 34, 94, D - 3, steel, steel, false);
            generateBox(level, chunk, c - 34, 95, 40, c + 34, 96, 41, yellow, yellow, false);
            generateBox(level, chunk, c + 6, 82, 40, c + 6, 94, 40, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y),
                    Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y), false);
            placeBlock(level, s(Blocks.ANVIL), c + 6, 81, 40, chunk);
            for (int y : DECKS) {
                for (int side : new int[]{-1, 1}) {
                    int x0 = side < 0 ? c - 34 : c + 31, x1 = x0 + 3;
                    int inner = side < 0 ? c - 31 : c + 31;
                    generateBox(level, chunk, x0, y, 8, x1, y, D - 3, slab, slab, false);
                    for (int z = 8; z <= D - 6; z++) placeBlock(level, bars, inner, y + 1, z, chunk);
                    for (int z = 10; z < D - 3; z += 16) generateBox(level, chunk, x0, 1, z, x0, y - 1, z, steel, steel, false);
                    for (int z = 12; z < D - 6; z += 10) placeBlock(level, s(Blocks.LANTERN), inner, y + 2, z, chunk);
                }
            }
            int bridgeY = DECKS[3];                               // boarding bridges at cockpit height
            for (int side : new int[]{-1, 1}) {
                int from = side < 0 ? c - 31 : c + 10, to = side < 0 ? c - 10 : c + 31;
                generateBox(level, chunk, from, bridgeY, 29, to, bridgeY, 31, slab, slab, false);
                for (int x = from; x <= to; x++) { placeBlock(level, bars, x, bridgeY + 1, 28, chunk); placeBlock(level, bars, x, bridgeY + 1, 32, chunk); }
                placeBlock(level, air(), side < 0 ? c - 31 : c + 31, bridgeY + 1, 29, chunk);
                placeBlock(level, air(), side < 0 ? c - 31 : c + 31, bridgeY + 1, 30, chunk);
                placeBlock(level, air(), side < 0 ? c - 31 : c + 31, bridgeY + 1, 31, chunk);
                placeBlock(level, yellow, side < 0 ? c - 10 : c + 10, bridgeY + 1, 30, chunk);
            }
            for (int x : new int[]{c - 33, c + 33})                // ladders on the back wall up to every deck
                for (int y = 1; y <= DECKS[3]; y++)
                    placeBlock(level, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH), x, y, D - 2, chunk);
        }

        // ---- control room between the bays, reached from the middle gantries
        int cy = DECKS[2];
        generateBox(level, chunk, 64, cy, 48, 85, cy + 10, D - 2, concrete, s(Blocks.AIR), false);
        generateBox(level, chunk, 65, cy, 49, 84, cy, D - 3, floor, floor, false);
        generateBox(level, chunk, 65, cy + 3, 48, 84, cy + 7, 48, glass, glass, false);
        generateBox(level, chunk, 64, cy + 1, 52, 64, cy + 3, 54, s(Blocks.AIR), s(Blocks.AIR), false);
        generateBox(level, chunk, 85, cy + 1, 52, 85, cy + 3, 54, s(Blocks.AIR), s(Blocks.AIR), false);
        for (int x = 67; x <= 82; x += 3) {
            placeBlock(level, s(Blocks.POLISHED_BLACKSTONE), x, cy + 1, 50, chunk);
            placeBlock(level, s(Blocks.DAYLIGHT_DETECTOR), x, cy + 2, 50, chunk);
            placeBlock(level, light, x, cy + 10, 55, chunk);
        }
        placeBlock(level, s(Blocks.LECTERN), 70, cy + 1, 60, chunk);
        createChest(level, chunk, r, 79, cy + 1, 60, LOOT);
        createChest(level, chunk, r, 80, cy + 1, 60, LOOT);

        // ---- props along the walls
        for (int x = 8; x < W - 8; x += 18) {
            if (Math.abs(x - 74) < 6) continue;
            generateBox(level, chunk, x, 1, D - 6, x + 2, 2, D - 5, s(Blocks.BARREL), s(Blocks.BARREL), false);
            placeBlock(level, s(Blocks.CAULDRON), x + 4, 1, D - 5, chunk);
            placeBlock(level, s(Blocks.CAULDRON), x + 4, 2, D - 5, chunk);
            placeBlock(level, s(Blocks.SMITHING_TABLE), x + 6, 1, D - 5, chunk);
        }

        // ---- parked mechs (only once, from the chunk that contains them)
        if (mechs) {
            MechSpec[] all = MechSpec.ALL.toArray(new MechSpec[0]);
            for (int c : BAYS) {
                MechSpec spec = all[r.nextInt(all.length)];
                BlockPos at = new BlockPos(getWorldX(c, 32), getWorldY(1), getWorldZ(c, 32));
                if (!chunk.isInside(at)) continue;
                int fx = getWorldX(c, 8) - at.getX(), fz = getWorldZ(c, 8) - at.getZ();
                float yaw = (float) (Mth.atan2(-fx, fz) * Mth.RAD_TO_DEG);
                MechEntity mech = ModEntities.MECHS.get(spec).get().create(level.getLevel());
                if (mech == null) continue;
                mech.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
                mech.yBodyRot = yaw;
                mech.yHeadRot = yaw;
                mech.setLivery(r.nextInt(MechEntity.LIVERIES.length));
                if (c == BAYS[0] && com.ironcolossi.Config.HANGAR_NPC_PILOTS.get()) mech.setNpc(true, null, at);   // one bay has a pilot on standby
                level.addFreshEntity(mech);
            }
        }
    }

    private static BlockState air() { return Blocks.AIR.defaultBlockState(); }
}
