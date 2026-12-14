package com.ironcolossi;

import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.registry.ModBlocks;
import com.ironcolossi.registry.ModEntities;
import com.ironcolossi.world.ModStructures;
import com.ironcolossi.registry.ModItems;
import com.ironcolossi.registry.ModTabs;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(IronColossi.MODID)
public class IronColossi {
    public static final String MODID = "ironcolossi";

    public IronColossi() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(bus);
        ModBlocks.BLOCK_ENTITIES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModItems.ITEMS.register(bus);
        com.ironcolossi.registry.ModSounds.SOUNDS.register(bus);
        ModStructures.TYPES.register(bus);
        ModStructures.PIECES.register(bus);
        ModTabs.TABS.register(bus);
        bus.addListener(this::commonSetup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }
}
