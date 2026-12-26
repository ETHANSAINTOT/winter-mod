package fr.mountain;

import net.minecraft.server.permissions.Permissions;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.LoggerFactory;

/**
 * Raises and saves the chunks of a disc before anybody goes there, from the centre outwards. A few at a time, fewer when the
 * server is late or short of memory; the work goes on where it was after a restart.
 */
final class Pregen extends SavedData {
    private static final net.minecraft.world.level.saveddata.SavedDataType<Pregen> TYPE = Tags.saved("pregen", Pregen::new, Pregen::read, Pregen::save);
    static final TicketType TICKET = new TicketType(0, TicketType.FLAG_LOADING);
    /** Largest disc accepted, in chunks. */
    static final int WIDEST = 256;
    /** Side of the squares the disc is cut into, and number of them kept loaded behind the work. */
    private static final int SIDE = 8, HELD = 2;
    /** Ticks without a chunk under way after which the memory is tested again. */
    private static final int PATIENCE = 60;
    /** Time of a tick, in milliseconds, over which the work slows down and then nearly stops; share of the memory likewise. */
    private static final double BUSY = 35, LATE = 46, FULL = .82;

    private int x, z, radius;
    /** Next square of chunks to begin. */
    private long next;
    private boolean running;
    private int idle;
    private long swept = System.nanoTime() - 60_000_000_000L;
    private long done, started, before;
    /** Chunks of the square under way still to ask for, and chunks asked for. */
    private final ArrayDeque<ChunkPos> todo = new ArrayDeque<>();
    private final Set<ChunkPos> flying = new HashSet<>();
    /** The last squares stay loaded: their edges serve the next one, and are written once instead of ten times. */
    private final ArrayDeque<List<ChunkPos>> held = new ArrayDeque<>();

    static Pregen of(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(TYPE);
    }

    static Pregen read(CompoundTag t) {
        Pregen p = new Pregen();
        p.x = t.getIntOr("X", 0);
        p.z = t.getIntOr("Z", 0);
        p.radius = Math.min(WIDEST, t.getIntOr("Radius", 0));
        p.next = t.getLongOr("Next", 0);
        p.running = t.getBooleanOr("Running", false);
        p.restart();
        return p;
    }

    public CompoundTag save(CompoundTag t) {
        t.putInt("X", x);
        t.putInt("Z", z);
        t.putInt("Radius", radius);
        // What was still under way is asked for again.
        t.putLong("Next", todo.isEmpty() && flying.isEmpty() ? next : Math.max(0, next - 2));
        t.putBoolean("Running", running);
        return t;
    }

    private void restart() {
        done = 0;
        before = next;
        started = System.nanoTime();
    }

    void start(int cx, int cz, int r) {
        x = cx;
        z = cz;
        radius = Math.max(1, Math.min(WIDEST, r));
        next = 0;
        todo.clear();
        running = true;
        restart();
        setDirty();
    }

    /** Stops asking for chunks; those under way are finished. */
    boolean pause() {
        boolean was = running;
        running = false;
        setDirty();
        return was;
    }

    boolean resume() {
        if (running || radius == 0 || next >= size(radius)) {
            return false;
        }
        running = true;
        restart();
        setDirty();
        return true;
    }

    boolean running() {
        return running || !held.isEmpty();
    }

    /** Squares of the spiral that covers a disc. */
    static long size(int radius) {
        long rings = (radius + SIDE - 1) / SIDE + 1;
        return (2 * rings + 1) * (2 * rings + 1);
    }

    /** Chunks of one square that lie within the disc, counted from its centre. */
    static List<ChunkPos> square(long i, int radius) {
        ChunkPos q = spiral(i);
        var out = new ArrayList<ChunkPos>();
        for (int k = 0; k < SIDE * SIDE; k++) {
            int a = q.x() * SIDE - SIDE / 2 + k % SIDE, b = q.z() * SIDE - SIDE / 2 + k / SIDE;
            if (a * a + b * b <= radius * radius) {
                out.add(new ChunkPos(a, b));
            }
        }
        return out;
    }

