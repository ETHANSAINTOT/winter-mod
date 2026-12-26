package fr.mountain;

import net.minecraft.server.permissions.Permissions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import fr.mountain.LiftService.Halt;
import fr.mountain.LiftService.Mode;
import fr.mountain.LiftTrack.Head;
import fr.mountain.LiftTrack.Role;

/** The lifts of one dimension, and everything that happens around them on the server. */
final class LiftNetwork extends SavedData {
    private static final net.minecraft.world.level.saveddata.SavedDataType<LiftNetwork> TYPE = Tags.saved("ropes", LiftNetwork::new, LiftNetwork::read, LiftNetwork::save);
    static final Identifier LIST = Mountain.id("ropes"), ONE = Mountain.id("rope"), GONE = Mountain.id("rope_gone"),
        SET = Mountain.id("rope_set");
    static final int MAX_SPAN = 1500, MAX_HEADS = 96;
    /** Metres of track looked at every second for something built in the way. */
    private static final double WATCH = 60;

    final LiftIndex lifts = new LiftIndex();
    /** Riders who left the game on a lift: which one, which vehicle, which seat. */
    final Map<UUID, CompoundTag> absent = new HashMap<>();
    private final Map<BlockPos, Double> cursor = new HashMap<>();
    private Map<BlockPos, Integer> riders = new HashMap<>();

    static LiftNetwork of(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(TYPE);
    }

    static LiftNetwork read(CompoundTag t) {
        LiftNetwork r = new LiftNetwork();
        for (Tag n : t.getListOrEmpty("Ropes")) {
            Ropeway w = Ropeway.load((CompoundTag) n);
            if (w != null) {
                r.lifts.put(w);
            }
        }
        CompoundTag away = t.getCompoundOrEmpty("Absent");
        for (String k : away.keySet()) {
            r.absent.put(UUID.fromString(k), away.getCompoundOrEmpty(k));
        }
        return r;
    }

    private ListTag list() {
        ListTag l = new ListTag();
        for (Ropeway w : lifts.all()) {
            l.add(w.save());
        }
        return l;
    }

    public CompoundTag save(CompoundTag t) {
        t.put("Ropes", list());
        CompoundTag away = new CompoundTag();
        absent.forEach((u, c) -> away.put(u.toString(), c));
        t.put("Absent", away);
        return t;
    }

    // ---- Shared with the clients --------------------------------------------------------
    /** What the client knows of the dimension it is in. */
    static volatile LiftIndex client = new LiftIndex();

    static void send(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.put("Ropes", of(p.level()).list());
        var b = Wire.sheet();
        b.writeNbt(t);
        Wire.send(p, LIST, b);
    }

    /** One lift has changed: it alone travels to the clients, under a new version. */
    void changed(ServerLevel l, Ropeway w) {
        w.version++;
        lifts.put(w);
        setDirty();
        for (ServerPlayer p : l.players()) {
            var b = Wire.sheet();
            b.writeNbt(w.save());
            Wire.send(p, ONE, b);
        }
    }

    void gone(ServerLevel l, BlockPos id) {
        lifts.remove(id);
        cursor.remove(id);
        setDirty();
        for (ServerPlayer p : l.players()) {
            var b = Wire.sheet();
            b.writeBlockPos(id);
            Wire.send(p, GONE, b);
        }
    }

    /** On the client: an older version arriving late changes nothing. */
    static void receive(CompoundTag t) {
        Ropeway w = Ropeway.load(t);
        if (w == null) {
            return;
        }
        Ropeway had = client.get(w.id);
        if (had == null || had.version <= w.version) {
            client.put(w);
        }
    }

    static LiftIndex index(Level l) {
        return l instanceof ServerLevel s ? of(s).lifts : client;
    }

    /** Lifts with a wheel or a cable near a point, built or generated. */
    static List<Ropeway> around(Level l, double x, double z, double margin) {
        LiftIndex built = index(l);
        List<Ropeway> out = built.around(x, z, margin);
        if (l.dimension() == Mountain.WORLD && Terrain.seed != 0) {
            Resort d = Lattice.at(Terrain.seed, (int) x, (int) z);
            if (d != null && (l instanceof ServerLevel || d.isReady())) {
                for (var k : d.ready().lifts) {
                    if (Math.min(Math.min(k.x1(), k.x2()) - x, Math.min(k.z1(), k.z2()) - z) > margin) {
                        continue;
                    }
                    Ropeway w = Ropeway.of(d, k);
                    if (built.get(w.id) == null && w.near(x, z, margin)) {
                        out.add(w);
                    }
                }
            }
        }
        return out;
    }

