package com.ironcolossi.interior;

import com.ironcolossi.entity.MechSpec;
import com.ironcolossi.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Builds a two-deck interior for a mech in the interior dimension, themed to match the mech.
 * Lower deck: airlock (exit hatch), engine room with reactor, armory with the Loadout Console.
 * Upper deck: crew quarters / workshop (Paint + Status consoles) and the cockpit with the Pilot Seat.
 * Everything inside the unbreakable hull can be broken and rebuilt freely.
 *
 * Local axes: x from -11 to 11, y from -1 to 14, z from -1 (rear) to 35 (front window).
 */
public final class InteriorBuilder {
    record Theme(BlockState floor, BlockState floor2, BlockState wall, BlockState accent, BlockState metal,
                 BlockState light, BlockState core, BlockState coreGlass, BlockState carpet, BlockState stairs) {}

    private InteriorBuilder() {}

    static Theme theme(MechSpec spec) {
        if (spec == MechSpec.IRONROOT_GOLIATH)
            return new Theme(Blocks.POLISHED_ANDESITE.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),
                    Blocks.WAXED_CUT_COPPER.defaultBlockState(), Blocks.WAXED_COPPER_BLOCK.defaultBlockState(), Blocks.OCHRE_FROGLIGHT.defaultBlockState(),
                    Blocks.VERDANT_FROGLIGHT.defaultBlockState(), Blocks.LIME_STAINED_GLASS.defaultBlockState(), Blocks.GREEN_CARPET.defaultBlockState(),
                    Blocks.STONE_BRICK_STAIRS.defaultBlockState());
        if (spec == MechSpec.SKYLANCE)
            return new Theme(Blocks.SMOOTH_QUARTZ.defaultBlockState(), Blocks.QUARTZ_BRICKS.defaultBlockState(), Blocks.QUARTZ_BLOCK.defaultBlockState(),
                    Blocks.PURPUR_BLOCK.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                    Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Blocks.PURPLE_STAINED_GLASS.defaultBlockState(), Blocks.PURPLE_CARPET.defaultBlockState(),
                    Blocks.QUARTZ_STAIRS.defaultBlockState());
        if (spec == MechSpec.EMBERCLAD)
            return new Theme(Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), Blocks.NETHER_BRICKS.defaultBlockState(),
                    Blocks.RED_NETHER_BRICKS.defaultBlockState(), Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(),
                    Blocks.SHROOMLIGHT.defaultBlockState(), Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), Blocks.RED_CARPET.defaultBlockState(),
                    Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState());
        return new Theme(Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.CUT_SANDSTONE.defaultBlockState(), Blocks.CUT_SANDSTONE.defaultBlockState(),
                Blocks.ORANGE_TERRACOTTA.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState(), Blocks.SEA_LANTERN.defaultBlockState(),
                Blocks.SEA_LANTERN.defaultBlockState(), Blocks.CYAN_STAINED_GLASS.defaultBlockState(), Blocks.ORANGE_CARPET.defaultBlockState(),
                Blocks.SMOOTH_SANDSTONE_STAIRS.defaultBlockState());
    }

    public static void build(ServerLevel level, BlockPos origin, MechSpec spec) {
        new Ctx(level, origin, theme(spec)).build();
    }

    private static final class Ctx {
        final ServerLevel level;
        final BlockPos o;
        final Theme t;

        Ctx(ServerLevel level, BlockPos o, Theme t) { this.level = level; this.o = o; this.t = t; }

        void set(int x, int y, int z, BlockState s) { level.setBlock(o.offset(x, y, z), s, 2); }

        void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
            for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
                    for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(x, y, z, s);
        }

        BlockState facing(BlockState s, Direction d) {
            return s.hasProperty(HorizontalDirectionalBlock.FACING) ? s.setValue(HorizontalDirectionalBlock.FACING, d) : s;
        }

        void build() {
            BlockState hull = ModBlocks.HULL_PLATING.get().defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            // ---- unbreakable shell and themed inner walls
            fill(-11, -1, -1, 11, 14, 35, hull);
            fill(-10, 0, 0, 10, 13, 34, t.wall());
            fill(-9, 1, 1, 9, 12, 33, air);
            fill(-9, 0, 1, 9, 0, 33, t.floor());                    // lower floor
            fill(-9, 7, 1, 9, 7, 33, t.floor2());                   // upper floor
            fill(-9, 13, 1, 9, 13, 33, t.wall());                   // ceiling
            for (int z = 2; z <= 32; z += 5) {                      // wall ribs
                fill(-9, 1, z, -9, 12, z, t.metal()); fill(9, 1, z, 9, 12, z, t.metal());
                fill(-9, 6, z, 9, 6, z, t.metal());
            }
            for (int z = 3; z <= 31; z += 5) {                      // ceiling lights, both decks
                set(-5, 6, z, t.light()); set(5, 6, z, t.light());
                set(-4, 12, z, t.light()); set(4, 12, z, t.light());
            }

            // ---- lower deck: airlock
            set(0, 1, 0, facing(ModBlocks.MECH_HATCH.get().defaultBlockState(), Direction.SOUTH));
            set(0, 2, 0, t.accent()); set(-1, 1, 0, t.accent()); set(1, 1, 0, t.accent()); set(-1, 2, 0, t.accent()); set(1, 2, 0, t.accent());
            for (int x = -9; x <= 9; x++) set(x, 0, 4, (x & 1) == 0 ? Blocks.YELLOW_CONCRETE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState());
            fill(-9, 1, 5, 9, 6, 5, t.wall());
            fill(-1, 1, 5, 1, 3, 5, air);
            set(-2, 3, 5, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true));
            set(2, 3, 5, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true));

            // ---- engine room with reactor
            fill(-1, 1, 11, 1, 5, 13, t.coreGlass());
            fill(0, 1, 12, 0, 5, 12, t.core());
            for (int[] c : new int[][]{{-2, 10}, {2, 10}, {-2, 14}, {2, 14}}) fill(c[0], 1, c[1], c[0], 5, c[1], Blocks.IRON_BARS.defaultBlockState());
            fill(-2, 6, 10, 2, 6, 14, t.metal());
            for (int z = 7; z <= 17; z += 2) {
                set(-8, 1, z, facing(Blocks.BLAST_FURNACE.defaultBlockState(), Direction.EAST));
                set(8, 1, z, facing(Blocks.BLAST_FURNACE.defaultBlockState(), Direction.WEST));
                set(-8, 2, z, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
                set(8, 2, z, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
            }
            for (int z = 8; z <= 16; z += 4) {
                fill(-7, 3, z, -7, 5, z, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, net.minecraft.core.Direction.Axis.Y));
                fill(7, 3, z, 7, 5, z, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, net.minecraft.core.Direction.Axis.Y));
            }
            fill(-8, 4, 7, -8, 4, 17, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
            fill(8, 4, 7, 8, 4, 17, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
            fill(-9, 1, 19, 9, 6, 19, t.wall());
            fill(-1, 1, 19, 1, 3, 19, air);

            // ---- armory
            set(0, 1, 32, facing(ModBlocks.LOADOUT_CONSOLE.get().defaultBlockState(), Direction.NORTH));
            set(-1, 1, 33, t.accent()); set(1, 1, 33, t.accent()); set(0, 2, 33, t.light());
            for (int z = 21; z <= 30; z += 3) {
                set(-8, 1, z, Blocks.ANVIL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                set(-8, 2, z, Blocks.END_ROD.defaultBlockState());
                set(-8, 3, z, Blocks.END_ROD.defaultBlockState());
            }
            set(-8, 1, 22, Blocks.SMITHING_TABLE.defaultBlockState());
            set(-8, 1, 25, Blocks.GRINDSTONE.defaultBlockState());
            for (int z = 21; z <= 24; z++) { set(4, 1, z, Blocks.BARREL.defaultBlockState()); set(5, 1, z, Blocks.BARREL.defaultBlockState()); set(4, 2, z, Blocks.BARREL.defaultBlockState()); }
            // stairs up to the upper deck (along x = 7..8, rising toward the front)
            fill(6, 7, 26, 9, 7, 33, air);
            for (int i = 0; i < 6; i++) {
                BlockState st = t.stairs().setValue(StairBlock.FACING, Direction.SOUTH);
                set(7, 1 + i, 27 + i, st); set(8, 1 + i, 27 + i, st);
                fill(7, 0, 27 + i, 8, i, 27 + i, t.floor2());
            }
            fill(6, 8, 26, 6, 8, 32, Blocks.IRON_BARS.defaultBlockState());

            // ---- upper deck: quarters / workshop
            for (int x = -6; x <= 6; x++) for (int z = 2; z <= 10; z++) set(x, 8, z, t.carpet());
            set(-8, 8, 6, facing(ModBlocks.STATUS_CONSOLE.get().defaultBlockState(), Direction.EAST));
            set(8, 8, 6, facing(ModBlocks.PAINT_CONSOLE.get().defaultBlockState(), Direction.WEST));
            set(-8, 8, 2, Blocks.CRAFTING_TABLE.defaultBlockState());
            set(-8, 8, 3, facing(Blocks.CHEST.defaultBlockState(), Direction.EAST));
            set(-8, 8, 9, facing(Blocks.CHEST.defaultBlockState(), Direction.EAST));
            set(8, 8, 2, Blocks.BOOKSHELF.defaultBlockState()); set(8, 9, 2, Blocks.BOOKSHELF.defaultBlockState());
            set(8, 8, 9, facing(Blocks.LECTERN.defaultBlockState(), Direction.WEST));
            set(-8, 8, 10, Blocks.BARREL.defaultBlockState());
            set(0, 12, 6, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
            set(0, 11, 6, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            fill(-9, 8, 13, 9, 12, 13, t.wall());
            fill(-1, 8, 13, 1, 10, 13, air);
            fill(-9, 8, 20, 9, 12, 20, t.wall());
            fill(-1, 8, 20, 1, 10, 20, air);
            for (int z = 14; z <= 19; z++) { set(-9, 10, z, t.coreGlass()); set(9, 10, z, t.coreGlass()); }

            // ---- cockpit
            fill(-5, 8, 28, 5, 8, 33, t.floor());
            set(0, 9, 30, facing(ModBlocks.PILOT_SEAT.get().defaultBlockState(), Direction.NORTH));
            for (int s : new int[]{-1, 1}) {
                fill(3 * s, 9, 31, 5 * s, 9, 33, t.metal());
                set(3 * s, 10, 32, Blocks.DAYLIGHT_DETECTOR.defaultBlockState());
                set(4 * s, 10, 32, Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
                set(5 * s, 10, 32, t.light());
                set(2 * s, 9, 33, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true));
            }
            // viewport: the front of the cockpit is unbreakable tinted glass
            fill(-7, 9, 34, 7, 12, 35, ModBlocks.VIEWPORT_GLASS.get().defaultBlockState());
            fill(-8, 9, 34, -8, 12, 34, t.metal()); fill(8, 9, 34, 8, 12, 34, t.metal());
            // ladder as a second way between decks, in the rear corner
            for (int y = 1; y <= 7; y++) set(-9, y, 1, Blocks.AIR.defaultBlockState());
            for (int y = 1; y <= 8; y++) set(-8, y, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            set(-8, 7, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            set(-8, 7, 2, Blocks.AIR.defaultBlockState());
            set(-8, 0, 1, t.floor());
        }
    }
}