    /** Cell of a square spiral: ring after ring around the centre, each cell once. */
    static ChunkPos spiral(long i) {
        if (i == 0) {
            return new ChunkPos(0, 0);
        }
        int r = (int) Math.ceil((Math.sqrt(i + 1) - 1) / 2);
        long k = i - (2L * r - 1) * (2L * r - 1);
        int side = (int) (k / (2 * r)), at = (int) (k % (2 * r)) - r + 1;
        return switch (side) {
            case 0 -> new ChunkPos(r, at);
            case 1 -> new ChunkPos(-at, r);
            case 2 -> new ChunkPos(-r, -at);
            default -> new ChunkPos(at, -r);
        };
    }

    /** How many chunks may be under way at once. */
    static int room(double tick, double memory, int cores) {
        if (memory > FULL) {
            return 0;
        }
        int most = Math.max(2, Math.min(24, cores));
        return tick > LATE ? 1 : tick > BUSY ? Math.max(1, most / 4) : most;
    }

    static void tick(ServerLevel l) {
        if (l.dimension() != Mountain.WORLD) {
            return;
        }
        Pregen p = of(l);
        if (p.running()) {
            p.work(l);
        }
    }

    private void work(ServerLevel l) {
        var cache = l.getChunkSource();
        flying.removeIf(q -> {
            boolean there = cache.getChunkNow(q.x(), q.z()) != null;
            done += there ? 1 : 0;
            return there;
        });
        // Part of what seems in use is only waiting to be swept: when that stops the work, the sweep is asked for, once a minute at most.
        idle = flying.isEmpty() ? idle + 1 : 0;
        int room = room(l.getServer().getAverageTickTimeNanos() / 1e6, Timings.memory(), Runtime.getRuntime().availableProcessors() - 2);
        if (room == 0 && idle > PATIENCE) {
            idle = 0;
            if (System.nanoTime() - swept > 60_000_000_000L) {
                swept = System.nanoTime();
                System.gc();
            }
            room = 1;
        }
        long all = size(radius);
        while (running && flying.size() < room && (!todo.isEmpty() || next < all)) {
            if (todo.isEmpty()) {
                var fresh = new ArrayList<ChunkPos>();
                for (ChunkPos q : square(next++, radius)) {
                    fresh.add(new ChunkPos(q.x() + x, q.z() + z));
                }
                if (!fresh.isEmpty()) {
                    held.add(fresh);
                    todo.addAll(fresh);
                }
                continue;
            }
            ChunkPos q = todo.poll();
            cache.addTicketWithRadius(TICKET, q, 0);
            flying.add(q);
        }
        boolean over = flying.isEmpty() && (!running || todo.isEmpty() && next >= all);
        while (held.size() > (over ? 0 : room == 0 ? 1 : HELD) && held.peek().stream().noneMatch(flying::contains)) {
            for (ChunkPos q : held.poll()) {
                cache.removeTicketWithRadius(TICKET, q, 0);
            }
        }
        if (over && !running && !todo.isEmpty()) {
            // Paused in the middle of a square: it is begun again later.
            todo.clear();
            next = Math.max(0, next - 1);
        }
        setDirty();
        if (running && over) {
            running = false;
            LoggerFactory.getLogger("mountain").info("Pre-generation finished: {} chunks in {} s", done, (System.nanoTime() - started) / 1_000_000_000);
            for (var q : l.getServer().getPlayerList().getPlayers()) {
                if (q.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                    q.sendSystemMessage(T.of(T.pack("Pre-generation finished: %s chunks", done)));
                }
            }
        }
    }

    String status() {
        if (radius == 0) {
            return "No pre-generation under way";
        }
        long all = size(radius);
        double passed = (System.nanoTime() - started) / 6e10, rate = done / Math.max(.02, passed);
        String state = T.pack(running ? "Pre-generation: %s %% of a disc of %s chunks" : next >= all ? "Pre-generation finished: %s %% of a disc of %s chunks"
            : "Pre-generation paused: %s %% of a disc of %s chunks", Math.round(100.0 * next / all), radius);
        if (!running || next == before) {
            return state;
        }
        long left = Math.round(Math.max(0, Math.PI * radius * radius * (1 - (double) next / all)) / Math.max(1, rate));
        return state + " • " + T.pack("%s chunks a minute", Math.round(rate)) + " • " + T.pack("about %s min left", left);
    }
}
