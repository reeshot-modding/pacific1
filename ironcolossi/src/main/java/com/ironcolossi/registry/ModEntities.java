package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.BastionWardenEntity;
import com.ironcolossi.entity.GravemawEntity;
import com.ironcolossi.entity.TitanProjectile;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = IronColossi.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, IronColossi.MODID);

    public static final RegistryObject<EntityType<BastionWardenEntity>> BASTION_WARDEN = ENTITIES.register("bastion_warden",
            () -> EntityType.Builder.of(BastionWardenEntity::new, MobCategory.MISC)
                    .sized(18f, 80f).clientTrackingRange(20).updateInterval(1).fireImmune()
                    .build("bastion_warden"));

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
        event.put(BASTION_WARDEN.get(), BastionWardenEntity.createAttributes().build());
        event.put(GRAVEMAW.get(), GravemawEntity.createAttributes().build());
    }
}
