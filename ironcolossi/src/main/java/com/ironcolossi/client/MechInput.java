package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.network.PilotPacket;
import com.ironcolossi.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Mouse controls while piloting: left click throws the melee combo (and mashes free when pinned, or slams a held
 * kaiju), right click held raises the guard, middle click grabs the kaiju in front (and throws it). Also the boost:
 * sprint while walking forward; it ramps in and out smoothly and, once the tank runs dry, stays off until it has
 * refilled to a third instead of stuttering on and off.
 */
@Mod.EventBusSubscriber(modid = IronColossi.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class MechInput {
    private static boolean lastGuard, wasBoosting;
    private static BoostLoop loop;

    private MechInput() {}

    private static MechEntity piloted(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return null;
        return mc.player.getVehicle() instanceof MechEntity m && m.getControllingPassenger() == mc.player ? m : null;
    }

    @SubscribeEvent
    public static void mouse(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        MechEntity mech = piloted(mc);
        if (mech == null || !mc.mouseHandler.isMouseGrabbed() || event.getAction() != GLFW.GLFW_PRESS) return;
        switch (event.getButton()) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> { melee(mc, mech); event.setCanceled(true); }
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> event.setCanceled(true);          // guard is polled every tick
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> { grab(mech); event.setCanceled(true); }
            default -> {}
        }
    }

    /** Same actions for players who moved attack / pick block onto keys; vanilla never acts while piloting. */
    @SubscribeEvent
    public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        MechEntity mech = piloted(mc);
        if (mech == null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isAttack()) melee(mc, mech);
        else if (event.isPickBlock()) grab(mech);
    }

    private static void melee(Minecraft mc, MechEntity mech) {
        ModNetwork.CHANNEL.sendToServer(PilotPacket.melee());
        if (mech.getPinned() > 0) {
            mc.player.playSound(ModSounds.UI_MASH.get(), 0.6f, 0.9f + mc.player.getRandom().nextFloat() * 0.3f);
            ClientShake.addFrom(null, mech.position(), 0.25f, 40);
            return;
        }
        // a small step into the blow so the combo feels connected (the pilot's client moves the mech)
        if (mech.getHeldId() < 0 && !mech.clientGuard && mech.onGround() && mech.getActiveSlot() < 0) {
            Vec3 fwd = Vec3.directionFromRotation(0, mech.getYRot());
            mech.setDeltaMovement(mech.getDeltaMovement().add(fwd.scale(0.35)));
        }
    }

    private static void grab(MechEntity mech) {
        if (FightFx.seizeIncoming()) FightFx.answered();
        ModNetwork.CHANNEL.sendToServer(PilotPacket.grab());
    }

    private static boolean guardHeld(Minecraft mc) {
        boolean rmb = mc.mouseHandler.isMouseGrabbed()
                && GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        return rmb || mc.options.keyUse.isDown();
    }

    /** Every client tick while piloting: guard, boost, and the aim / lock / boost / guard packet. */
    public static void tick(Minecraft mc, MechEntity mech) {
        boolean guard = mc.screen == null && guardHeld(mc) && mech.getHeldId() < 0 && mech.getPinned() <= 0 && !mech.isCarried();
        mech.clientGuard = guard;
        if (guard && !lastGuard) FightFx.answered();
        lastGuard = guard;

        boolean wantBoost = mc.screen == null && mc.options.keySprint.isDown() && mc.player.zza > 0 && !guard
                && mech.getPinned() <= 0 && mech.getHeldId() < 0 && !mech.isCarried();
        if (mech.boostLocked && mech.boostEnergy >= 35) mech.boostLocked = false;
        boolean boosting = wantBoost && !mech.boostLocked && mech.boostEnergy > 0;
        if (boosting) {
            mech.boostEnergy = Math.max(0, mech.boostEnergy - 0.9f);
            if (mech.boostEnergy <= 0) mech.boostLocked = true;
        } else {
            mech.boostEnergy = Math.min(100, mech.boostEnergy + (wantBoost ? 0.25f : 0.6f));
        }
        mech.boostRampO = mech.boostRamp;
        mech.boostRamp = Mth.approach(mech.boostRamp, boosting ? 1f : 0f, boosting ? 0.07f : 0.05f);
        if (boosting && (loop == null || loop.isStopped())) {
            loop = new BoostLoop(mech);
            mc.getSoundManager().play(loop);
        }
        if (boosting && !wasBoosting) ClientShake.addFrom(null, mech.position(), 0.3f, 40);
        wasBoosting = boosting;

        mech.freeLook = ModKeys.FREE_LOOK.isDown();
        mech.setLockId(TargetLock.id());
        mech.setBoosting(boosting);
        if (mc.player.tickCount % 2 == 0)
            ModNetwork.CHANNEL.sendToServer(PilotPacket.aim(TitanCamera.crosshairTarget(mc, mech), TargetLock.id(), boosting, guard));
    }

    /** Thruster roar that follows the piloted mech and swells / fades with the boost ramp. */
    static final class BoostLoop extends AbstractTickableSoundInstance {
        private final MechEntity mech;

        BoostLoop(MechEntity mech) {
            super(ModSounds.MECH_BOOST_LOOP.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.mech = mech;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01f;
            this.x = mech.getX(); this.y = mech.getY() + 40; this.z = mech.getZ();
        }

        @Override
        public void tick() {
            if (mech.isRemoved() || !mech.isAlive() || (mech.boostRamp <= 0.01f && mech.boostRampO <= 0.01f)) { stop(); return; }
            x = mech.getX(); y = mech.getY() + 40; z = mech.getZ();
            volume = Math.max(0.01f, mech.boostRamp * 5f);         // > 1 only widens the range: the chase camera sits far back
            pitch = 0.85f + 0.25f * mech.boostRamp;
        }

        @Override public boolean canStartSilent() { return true; }
    }
}
