package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.BastionWardenEntity;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.network.WeaponPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = IronColossi.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientForgeEvents {
    private static final RandomSource RANDOM = RandomSource.create();

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ClientShake.tick();
        Minecraft mc = Minecraft.getInstance();
        boolean piloting = mc.player != null && mc.player.getVehicle() instanceof BastionWardenEntity;
        for (int i = 0; i < ModKeys.WEAPONS.length; i++) {
            while (ModKeys.WEAPONS[i].consumeClick()) {
                if (piloting) ModNetwork.CHANNEL.sendToServer(new WeaponPacket(i));
            }
        }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        float s = ClientShake.get();
        if (s <= 0) return;
        event.setPitch(event.getPitch() + (RANDOM.nextFloat() - 0.5f) * s * 2f);
        event.setYaw(event.getYaw() + (RANDOM.nextFloat() - 0.5f) * s * 1.5f);
        event.setRoll(event.getRoll() + (RANDOM.nextFloat() - 0.5f) * s * 2.5f);
    }
}
