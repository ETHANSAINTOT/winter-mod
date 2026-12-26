package fr.mountain;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

final class Records extends SavedData {
    private static final net.minecraft.world.level.saveddata.SavedDataType<Records> TYPE = Tags.saved("courses", Records::new, Records::read, Records::save);
    final Map<UUID, BlockPos> home = new HashMap<>();
    final Map<BlockPos, List<BlockPos>> routes = new HashMap<>();
    final Map<String, Integer> best = new HashMap<>();

    static Records of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public CompoundTag save(CompoundTag t) {
        CompoundTag homes = new CompoundTag(), courses = new CompoundTag(), times = new CompoundTag();
        home.forEach((id, pos) -> homes.putIntArray(id.toString(), new int[] {pos.getX(), pos.getY(), pos.getZ()}));
        routes.forEach((start, points) -> {
            int[] a = new int[points.size() * 3 + 3];
            int i = 0;
            for (var list : List.of(List.of(start), points)) {
                for (BlockPos q : list) {
                    a[i++] = q.getX();
                    a[i++] = q.getY();
                    a[i++] = q.getZ();
                }
            }
            courses.putIntArray(Long.toString(start.asLong()), a);
        });
        best.forEach(times::putInt);
        t.put("homes", homes);
        t.put("courses", courses);
        t.put("times", times);
        return t;
    }

    private static BlockPos at(int[] a, int i) {
        return new BlockPos(a[i], a[i + 1], a[i + 2]);
    }

    /** Positions packed by the stock 26-12-26 layout, from saves older than the taller worlds. */
    static BlockPos old(long v) {
        return new BlockPos((int) (v >> 38), (int) (v << 52 >> 52), (int) (v << 26 >> 38));
    }

    /** Marks set before version 4 carry the former names of the disciplines. */
    private static String renamed(String key) {
        return key.replace("trace_PISTE_", "trace_RUN_").replace("trace_FOND_", "trace_NORDIC_TRACK_").replace("saut_", "jump_");
    }

    static Records read(CompoundTag t) {
        Records r = new Records();
        var homes = t.getCompoundOrEmpty("homes");
        var courses = t.getCompoundOrEmpty("courses");
        var times = t.getCompoundOrEmpty("times");
        for (String key : homes.keySet()) {
            r.home.put(UUID.fromString(key),
                homes.contains(key) ? at(Tags.ints(homes, key), 0) : old(homes.getLongOr(key, 0)));
        }
        for (String key : courses.keySet()) {
            if (!courses.contains(key)) {
                r.routes.put(old(Long.parseLong(key)), Arrays.stream(courses.getLongArray(key).orElseGet(() -> new long[0])).mapToObj(Records::old).toList());
                continue;
            }
            int[] a = Tags.ints(courses, key);
            List<BlockPos> list = new ArrayList<>();
            for (int i = 3; i + 2 < a.length; i += 3) {
                list.add(at(a, i));
            }
            r.routes.put(at(a, 0), List.copyOf(list));
        }
        for (String key : times.keySet()) {
            r.best.put(renamed(key), times.getIntOr(key, 0));
        }
        return r;
    }
}
