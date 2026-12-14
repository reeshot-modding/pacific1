package com.ironcolossi.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/** Builds Hangar Kit hangars a couple of chunk columns per tick so the server never freezes. */
public final class HangarJobs {
    private record Job(ServerLevel level, HangarPiece piece, Deque<ChunkPos> chunks) {}
    private static final List<Job> JOBS = new ArrayList<>();

    private HangarJobs() {}

    public static void start(ServerLevel level, HangarPiece piece) {
        BoundingBox b = piece.getBoundingBox();
        Deque<ChunkPos> chunks = new ArrayDeque<>();
        for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++)
            for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) chunks.add(new ChunkPos(cx, cz));
        JOBS.add(new Job(level, piece, chunks));
    }

    public static void tick() {
        Iterator<Job> it = JOBS.iterator();
        while (it.hasNext()) {
            Job j = it.next();
            for (int n = 0; n < 2 && !j.chunks().isEmpty(); n++) {
                ChunkPos cp = j.chunks().poll();
                BoundingBox b = j.piece().getBoundingBox();
                BoundingBox chunkBox = new BoundingBox(cp.getMinBlockX(), b.minY() - 64, cp.getMinBlockZ(), cp.getMaxBlockX(), b.maxY(), cp.getMaxBlockZ());
                j.piece().postProcess(j.level(), j.level().structureManager(), j.level().getChunkSource().getGenerator(),
                        j.level().getRandom(), chunkBox, cp, new BlockPos(b.minX(), b.minY(), b.minZ()));
            }
            if (j.chunks().isEmpty()) it.remove();
        }
    }
}
