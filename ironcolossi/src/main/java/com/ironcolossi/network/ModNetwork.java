package com.ironcolossi.network;

import com.ironcolossi.IronColossi;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public class ModNetwork {
    private static final String VERSION = "7";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(IronColossi.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, WeaponPacket.class, WeaponPacket::encode, WeaponPacket::new, (m, c) -> { c.get().enqueueWork(() -> m.handle(c)); c.get().setPacketHandled(true); });
        CHANNEL.registerMessage(id++, ShakePacket.class, ShakePacket::encode, ShakePacket::new, (m, c) -> { c.get().enqueueWork(() -> m.handle(c)); c.get().setPacketHandled(true); });
        CHANNEL.registerMessage(id++, PilotPacket.class, PilotPacket::encode, PilotPacket::new, (m, c) -> { c.get().enqueueWork(() -> m.handle(c)); c.get().setPacketHandled(true); });
        CHANNEL.registerMessage(id++, FightPacket.class, FightPacket::encode, FightPacket::new, (m, c) -> { c.get().enqueueWork(() -> m.handle(c)); c.get().setPacketHandled(true); });
        CHANNEL.registerMessage(id++, CinematicPacket.class, CinematicPacket::encode, CinematicPacket::new, (m, c) -> { c.get().enqueueWork(() -> m.handle(c)); c.get().setPacketHandled(true); });
        CHANNEL.registerMessage(id++, StationPacket.class, StationPacket::encode, StationPacket::new, (m, c) -> { c.get().enqueueWork(() -> m.handle(c)); c.get().setPacketHandled(true); });
        // loadout goes both ways, so it is registered without a fixed direction
        CHANNEL.registerMessage(id++, LoadoutPacket.class, LoadoutPacket::encode, LoadoutPacket::new, (m, c) -> { c.get().enqueueWork(() -> m.handle(c)); c.get().setPacketHandled(true); }, Optional.empty());
    }

    /** Camera shake for every player near a big impact. */
    public static void shake(ServerLevel level, Vec3 at, float strength, double range) {
        CHANNEL.send(PacketDistributor.NEAR.with(PacketDistributor.TargetPoint.p(at.x, at.y, at.z, range, level.dimension())),
                new ShakePacket(at, strength, (float) range));
    }
}
