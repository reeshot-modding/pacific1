package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.GravemawEntity;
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

    public static final RegistryObject<EntityType<GravemawEntity>> GRAVEMAW = ENTITIES.register("gravemaw",
            () -> EntityType.Builder.of(GravemawEntity::new, MobCategory.MONSTER)
                    .sized(20f, 80f).clientTrackingRange(20).updateInterval(1).fireImmune()
                    .build("gravemaw"));

    public static final RegistryObject<EntityType<TitanProjectile>> TITAN_PROJECTILE = ENTITIES.register("titan_projectile",
            () -> EntityType.Builder.<TitanProjectile>of(TitanProjectile::new, MobCategory.MISC)
                    .sized(2.5f, 2.5f).clientTrackingRange(16).updateInterval(1)
                    .build("titan_projectile"));

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        MECHS.forEach((spec, type) -> event.put(type.get(), MechEntity.createAttributes(spec).build()));
        event.put(GRAVEMAW.get(), GravemawEntity.createAttributes().build());
    }
}
