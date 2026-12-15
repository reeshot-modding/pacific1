package com.ironcolossi.network;

import com.ironcolossi.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Server -> pilot: fight events that drive the quick-time prompts, feedback text and client-side pushes. */
public class FightPacket {
    /** a = kaiju id, b = ticks to impact, c = suggested answer (0 left, 1 right, 2 back, 3 block). */
    public static final int TELEGRAPH = 0;
    public static final int PERFECT_DODGE = 1;
    public static final int PARRY = 2;
    /** a = kaiju id, b = ticks, c = presses needed. */
    public static final int PINNED = 3;
    /** a = 1 if the pilot broke free, 0 if the kaiju let go. */
    public static final int FREED = 4;
    /** x, y, z = velocity to add to the piloted mech (the pilot's client simulates its movement). */
    public static final int IMPULSE = 5;
    /** b = damage taken (heavy hits shake the cockpit). */
    public static final int HIT = 6;
    /** a = combo step, b = 1 if it connected. */
    public static final int COMBO = 7;
    public static final int GRAB_MISS = 8;
    public static final int BLOCKED = 9;
    /** a = new damage stage. */
    public static final int ARMOR_BREACH = 10;
    /** a = kaiju id: the held kaiju broke free. */
    public static final int HOLD_BROKEN = 11;
    /** a = side (0 left, 1 right): a kaiju tore an arm off. */
    public static final int ARM_LOST = 12;
    /** a = kaiju id: the counter-grab worked, the mech has it in a clinch. */
    public static final int CLINCH = 13;
    /** a = side, b = ticks: caught in a kaiju's grip, the arm is being wrenched. */
    public static final int SEIZED = 14;
    /** a = kaiju id: a finisher has started. */
    public static final int FINISHER = 15;
    /** a = ticks: weapons knocked offline by an electrical discharge. */
    public static final int OVERLOAD = 16;

    public final int kind, a, b, c;
    public final float x, y, z;

    public FightPacket(int kind, int a, int b, int c, Vec3 v) {
        this.kind = kind; this.a = a; this.b = b; this.c = c;
        this.x = (float) v.x; this.y = (float) v.y; this.z = (float) v.z;
    }

    public FightPacket(int kind, int a, int b, int c) { this(kind, a, b, c, Vec3.ZERO); }

    public FightPacket(FriendlyByteBuf buf) {
        kind = buf.readByte(); a = buf.readVarInt() - 1; b = buf.readVarInt(); c = buf.readVarInt();
        x = buf.readFloat(); y = buf.readFloat(); z = buf.readFloat();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByte(kind); buf.writeVarInt(a + 1); buf.writeVarInt(Math.max(0, b)); buf.writeVarInt(Math.max(0, c));
        buf.writeFloat(x); buf.writeFloat(y); buf.writeFloat(z);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.fight(this));
    }

    public static void send(ServerPlayer p, FightPacket pkt) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), pkt);
    }
}
