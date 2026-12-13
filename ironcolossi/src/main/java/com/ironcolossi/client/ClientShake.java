package com.ironcolossi.client;

import com.ironcolossi.entity.BastionWardenEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Distance-scaled camera shake from titan footsteps and impacts. */
public final class ClientShake {
    private static float intensity;

    private ClientShake() {}

    public static void addFrom(Entity source, Vec3 at, float strength, double range) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        double d = p.position().distanceTo(at);
        float s = (float) (strength * Math.max(0, 1 - d / range));
        // pilots feel their own footsteps less: the cockpit is damped
        if (source != null && p.getVehicle() == source && source instanceof BastionWardenEntity) s *= 0.35f;
        intensity = Math.min(3.5f, Math.max(intensity, s));
    }

    public static void tick() {
        intensity *= 0.86f;
        if (intensity < 0.01f) intensity = 0;
    }

    public static float get() { return intensity; }
}
