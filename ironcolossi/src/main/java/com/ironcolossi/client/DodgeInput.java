package com.ironcolossi.client;

import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.network.PilotPacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Dodging in a mech: double-tap A, D, S (or W) to dash that way, or press the Dodge key while steering.
 * The pilot's client moves the mech (it simulates a piloted mech), the server spends a charge and makes the mech
 * untouchable for a moment.
 */
public final class DodgeInput {
    private static final int WINDOW = 7;
    private static final boolean[] was = new boolean[4];
    private static final int[] lastTap = {-100, -100, -100, -100};
    private static int clock;

    private DodgeInput() {}

    public static void tick(Minecraft mc, MechEntity mech) {
        clock++;
        KeyMapping[] keys = {mc.options.keyLeft, mc.options.keyRight, mc.options.keyDown, mc.options.keyUp};
        for (int i = 0; i < 4; i++) {
            boolean down = keys[i].isDown();
            if (down && !was[i]) {
                if (clock - lastTap[i] <= WINDOW) { dodge(mc, mech, i); lastTap[i] = -100; }
                else lastTap[i] = clock;
            }
            was[i] = down;
        }
        while (ModKeys.DODGE.consumeClick()) {
            float strafe = mc.player.xxa, fwd = mc.player.zza;
            dodge(mc, mech, strafe > 0.1f ? 0 : strafe < -0.1f ? 1 : fwd > 0.1f ? 3 : 2);
        }
    }

    /** dir: 0 left, 1 right, 2 back, 3 forward. */
    public static void dodge(Minecraft mc, MechEntity mech, int dir) {
        if (mech.getDodges() <= 0 || mech.dodgeTicks > 0 || mech.isCarried() || !mech.isAlive()) return;
        float yaw = mech.getYRot() * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 left = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        Vec3 d = switch (dir) { case 0 -> left; case 1 -> left.scale(-1); case 2 -> fwd.scale(-1); default -> fwd; };
        mech.dodgeVel = d.scale(2.5);
        mech.dodgeTicks = 6;
        mech.setDeltaMovement(d.scale(2.8).add(0, 0.4, 0));
        ModNetwork.CHANNEL.sendToServer(PilotPacket.dodge(dir));
        ClientShake.addFrom(null, mech.position(), 0.5f, 60);
        mc.player.playSound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.5f, 0.6f);
    }
}
