package com.ironcolossi.client;

import net.minecraft.client.Minecraft;

/** Client-only entry points called from packets. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void fight(com.ironcolossi.network.FightPacket pkt) { FightFx.onPacket(pkt); }

    public static void openLoadout(int[] slots, String mechName, int livery) {
        Minecraft.getInstance().setScreen(new LoadoutScreen(slots, mechName, livery));
    }
}
