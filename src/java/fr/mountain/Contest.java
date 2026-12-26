package fr.mountain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Events on the courses of a resort: the lists of the best, the runs to chase, and heats with several riders. */
final class Contest {
    static final Identifier ASK = Mountain.id("contest_ask"), TELL = Mountain.id("contest_tell"), ORDER = Mountain.id("contest_order"), GHOST = Mountain.id("ghost");
    /** Longest time to gather, then to finish, in ticks. */
    private static final int GATHER = 1200, LENGTH = 7200, COUNT = 100;
    /** Riders this close to the start when the countdown ends are in the race. */
    private static final double START = 45;
    private static final int[] POINTS = {100, 80, 60, 50, 45, 40, 36, 32, 29, 26};

    /** The disciplines: what they are held on and what decides. */
    enum Event {
        SLALOM("Slalom", Rankings.Unit.TIME), PARALLEL("Parallel slalom", Rankings.Unit.TIME), GIANT("Giant slalom", Rankings.Unit.TIME), SUPER_G("Super-G", Rankings.Unit.TIME),
        DOWNHILL("Downhill", Rankings.Unit.TIME), CROSS("Ski and snowboard cross", Rankings.Unit.TIME), PIPE("Half-pipe", Rankings.Unit.POINTS), SLOPESTYLE("Slopestyle", Rankings.Unit.POINTS),
        BIG_AIR("Big Air", Rankings.Unit.METRES), JUMP("Ski jumping", Rankings.Unit.METRES), SPEED("Speed skiing", Rankings.Unit.SPEED), BIATHLON("Biathlon", Rankings.Unit.TIME),
        LUGE("Sled run", Rankings.Unit.TIME), COASTER("Alpine coaster", Rankings.Unit.TIME), MOUNTAIN_BIKE("Downhill bike", Rankings.Unit.TIME), FREERIDE("Freeride before the judges", Rankings.Unit.POINTS), OWN("Home-made course", Rankings.Unit.TIME);

        final String label;
        final Rankings.Unit unit;

        Event(String label, Rankings.Unit unit) {
            this.label = label;
            this.unit = unit;
        }

        /** What is held on a path, null when nothing is. */
        static Event on(Resort.Path p, String gear) {
            return switch (p.type) {
                case SLALOM -> p.parallel() ? PARALLEL : SLALOM;
                case GIANT_SLALOM -> p.name.contains("Super-G") ? SUPER_G : GIANT;
                case CROSS -> CROSS;
                case PIPE -> PIPE;
                case PARK -> SLOPESTYLE;
                case AIR -> BIG_AIR;
                case JUMP -> JUMP;
                case SPEED -> SPEED;
                case LUGE -> LUGE;
                case NORDIC_TRACK -> BIATHLON;
                case BIKE -> MOUNTAIN_BIKE;
                case RUN -> gear.endsWith("bike") ? MOUNTAIN_BIKE : DOWNHILL;
                case TRAIL -> gear.endsWith("bike") ? MOUNTAIN_BIKE : null;
                default -> null;
            };
        }
    }

    /** Something to hold a race on; the black runs are used twice, against the clock and before the judges. */
    record Course(Resort.Path path, Event event) {
        String key(String family) {
            return path.type + "_" + (int) path.x[0] + "_" + (int) path.z[0] + "_" + family + (event == Event.FREERIDE ? "_free" : "");
        }

        String title() {
            return event == Event.FREERIDE ? path.title() + " • " + event.label : path.title();
        }
    }

    /** A heat being prepared or run. */
    private static final class Heat {
        final ServerLevel level;
        final Course course;
        final Event event;
        final String host;
        final long opened;
        final double x, z;
        long go = -1;
        final Set<UUID> riders = new HashSet<>();
        final Map<UUID, Integer> marks = new HashMap<>();
        final Map<UUID, String> names = new HashMap<>();
        final Set<UUID> early = new HashSet<>();

        Heat(ServerLevel l, Course c, String host) {
            level = l;
            course = c;
            event = c.event;
            this.host = host;
            opened = l.getGameTime();
            double[] q = c.path.point(3);
            x = q[0];
            z = q[2];
        }
    }

    private static final List<Heat> HEATS = new ArrayList<>();

    private Contest() {
    }

    static void clear() {
        HEATS.clear();
    }

    // ---- Marks ---------------------------------------------------------------------------
    /** A finished run, jump or measure: into the list of its course, and of the heat if there is one. */
    static void enter(ServerPlayer p, Resort.Path path, String gear, Event event, int value, List<int[]> way) {
        Course c = new Course(path, event);
        enter(p, c.key(Rankings.family(gear)), c.title(), c, event, value, gear, way);
    }

