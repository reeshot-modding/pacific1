package com.ironcolossi.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.ArrayList;
import java.util.List;

/**
 * A whole city as one code-built piece, generated column by column so each chunk only touches its own 16x16 columns.
 * <pre>
 *   ring road (12) | block (56) | avenue (40) | block (56) | avenue (40) | block (56) | ring road (12)   = 272
 * </pre>
 * Avenues are 40 blocks wide so mechs and kaiju fit. The centre block is a plaza with a fountain and a statue.
 */
public class CityPiece extends StructurePiece {
    public static final int S = 272, RING = 12, BLOCK = 56, AVE = 40, WALK = 4, TOP = 160, DEPTH = 1;
    public static final int[] BLOCK_START = {RING, RING + BLOCK + AVE, RING + 2 * (BLOCK + AVE)};

    enum Style { GLASS, OFFICE, BRICK, BRUTAL, DECO, SHOPS }

    /** A building on a lot, in block-local coordinates (inclusive). tiers: heights where the footprint steps in by 3. */
    record Building(Style style, int x0, int z0, int x1, int z1, int h, int[] tiers, int front, int palette, long hash) {
        int w() { return x1 - x0 + 1; }
        int d() { return z1 - z0 + 1; }
    }

    private final long seed;
    private final int baseY;
    private List<Building>[] plans;

    public CityPiece(int x, int y, int z, long seed) {
        super(ModStructures.CITY_PIECE.get(), 0, new BoundingBox(x, y - DEPTH, z, x + S - 1, y + TOP, z + S - 1));
        setOrientation(null);
        this.seed = seed;
        this.baseY = y;
    }

    public CityPiece(CompoundTag tag) {
        super(ModStructures.CITY_PIECE.get(), tag);
        this.seed = tag.getLong("Seed");
        this.baseY = tag.getInt("BaseY");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("Seed", seed);
        tag.putInt("BaseY", baseY);
    }

    public long seed() { return seed; }
    public int baseY() { return baseY; }
    public String name() { return CityNames.name(seed); }
    public BlockPos centre() { return new BlockPos(boundingBox.minX() + S / 2, baseY, boundingBox.minZ() + S / 2); }

