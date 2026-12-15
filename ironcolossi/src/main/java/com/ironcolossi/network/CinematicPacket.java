package com.ironcolossi.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Server → client: play a cutscene. a/b are entity ids (subject, second subject), x/y/z a point, plus a title card. */
public class CinematicPacket {
    public static final int KAIJU_ARRIVAL = 0, FINISHER = 1, KAIJU_DOWN = 2, MECH_DROP = 3, CITY_ALERT = 4;

    public final int type, a, b;
    public final double x, y, z;
    public final String title, subtitle;

    public CinematicPacket(int type, int a, int b, Vec3 at, String title, String subtitle) {
        this.type = type; this.a = a; this.b = b; this.x = at.x; this.y = at.y; this.z = at.z;
        this.title = title == null ? "" : title; this.subtitle = subtitle == null ? "" : subtitle;
    }

    public CinematicPacket(FriendlyByteBuf buf) {
        type = buf.readVarInt(); a = buf.readInt(); b = buf.readInt();
        x = buf.readDouble(); y = buf.readDouble(); z = buf.readDouble();
        title = buf.readUtf(64); subtitle = buf.readUtf(96);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(type); buf.writeInt(a); buf.writeInt(b);
        buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z);
        buf.writeUtf(title, 64); buf.writeUtf(subtitle, 96);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.ironcolossi.client.Cinematics.start(this));
    }

    /** Send to every player within {@code range} of {@code at}. */
    public static void near(ServerLevel level, Vec3 at, double range, CinematicPacket p) {
        if (!com.ironcolossi.Config.CUTSCENES.get()) return;
        for (ServerPlayer pl : level.players())
            if (pl.distanceToSqr(at) < range * range) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> pl), p);
    }

    public static void to(ServerPlayer pl, CinematicPacket p) {
        if (com.ironcolossi.Config.CUTSCENES.get()) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> pl), p);
    }
}