    static void enter(ServerPlayer p, String key, String title, Course course, Event event, int value, String gear, List<int[]> way) {
        ServerLevel l = p.level();
        String name = p.getGameProfile().name();
        Rankings.Ghost g = way.size() < 6 ? null : new Rankings.Ghost(p.getUUID(), name, gear, way.stream().flatMapToInt(Arrays::stream).toArray());
        int rank = Rankings.of(l).submit(p, key, event.unit, value, g);
        if (rank == 1) {
            p.sendSystemMessage(T.of("🏆 %s  •  course record: %s", T.of(title), event.unit.show(value)).withStyle(ChatFormatting.GOLD));
            Logbook.grant(p, "record");
        } else if (rank > 1) {
            p.sendSystemMessage(T.of("%s  •  rank %s: %s", T.of(title), rank, event.unit.show(value)).withStyle(ChatFormatting.YELLOW));
        }
        for (Heat h : HEATS) {
            if (h.go > 0 && h.course.equals(course) && h.riders.contains(p.getUUID())) {
                // The clock of a heat is the same for all: the first one down has won.
                boolean time = event.unit == Rankings.Unit.TIME;
                int mark = time ? (int) (l.getGameTime() - h.go) * 5 + (h.early.contains(p.getUUID()) ? 300 : 0) : value;
                Integer old = h.marks.get(p.getUUID());
                if (old == null || event.unit.better(mark, old)) {
                    h.marks.put(p.getUUID(), mark);
                    tell(h, name + ": " + event.unit.show(mark));
                }
            }
        }
    }

    /** Sends the run to chase to somebody who has just set off. */
    static void chase(ServerPlayer p, Resort.Path path, String gear) {
        Rankings.Ghost g = path == null ? null : Rankings.of(p.level()).rival(new Course(path, Event.on(path, gear)).key(Rankings.family(gear)), p.getUUID());
        show(p, g, false);
    }

    /** No run on the way any more. */
    static void lose(ServerPlayer p) {
        show(p, null, false);
    }

    private static void show(ServerPlayer p, Rankings.Ghost g, boolean replay) {
        var b = Wire.sheet();
        CompoundTag t = g == null ? new CompoundTag() : g.save();
        t.putBoolean("Replay", replay);
        b.writeNbt(t);
        Wire.send(p, GHOST, b);
    }

    // ---- Heats ---------------------------------------------------------------------------
    private static void tell(Heat h, String text) {
        for (ServerPlayer q : h.level.players()) {
            if (h.riders.contains(q.getUUID()) || Math.hypot(q.getX() - h.x, q.getZ() - h.z) < 220) {
                q.sendSystemMessage(T.of(text).withStyle(ChatFormatting.AQUA));
            }
        }
    }

    static void tick(ServerLevel l) {
        long now = l.getGameTime();
        for (Heat h : List.copyOf(HEATS)) {
            if (h.level != l) {
                continue;
            }
            if (h.go < 0) {
                if (now - h.opened > GATHER) {
                    begin(h);
                }
                continue;
            }
            long left = h.go - now;
            if (left > 0) {
                count(h, left);
            } else if (left == 0) {
                gun(h);
            } else if (-left > LENGTH || h.event.unit == Rankings.Unit.TIME && h.marks.keySet().containsAll(h.riders)) {
                finish(h);
            }
        }
    }

    private static void begin(Heat h) {
        h.go = h.level.getGameTime() + COUNT;
        for (ServerPlayer p : h.level.players()) {
            if (!p.isSpectator() && Math.hypot(p.getX() - h.x, p.getZ() - h.z) < START) {
                h.riders.add(p.getUUID());
                h.names.put(p.getUUID(), p.getGameProfile().name());
            }
        }
        if (h.riders.isEmpty()) {
            tell(h, "Nobody at the start: the event is off");
            HEATS.remove(h);
        } else {
            tell(h, T.pack("%s riders at the start of %s", h.riders.size(), h.course.title()));
        }
    }

    private static List<ServerPlayer> riders(Heat h) {
        return h.level.players().stream().filter(p -> h.riders.contains(p.getUUID())).toList();
    }

