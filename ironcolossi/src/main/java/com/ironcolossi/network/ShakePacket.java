package com.ironcolossi.network;

import com.ironcolossi.client.ClientShake;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ShakePacket {
    private final double x, y, z;
    private final float strength, range;

    public ShakePacket(Vec3 at, float strength, float range) {
        this.x = at.x; this.y = at.y; this.z = at.z; this.strength = strength; this.range = range;
    }

    public ShakePacket(FriendlyByteBuf buf) {
        x = buf.readDouble(); y = buf.readDouble(); z = buf.readDouble(); strength = buf.readFloat(); range = buf.readFloat();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z); buf.writeFloat(strength); buf.writeFloat(range);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientShake.addFrom(null, new Vec3(x, y, z), strength, range));
    }
}
