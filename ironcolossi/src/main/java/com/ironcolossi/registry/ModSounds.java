package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Every sound in the mod is synthesised by tools/gen_sounds.py (no samples); sounds.json lists the variants. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, IronColossi.MODID);

    public static final RegistryObject<SoundEvent> AIRLIFT_ROTOR = reg("airlift_rotor");

    // mechs
    public static final RegistryObject<SoundEvent> MECH_STEP = reg("mech_step");
    public static final RegistryObject<SoundEvent> MECH_SERVO = reg("mech_servo");
    public static final RegistryObject<SoundEvent> MECH_SWING = reg("mech_swing");
    public static final RegistryObject<SoundEvent> MECH_IMPACT = reg("mech_impact");
    public static final RegistryObject<SoundEvent> MECH_BLOCK = reg("mech_block");
    public static final RegistryObject<SoundEvent> MECH_PARRY = reg("mech_parry");
    public static final RegistryObject<SoundEvent> MECH_ARMOR_BREAK = reg("mech_armor_break");
    public static final RegistryObject<SoundEvent> MECH_BOOST_START = reg("mech_boost_start");
    public static final RegistryObject<SoundEvent> MECH_BOOST_LOOP = reg("mech_boost_loop");
    public static final RegistryObject<SoundEvent> MECH_DODGE = reg("mech_dodge");
    public static final RegistryObject<SoundEvent> MECH_GRAB = reg("mech_grab");
    public static final RegistryObject<SoundEvent> MECH_THROW = reg("mech_throw");
    public static final RegistryObject<SoundEvent> MECH_POWER_UP = reg("mech_power_up");
    public static final RegistryObject<SoundEvent> MECH_HURT = reg("mech_hurt");
    public static final RegistryObject<SoundEvent> MECH_ALARM = reg("mech_alarm");
    public static final RegistryObject<SoundEvent> CITY_SIREN = reg("city_siren");

    // weapons
    public static final RegistryObject<SoundEvent> PLASMA_CHARGE = reg("plasma_charge");
    public static final RegistryObject<SoundEvent> PLASMA_FIRE = reg("plasma_fire");
    public static final RegistryObject<SoundEvent> MISSILE_LAUNCH = reg("missile_launch");
    public static final RegistryObject<SoundEvent> EXPLOSION = reg("explosion");
    public static final RegistryObject<SoundEvent> FLAMETHROWER = reg("flamethrower");
    public static final RegistryObject<SoundEvent> BEAM_FIRE = reg("beam_fire");
    public static final RegistryObject<SoundEvent> BLADE_SWING = reg("blade_swing");
    public static final RegistryObject<SoundEvent> FLAK_FIRE = reg("flak_fire");

    // kaiju
    public static final RegistryObject<SoundEvent> KAIJU_ROAR = reg("kaiju_roar");
    public static final RegistryObject<SoundEvent> KAIJU_GROWL = reg("kaiju_growl");
    public static final RegistryObject<SoundEvent> KAIJU_SNARL = reg("kaiju_snarl");
    public static final RegistryObject<SoundEvent> KAIJU_PAIN = reg("kaiju_pain");
    public static final RegistryObject<SoundEvent> KAIJU_STEP = reg("kaiju_step");
    public static final RegistryObject<SoundEvent> KAIJU_DEATH = reg("kaiju_death");
    public static final RegistryObject<SoundEvent> KAIJU_SLAM = reg("kaiju_slam");

    // battle music (streamed; plays while a kaiju is near)
    public static final RegistryObject<SoundEvent> MUSIC_BATTLE = reg("music_battle");
    public static final RegistryObject<SoundEvent> MUSIC_ENRAGED = reg("music_enraged");

    // cockpit cues (played only for the pilot)
    public static final RegistryObject<SoundEvent> UI_WARNING = reg("ui_warning");
    public static final RegistryObject<SoundEvent> UI_PERFECT = reg("ui_perfect");
    public static final RegistryObject<SoundEvent> UI_LOCK = reg("ui_lock");
    public static final RegistryObject<SoundEvent> UI_MASH = reg("ui_mash");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(IronColossi.MODID, name)));
    }

    private ModSounds() {}
}