    private static void count(Heat h, long left) {
        for (ServerPlayer p : riders(h)) {
            if (left % 20 == 0 && left <= 60) {
                Travel.title(p, "" + left / 20, "Stay behind the start");
                Noise.tell(p, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1, 1);
            }
            // Off before the signal: three seconds more at the end.
            if (left < 60 && Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) > .25 && h.early.add(p.getUUID())) {
                tell(h, T.pack("False start of %s: +3 s", p.getGameProfile().name()));
            }
        }
    }

    private static void gun(Heat h) {
        for (ServerPlayer p : riders(h)) {
            Travel.title(p, "Go!", h.course.title());
            Noise.tell(p, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1, 1.6f);
        }
    }

    private static void finish(Heat h) {
        HEATS.remove(h);
        List<UUID> order = new ArrayList<>(h.marks.keySet());
        Comparator<UUID> best = Comparator.comparingInt(h.marks::get);
        order.sort(h.event.unit.high ? best.reversed() : best);
        tell(h, T.pack("Results • %s", h.course.title()));
        for (int k = 0; k < order.size(); k++) {
            UUID who = order.get(k);
            tell(h, (k + 1) + ".  " + h.names.get(who) + "  •  " + h.event.unit.show(h.marks.get(who)));
            if (h.level.getPlayerByUUID(who) instanceof ServerPlayer p) {
                Logbook.score(p, "competition", POINTS[Math.min(k, POINTS.length - 1)] * Math.min(4, order.size()) / 4);
                if (order.size() > 1 && k == 0) {
                    Logbook.grant(p, "podium");
                }
            }
        }
        for (UUID who : h.riders) {
            if (!h.marks.containsKey(who)) {
                tell(h, "—  " + h.names.get(who) + "  •  did not finish");
            }
        }
    }

    // ---- The board -----------------------------------------------------------------------
    /** What can be held in a resort, one discipline after the other. */
    static List<Course> courses(Resort d) {
        List<Course> l = new ArrayList<>();
        for (Resort.Path p : d.ready().paths) {
            Event e = Event.on(p, "");
            if (e == null || p.type == Resort.Type.RUN && (p.number == 0 || p.color < 2)) {
                continue;
            }
            l.add(new Course(p, e));
            if (p.type == Resort.Type.RUN && p.color == 3) {
                l.add(new Course(p, Event.FREERIDE));
            }
        }
        l.sort(Comparator.comparingInt((Course c) -> c.event.ordinal()).thenComparingInt(c -> c.path.number));
        return l;
    }

    private static Heat heat(Course c) {
        return HEATS.stream().filter(h -> h.course.equals(c)).findFirst().orElse(null);
    }

    private static Resort around(ServerPlayer p) {
        return p.level().dimension() == Mountain.WORLD ? Lattice.at(Terrain.seed, p.getBlockX(), p.getBlockZ()) : null;
    }

    static void picture(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        ListTag list = new ListTag();
        Resort d = around(p);
        if (d != null) {
            t.putString("Resort", d.name);
            Rankings r = Rankings.of(p.level());
            List<Course> all = courses(d);
            for (int i = 0; i < all.size(); i++) {
                Course q = all.get(i);
                CompoundTag c = new CompoundTag();
                c.putInt("Course", i);
                c.putString("Name", q.path.title());
                c.putString("Event", q.event.label);
                c.putIntArray("From", new int[]{(int) q.path.x[0], (int) q.path.y[0], (int) q.path.z[0]});
                Heat h = heat(q);
                c.putInt("Heat", h == null ? 0 : h.go < 0 ? 1 : 2);
                c.putBoolean("Host", h != null && h.host.equals(p.getGameProfile().name()));
                CompoundTag tops = new CompoundTag();
                for (String f : new String[]{"ski", "board", "bike", "sled"}) {
                    List<Rankings.Mark> marks = r.courses.getOrDefault(q.key(f), List.of());
                    ListTag lines = new ListTag();
                    for (int k = 0; k < Math.min(8, marks.size()); k++) {
                        lines.add(StringTag.valueOf((k + 1) + ".  " + marks.get(k).name() + "  •  " + q.event.unit.show(marks.get(k).value())));
                    }
                    if (!lines.isEmpty()) {
                        tops.put(f, lines);
                    }
                }
                c.put("Tops", tops);
                list.add(c);
            }
        }
        t.put("Courses", list);
        var b = Wire.sheet();
        b.writeNbt(t);
        Wire.send(p, TELL, b);
    }

    /** START opens a heat, or begins it at once; REPLAY shows the best run again. */
    static void order(ServerPlayer p, int at, String what, String family) {
        ServerLevel l = p.level();
        Resort d = around(p);
        List<Course> all = d == null ? List.of() : courses(d);
        if (at < 0 || at >= all.size()) {
            return;
        }
        Course q = all.get(at);
        String me = p.getGameProfile().name();
        if (what.equals("REPLAY")) {
            Rankings.Ghost g = Rankings.of(l).ghosts.get(q.key(family));
            if (g == null) {
                Mountain.info(p, "No run recorded on this course yet");
            } else {
                show(p, g, true);
            }
            return;
        }
        Heat h = heat(q);
        if (h == null) {
            if (HEATS.stream().anyMatch(o -> o.host.equals(me))) {
                Mountain.info(p, "One event at a time");
                return;
            }
            Heat open = new Heat(l, q, me);
            HEATS.add(open);
            for (ServerPlayer o : l.players()) {
                if (Math.hypot(o.getX() - d.cx, o.getZ() - d.cz) < d.radius + 400) {
                    o.sendSystemMessage(T.of("%s opens an event: %s • start in a minute at %s", me, T.of(q.title()), (int) open.x + " " + (int) open.z).withStyle(ChatFormatting.GOLD));
                }
            }
        } else if (h.go < 0 && h.host.equals(me)) {
            begin(h);
        }
        picture(p);
    }

    static void receive() {
        Wire.onServer(ASK, (server, p, buf) -> server.execute(() -> picture(p)));
        Wire.onServer(ORDER, (server, p, buf) -> {
            int at = buf.readVarInt();
            String what = buf.readUtf(20), family = buf.readUtf(20);
            server.execute(() -> order(p, at, what, family));
        });
    }
}
