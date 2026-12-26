package fr.mountain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/** Lifts by name and by chunk: finding those around a point costs the same with one line or with a hundred. */
final class LiftIndex {
    private final Map<BlockPos, Ropeway> all = new LinkedHashMap<>();
    private final Map<Long, List<Ropeway>> chunks = new HashMap<>();
    private final Map<BlockPos, Set<Long>> where = new HashMap<>();

    Collection<Ropeway> all() {
        return all.values();
    }

    Ropeway get(BlockPos id) {
        return all.get(id);
    }

    void put(Ropeway w) {
        remove(w.id);
        all.put(w.id, w);
        Set<Long> cells = new HashSet<>();
        for (int i = 0; i < w.track.x.length; i++) {
            cells.add(ChunkPos.pack((int) Math.floor(w.track.x[i]) >> 4, (int) Math.floor(w.track.z[i]) >> 4));
        }
        for (LiftTrack.Head h : w.heads) {
            cells.add(ChunkPos.pack((int) Math.floor(h.x()) >> 4, (int) Math.floor(h.z()) >> 4));
        }
        where.put(w.id, cells);
        for (long c : cells) {
            chunks.computeIfAbsent(c, k -> new ArrayList<>()).add(w);
        }
    }

    Ropeway remove(BlockPos id) {
        Ropeway w = all.remove(id);
        Set<Long> cells = where.remove(id);
        if (cells != null) {
            for (long c : cells) {
                List<Ropeway> l = chunks.get(c);
                l.removeIf(o -> o.id.equals(id));
                if (l.isEmpty()) {
                    chunks.remove(c);
                }
            }
        }
        return w;
    }

    /** Lifts whose track or supports lie in the chunks within a margin of a point. */
    List<Ropeway> around(double x, double z, double margin) {
        List<Ropeway> out = new ArrayList<>();
        if (margin > 48) {
            for (Ropeway w : all.values()) {
                if (w.near(x, z, margin)) {
                    out.add(w);
                }
            }
            return out;
        }
        int x1 = (int) Math.floor(x + margin) >> 4, z1 = (int) Math.floor(z + margin) >> 4;
        for (int i = (int) Math.floor(x - margin) >> 4; i <= x1; i++) {
            for (int j = (int) Math.floor(z - margin) >> 4; j <= z1; j++) {
                for (Ropeway w : chunks.getOrDefault(ChunkPos.pack(i, j), List.of())) {
                    if (!out.contains(w)) {
                        out.add(w);
                    }
                }
            }
        }
        return out;
    }

    /** The lift hung from a support. */
    Ropeway through(BlockPos p) {
        for (Ropeway w : chunks.getOrDefault(ChunkPos.pack(p.getX() >> 4, p.getZ() >> 4), List.of())) {
            for (LiftTrack.Head h : w.heads) {
                if (same(h, p)) {
                    return w;
                }
            }
        }
        return null;
    }

    static boolean same(LiftTrack.Head h, BlockPos p) {
        return Math.floor(h.x()) == p.getX() && Math.floor(h.y()) == p.getY() && Math.floor(h.z()) == p.getZ();
    }
}
