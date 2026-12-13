package com.ironcolossi.network;

import com.ironcolossi.IronColossi;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(IronColossi.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(WeaponPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WeaponPacket::encode).decoder(WeaponPacket::new).consumerMainThread(WeaponPacket::handle).add();
        CHANNEL.messageBuilder(ShakePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShakePacket::encode).decoder(ShakePacket::new).consumerMainThread(ShakePacket::handle).add();
        CHANNEL.messageBuilder(PilotPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PilotPacket::encode).decoder(PilotPacket::new).consumerMainThread(PilotPacket::handle).add();
    }

    /** Camera shake for every player near a big impact. */
    public static void shake(ServerLevel level, Vec3 at, float strength, double range) {
        CHANNEL.send(PacketDistributor.NEAR.with(PacketDistributor.TargetPoint.p(at.x, at.y, at.z, range, level.dimension())),
                new ShakePacket(at, strength, (float) range));
    }
}
