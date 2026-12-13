package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import com.ironcolossi.item.AbyssalLureItem;
import com.ironcolossi.item.MechCoreItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, IronColossi.MODID);

    public static final RegistryObject<Item> BASTION_WARDEN_CORE = ITEMS.register("bastion_warden_core",
            () -> new MechCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> ABYSSAL_LURE = ITEMS.register("abyssal_lure",
            () -> new AbyssalLureItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> GRAVEMAW_SPAWN_EGG = ITEMS.register("gravemaw_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GRAVEMAW, 0x22383a, 0xc8ff3a, new Item.Properties()));
}
