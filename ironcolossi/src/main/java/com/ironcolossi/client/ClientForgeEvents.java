package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.WeaponType;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.network.PilotPacket;
import com.ironcolossi.network.WeaponPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = IronColossi.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientForgeEvents {
    private static final RandomSource RANDOM = RandomSource.create();

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ClientShake.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        TitanCamera.tick(mc);
        MechEntity mech = mc.player.getVehicle() instanceof MechEntity m ? m : null;
        TargetLock.tick(mc, mech);

        while (ModKeys.BOARD.consumeClick()) {                 // R: board on foot, lock on / release in a mech
            if (mech != null) TargetLock.toggle(mc, mech);
            else if (mc.player.getVehicle() == null) ModNetwork.CHANNEL.sendToServer(PilotPacket.board());
        }
        while (ModKeys.INTERIOR.consumeClick()) { if (mech != null) ModNetwork.CHANNEL.sendToServer(PilotPacket.cockpit()); }
        if (mech != null) DodgeInput.tick(mc, mech);
        while (ModKeys.CAMERA.consumeClick()) { if (mech != null) TitanCamera.toggle(mc); }
        while (ModKeys.LOCK.consumeClick()) { if (mech != null) TargetLock.cycle(mc, mech); }
        for (int i = 0; i < ModKeys.WEAPONS.length; i++) {
            while (ModKeys.WEAPONS[i].consumeClick()) { if (mech != null) fire(mech, i); }
        }
        if (mech != null) {
            // boost while sprint is held and there is energy; regenerate otherwise
            boolean wantBoost = mc.options.keySprint.isDown() && mc.player.zza > 0;
            if (wantBoost && mech.boostEnergy > 0) mech.boostEnergy = Math.max(0, mech.boostEnergy - 1.2f);
            else mech.boostEnergy = Math.min(100, mech.boostEnergy + 0.5f);
            boolean boosting = wantBoost && mech.boostEnergy > 0;
            mech.freeLook = ModKeys.FREE_LOOK.isDown();
            mech.setLockId(TargetLock.id());
            mech.setBoosting(boosting);
            if (mc.player.tickCount % 2 == 0)
                ModNetwork.CHANNEL.sendToServer(PilotPacket.aim(TitanCamera.crosshairTarget(mc, mech), TargetLock.id(), boosting));
        }
    }

    private static void fire(MechEntity mech, int slot) {
        WeaponType w = mech.getWeapon(slot);
        // a piloted mech's movement is simulated on this client, so jumps and dashes are applied here
        if (w.impulse != WeaponType.Impulse.NONE && mech.getCooldown(slot) == 0 && mech.getActiveSlot() < 0 && mech.onGround()) {
            Vec3 fwd = Vec3.directionFromRotation(0, mech.getYRot());
            if (w.impulse == WeaponType.Impulse.DASH) mech.setDeltaMovement(fwd.scale(3.5).add(0, 0.7, 0));
            else mech.setDeltaMovement(fwd.scale(1.4).add(0, 2.4, 0));
        }
        ModNetwork.CHANNEL.sendToServer(new WeaponPacket(slot));
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.side == LogicalSide.CLIENT
                && event.player == Minecraft.getInstance().player) {
            TitanCollision.apply(event.player);
        }
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null && mc.player.getVehicle() instanceof MechEntity
                && !mc.options.getCameraType().isFirstPerson()) {
            TitanCamera.zoom(event.getScrollDelta());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        TitanCamera.position(event);
        float s = ClientShake.get();
        if (s <= 0) return;
        event.setPitch(event.getPitch() + (RANDOM.nextFloat() - 0.5f) * s * 2f);
        event.setYaw(event.getYaw() + (RANDOM.nextFloat() - 0.5f) * s * 1.5f);
        event.setRoll(event.getRoll() + (RANDOM.nextFloat() - 0.5f) * s * 2.5f);
    }
}
