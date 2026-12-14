package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechSpec;
import com.ironcolossi.item.AbyssalLureItem;
import com.ironcolossi.item.HangarKitItem;
import com.ironcolossi.item.MechCoreItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, IronColossi.MODID);

    public static final List<RegistryObject<Item>> MECH_CORES = new ArrayList<>();

    static {
        for (MechSpec spec : MechSpec.ALL) {
            MECH_CORES.add(ITEMS.register(spec.id() + "_core", () -> new MechCoreItem(
                    () -> ModEntities.MECHS.get(spec).get(), spec,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant())));
        }
    }

    public static final RegistryObject<Item> ABYSSAL_LURE = ITEMS.register("abyssal_lure",
            () -> new AbyssalLureItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> GRAVEMAW_SPAWN_EGG = ITEMS.register("gravemaw_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GRAVEMAW, 0x26302f, 0xc8ff3a, new Item.Properties()));
    public static final RegistryObject<Item> CRAGBACK_SPAWN_EGG = ITEMS.register("cragback_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.CRAGBACK, 0x5a5046, 0x3dffe0, new Item.Properties()));
    public static final RegistryObject<Item> SKYREAVER_SPAWN_EGG = ITEMS.register("skyreaver_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SKYREAVER, 0x23233a, 0x5fd6ff, new Item.Properties()));
    public static final RegistryObject<Item> HANGAR_KIT = ITEMS.register("hangar_kit",
            () -> new HangarKitItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
}
