package com.ironcolossi.event;

import com.ironcolossi.Config;
import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.registry.ModSounds;
import com.ironcolossi.world.CityPiece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Kaiju attacks on generated cities. While a player is inside a city that hasn't been hit recently, there is a small
 * chance every ten seconds that the sirens start; ten seconds later a kaiju comes in from outside the city and NPC
 * pilots in randomly built mechs are flown in to the avenue intersections to meet it.
 */
public final class CityAttacks {
    public static final ResourceKey<Structure> CITY = ResourceKey.create(Registries.STRUCTURE, new ResourceLocation(IronColossi.MODID, "city"));

    private record Pending(ServerLevel level, CityPiece city, ServerPlayer focus, EntityType<? extends KaijuEntity> type, int[] ticks) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    private CityAttacks() {}

    /** The city the position is in, or null. */
    public static CityPiece cityAt(ServerLevel level, BlockPos pos) {
        Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(CITY);
        if (s == null) return null;
        StructureStart st = level.structureManager().getStructureAt(pos, s);
        if (st == null || !st.isValid() || st.getPieces().isEmpty()) return null;
        return st.getPieces().get(0) instanceof CityPiece cp ? cp : null;
    }

    public static void tick(MinecraftServer server) {
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            int t = ++p.ticks[0];
            if (t % 90 == 1) siren(p);
            if (t == 200) { attack(p); it.remove(); }
        }
        ServerLevel ow = server.overworld();
        if (!Config.CITY_ATTACKS.get() || ow.getDifficulty() == Difficulty.PEACEFUL || ow.getGameTime() % 200 != 37) return;
        for (ServerPlayer pl : ow.players()) {
            if (pl.isSpectator() || pl.isCreative() && !(pl.getVehicle() instanceof MechEntity)) continue;
            CityPiece city = cityAt(ow, pl.blockPosition());
            if (city == null) continue;
            if (!PENDING.isEmpty() || KaijuEvents.activeNear(ow, Vec3.atCenterOf(city.centre()), 500)) continue;
            Data data = Data.get(ow);
            long key = city.centre().asLong();
            long last = data.last.getOrDefault(key, Long.MIN_VALUE / 2);
            if (ow.getGameTime() - last < Config.CITY_ATTACK_COOLDOWN.get() * 1200L) continue;
            if (ow.random.nextDouble() > Config.CITY_ATTACK_CHANCE.get()) continue;
            data.last.put(key, ow.getGameTime());
            data.setDirty();
            start(ow, city, pl);
            break;
        }
    }

    /** Starts an attack on {@code city} right away (also used by /ironcolossi-style triggers and tests). */
    public static void start(ServerLevel level, CityPiece city, ServerPlayer focus) {
        List<EntityType<? extends KaijuEntity>> t = KaijuBreaches.types();
        EntityType<? extends KaijuEntity> type = t.get(level.random.nextInt(t.size()));
        Pending p = new Pending(level, city, focus, type, new int[]{0});
        PENDING.add(p);
        Component title = Component.literal("KAIJU ALERT").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        Component sub = Component.literal(type.getDescription().getString() + " approaching " + city.name() + " - take cover").withStyle(ChatFormatting.GOLD);
        com.ironcolossi.network.CinematicPacket.near(level, Vec3.atCenterOf(city.centre()), 400, new com.ironcolossi.network.CinematicPacket(
                com.ironcolossi.network.CinematicPacket.CITY_ALERT, -1, -1, Vec3.atCenterOf(city.centre()), city.name(), "Kaiju alert  -  take cover"));
        for (ServerPlayer pl : near(p, 600)) {
            pl.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 30));
            pl.connection.send(new ClientboundSetTitleTextPacket(title));
            pl.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            pl.sendSystemMessage(Component.literal("[" + city.name() + " Civil Defence] Kaiju sighted. Defence pilots are scrambling.")
                    .withStyle(ChatFormatting.RED));
        }
    }

    private static List<ServerPlayer> near(Pending p, double r) {
        Vec3 c = Vec3.atCenterOf(p.city.centre());
        return p.level.players().stream().filter(pl -> pl.position().distanceToSqr(c) < r * r).toList();
    }

    private static void siren(Pending p) {
        for (BlockPos at : p.city.intersections())
            p.level.playSound(null, at.getX(), at.getY() + 30, at.getZ(), ModSounds.CITY_SIREN.get(), SoundSource.HOSTILE, 14f, 1f);
    }

    private static void attack(Pending p) {
        ServerLevel level = p.level;
        KaijuEntity k = p.type.create(level);
        if (k == null) return;
        BlockPos c = p.city.centre();
        double a = level.random.nextDouble() * Math.PI * 2;
        double x = c.getX() + Math.cos(a) * 200, z = c.getZ() + Math.sin(a) * 200;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        float yaw = (float) (Mth.atan2(c.getZ() - z, c.getX() - x) * Mth.RAD_TO_DEG) - 90f;
        k.moveTo(x, y, z, yaw, 0);
        k.yBodyRot = yaw;
        k.yHeadRot = yaw;
        k.setEmerging(80);
        level.addFreshEntity(k);
        ServerPlayer focus = p.focus.isRemoved() ? null : p.focus;
        if (focus != null) k.setTarget(focus);
        // defenders land at the intersections nearest the kaiju's approach
        List<BlockPos> pads = new ArrayList<>(p.city.intersections());
        Vec3 from = new Vec3(x, y, z);
        pads.sort(Comparator.comparingDouble(b -> Vec3.atCenterOf(b).distanceToSqr(from)));
        int n = Config.CITY_DEFENDERS.get();
        for (int i = 0; i < n; i++) {
            BlockPos pad = pads.get(i % pads.size());
            Vec3 at = Vec3.atBottomCenterOf(pad).add((i / pads.size()) * 24, 0, 0);
            KaijuEvents.airliftDefender(level, at, a + Math.PI + (i - n / 2.0) * 0.6);
        }
        if (focus != null) KaijuEvents.begin(level, k, focus);
        for (ServerPlayer pl : near(p, 600))
            pl.sendSystemMessage(Component.literal("[" + p.city.name() + " Civil Defence] " + n + " defence mech" + (n == 1 ? "" : "s")
                    + " inbound by airlift.").withStyle(ChatFormatting.AQUA));
    }

    /** Last attack time per city (keyed by the city centre). */
    public static class Data extends SavedData {
        final Map<Long, Long> last = new HashMap<>();

        static Data get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Data::load, Data::new, "ironcolossi_cities");
        }

        static Data load(CompoundTag tag) {
            Data d = new Data();
            for (Tag t : tag.getList("Cities", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                d.last.put(c.getLong("Pos"), c.getLong("Last"));
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag list = new ListTag();
            last.forEach((k, v) -> {
                CompoundTag c = new CompoundTag();
                c.putLong("Pos", k);
                c.putLong("Last", v);
                list.add(c);
            });
            tag.put("Cities", list);
            return tag;
        }
    }
}