    /** Avenue intersections (good landing zones), in world coordinates. */
    public List<BlockPos> intersections() {
        List<BlockPos> out = new ArrayList<>();
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int lx = BLOCK_START[a] + BLOCK + AVE / 2, lz = BLOCK_START[b] + BLOCK + AVE / 2;
            out.add(new BlockPos(boundingBox.minX() + lx, baseY + 1, boundingBox.minZ() + lz));
        }
        return out;
    }

    // ------------------------------------------------------------------ layout

    /** Which block (0..2) a local coordinate falls in, or -1 for a road. */
    static int blockOf(int v) {
        for (int k = 0; k < 3; k++) if (v >= BLOCK_START[k] && v < BLOCK_START[k] + BLOCK) return k;
        return -1;
    }

    static long mix(long h) {
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL; h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L; h ^= h >>> 33;
        return h;
    }

    private long hash(int a, int b, int c) { return mix(seed * 31 + a * 73856093L ^ b * 19349663L ^ c * 83492791L); }
    private double rnd(int a, int b, int c) { return (hash(a, b, c) >>> 11) * 0x1.0p-53; }

    @SuppressWarnings("unchecked")
    private List<Building>[] plans() {
        if (plans != null) return plans;
        List<Building>[] p = new List[9];
        RandomSource r = RandomSource.create(seed);
        for (int bi = 0; bi < 3; bi++) for (int bj = 0; bj < 3; bj++) {
            List<Building> list = new ArrayList<>();
            p[bi * 3 + bj] = list;
            if (bi == 1 && bj == 1) continue;                              // plaza
            boolean downtown = bi == 1 || bj == 1;                         // blocks touching the plaza are the skyline
            int lo = WALK, hi = BLOCK - 1 - WALK, mid = (lo + hi) / 2;
            int kind = r.nextInt(downtown ? 3 : 4);
            if (kind == 0) {                                               // one big tower
                Style st = downtown ? (r.nextBoolean() ? Style.GLASS : Style.DECO) : (r.nextBoolean() ? Style.OFFICE : Style.BRUTAL);
                list.add(building(r, st, lo + 1, lo + 1, hi - 1, hi - 1, downtown, bi, bj));
            } else if (kind == 1) {                                        // two halves
                boolean alongX = r.nextBoolean();
                for (int h = 0; h < 2; h++) {
                    Style st = pick(r, downtown);
                    if (alongX) list.add(building(r, st, h == 0 ? lo + 1 : mid + 2, lo + 1, h == 0 ? mid - 1 : hi - 1, hi - 1, downtown, bi, bj));
                    else list.add(building(r, st, lo + 1, h == 0 ? lo + 1 : mid + 2, hi - 1, h == 0 ? mid - 1 : hi - 1, downtown, bi, bj));
                }
            } else {                                                       // four lots
                for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                    Style st = pick(r, downtown);
                    list.add(building(r, st, a == 0 ? lo + 1 : mid + 2, b == 0 ? lo + 1 : mid + 2,
                            a == 0 ? mid - 1 : hi - 1, b == 0 ? mid - 1 : hi - 1, downtown, bi, bj));
                }
            }
        }
        return plans = p;
    }

    private static Style pick(RandomSource r, boolean downtown) {
        Style[] s = downtown ? new Style[]{Style.GLASS, Style.OFFICE, Style.DECO, Style.BRUTAL, Style.BRICK}
                : new Style[]{Style.BRICK, Style.BRICK, Style.SHOPS, Style.SHOPS, Style.OFFICE, Style.BRUTAL};
        return s[r.nextInt(s.length)];
    }

    private Building building(RandomSource r, Style st, int x0, int z0, int x1, int z1, boolean downtown, int bi, int bj) {
        int size = Math.min(x1 - x0, z1 - z0);
        int h = switch (st) {
            case SHOPS -> 9 + r.nextInt(2) * 4;
            case BRICK -> 17 + r.nextInt(5) * 4;
            case BRUTAL -> 29 + r.nextInt(6) * 4;
            case OFFICE -> 33 + r.nextInt(8) * 4;
            case GLASS -> 49 + r.nextInt(10) * 4 + (size > 30 ? 24 : 0);
            case DECO -> 45 + r.nextInt(9) * 4 + (size > 30 ? 20 : 0);
        };
        if (downtown && st != Style.SHOPS && st != Style.BRICK) h += 12;
        h = Math.min(h, TOP - 30);
        int[] tiers = switch (st) {
            case GLASS -> new int[]{h * 2 / 3 / 4 * 4 + 1};
            case DECO -> new int[]{h / 2 / 4 * 4 + 1, h * 3 / 4 / 4 * 4 + 1, h * 7 / 8 / 4 * 4 + 1};
            case OFFICE -> size > 30 ? new int[]{h * 3 / 4 / 4 * 4 + 1} : new int[0];
            default -> new int[0];
        };
        // entrance faces the closest road: the lot edges that touch the sidewalk
        int front;
        int mid = BLOCK / 2;
        boolean west = x0 < mid, north = z0 < mid;
        front = r.nextBoolean() ? (west ? 0 : 1) : (north ? 2 : 3);       // 0 -x, 1 +x, 2 -z, 3 +z
        return new Building(st, x0, z0, x1, z1, h, tiers, front, r.nextInt(4), r.nextLong());
    }

    // ------------------------------------------------------------------ generation

    private WorldGenLevel lvl;
    private BoundingBox clip;

    private void set(int lx, int y, int lz, BlockState s) {
        BlockPos p = new BlockPos(boundingBox.minX() + lx, baseY + y, boundingBox.minZ() + lz);
        if (clip.isInside(p)) lvl.setBlock(p, s, 2);
    }

    private static BlockState s(Block b) { return b.defaultBlockState(); }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator gen, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        lvl = level;
        clip = chunk;
        plans();
        int x0 = Math.max(chunk.minX(), boundingBox.minX()) - boundingBox.minX(), x1 = Math.min(chunk.maxX(), boundingBox.maxX()) - boundingBox.minX();
        int z0 = Math.max(chunk.minZ(), boundingBox.minZ()) - boundingBox.minZ(), z1 = Math.min(chunk.maxZ(), boundingBox.maxZ()) - boundingBox.minZ();
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) column(x, z);
        populate(level, chunk);
        lvl = null;
        clip = null;
    }

    private void column(int x, int z) {
        // foundation, then clear the air above (hills inside the city are cut away)
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int wx = boundingBox.minX() + x, wz = boundingBox.minZ() + z;
        for (int y = -1; y > -40; y--) {
            m.set(wx, baseY + y, wz);
            BlockState at = lvl.getBlockState(m);
            if (!at.isAir() && at.getFluidState().isEmpty() && !at.is(Blocks.WATER) && at.isSolid()) break;
            lvl.setBlock(m, y > -4 ? s(Blocks.DIRT) : s(Blocks.STONE), 2);
        }
        int edge = Math.min(Math.min(x, z), Math.min(S - 1 - x, S - 1 - z));
        for (int y = 1; y < 56; y++) set(x, y, z, s(Blocks.AIR));
        if (edge < 3) {                                               // grass verge around the outside
            set(x, 0, z, s(Blocks.GRASS_BLOCK));
            return;
        }
        int bi = blockOf(x), bj = blockOf(z);
        if (bi < 0 || bj < 0) { road(x, z, bi, bj); return; }
        int bx = x - BLOCK_START[bi], bz = z - BLOCK_START[bj];
        int o = Math.min(Math.min(bx, bz), Math.min(BLOCK - 1 - bx, BLOCK - 1 - bz));
        if (o < WALK) { sidewalk(x, z, bx, bz, o); return; }
        if (bi == 1 && bj == 1) { plaza(x, z, bx, bz); return; }
        set(x, 0, z, s(Blocks.SMOOTH_STONE));
        set(x, 1, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        for (Building b : plans()[bi * 3 + bj])
            if (bx >= b.x0 && bx <= b.x1 && bz >= b.z0 && bz <= b.z1) { building(b, x, z, bx - b.x0, bz - b.z0); return; }
        // courtyard between lots: little gardens
        double n = rnd(x, z, 7);
        set(x, 0, z, s(Blocks.GRASS_BLOCK));
        set(x, 1, z, n < 0.08 ? s(Blocks.POPPY) : n < 0.16 ? s(Blocks.DANDELION) : n < 0.5 ? s(Blocks.GRASS) : s(Blocks.AIR));
    }

    // ------------------------------------------------------------------ streets

    private void road(int x, int z, int bi, int bj) {
        double n = rnd(x, z, 1);
        set(x, 0, z, n < 0.06 ? s(Blocks.ANDESITE) : n < 0.1 ? s(Blocks.CYAN_TERRACOTTA) : s(Blocks.GRAY_CONCRETE));
        set(x, -1, z, s(Blocks.STONE));
        boolean ringX = x < RING || x >= S - RING, ringZ = z < RING || z >= S - RING;
        if (ringX || ringZ) {                                             // ring road: just an edge line
            int a = ringX ? (x < RING ? x : S - 1 - x) : (z < RING ? z : S - 1 - z);
            if (a == 3 && bi >= 0 != (bj >= 0)) set(x, 0, z, s(Blocks.WHITE_CONCRETE));
            return;
        }
        if (bi < 0 && bj < 0) {                                           // intersection: zebra crossings along its edges
            int ax = aveOffset(x), az = aveOffset(z);
            boolean nearX = ax < 6 || ax >= AVE - 6, nearZ = az < 6 || az >= AVE - 6;
            if (nearX && !nearZ && ax != 0 && ax != AVE - 1 && (z / 2) % 2 == 0 && ax > 1 && ax < AVE - 2) set(x, 0, z, s(Blocks.WHITE_CONCRETE));
            if (nearZ && !nearX && az != 0 && az != AVE - 1 && (x / 2) % 2 == 0 && az > 1 && az < AVE - 2) set(x, 0, z, s(Blocks.WHITE_CONCRETE));
            return;
        }
        boolean alongZ = bi < 0;                                         // the avenue runs along z when x is in the avenue
        int across = alongZ ? aveOffset(x) : aveOffset(z), along = alongZ ? z : x;
        if (across == 19 || across == 20) set(x, 0, z, s(Blocks.YELLOW_CONCRETE));
        else if ((across == 10 || across == 29) && (along / 4) % 2 == 0) set(x, 0, z, s(Blocks.WHITE_CONCRETE));
        // parked and abandoned cars
        int[] laneStart = {2, 13, 23, 34};
        for (int li = 0; li < laneStart.length; li++) {
            int c = across - laneStart[li];
            if (c < 0 || c > 2) continue;
            int slot = Math.floorDiv(along, 9), u = Math.floorMod(along, 9);
            if (u > 4) continue;
            double ch = rnd(slot, li, alongZ ? x / AVE * 7 + 1 : z / AVE * 7 + 2);
            if (ch > (li == 0 || li == 3 ? 0.42 : 0.12)) continue;
            car(x, z, c, u, (int) (ch * 1000) % 8);
        }
    }

    private static int aveOffset(int v) {
        for (int k = 0; k < 2; k++) {
            int s = BLOCK_START[k] + BLOCK;
            if (v >= s && v < s + AVE) return v - s;
        }
        return -1;
    }

    private static final Block[] CAR = {Blocks.RED_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.BLUE_CONCRETE,
            Blocks.LIGHT_GRAY_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.GREEN_CONCRETE, Blocks.ORANGE_CONCRETE};

    /** c = 0..2 across the car, u = 0..4 along it. */
    private void car(int x, int z, int c, int u, int color) {
        BlockState body = s(CAR[color]);
        boolean wheel = (u == 0 || u == 4) && c != 1;
        set(x, 1, z, wheel ? s(Blocks.BLACK_CONCRETE) : body);
        if (u == 0 || u == 4) {
            set(x, 2, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            return;
        }
        set(x, 2, z, c == 1 && u == 2 ? body : s(Blocks.LIGHT_GRAY_STAINED_GLASS));
        set(x, 3, z, color == 5 && u == 2 && c == 1 ? s(Blocks.REDSTONE_LAMP) : Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
    }

    private void sidewalk(int x, int z, int bx, int bz, int o) {
        set(x, 0, z, s(Blocks.SMOOTH_STONE));
        set(x, 1, z, o == 0 ? Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState() : Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        boolean corner = (bx < WALK || bx >= BLOCK - WALK) && (bz < WALK || bz >= BLOCK - WALK);
        if (corner) {                                                     // traffic lights on the corners
            int cx = bx < WALK ? bx : BLOCK - 1 - bx, cz = bz < WALK ? bz : BLOCK - 1 - bz;
            if (cx == 1 && cz == 1) {
                set(x, 1, z, s(Blocks.SMOOTH_STONE));
                for (int y = 2; y <= 8; y++) set(x, y, z, s(Blocks.POLISHED_BLACKSTONE_WALL));
                set(x, 9, z, s(Blocks.BLACK_CONCRETE));
                set(x, 10, z, s(Blocks.RED_CONCRETE));
                set(x, 11, z, s(Blocks.YELLOW_CONCRETE));
                set(x, 12, z, s(Blocks.LIME_CONCRETE));
                set(x, 13, z, s(Blocks.BLACK_CONCRETE));
            }
            return;
        }
        boolean xEdge = Math.min(bx, BLOCK - 1 - bx) == o;               // walking along z
        int t = xEdge ? bz : bx;
        if (t < 7 || t > BLOCK - 8) return;
        int ph = t % 16;
        if (ph == 4 && o == 1) {                                          // streetlight, head over the road
            set(x, 1, z, s(Blocks.SMOOTH_STONE));
            for (int y = 2; y <= 10; y++) set(x, y, z, s(Blocks.ANDESITE_WALL));
            set(x, 11, z, s(Blocks.POLISHED_ANDESITE_SLAB));
        } else if (ph == 4 && o == 0) {
            set(x, 11, z, s(Blocks.POLISHED_ANDESITE_SLAB));
            set(x, 10, z, s(Blocks.SEA_LANTERN));
        } else if (ph >= 11 && ph <= 13 && o >= 1 && o <= 3) {           // street tree
            if (ph == 12 && o == 2) {
                set(x, 1, z, s(Blocks.GRASS_BLOCK));
                for (int y = 2; y <= 5; y++) set(x, y, z, s(Blocks.OAK_LOG));
                leaves(x, 6, z, Blocks.OAK_LEAVES);
                leaves(x, 7, z, Blocks.OAK_LEAVES);
            } else {
                set(x, 1, z, s(Blocks.COARSE_DIRT));
                for (int y = 5; y <= 7; y++) leaves(x, y, z, Blocks.OAK_LEAVES);
            }
        } else if (ph == 8 && o == 3) {                                    // bench
            Direction face = xEdge ? (bx < BLOCK / 2 ? Direction.WEST : Direction.EAST) : (bz < BLOCK / 2 ? Direction.NORTH : Direction.SOUTH);
            set(x, 2, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, face.getOpposite()));
        } else if (ph == 0 && o == 1 && rnd(x, z, 3) < 0.5) {
            set(x, 2, z, s(Blocks.RED_NETHER_BRICK_WALL));                 // hydrant
        }
    }

    private void leaves(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
    }

    // ------------------------------------------------------------------ plaza

    private void plaza(int x, int z, int bx, int bz) {
        int cx = BLOCK / 2, cz = BLOCK / 2;
        double dx = bx - cx + 0.5, dz = bz - cz + 0.5, r = Math.sqrt(dx * dx + dz * dz);
        boolean path = Math.abs(dx) < 3 || Math.abs(dz) < 3 || Math.abs(Math.abs(dx) - Math.abs(dz)) < 2;
        if (r < 12) {                                                    // fountain
            if (r >= 11) {
                set(x, 0, z, s(Blocks.STONE_BRICKS));
                set(x, 1, z, s(Blocks.SMOOTH_QUARTZ));
                set(x, 2, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
            } else if (r >= 3.5) {
                set(x, -1, z, s(Blocks.PRISMARINE_BRICKS));
                set(x, 0, z, s(Blocks.WATER));
                set(x, 1, z, s(Blocks.WATER));
                if (Math.abs(r - 7) < 0.6 && (Math.abs(dx) < 0.7 || Math.abs(dz) < 0.7)) {
                    set(x, 1, z, s(Blocks.SMOOTH_QUARTZ));
                    set(x, 2, z, s(Blocks.SEA_LANTERN));
                }
            } else {
                for (int y = 0; y <= 4; y++) set(x, y, z, y == 4 ? s(Blocks.CHISELED_STONE_BRICKS) : s(Blocks.STONE_BRICKS));
            }
            statue(x, z, bx - cx, bz - cz);
            return;
        }
        if (path) {
            set(x, 0, z, ((bx + bz) & 1) == 0 ? s(Blocks.STONE_BRICKS) : s(Blocks.POLISHED_ANDESITE));
            int along = Math.abs(dx) < 3 ? Math.abs(bz - cz) : Math.abs(bx - cx);
            boolean edgeOfPath = Math.abs(dx) < 3 ? Math.abs(dx) > 2 : Math.abs(dz) < 3 && Math.abs(dz) > 2;
            if (edgeOfPath && along % 8 == 0 && along > 12) {
                for (int y = 1; y <= 4; y++) set(x, y, z, s(Blocks.DARK_OAK_FENCE));
                set(x, 5, z, s(Blocks.LANTERN));
            }
            return;
        }
        set(x, 0, z, s(Blocks.GRASS_BLOCK));
        int qx = Math.floorMod(bx - 4, 12), qz = Math.floorMod(bz - 4, 12);
        if (r > 15 && qx >= 4 && qx <= 8 && qz >= 4 && qz <= 8) {        // park trees
            if (qx == 6 && qz == 6) {
                for (int y = 1; y <= 6; y++) set(x, y, z, s(Blocks.BIRCH_LOG));
                for (int y = 6; y <= 9; y++) leaves(x, y, z, Blocks.BIRCH_LEAVES);
            } else {
                int dd = Math.abs(qx - 6) + Math.abs(qz - 6);
                for (int y = 5 + (dd > 2 ? 1 : 0); y <= 8 - (dd > 2 ? 1 : 0); y++) leaves(x, y, z, Blocks.BIRCH_LEAVES);
            }
            return;
        }
        double n = rnd(x, z, 9);
        set(x, 1, z, n < 0.06 ? s(Blocks.CORNFLOWER) : n < 0.1 ? s(Blocks.AZURE_BLUET) : n < 0.4 ? s(Blocks.GRASS) : s(Blocks.AIR));
        if (bx == BLOCK / 2 + 4 && bz == WALK + 2) nameSign(x, z);
    }

    private void nameSign(int x, int z) {
        set(x, 1, z, s(Blocks.POLISHED_ANDESITE));
        BlockState sign = Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 8);
        set(x, 2, z, sign);
        BlockPos p = new BlockPos(boundingBox.minX() + x, baseY + 2, boundingBox.minZ() + z);
        if (clip.isInside(p) && lvl.getBlockEntity(p) instanceof SignBlockEntity be) {
            be.setText(be.getFrontText().setMessage(1, Component.literal("Welcome to")).setMessage(2, Component.literal(name())), true);
        }
    }

    /**
     * Statue on the fountain plinth: an original guardian mech in weathered copper, both hands resting on a sword
     * planted point-down in front of it. Coordinates relative to the plaza centre; y from the top of the plinth (5).
     */
    private static final int[][] STATUE = {
            // x0, y0, z0, x1, y1, z1, material (0 copper, 1 cut copper, 2 dark plate, 3 glow)
            {-3, 0, -2, -1, 1, 2, 2}, {1, 0, -2, 3, 1, 2, 2},            // feet
            {-3, 2, -1, -1, 8, 1, 0}, {1, 2, -1, 3, 8, 1, 0},            // shins
            {-3, 4, -2, -1, 5, -2, 1}, {1, 4, -2, 3, 5, -2, 1},          // knee plates
            {-3, 9, -1, -1, 13, 1, 1}, {1, 9, -1, 3, 13, 1, 1},          // thighs
            {-3, 14, -2, 3, 16, -1 + 3, 2},                              // hips
            {-4, 17, -2, 4, 22, 2, 0},                                   // torso
            {-2, 18, -3, 2, 21, -3, 1}, {-1, 19, -4, 1, 20, -4, 3},      // chest plate + core
            {-5, 22, -2, 5, 24, 2, 1},                                   // shoulders/collar
            {-8, 21, -2, -5, 25, 2, 2}, {5, 21, -2, 8, 25, 2, 2},        // pauldrons
            {-7, 15, -2, -5, 20, 0, 0}, {5, 15, -2, 7, 20, 0, 0},        // upper arms
            {-6, 13, -5, -4, 15, -1, 1}, {4, 13, -5, 6, 15, -1, 1},      // forearms angled forward
            {-3, 13, -6, 3, 14, -5, 2},                                  // hands on the pommel
            {-1, 25, -1, 1, 28, 1, 0}, {-2, 26, -2, 2, 27, -2, 1},       // head + visor frame
            {-1, 27, -3, 1, 27, -3, 3},                                  // visor slit
            {0, 29, 0, 0, 31, 0, 2},                                     // antenna
            {-4, 11, -7, 4, 12, -7, 2},                                  // sword guard
            {-1, -3, -7, 1, 10, -7, 4},                                  // blade, planted in the fountain
            {0, 13, -7, 0, 15, -7, 2},                                   // grip and pommel
    };

    private void statue(int x, int z, int rx, int rz) {
        for (int[] b : STATUE) {
            if (rx < b[0] || rx > b[3] || rz < b[2] || rz > b[5]) continue;
            BlockState st = switch (b[6]) {
                case 0 -> s(Blocks.WAXED_OXIDIZED_COPPER);
                case 1 -> s(Blocks.WAXED_OXIDIZED_CUT_COPPER);
                case 2 -> s(Blocks.WAXED_WEATHERED_COPPER);
                case 3 -> s(Blocks.SEA_LANTERN);
                default -> s(Blocks.WAXED_EXPOSED_COPPER);
            };
            for (int y = b[1]; y <= b[4]; y++) set(x, 5 + y, z, st);
        }
    }

    // ------------------------------------------------------------------ buildings

    private record Mats(BlockState wall, BlockState corner, BlockState window, BlockState band, BlockState floor, BlockState light,
                        BlockState roof) {}

    private Mats mats(Building b) {
        int p = b.palette;
        return switch (b.style) {
            case GLASS -> new Mats(s(new Block[]{Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS}[p]),
                    s(Blocks.IRON_BLOCK), s(new Block[]{Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS}[p]),
                    s(Blocks.LIGHT_GRAY_CONCRETE), s(Blocks.SMOOTH_STONE), s(Blocks.SEA_LANTERN), s(Blocks.LIGHT_GRAY_CONCRETE));
            case OFFICE -> new Mats(s(new Block[]{Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_SANDSTONE, Blocks.CALCITE}[p]),
                    s(Blocks.GRAY_CONCRETE), s(Blocks.LIGHT_BLUE_STAINED_GLASS), s(Blocks.GRAY_CONCRETE), s(Blocks.SMOOTH_STONE),
                    s(Blocks.SEA_LANTERN), s(Blocks.GRAY_CONCRETE));
            case BRICK -> new Mats(s(new Block[]{Blocks.BRICKS, Blocks.BRICKS, Blocks.MUD_BRICKS, Blocks.RED_NETHER_BRICKS}[p]),
                    s(Blocks.STONE_BRICKS), s(Blocks.GLASS_PANE), s(Blocks.SMOOTH_STONE), s(Blocks.SPRUCE_PLANKS),
                    s(Blocks.SHROOMLIGHT), s(Blocks.STONE_BRICKS));
            case BRUTAL -> new Mats(s(new Block[]{Blocks.LIGHT_GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.TUFF, Blocks.ANDESITE}[p]),
                    s(Blocks.POLISHED_ANDESITE), s(Blocks.BLACK_STAINED_GLASS), s(Blocks.GRAY_CONCRETE), s(Blocks.SMOOTH_STONE),
                    s(Blocks.OCHRE_FROGLIGHT), s(Blocks.POLISHED_ANDESITE));
            case DECO -> new Mats(s(new Block[]{Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_QUARTZ, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE}[p]),
                    s(Blocks.CHISELED_SANDSTONE), s(Blocks.BLACK_STAINED_GLASS), s(Blocks.GOLD_BLOCK), s(Blocks.SMOOTH_STONE),
                    s(Blocks.GLOWSTONE), s(Blocks.SMOOTH_SANDSTONE));
            case SHOPS -> new Mats(s(new Block[]{Blocks.WHITE_TERRACOTTA, Blocks.BRICKS, Blocks.LIGHT_GRAY_CONCRETE, Blocks.YELLOW_TERRACOTTA}[p]),
                    s(Blocks.STONE_BRICKS), s(Blocks.GLASS_PANE), s(Blocks.DARK_OAK_PLANKS), s(Blocks.SPRUCE_PLANKS),
                    s(Blocks.GLOWSTONE), s(Blocks.STONE_BRICKS));
        };
    }

    private static final Block[] AWNING = {Blocks.RED_WOOL, Blocks.GREEN_WOOL, Blocks.BLUE_WOOL, Blocks.ORANGE_WOOL, Blocks.PURPLE_WOOL};

    /** u, v: offsets inside the building's lot. */
    private void building(Building b, int x, int z, int u, int v) {
        Mats m = mats(b);
        int w = b.w(), d = b.d();
        set(x, 0, z, m.floor);
        set(x, 1, z, s(Blocks.AIR));
        int inset = 0, tierTop = b.tiers.length > 0 ? b.tiers[0] : b.h;
        for (int y = 1; y <= b.h + 1; y++) {
            int ti = 0;
            while (ti < b.tiers.length && y > b.tiers[ti]) ti++;
            inset = ti * 3;
            int top = ti < b.tiers.length ? b.tiers[ti] : b.h;
            int cu = u - inset, cv = v - inset, cw = w - 2 * inset, cd = d - 2 * inset;
            if (cu < 0 || cv < 0 || cu >= cw || cv >= cd) {
                // just outside a setback: the terrace roof of the tier below gets a parapet
                int below = ti - 1;
                if (below >= 0 && y == b.tiers[below] + 1) {
                    int pu = u - below * 3, pv = v - below * 3, pw = w - below * 6, pd = d - below * 6;
                    boolean pEdge = pu == 0 || pv == 0 || pu == pw - 1 || pv == pd - 1;
                    if (pu >= 0 && pv >= 0 && pu < pw && pv < pd && pEdge) set(x, y, z, b.style == Style.GLASS ? s(Blocks.GLASS) : m.corner);
                    else if (b.style == Style.DECO && pu >= 0 && pv >= 0 && pu < pw && pv < pd && (pu + pv) % 7 == 0) set(x, y, z, s(Blocks.END_ROD));
                }
                continue;
            }
            boolean ex = cu == 0 || cu == cw - 1, ez = cv == 0 || cv == cd - 1;
            int fy = y % 4;
            if (y == top + 1) {                                           // roof level
                if (ex || ez) set(x, y, z, parapet(b, m, y, cu, cv));
                else roofFeature(b, x, y, z, cu, cv, cw, cd, ti == b.tiers.length);
                continue;
            }
            if (y > top) continue;
            if (y == top) { set(x, y, z, ex || ez ? m.band : m.roof); continue; }
            if (ex && ez) { set(x, y, z, m.corner); continue; }
            if (ex || ez) {
                int along = ex ? cv : cu, len = ex ? cd : cw;
                set(x, y, z, facade(b, m, y, fy, along, len, ex ? (cu == 0 ? 0 : 1) : (cv == 0 ? 2 : 3), x, z));
                continue;
            }
            // interior
            if (fy == 0) {
                boolean shaft = cu == 1 && cv == 1;
                if (shaft) set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
                else set(x, y, z, cu % 5 == 2 && cv % 5 == 2 && rnd(x, y, z) < 0.75 ? m.light : m.floor);
            } else if (cu == 1 && cv == 1) {
                set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
            } else {
                set(x, y, z, interior(b, y, fy, cu, cv, cw, cd, x, z));
            }
        }
    }

    private BlockState parapet(Building b, Mats m, int y, int cu, int cv) {
        return switch (b.style) {
            case GLASS -> s(Blocks.GLASS);
            case BRICK, SHOPS -> Blocks.STONE_BRICK_SLAB.defaultBlockState();
            case DECO -> s(Blocks.CUT_SANDSTONE);
            default -> m.corner;
        };
    }

    private BlockState facade(Building b, Mats m, int y, int fy, int along, int len, int side, int x, int z) {
        boolean front = side == b.front;
        int mid = len / 2;
        // entrance on the ground floor
        if (front && y <= 3 && Math.abs(along - mid + 0.5) < 2) {
            if (y == 3) return b.style == Style.DECO ? s(Blocks.GOLD_BLOCK) : m.band;
            return s(Blocks.AIR);
        }
        switch (b.style) {
            case GLASS -> {
                if (fy == 0) return m.band;
                if (along % 6 == 0) return m.corner;                      // mullions
                return m.window;
            }
            case OFFICE -> {
                if (fy == 0 || fy == 1) return m.wall;
                return along % 3 == 0 ? m.band : m.window;
            }
            case BRICK -> {
                if (fy == 0) return m.band;
                if ((fy == 2 || fy == 3) && along % 4 >= 1 && along % 4 <= 2) {
                    if (fy == 2 && y > 4 && rnd(x, y, z) < 0.15) return s(Blocks.FLOWER_POT);
                    return m.window;
                }
                return m.wall;
            }
            case BRUTAL -> {
                if (fy == 0) return m.band;
                if (along % 3 == 1 && fy != 1) return m.window;           // narrow slit windows
                return m.wall;
            }
            case DECO -> {
                if (along % 5 == 0) return y % 8 < 4 ? m.band : m.corner;     // gilded vertical piers
                if (fy == 0) return m.wall;
                return m.window;
            }
            case SHOPS -> {
                if (y <= 3) {                                             // storefronts
                    if (along % 6 == 0) return m.corner;
                    return y == 3 ? m.band : s(Blocks.GLASS);
                }
                if (y == 4) return s(AWNING[(int) Math.floorMod(b.hash, (long) AWNING.length)]);
                if (fy == 0) return m.band;
                if ((fy == 2 || fy == 3) && along % 3 == 1) return m.window;
                return m.wall;
            }
        }
        return m.wall;
    }

    /** Interior furnishings, kept low so the floors read as offices/flats through the windows. */
    private BlockState interior(Building b, int y, int fy, int cu, int cv, int cw, int cd, int x, int z) {
        if (fy != 1) return s(Blocks.AIR);
        double n = rnd(x, y, z);
        if (y == 1 && b.style == Style.SHOPS) {
            if (cu == 2 && cv == cd - 3) return Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT);
            if (cu == 2 && cv == cd - 2) return Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD);
            if (cu == cw - 3 && cv == cd - 2) {
                Block[] jobs = {Blocks.LECTERN, Blocks.BARREL, Blocks.SMOKER, Blocks.CARTOGRAPHY_TABLE, Blocks.LOOM, Blocks.BREWING_STAND, Blocks.FLETCHING_TABLE};
                return s(jobs[(int) Math.floorMod(b.hash >> 8, (long) jobs.length)]);
            }
            if (cv == 3 && cu > 2 && cu < cw - 3) return s(Blocks.SPRUCE_PLANKS);     // counter
            return s(Blocks.AIR);
        }
        if (b.style == Style.BRICK) {
            if (cu == 2 && cv == 3 && y > 4) return Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT);
            if (cu == 2 && cv == 4 && y > 4) return Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD);
            if (cu == cw - 3 && cv == 2) return s(Blocks.BOOKSHELF);
            return s(Blocks.AIR);
        }
        // offices: rows of desks with a computer-ish glow
        if (cu % 4 == 2 && cv > 2 && cv < cd - 3 && cv % 6 != 0)
            return n < 0.12 ? s(Blocks.BLACK_STAINED_GLASS) : Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        if (cu == cw - 2 && cv == cd - 2) return s(Blocks.POTTED_FERN);
        return s(Blocks.AIR);
    }

    private void roofFeature(Building b, int x, int y, int z, int cu, int cv, int cw, int cd, boolean topTier) {
        set(x, y, z, s(Blocks.AIR));
        if (!topTier) return;
        int mu = cw / 2, mv = cd / 2;
        long h = b.hash;
        switch (b.style) {
            case GLASS -> {
                if (cw >= 18 && (h & 1) == 0) {                          // helipad
                    int du = Math.abs(cu - mu), dv = Math.abs(cv - mv);
                    if (du <= 6 && dv <= 6) {
                        set(x, y - 1, z, du == 6 || dv == 6 ? s(Blocks.YELLOW_CONCRETE) : s(Blocks.GRAY_CONCRETE));
                        boolean hMark = (du == 3 && dv <= 3) || (dv == 0 && du <= 3);
                        if (hMark) set(x, y - 1, z, s(Blocks.WHITE_CONCRETE));
                        if ((du == 6 || dv == 6) && (cu + cv) % 4 == 0) set(x, y, z, s(Blocks.VERDANT_FROGLIGHT));
                    }
                } else if (cu == mu && cv == mv) {                       // antenna mast
                    for (int k = 0; k < 18; k++) set(x, y + k, z, k < 4 ? s(Blocks.IRON_BLOCK) : s(Blocks.IRON_BARS));
                    set(x, y + 18, z, s(Blocks.LIGHTNING_ROD));
                    set(x, y + 19, z, s(Blocks.REDSTONE_LAMP));
                }
            }
            case DECO -> {                                                // stepped crown and spire
                int du = Math.abs(cu - mu), dv = Math.abs(cv - mv), dd = Math.max(du, dv);
                int rise = Math.max(0, 6 - dd);
                for (int k = 0; k < rise; k++) set(x, y + k, z, k == rise - 1 && dd % 2 == 0 ? s(Blocks.GOLD_BLOCK) : s(Blocks.SMOOTH_SANDSTONE));
                if (du == 0 && dv == 0) for (int k = rise; k < rise + 14; k++) set(x, y + k, z, k < rise + 10 ? s(Blocks.CHISELED_SANDSTONE) : s(Blocks.END_ROD));
            }
            case BRICK, SHOPS -> {
                int wu = Math.floorMod(h >> 4, Math.max(1, cw - 6)) + 1, wv = Math.floorMod(h >> 12, Math.max(1, cd - 6)) + 1;
                if (b.style == Style.BRICK && cu >= wu && cu < wu + 4 && cv >= wv && cv < wv + 4) {     // water tower
                    boolean leg = (cu == wu || cu == wu + 3) && (cv == wv || cv == wv + 3);
                    for (int k = 0; k < 3; k++) if (leg) set(x, y + k, z, s(Blocks.SPRUCE_FENCE));
                    boolean rim = cu == wu || cu == wu + 3 || cv == wv || cv == wv + 3;
                    boolean cornerCut = (cu == wu || cu == wu + 3) && (cv == wv || cv == wv + 3);
                    if (!cornerCut) for (int k = 3; k < 8; k++) set(x, y + k, z, rim ? s(Blocks.SPRUCE_PLANKS) : s(Blocks.WATER));
                    if (!cornerCut) set(x, y + 8, z, Blocks.SPRUCE_SLAB.defaultBlockState());
                } else if (rnd(x, y, z) < 0.04) {
                    set(x, y, z, s(Blocks.IRON_BLOCK));                    // AC unit
                    set(x, y + 1, z, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.BOTTOM));
                } else if (rnd(x, y, z + 1) < 0.02) {
                    set(x, y, z, s(Blocks.BRICKS));                         // chimney
                    set(x, y + 1, z, s(Blocks.POLISHED_BLACKSTONE_WALL));
                }
            }
            default -> {
                if (cu % 6 == 3 && cv % 6 == 3) {
                    set(x, y, z, s(Blocks.IRON_BLOCK));
                    set(x, y + 1, z, s(Blocks.HOPPER));
                }
            }
        }
    }

    // ------------------------------------------------------------------ people

    private void populate(WorldGenLevel level, BoundingBox chunk) {
        RandomSource r = RandomSource.create(seed ^ 0x51ab1eL);
        List<int[]> spots = new ArrayList<>();
        int c = BLOCK_START[1] + BLOCK / 2;
        for (int i = 0; i < 10; i++) {                                    // plaza crowd around the fountain
            double a = i / 10.0 * Math.PI * 2;
            spots.add(new int[]{c + (int) (Math.cos(a) * 15), c + (int) (Math.sin(a) * 15), 0});
        }
        for (int bi = 0; bi < 3; bi++) for (int bj = 0; bj < 3; bj++) {
            if (bi == 1 && bj == 1) continue;
            for (int k = 0; k < 2; k++)
                spots.add(new int[]{BLOCK_START[bi] + 2 + r.nextInt(BLOCK - 4), BLOCK_START[bj] + (k == 0 ? 2 : BLOCK - 3), 0});
        }
        spots.add(new int[]{c - 20, c + 20, 1});
        spots.add(new int[]{c + 20, c - 20, 1});
        for (int[] sp : spots) {
            BlockPos p = new BlockPos(boundingBox.minX() + sp[0], baseY + 2, boundingBox.minZ() + sp[1]);
            if (!chunk.isInside(p)) continue;
            Mob mob = (sp[2] == 1 ? EntityType.IRON_GOLEM : EntityType.VILLAGER).create(level.getLevel());
            if (mob == null) continue;
            mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360, 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null, null);
            mob.setPersistenceRequired();
            level.addFreshEntityWithPassengers(mob);
        }
    }
}
