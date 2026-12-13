package com.ironcolossi.event;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.BastionWardenEntity;
import com.ironcolossi.entity.TitanUtil;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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
        if (!(victim.getVehicle() instanceof BastionWardenEntity mech)) return;
        DamageSource s = event.getSource();
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        Entity attacker = s.getEntity();
        if (attacker != null && attacker != mech && attacker != victim && !s.is(DamageTypeTags.IS_EXPLOSION)) {
            mech.hurt(s, event.getAmount());
        }
    }

    /** Titans (and their pilots) are not hurt by their own explosions. */
    @SubscribeEvent
    public static void onDetonate(ExplosionEvent.Detonate event) {
        LivingEntity owner = event.getExplosion().getIndirectSourceEntity();
        if (owner == null || !TitanUtil.isTitan(owner)) return;
        event.getAffectedEntities().removeIf(e -> TitanUtil.isFriendly(owner, e) || e.getVehicle() == owner);
    }
}
