package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.WeaponType;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.network.PilotPacket;
import com.ironcolossi.network.WeaponPacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraft.resources.ResourceLocation;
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
        Cinematics.tick(mc);
        CinematicLook.tick(mc);
        while (ModKeys.CINEMA.consumeClick()) Cinematics.toggleFree(mc);
        if (Cinematics.active()) {                                    // controls are held during a cutscene
            for (KeyMapping k : ModKeys.WEAPONS) while (k.consumeClick()) {}
            while (ModKeys.BOARD.consumeClick()) {}
            while (ModKeys.INTERIOR.consumeClick()) {}
            FightFx.tick(mc, null);
            BattleMusic.tick(mc);
            return;
        }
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
        FightFx.tick(mc, mech);
        BattleMusic.tick(mc);
        if (mech != null) MechInput.tick(mc, mech);
    }

    /** Boost widens the view a little; landed blows and perfect dodges kick it (both eased, never snapping). */
    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof MechEntity mech)) return;
        float pt = (float) event.getPartialTick();
        float ramp = Mth.lerp(pt, mech.boostRampO, mech.boostRamp);
        event.setFOV(event.getFOV() * (1.0 + 0.08 * ramp) * FightFx.fovKick(pt));
    }

    @SubscribeEvent
    public static void cinemaFog(ViewportEvent.RenderFog event) { CinematicLook.fog(event); }

    @SubscribeEvent
    public static void cinemaFogColor(ViewportEvent.ComputeFogColor event) { CinematicLook.fogColor(event); }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void cinemaFov(ViewportEvent.ComputeFov event) { Cinematics.fov(event); }

    @SubscribeEvent
    public static void cinemaInput(net.minecraftforge.client.event.MovementInputUpdateEvent event) { Cinematics.input(event); }

    @SubscribeEvent
    public static void cinemaOverlay(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        Cinematics.render(event.getGuiGraphics(), event.getPartialTick());
    }

    private static void fire(MechEntity mech, int slot) {
        WeaponType w = mech.getWeapon(slot);
        // a piloted mech's movement is simulated on this client, so jumps and dashes are applied here
        if (w.impulse != WeaponType.Impulse.NONE && mech.getCooldown(slot) == 0 && mech.getActiveSlot() < 0 && mech.onGround()
                && !mech.clientGuard && mech.getHeldId() < 0 && mech.getPinned() <= 0) {
            Vec3 fwd = Vec3.directionFromRotation(0, mech.getYRot());
            if (w.impulse == WeaponType.Impulse.DASH) mech.setDeltaMovement(fwd.scale(3.5).add(0, 0.7, 0));
            else mech.setDeltaMovement(fwd.scale(1.4).add(0, 2.4, 0));
        }
        ModNetwork.CHANNEL.sendToServer(new WeaponPacket(slot));
    }

    /** While piloting, the vanilla hotbar, hearts, crosshair and mount bar are hidden: the mech HUD replaces them. */
    @SubscribeEvent
    public static void hideVanillaHud(RenderGuiOverlayEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (Cinematics.anyCamera()) { event.setCanceled(true); return; }   // cutscenes / cinematic camera: no HUD at all
        if (mc.player == null || !(mc.player.getVehicle() instanceof MechEntity)) return;
        ResourceLocation id = event.getOverlay().id();
        for (VanillaGuiOverlay o : new VanillaGuiOverlay[]{VanillaGuiOverlay.HOTBAR, VanillaGuiOverlay.CROSSHAIR, VanillaGuiOverlay.PLAYER_HEALTH,
                VanillaGuiOverlay.ARMOR_LEVEL, VanillaGuiOverlay.FOOD_LEVEL, VanillaGuiOverlay.AIR_LEVEL, VanillaGuiOverlay.MOUNT_HEALTH,
                VanillaGuiOverlay.JUMP_BAR, VanillaGuiOverlay.EXPERIENCE_BAR}) {
            if (o.id().equals(id)) { event.setCanceled(true); return; }
        }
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
        if (Cinematics.anyCamera()) Cinematics.camera(event);
        else TitanCamera.position(event);
        float s = ClientShake.get();
        if (s <= 0) return;
        event.setPitch(event.getPitch() + (RANDOM.nextFloat() - 0.5f) * s * 2f);
        event.setYaw(event.getYaw() + (RANDOM.nextFloat() - 0.5f) * s * 1.5f);
        event.setRoll(event.getRoll() + (RANDOM.nextFloat() - 0.5f) * s * 2.5f);
    }
}