    static Ropeway find(Level l, BlockPos id) {
        Ropeway built = index(l).get(id);
        if (built != null || l.dimension() != Mountain.WORLD || Terrain.seed == 0) {
            return built;
        }
        Resort d = Lattice.at(Terrain.seed, id.getX(), id.getZ());
        if (d != null && (l instanceof ServerLevel || d.isReady())) {
            for (var k : d.ready().lifts) {
                if (k.x1() == id.getX() && k.z1() == id.getZ()) {
                    return Ropeway.of(d, k);
                }
            }
        }
        return null;
    }

    /** The built lift that uses a wheel or a pylon head. */
    static Ropeway through(Level l, BlockPos head) {
        return index(l).through(head);
    }

    static Head head(Level l, BlockPos p, boolean end) {
        Role role = end ? Role.END : l.getBlockState(p).getBlock() instanceof Support s ? s.role : Role.PYLON;
        return new Head(p.getX() + .5, p.getY() + .25, p.getZ() + .5, role == Role.END && !end ? Role.STATION : role);
    }

    /** Looks at the whole line, and tells what is in the way. */
    LiftClearance.Report inspect(ServerLevel l, Ropeway w) {
        var report = LiftClearance.check(l, w, around(l, w.heads[0].x(), w.heads[0].z(), 3000));
        w.obstructed = !report.clear();
        return report;
    }

    /** A support is gone: without a wheel there is no lift, without a pylon the cable tightens. */
    static void broken(ServerLevel l, BlockPos p) {
        LiftNetwork r = of(l);
        Ropeway w = r.lifts.through(p);
        if (w == null) {
            return;
        }
        List<Head> left = new ArrayList<>(List.of(w.heads));
        int at = 0;
        while (!LiftIndex.same(w.heads[at], p)) {
            at++;
        }
        left.remove(at);
        boolean wheel = at == 0 || at == w.heads.length - 1;
        Head[] heads = left.toArray(new Head[0]);
        if (wheel || LiftBuilder.unfit(w.kind, heads) != null) {
            r.gone(l, w.id);
            if (w.kit) {
                LiftKit.takeDown(l, w.id, null);
            }
            return;
        }
        Ropeway n = w.copy(heads);
        n.fleet++;
        n.clock = w.clock.restart(l.getGameTime());
        n.build();
        r.inspect(l, n);
        r.regulate(l, n);
        r.changed(l, n);
    }

    /** Redstone on a wheel is the emergency stop. */
    boolean signal(ServerLevel l, Ropeway w) {
        for (Head h : w.heads) {
            BlockPos p = BlockPos.containing(h.x(), h.y(), h.z());
            if (h.station() && l.isLoaded(p) && l.hasNeighborSignal(p)) {
                return true;
            }
        }
        return false;
    }

    static void power(ServerLevel l, Ropeway w) {
        LiftNetwork r = of(l);
        boolean on = r.signal(l, w);
        if (on != w.powered) {
            w.powered = on;
            r.regulate(l, w);
            r.changed(l, w);
        }
    }

    // ---- Running -----------------------------------------------------------------------
    /** What should hold a lift right now. */
    private Halt reason(ServerLevel l, Ropeway w) {
        LiftService s = w.service;
        if (w.powered || s.stopped) {
            return Halt.EMERGENCY;
        }
        if (w.obstructed) {
            return Halt.OBSTACLE;
        }
        if (s.fault != LiftService.Fault.NONE) {
            return Halt.FAULT;
        }
        if (s.mode == Mode.MAINTENANCE) {
            return Halt.MAINTENANCE;
        }
        if (s.mode == Mode.CLOSED) {
            return Halt.CLOSED;
        }
        if (!s.hour(l.getOverworldClockTime())) {
            return Halt.HOURS;
        }
        if (Weather.thundering(l, w.heads[0].x(), w.heads[0].z()) && w.kind.family != LiftKind.Family.RAIL && w.kind.family != LiftKind.Family.BELT) {
            return Halt.STORM;
        }
        return s.wind > 0 && Weather.wind(l, w.heads[0].x(), w.track.maxY, w.heads[0].z()) > s.wind ? Halt.WIND : Halt.NONE;
    }

