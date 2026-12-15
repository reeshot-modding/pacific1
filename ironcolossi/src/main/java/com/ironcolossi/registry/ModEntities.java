package com.ironcolossi.registry;

import com.ironcolossi.entity.KaijuCarcassEntity;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.CragbackEntity;
import com.ironcolossi.entity.VoltspineEntity;
import com.ironcolossi.entity.GravemawEntity;
import com.ironcolossi.entity.SkyreaverEntity;
import com.ironcolossi.entity.TidewrathEntity;
import com.ironcolossi.entity.MagmarothEntity;
import com.ironcolossi.entity.BroodmotherEntity;
import com.ironcolossi.entity.ParasiteEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.MechSpec;
import com.ironcolossi.entity.TitanProjectile;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = IronColossi.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, IronColossi.MODID);

    /** One entity type per mech design, in MechSpec.ALL order. */
    public static final Map<MechSpec, RegistryObject<EntityType<MechEntity>>> MECHS = new LinkedHashMap<>();

    static {
        for (MechSpec spec : MechSpec.ALL) {
            MECHS.put(spec, ENTITIES.register(spec.id(), () -> EntityType.Builder.<MechEntity>of(
                            (type, level) -> new MechEntity(type, level, spec), MobCategory.MISC)
                    .sized(spec.width(), 80f).clientTrackingRange(20).updateInterval(1).fireImmune()
                    .build(spec.id())));
        }
    }

    /** v0.10: mechs assembled from parts at the Mech Assembly Station (one combined model, parts chosen per entity). */
    public static final RegistryObject<EntityType<MechEntity>> CUSTOM_MECH = ENTITIES.register("custom_mech",
            () -> EntityType.Builder.<MechEntity>of((type, level) -> new MechEntity(type, level, com.ironcolossi.entity.MechParts.spec(0, null)), MobCategory.MISC)
                    .sized(18f, 80f).clientTrackingRange(20).updateInterval(1).fireImmune().build("custom_mech"));

    public static final RegistryObject<EntityType<GravemawEntity>> GRAVEMAW = ENTITIES.register("gravemaw",
            () -> EntityType.Builder.of(GravemawEntity::new, MobCategory.MONSTER)
                    .sized(20f, 80f).clientTrackingRange(20).updateInterval(1).fireImmune()
                    .build("gravemaw"));

    public static final RegistryObject<EntityType<VoltspineEntity>> VOLTSPINE = ENTITIES.register("voltspine",
            () -> EntityType.Builder.of(VoltspineEntity::new, MobCategory.MONSTER)
                    .sized(24f, 56f).clientTrackingRange(20).updateInterval(1).fireImmune()
                    .build("voltspine"));

    public static final RegistryObject<EntityType<CragbackEntity>> CRAGBACK = ENTITIES.register("cragback",
            () -> EntityType.Builder.of(CragbackEntity::new, MobCategory.MONSTER)
                    .sized(26f, 72f).clientTrackingRange(20).updateInterval(1).fireImmune()
                    .build("cragback"));

    public static final RegistryObject<EntityType<SkyreaverEntity>> SKYREAVER = ENTITIES.register("skyreaver",
            () -> EntityType.Builder.of(SkyreaverEntity::new, MobCategory.MONSTER)
                    .sized(28f, 70f).clientTrackingRange(24).updateInterval(1).fireImmune()
                    .build("skyreaver"));

    public static final RegistryObject<EntityType<TidewrathEntity>> TIDEWRATH = ENTITIES.register("tidewrath",
            () -> EntityType.Builder.of(TidewrathEntity::new, MobCategory.MONSTER)
                    .sized(22f, 78f).clientTrackingRange(20).updateInterval(1).fireImmune().build("tidewrath"));
    public static final RegistryObject<EntityType<MagmarothEntity>> MAGMAROTH = ENTITIES.register("magmaroth",
            () -> EntityType.Builder.of(MagmarothEntity::new, MobCategory.MONSTER)
                    .sized(24f, 80f).clientTrackingRange(20).updateInterval(1).fireImmune().build("magmaroth"));
    public static final RegistryObject<EntityType<BroodmotherEntity>> BROODMOTHER = ENTITIES.register("broodmother",
            () -> EntityType.Builder.of(BroodmotherEntity::new, MobCategory.MONSTER)
                    .sized(30f, 75f).clientTrackingRange(20).updateInterval(1).fireImmune().build("broodmother"));
    public static final RegistryObject<EntityType<ParasiteEntity>> PARASITE = ENTITIES.register("parasite",
            () -> EntityType.Builder.of(ParasiteEntity::new, MobCategory.MONSTER)
                    .sized(1.2f, 0.7f).clientTrackingRange(8).build("parasite"));

    public static final RegistryObject<EntityType<com.ironcolossi.entity.DebrisEntity>> DEBRIS = ENTITIES.register("debris",
            () -> EntityType.Builder.<com.ironcolossi.entity.DebrisEntity>of(com.ironcolossi.entity.DebrisEntity::new, MobCategory.MISC)
                    .sized(0.9f, 0.9f).clientTrackingRange(8).updateInterval(20).build("debris"));
    public static final RegistryObject<EntityType<com.ironcolossi.entity.AirliftEntity>> AIRLIFT = ENTITIES.register("airlift",
            () -> EntityType.Builder.<com.ironcolossi.entity.AirliftEntity>of(com.ironcolossi.entity.AirliftEntity::new, MobCategory.MISC)
                    .sized(4f, 4f).clientTrackingRange(24).updateInterval(1).fireImmune().build("airlift"));
    public static final RegistryObject<EntityType<KaijuCarcassEntity>> KAIJU_CARCASS = ENTITIES.register("kaiju_carcass",
            () -> EntityType.Builder.<KaijuCarcassEntity>of(KaijuCarcassEntity::new, MobCategory.MISC)
                    .sized(2f, 2f).clientTrackingRange(20).updateInterval(3).fireImmune().build("kaiju_carcass"));
    public static final RegistryObject<EntityType<TitanProjectile>> TITAN_PROJECTILE = ENTITIES.register("titan_projectile",
            () -> EntityType.Builder.<TitanProjectile>of(TitanProjectile::new, MobCategory.MISC)
                    .sized(2.5f, 2.5f).clientTrackingRange(16).updateInterval(1)
                    .build("titan_projectile"));

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        MECHS.forEach((spec, type) -> event.put(type.get(), MechEntity.createAttributes(spec).build()));
        event.put(CUSTOM_MECH.get(), MechEntity.createAttributes(com.ironcolossi.entity.MechParts.spec(0, null)).build());
        event.put(GRAVEMAW.get(), GravemawEntity.createAttributes().build());
        event.put(CRAGBACK.get(), CragbackEntity.createAttributes().build());
        event.put(VOLTSPINE.get(), VoltspineEntity.createAttributes().build());
        event.put(SKYREAVER.get(), SkyreaverEntity.createAttributes().build());
        event.put(TIDEWRATH.get(), TidewrathEntity.createAttributes().build());
        event.put(MAGMAROTH.get(), MagmarothEntity.createAttributes().build());
        event.put(BROODMOTHER.get(), BroodmotherEntity.createAttributes().build());
        event.put(PARASITE.get(), ParasiteEntity.createAttributes().build());
    }
}
