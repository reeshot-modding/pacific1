package com.ironcolossi.event;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.TitanUtil;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = IronColossi.MODID)
public class CommonEvents {

    /** The cockpit protects the pilot: hits on the pilot are absorbed by the mech's armour instead. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.getVehicle() instanceof MechEntity mech)) return;
        DamageSource s = event.getSource();
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        Entity attacker = s.getEntity();
        if (attacker != null && attacker != mech && attacker != victim && !s.is(DamageTypeTags.IS_EXPLOSION)) {
            mech.hurt(s, event.getAmount());
        }
    }

    /** /ironcolossi cityattack : start a kaiju attack on the city you are standing in (ops only). */
    @SubscribeEvent
    public static void commands(net.minecraftforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("ironcolossi")
                .requires(src -> src.hasPermission(2))
                .then(net.minecraft.commands.Commands.literal("cityattack").executes(ctx -> {
                    var pl = ctx.getSource().getPlayerOrException();
                    var city = CityAttacks.cityAt(pl.serverLevel(), pl.blockPosition());
                    if (city == null) {
                        ctx.getSource().sendFailure(net.minecraft.network.chat.Component.literal("You are not in a city. Try /locate structure ironcolossi:city"));
                        return 0;
                    }
                    CityAttacks.start(pl.serverLevel(), city, pl);
                    return 1;
                })));
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        com.ironcolossi.world.HangarJobs.tick();
        KaijuBreaches.tick(event.getServer());
        KaijuEvents.tick(event.getServer());
        CityAttacks.tick(event.getServer());
        com.ironcolossi.world.Airlifts.tick(event.getServer());
        com.ironcolossi.world.Destruction.tick(event.getServer());
    }

    /** Titans (and their pilots) are not hurt by their own explosions. */
    @SubscribeEvent
    public static void onDetonate(ExplosionEvent.Detonate event) {
        LivingEntity owner = event.getExplosion().getIndirectSourceEntity();
        if (owner == null || !TitanUtil.isTitan(owner)) return;
        event.getAffectedEntities().removeIf(e -> TitanUtil.isFriendly(owner, e) || e.getVehicle() == owner);
    }
}