    /** Sets the pace that suits the situation; true when it changed. */
    boolean regulate(ServerLevel l, Ropeway w) {
        Halt why = reason(l, w);
        double rate = switch (why) {
            case NONE -> {
                boolean breeze = w.service.wind > 0 && Weather.wind(l, w.heads[0].x(), w.track.maxY, w.heads[0].z()) > w.service.wind * .75;
                yield w.service.mode == Mode.SLOWED || breeze ? .5 : 1;
            }
            case EMERGENCY, OBSTACLE -> 0;
            // The backup engine brings everybody home, slowly.
            case FAULT -> w.service.backup ? Math.max(.2, w.service.fault.crawl) : w.service.fault.crawl * .5;
            // Nobody is left hanging when a lift closes: it empties first.
            case WIND, STORM -> aboard(w) > 0 ? .4 : 0;
            default -> aboard(w) > 0 ? 1 : 0;
        };
        double wanted = w.speed * rate, before = w.clock.target();
        boolean told = w.halt != why;
        w.halt = why;
        w.pace(l.getGameTime(), wanted);
        return told || w.clock.target() != before;
    }

    int aboard(Ropeway w) {
        return riders.getOrDefault(w.id, 0);
    }

    static void tick(ServerLevel l) {
        long now = l.getGameTime();
        LiftNetwork r = of(l);
        if (now % 2 == 0) {
            for (LiftQueue.Line q : LiftQueue.lines()) {
                if (q.level().equals(l.dimension())) {
                    LiftGates.serve(l, q);
                }
            }
        }
        if (now % 20 != 0) {
            return;
        }
        LiftQueue.expire(now);
        if (now % 40 == 0) {
            r.adopt(l);
        }
        Map<BlockPos, Integer> count = new HashMap<>();
        for (LiftVehicle v : l.getEntities(Mountain.LIFT_VEHICLE, e -> e.isVehicle())) {
            count.merge(v.lift(), v.getPassengers().size(), Integer::sum);
        }
        r.riders = count;
        for (Ropeway w : new ArrayList<>(r.lifts.all())) {
            boolean change = w.settle(now);
            change |= r.watch(l, w);
            change |= r.seen(l, w) && LiftFaults.run(l, w);
            change |= r.regulate(l, w);
            if (change) {
                r.changed(l, w);
            }
        }
    }

    private boolean seen(ServerLevel l, Ropeway w) {
        for (ServerPlayer p : l.players()) {
            if (w.near(p.getX(), p.getZ(), 400)) {
                return true;
            }
        }
        return false;
    }

    /** The lifts of a resort run by themselves until something happens: wind, or the first fault. From then on they are kept here. */
    private void adopt(ServerLevel l) {
        if (l.dimension() != Mountain.WORLD) {
            return;
        }
        Set<BlockPos> met = new HashSet<>();
        for (ServerPlayer p : l.players()) {
            for (Ropeway w : around(l, p.getX(), p.getZ(), 400)) {
                if (w.resort && lifts.get(w.id) == null && met.add(w.id)) {
                    boolean breaks = Settings.server.breakdowns && l.getRandom().nextDouble() < LiftFaults.chance(.2) * 2;
                    if (reason(l, w) != Halt.NONE || breaks) {
                        change(l, w, n -> {
                            if (breaks) {
                                n.service.fault = LiftFaults.pick(n, Weather.at(l, n.heads[0].x(), n.heads[0].z()).sky(), l.getRandom());
                                LiftFaults.tell(l, n, T.pack("%s: %s", n.name, n.service.fault.label));
                            }
                        });
                    }
                }
            }
        }
    }

    /** Walks along the line, a stretch a second, where somebody is around to see it. */
    private boolean watch(ServerLevel l, Ropeway w) {
        boolean seen = false;
        for (ServerPlayer p : l.players()) {
            seen |= w.near(p.getX(), p.getZ(), 64);
        }
        if (!seen) {
            return false;
        }
        double at = cursor.getOrDefault(w.id, 0.0);
        if (w.obstructed) {
            boolean still = !LiftClearance.check(l, w, around(l, w.heads[0].x(), w.heads[0].z(), 3000)).clear();
            w.obstructed = still;
            return !still;
        }
        List<BlockPos> found = new ArrayList<>();
        LiftClearance.sweep(l, w, at, Math.min(w.track.length, at + WATCH), found);
        cursor.put(w.id, at + WATCH >= w.track.length ? 0 : at + WATCH);
        if (found.isEmpty()) {
            return false;
        }
        w.obstructed = true;
        BlockPos p = found.get(0);
        for (ServerPlayer s : l.players()) {
            if (w.near(s.getX(), s.getZ(), 64)) {
                Mountain.info(s, T.pack("%s stops: something is in the way at %s", w.name, p.getX() + " " + p.getY() + " " + p.getZ()));
            }
        }
        return true;
    }

