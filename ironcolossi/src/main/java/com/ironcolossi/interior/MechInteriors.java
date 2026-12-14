package com.ironcolossi.interior;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Remembers which interior cell belongs to which mech, and where that mech was last seen. */
public class MechInteriors extends SavedData {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(IronColossi.MODID, "mech_interior"));
    public static final int SPACING = 256;

    public static class Entry {
        public UUID mech;
        public ResourceKey<Level> dim;
        public BlockPos pos;
        public String spec;
        public boolean built;
    }

    private final Map<Integer, Entry> entries = new HashMap<>();
    private int next = 1;

    public static MechInteriors get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(MechInteriors::load, MechInteriors::new, "ironcolossi_interiors");
    }

    public static BlockPos origin(int id) { return new BlockPos(id * SPACING, 64, 0); }
    public static int cellOf(double x) { return Math.floorDiv((int) Math.floor(x) + SPACING / 2, SPACING); }

    public int allocate(MechEntity mech) {
        int id = next++;
        Entry e = new Entry();
        entries.put(id, e);
        update(id, mech);
        return id;
    }

    public void update(int id, MechEntity mech) {
        Entry e = entries.computeIfAbsent(id, k -> new Entry());
        e.mech = mech.getUUID();
        e.dim = mech.level().dimension();
        e.pos = mech.blockPosition();
        e.spec = mech.getSpec().id();
        setDirty();
    }

    public Entry get(int id) { return entries.get(id); }

    public void markBuilt(int id) {
        Entry e = entries.get(id);
        if (e != null) { e.built = true; setDirty(); }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("Next", next);
        ListTag list = new ListTag();
        entries.forEach((id, e) -> {
            if (e.mech == null) return;
            CompoundTag c = new CompoundTag();
            c.putInt("Id", id);
            c.putUUID("Mech", e.mech);
            c.putString("Dim", e.dim.location().toString());
            c.putLong("Pos", e.pos.asLong());
            c.putString("Spec", e.spec == null ? "" : e.spec);
            c.putBoolean("Built", e.built);
            list.add(c);
        });
        tag.put("Entries", list);
        return tag;
    }

    public static MechInteriors load(CompoundTag tag) {
        MechInteriors d = new MechInteriors();
        d.next = Math.max(1, tag.getInt("Next"));
        for (Tag t : tag.getList("Entries", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Entry e = new Entry();
            e.mech = c.getUUID("Mech");
            e.dim = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(c.getString("Dim")));
            e.pos = BlockPos.of(c.getLong("Pos"));
            e.spec = c.getString("Spec");
            e.built = c.getBoolean("Built");
            d.entries.put(c.getInt("Id"), e);
        }
        return d;
    }
}
