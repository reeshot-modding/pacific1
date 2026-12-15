package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechSpec;
import com.ironcolossi.item.AbyssalLureItem;
import com.ironcolossi.item.HangarKitItem;
import com.ironcolossi.item.MechCoreItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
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
    public static final RegistryObject<Item> VOLTSPINE_SPAWN_EGG = ITEMS.register("voltspine_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.VOLTSPINE, 0x26313f, 0x5fd0ff, new Item.Properties()));
    public static final RegistryObject<Item> CRAGBACK_SPAWN_EGG = ITEMS.register("cragback_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.CRAGBACK, 0x5a5046, 0x3dffe0, new Item.Properties()));
    public static final RegistryObject<Item> SKYREAVER_SPAWN_EGG = ITEMS.register("skyreaver_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SKYREAVER, 0x23233a, 0x5fd6ff, new Item.Properties()));
    public static final RegistryObject<Item> TIDEWRATH_SPAWN_EGG = ITEMS.register("tidewrath_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.TIDEWRATH, 0x1b2f3a, 0x43f5ff, new Item.Properties()));
    public static final RegistryObject<Item> MAGMAROTH_SPAWN_EGG = ITEMS.register("magmaroth_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.MAGMAROTH, 0x2a2420, 0xff6a1a, new Item.Properties()));
    public static final RegistryObject<Item> BROODMOTHER_SPAWN_EGG = ITEMS.register("broodmother_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.BROODMOTHER, 0x2c1f2a, 0xff5ad1, new Item.Properties()));
    public static final RegistryObject<Item> KAIJU_CRYSTAL = ITEMS.register("kaiju_crystal", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> KAIJU_HIDE = ITEMS.register("kaiju_hide", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> KAIJU_HEART = ITEMS.register("kaiju_heart", () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    /** Calls a mech you have piloted; it arrives slung under an airlift formation. */
    public static final RegistryObject<Item> AIRLIFT_BEACON = ITEMS.register("airlift_beacon",
            () -> new com.ironcolossi.item.AirliftBeaconItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    // carved from kaiju carcasses
    public static final RegistryObject<Item> KAIJU_MEAT = ITEMS.register("kaiju_meat", () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(5).saturationMod(0.3f).meat()
                    .effect(() -> new MobEffectInstance(MobEffects.HUNGER, 400, 0), 0.4f).build())));
    public static final RegistryObject<Item> COOKED_KAIJU_MEAT = ITEMS.register("cooked_kaiju_meat", () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(10).saturationMod(0.9f).meat().build())));
    public static final RegistryObject<Item> KAIJU_BONE = ITEMS.register("kaiju_bone", () -> new Item(new Item.Properties()));
    /** Carves carcasses three times faster than anything else. */
    public static final RegistryObject<Item> CARCASS_CLEAVER = ITEMS.register("carcass_cleaver",
            () -> new SwordItem(Tiers.IRON, 4, -2.9f, new Item.Properties().durability(900)));
    public static final RegistryObject<Item> TITAN_ALLOY = ITEMS.register("titan_alloy", () -> new Item(new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> REACTOR_CORE = ITEMS.register("reactor_core", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    public static final RegistryObject<Item> CUSTOM_CORE = ITEMS.register("custom_core",
            () -> new com.ironcolossi.item.CustomCoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> PILOT_CONTRACT = ITEMS.register("pilot_contract",
            () -> new com.ironcolossi.item.PilotContractItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<Item> HANGAR_KIT = ITEMS.register("hangar_kit",
            () -> new HangarKitItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
}
