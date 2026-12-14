package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, IronColossi.MODID);

    public static final RegistryObject<SoundEvent> AIRLIFT_ROTOR = SOUNDS.register("airlift_rotor",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(IronColossi.MODID, "airlift_rotor")));

    private ModSounds() {}
}
