package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import com.ironcolossi.block.RepairStationBlock;
import com.ironcolossi.block.RepairStationBlockEntity;
import com.ironcolossi.interior.ConsoleBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TintedGlassBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, IronColossi.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, IronColossi.MODID);

    private static BlockBehaviour.Properties console() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3f, 6f).sound(SoundType.METAL).lightLevel(s -> 7);
    }

    public static final RegistryObject<Block> HULL_PLATING = register("hull_plating",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(-1f, 3600000f).sound(SoundType.METAL).noLootTable()));
    public static final RegistryObject<Block> VIEWPORT_GLASS = register("viewport_glass",
            () -> new TintedGlassBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(-1f, 3600000f)
                    .sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
    public static final RegistryObject<Block> PILOT_SEAT = register("pilot_seat", () -> new ConsoleBlock(ConsoleBlock.Kind.PILOT_SEAT, console()));
    public static final RegistryObject<Block> MECH_HATCH = register("mech_hatch", () -> new ConsoleBlock(ConsoleBlock.Kind.HATCH, console()));
    public static final RegistryObject<Block> LOADOUT_CONSOLE = register("loadout_console", () -> new ConsoleBlock(ConsoleBlock.Kind.LOADOUT, console()));
    public static final RegistryObject<Block> PAINT_CONSOLE = register("paint_console", () -> new ConsoleBlock(ConsoleBlock.Kind.PAINT, console()));
    public static final RegistryObject<Block> STATUS_CONSOLE = register("status_console", () -> new ConsoleBlock(ConsoleBlock.Kind.STATUS, console()));

    public static final RegistryObject<Block> REPAIR_STATION = register("repair_station",
            () -> new RepairStationBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4f, 8f).sound(SoundType.METAL).lightLevel(s -> 10)));
    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<BlockEntityType<RepairStationBlockEntity>> REPAIR_STATION_BE = BLOCK_ENTITIES.register("repair_station",
            () -> BlockEntityType.Builder.of(RepairStationBlockEntity::new, REPAIR_STATION.get()).build(null));

    private static RegistryObject<Block> register(String name, Supplier<Block> block) {
        RegistryObject<Block> b = BLOCKS.register(name, block);
        ModItems.ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties()));
        return b;
    }
}
