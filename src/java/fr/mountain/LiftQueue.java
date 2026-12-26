package fr.mountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** The queues at the foot of the lifts: one for each station and direction, first come first served. */
final class LiftQueue {
    static final int PATIENCE = 2400;

    /** Where one waits: a dimension, a lift, a station and whether the vehicles go up from there. */
    record Line(ResourceKey<Level> level, BlockPos lift, int head, boolean up) {
    }

    record Ticket(UUID player, Line line, BlockPos gate, long since) {
    }

    private static final Map<UUID, Ticket> TICKETS = new HashMap<>();
    private static final Map<Line, LinkedHashMap<UUID, Ticket>> QUEUES = new HashMap<>();

    private LiftQueue() {
    }

    /** Joins the end of a queue; asking twice at the same gate keeps the place. */
    static int join(UUID player, Line line, BlockPos gate, long now) {
        Ticket had = TICKETS.get(player);
        if (had == null || !had.line.equals(line)) {
            leave(player);
            Ticket t = new Ticket(player, line, gate, now);
            TICKETS.put(player, t);
            QUEUES.computeIfAbsent(line, k -> new LinkedHashMap<>()).put(player, t);
        }
        return place(player);
    }

    static Ticket of(UUID player) {
        return TICKETS.get(player);
    }

    /** 1 for the first in the queue, 0 for somebody who is not waiting. */
    static int place(UUID player) {
        Ticket t = TICKETS.get(player);
        if (t == null) {
            return 0;
        }
        int n = 1;
        for (UUID u : QUEUES.get(t.line).keySet()) {
            if (u.equals(player)) {
                return n;
            }
            n++;
        }
        return 0;
    }

    static void leave(UUID player) {
        Ticket t = TICKETS.remove(player);
        if (t == null) {
            return;
        }
        var q = QUEUES.get(t.line);
        q.remove(player);
        if (q.isEmpty()) {
            QUEUES.remove(t.line);
        }
    }

    static List<Ticket> waiting(Line line) {
        var q = QUEUES.get(line);
        return q == null ? List.of() : new ArrayList<>(q.values());
    }

    static List<Line> lines() {
        return new ArrayList<>(QUEUES.keySet());
    }

    /** People waiting for a lift, all stations together. */
    static int length(ResourceKey<Level> level, BlockPos lift) {
        int n = 0;
        for (var e : QUEUES.entrySet()) {
            n += e.getKey().level.equals(level) && e.getKey().lift.equals(lift) ? e.getValue().size() : 0;
        }
        return n;
    }

    static void expire(long now) {
        List<UUID> gone = new ArrayList<>();
        for (Iterator<Ticket> i = TICKETS.values().iterator(); i.hasNext(); ) {
            Ticket t = i.next();
            if (now - t.since > PATIENCE || now < t.since) {
                gone.add(t.player);
            }
        }
        gone.forEach(LiftQueue::leave);
    }

    static void clear() {
        TICKETS.clear();
        QUEUES.clear();
    }
}
