package com.ironcolossi.world;

import com.ironcolossi.entity.MechEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Where every mech that someone has piloted was last seen, and who has piloted it. The Airlift Beacon calls mechs
 * from this list, so a mech can be fetched even when its chunk is unloaded.
 */
public class MechDirectory extends SavedData {
    private static final String NAME = "ironcolossi_mech_directory";

    public static class Entry {
        public final UUID id;
        public ResourceKey<Level> dim = Level.OVERWORLD;
        public BlockPos pos = BlockPos.ZERO;
        public String typeKey = "";
        @Nullable public String customName;
        public long lastPiloted;
        public final Set<UUID> pilots = new HashSet<>();

        Entry(UUID id) { this.id = id; }

        public Component displayName() {
            return customName != null ? Component.literal(customName) : Component.translatable(typeKey);
        }
    }

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    public static MechDirectory get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(MechDirectory::load, MechDirectory::new, NAME);
    }

    private static void fill(Entry e, MechEntity mech) {
        e.dim = mech.level().dimension();
        e.pos = mech.blockPosition();
        e.typeKey = mech.getType().getDescriptionId();
        e.customName = mech.hasCustomName() ? mech.getCustomName().getString() : null;
    }

    public void recordPilot(MechEntity mech, Player pilot) {
        Entry e = entries.computeIfAbsent(mech.getUUID(), Entry::new);
        fill(e, mech);
        e.pilots.add(pilot.getUUID());
        e.lastPiloted = mech.level().getGameTime();
        setDirty();
    }

    /** Called now and then by each mech; only mechs that have been piloted are tracked. */
    public void update(MechEntity mech) {
        Entry e = entries.get(mech.getUUID());
        if (e == null) return;
        if (e.dim != mech.level().dimension() || e.pos.distSqr(mech.blockPosition()) > 16) {
            fill(e, mech);
            setDirty();
        }
    }

    public void remove(UUID id) {
        if (entries.remove(id) != null) setDirty();
    }

    @Nullable
    public Entry get(UUID id) { return entries.get(id); }

    /** The mechs this player has piloted, most recently piloted first. */
    public List<Entry> knownTo(UUID player) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries.values()) if (e.pilots.contains(player)) out.add(e);
        out.sort(Comparator.comparingLong((Entry e) -> e.lastPiloted).reversed());
        return out;
    }

    // ------------------------------------------------------------------ save / load
    private static MechDirectory load(CompoundTag tag) {
        MechDirectory d = new MechDirectory();
        for (Tag t : tag.getList("Mechs", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Entry e = new Entry(c.getUUID("Id"));
            e.dim = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(c.getString("Dim")));
            e.pos = NbtUtils.readBlockPos(c.getCompound("Pos"));
            e.typeKey = c.getString("Type");
            e.customName = c.contains("Name") ? c.getString("Name") : null;
            e.lastPiloted = c.getLong("LastPiloted");
            for (Tag p : c.getList("Pilots", Tag.TAG_INT_ARRAY)) e.pilots.add(NbtUtils.loadUUID(p));
            d.entries.put(e.id, e);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Entry e : entries.values()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", e.id);
            c.putString("Dim", e.dim.location().toString());
            c.put("Pos", NbtUtils.writeBlockPos(e.pos));
            c.putString("Type", e.typeKey);
            if (e.customName != null) c.putString("Name", e.customName);
            c.putLong("LastPiloted", e.lastPiloted);
            ListTag pilots = new ListTag();
            for (UUID p : e.pilots) pilots.add(NbtUtils.createUUID(p));
            c.put("Pilots", pilots);
            list.add(c);
        }
        tag.put("Mechs", list);
        return tag;
    }
}
