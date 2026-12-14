package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, IronColossi.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ironcolossi"))
            .icon(() -> new ItemStack(ModItems.MECH_CORES.get(0).get()))
            .displayItems((params, out) -> {
                for (RegistryObject<Item> core : ModItems.MECH_CORES) out.accept(core.get());
                out.accept(ModItems.ABYSSAL_LURE.get());
                out.accept(ModItems.GRAVEMAW_SPAWN_EGG.get());
                out.accept(ModItems.CRAGBACK_SPAWN_EGG.get());
                out.accept(ModItems.SKYREAVER_SPAWN_EGG.get());
                out.accept(ModItems.TIDEWRATH_SPAWN_EGG.get());
                out.accept(ModItems.MAGMAROTH_SPAWN_EGG.get());
                out.accept(ModItems.BROODMOTHER_SPAWN_EGG.get());
                out.accept(ModItems.KAIJU_CRYSTAL.get());
                out.accept(ModItems.KAIJU_HIDE.get());
                out.accept(ModItems.KAIJU_HEART.get());
                out.accept(ModItems.AIRLIFT_BEACON.get());
                out.accept(ModItems.KAIJU_MEAT.get());
                out.accept(ModItems.COOKED_KAIJU_MEAT.get());
                out.accept(ModItems.KAIJU_BONE.get());
                out.accept(ModItems.CARCASS_CLEAVER.get());
                out.accept(ModItems.TITAN_ALLOY.get());
                out.accept(ModItems.REACTOR_CORE.get());
                out.accept(ModItems.HANGAR_KIT.get());
                out.accept(ModBlocks.REPAIR_STATION.get());
                out.accept(ModBlocks.PILOT_SEAT.get());
                out.accept(ModBlocks.MECH_HATCH.get());
                out.accept(ModBlocks.LOADOUT_CONSOLE.get());
                out.accept(ModBlocks.PAINT_CONSOLE.get());
                out.accept(ModBlocks.STATUS_CONSOLE.get());
            }).build());
}
