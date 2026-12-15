package com.ironcolossi.event;

import com.ironcolossi.Config;
import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * Kaiju Breaches: at nightfall there is a chance that a kaiju surfaces somewhere near a random player,
 * with a warning a few seconds earlier. Tunable (or switched off) in config/ironcolossi-common.toml.
 */
public final class KaijuBreaches {
    private static int warningTicks = -1;
    private static ServerPlayer warned;
    private static EntityType<? extends KaijuEntity> pending;

    private KaijuBreaches() {}

    public static List<EntityType<? extends KaijuEntity>> types() {
        return List.of(ModEntities.GRAVEMAW.get(), ModEntities.CRAGBACK.get(), ModEntities.SKYREAVER.get(),
                ModEntities.TIDEWRATH.get(), ModEntities.MAGMAROTH.get(), ModEntities.BROODMOTHER.get(), ModEntities.VOLTSPINE.get());
    }

    public static void tick(MinecraftServer server) {
        ServerLevel ow = server.overworld();
        if (warningTicks > 0 && --warningTicks == 0) arrive(ow);
        if (!Config.BREACHES.get() || ow.getDifficulty() == Difficulty.PEACEFUL) return;
        long time = ow.getDayTime();
        if (time % 24000L != 13000L) return;                     // nightfall
        if (time / 24000L < Config.BREACH_GRACE_DAYS.get()) return;
        if (ow.random.nextDouble() > Config.BREACH_CHANCE.get()) return;
        List<ServerPlayer> players = ow.players().stream().filter(p -> !p.isSpectator() && !p.isCreative()).toList();
        if (players.isEmpty()) return;
        warned = players.get(ow.random.nextInt(players.size()));
        List<EntityType<? extends KaijuEntity>> t = types();
        pending = t.get(ow.random.nextInt(t.size()));
        warningTicks = 200;
        for (ServerPlayer p : ow.players()) {
            p.sendSystemMessage(Component.translatable("message.ironcolossi.breach_warning", warned.getDisplayName()).withStyle(ChatFormatting.RED));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1f, 0.6f);
        }
    }

    private static void arrive(ServerLevel ow) {
        if (warned == null || pending == null || warned.isRemoved() || warned.level() != ow) return;
        KaijuEntity k = pending.create(ow);
        if (k == null) return;
        double a = ow.random.nextDouble() * Math.PI * 2;
        double x = warned.getX() + Math.cos(a) * 140, z = warned.getZ() + Math.sin(a) * 140;
        int y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        float yaw = (float) (Mth.atan2(warned.getZ() - z, warned.getX() - x) * Mth.RAD_TO_DEG) - 90f;
        k.moveTo(x, y, z, yaw, 0);
        k.setEmerging(80);
        ow.addFreshEntity(k);
        k.setTarget(warned);
        KaijuEvents.begin(ow, k, warned);
        for (ServerPlayer p : ow.players())
            p.sendSystemMessage(Component.translatable("message.ironcolossi.breach", k.getDisplayName(), (int) x, (int) z).withStyle(ChatFormatting.DARK_RED));
        warned = null;
        pending = null;
    }
}