    // ---- Settings ----------------------------------------------------------------------
    static boolean mayRun(ServerPlayer p, Ropeway w) {
        return p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || p.mayBuild() && (w.resort ? p.isCreative() : w.service.allows(p.getUUID()));
    }

    static void configure(ServerPlayer p, CompoundTag t) {
        ServerLevel l = p.level();
        int[] i = Tags.ints(t, "Id");
        Ropeway w = i.length < 3 ? null : find(l, new BlockPos(i[0], i[1], i[2]));
        if (w == null) {
            return;
        }
        boolean close = false;
        for (Head h : w.heads) {
            close |= Math.hypot(p.getX() - h.x(), p.getZ() - h.z()) < (h.station() ? ControlDesk.REACH : 12);
        }
        if (!close) {
            return;
        }
        if (!mayRun(p, w)) {
            Mountain.info(p,
                w.service.ownerName.isEmpty() ? "You may not run this lift" : T.pack("This lift belongs to %s", w.service.ownerName));
            send(p);
            return;
        }
        String no = change(l, w, n -> read(n, t));
        if (no != null) {
            Mountain.info(p, no);
            // The panel shows what was asked: put the truth back on it.
            var b = Wire.sheet();
            b.writeNbt(w.save());
            Wire.send(p, ONE, b);
        }
    }

    /** Settings sent by a panel; what a player may not decide is left alone. */
    static void read(Ropeway n, CompoundTag t) {
        if (!n.kit) {
            n.kind = LiftKind.of(t.getStringOr("Car", ""));
            n.seats = t.getIntOr("Seats", 0);
        }
        n.color = Math.floorMod(t.getIntOr("Color", 0), 16);
        n.doors = Math.floorMod(t.getIntOr("Doors", 0), Ropeway.DOORS.length);
        n.cover = t.getBooleanOr("Cover", false);
        n.gap = t.getDoubleOr("Gap", 0);
        n.speed = t.getDoubleOr("Speed", 0);
        String name = t.getStringOr("Typed", "").strip();
        if (!name.isEmpty()) {
            n.name = T.raw(name.substring(0, Math.min(40, name.length())));
        }
        LiftService asked = LiftService.load(t.getCompoundOrEmpty("Service")), s = n.service;
        s.mode = asked.mode;
        s.opens = asked.opens;
        s.closes = asked.closes;
        s.wind = Math.max(0, Math.min(150, asked.wind));
        s.flow = asked.flow;
        s.backup = asked.backup;
        s.passes = asked.passes;
        s.last = asked.last < n.heads.length - 1 && asked.last > 0 && n.heads[asked.last].station() ? asked.last : 0;
    }

    /** Applies a change without moving or losing anybody; returns why it is refused, or null. */
    static String change(ServerLevel l, Ropeway w, Consumer<Ropeway> edit) {
        LiftNetwork r = of(l);
        long now = l.getGameTime();
        Ropeway n = w.copy(w.heads);
        edit.accept(n);
        if (Double.isNaN(n.gap) || Double.isNaN(n.speed)) {
            return "This setting makes no sense";
        }
        n.build();
        if (!n.sameFleet(w)) {
            String no = LiftBuilder.unfit(n.kind, n.heads);
            if (no != null) {
                return no;
            }
            if (w.former != null) {
                return "The fleet is still being changed: wait until the old vehicles are in";
            }
            if (!(n.kind.loop() && w.kind.loop()) && r.aboard(w) > 0) {
                return "Close the lift first: there are riders on it";
            }
            n.replace(w, now);
            r.inspect(l, n);
        } else {
            n.adopt(w);
        }
        r.regulate(l, n);
        r.changed(l, n);
        return null;
    }

    static void stop() {
        LiftQueue.clear();
        LiftRiders.FALLING.clear();
        LiftFaults.clear();
        ControlRoom.clear();
    }
}
