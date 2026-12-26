package fr.mountain;

import net.minecraft.server.permissions.Permissions;
import fr.mountain.LiftService.Fault;
import fr.mountain.LiftService.Halt;
import fr.mountain.LiftService.Mode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Everything about a resort at one glance, for the control room and for the telephone; and the orders given from there. */
final class ControlRoom {
    static final Identifier ASK = Mountain.id("resort_ask"), TELL = Mountain.id("resort_tell"), ORDER = Mountain.id("resort_order");
    /** Metres around the player that count as one resort outside the generated ones. */
    static final int AROUND = 1600;
    /** Times of the last boardings of every lift. */
    private static final Map<BlockPos, Deque<Long>> BOARDED = new HashMap<>();

    enum Order { OPEN, SLOW, CLOSE, MAINTENANCE, STOP, REPAIR, OPEN_ALL, CLOSE_ALL, RUN, STAFF, SHARE, HELP }

    private ControlRoom() {
    }

    // ---- Measures ------------------------------------------------------------------------
    static void boarded(Ropeway w, long now) {
        Deque<Long> d = BOARDED.computeIfAbsent(w.id, k -> new ArrayDeque<>());
        d.add(now);
        while (d.size() > 4000 || !d.isEmpty() && now - d.peek() > 72000) {
            d.poll();
        }
    }

    /** People an hour over the last ten minutes. */
    static int flow(Ropeway w, long now) {
        Deque<Long> d = BOARDED.get(w.id);
        return d == null ? 0 : (int) d.stream().filter(t -> now - t <= 12000).count() * 6;
    }

    /** Kilowatts drawn by the motor: the cable to drag along, the vehicles on it, the riders to lift. */
    static double power(Ropeway w, int riders, double rate) {
        double v = w.speed * 20 * rate, kilometres = w.track.length / 1000;
        double drag = (w.kind.family == LiftKind.Family.RAIL ? 26 : 9) * kilometres * v;
        double load = riders * 80 * Units.G * v * w.drop() / Math.max(1, w.track.top) / 1000;
        return rate <= 0 ? .5 : 6 + drag + load / .85;
    }

    static double wait(Ropeway w, int queue) {
        return queue * 60.0 / Math.max(1, w.hourly() * w.service.flow / 100.0);
    }

    // ---- Runs ----------------------------------------------------------------------------
    private static String run(Resort d, Resort.Path p) {
        return "closed_" + d.cx + "_" + d.cz + "_" + p.index;
    }

    static boolean closed(ServerLevel l, Resort d, Resort.Path p) {
        if (Records.of(l).best.getOrDefault(run(d, p), 0) == 1) {
            return true;
        }
        // The patrol keeps the steepest runs shut when the slopes may let go.
        return p.type == Resort.Type.RUN && p.color == 3 && Settings.server.avalanches && Weather.avalanche(l, new BlockPos(d.cx, d.yp, d.cz)) >= 4;
    }

    // ---- The picture ---------------------------------------------------------------------
    static List<Ropeway> lifts(ServerLevel l, Resort d, double x, double z) {
        List<Ropeway> all = d == null ? LiftNetwork.around(l, x, z, AROUND) : LiftNetwork.around(l, d.cx, d.cz, d.radius + 250);
        if (d != null) {
            all.removeIf(w -> Lattice.at(Terrain.seed, w.id.getX(), w.id.getZ()) != d);
        }
        return all;
    }

    private static Resort resort(ServerLevel l, ServerPlayer p) {
        return l.dimension() == Mountain.WORLD && Terrain.seed != 0 ? Plan.subject(Terrain.seed, p.getBlockX(), p.getBlockZ()) : null;
    }

    static CompoundTag picture(ServerPlayer p) {
        ServerLevel l = p.level();
        long now = l.getGameTime();
        Resort d = resort(l, p);
        CompoundTag t = new CompoundTag();
        t.putString("Name", d == null ? "" : d.name);
        t.putLong("Day", l.getOverworldClockTime());
        LiftNetwork net = LiftNetwork.of(l);
        ListTag lifts = new ListTag();
        double energy = 0;
        for (Ropeway w : lifts(l, d, p.getX(), p.getZ())) {
            CompoundTag c = new CompoundTag();
            c.putIntArray("Id", new int[]{w.id.getX(), w.id.getY(), w.id.getZ()});
            c.putString("Name", w.name);
            c.putString("Kind", w.kind.label);
            c.putInt("Seats", w.seats);
            c.putString("State", w.halt == Halt.NONE ? w.service.mode.label : w.halt == Halt.FAULT ? w.service.fault.label : w.halt.label);
            c.putInt("Light", w.halt != Halt.NONE ? 2 : w.service.mode == Mode.SLOWED ? 1 : 0);
            int queue = LiftQueue.length(l.dimension(), w.id), aboard = net.aboard(w);
            double rate = w.clock.target() / Math.max(1e-6, w.speed / w.kind.speed);
            double kw = power(w, aboard, Math.max(0, Math.min(1, rate)));
            energy += kw;
            c.putInt("Queue", queue);
            c.putInt("Aboard", aboard);
            c.putInt("Wait", (int) Math.ceil(wait(w, queue)));
            c.putInt("Flow", flow(w, now));
            c.putInt("Offered", w.hourly() * w.service.flow / 100);
            c.putInt("Wind", (int) Math.round(Weather.wind(l, w.heads[0].x(), w.track.maxY, w.heads[0].z())));
            c.putInt("Limit", w.service.wind);
            c.putInt("Power", (int) Math.round(kw));
            c.putInt("Wear", (int) Math.round(w.service.wear * 100));
            c.putInt("Opens", w.service.opens);
            c.putInt("Closes", w.service.closes);
            c.putLong("Carried", w.service.carried);
            c.putBoolean("Mine", LiftNetwork.mayRun(p, w));
            c.putBoolean("Repair", w.service.fault != Fault.NONE || LiftFaults.due(w));
            c.putString("Owner", w.service.ownerName);
            var a = w.heads[0];
            var b = w.heads[w.heads.length - 1];
            c.putIntArray("From", new int[]{(int) a.x(), (int) a.y(), (int) a.z()});
            c.putIntArray("To", new int[]{(int) b.x(), (int) b.y(), (int) b.z()});
            ListTag staff = new ListTag();
            w.service.staff.forEach(u -> staff.add(StringTag.valueOf(name(l, u))));
            c.put("Staff", staff);
            lifts.add(c);
        }
        t.put("Lifts", lifts);
        t.putInt("Power", (int) Math.round(energy));
        t.put("Runs", runs(l, d));
        ListTag sky = new ListTag();
        Weather.bulletin(l, p.blockPosition()).forEach(s -> sky.add(StringTag.valueOf(s)));
        t.put("Weather", sky);
        t.put("Stats", Stats.all(p));
        t.putBoolean("Shared", shares(p));
        t.putBoolean("Boss", p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || p.isCreative());
        ListTag friends = new ListTag();
        for (ServerPlayer o : l.players()) {
            if (o != p && !o.isSpectator() && shares(o)) {
                CompoundTag c = new CompoundTag();
                c.putString("Name", o.getScoreboardName());
                c.putIntArray("At", new int[]{o.getBlockX(), o.getBlockY(), o.getBlockZ()});
                c.putString("On", o.getVehicle() instanceof Ride r ? "item.mountain." + r.gear() : o.getVehicle() instanceof LiftVehicle v && v.line() != null ? v.line().name : "");
                friends.add(c);
            }
        }
        t.put("Friends", friends);
        return t;
    }

    private static ListTag runs(ServerLevel l, Resort d) {
        ListTag runs = new ListTag();
        if (d == null) {
            return runs;
        }
        double hour = Weather.hour(l);
        List<Resort.Path> order = new ArrayList<>(d.ready().paths);
        // The marked runs first, by number, then the courses and the trails.
        order.sort(java.util.Comparator.comparingInt((Resort.Path q) -> q.type == Resort.Type.RUN && q.number > 0 ? q.number : 1000 + q.type.ordinal()));
        for (Resort.Path q : order) {
            if (q.type == Resort.Type.TOW || q.type.water() || q.type == Resort.Type.TRAIL && q.number >= 9) {
                continue;
            }
            CompoundTag c = new CompoundTag();
            int n = q.x.length;
            c.putInt("Index", q.index);
            c.putString("Name", q.name);
            c.putInt("Number", q.number);
            c.putInt("Color", q.type == Resort.Type.RUN ? Math.floorMod(q.color, 4) : -1);
            c.putInt("Length", (int) q.length());
            c.putInt("Drop", (int) (q.y[0] - q.y[n - 1]));
            c.putBoolean("Closed", closed(l, d, q));
            c.putIntArray("From", new int[]{(int) q.x[0], (int) q.y[0], (int) q.z[0]});
            if (q.type != Resort.Type.TRAIL) {
                double[] a = q.point(q.length() * .5), b = q.point(q.length() * .5 + 20);
                double fall = (b[1] - a[1]) / 20;
                var snow = Snow.at(l, a[0], a[1], a[2], true, a[3] * fall, a[4] * fall);
                c.putString("Snow", snow.label);
                c.putInt("Crowd", (int) Math.round(Math.min(100, Snow.crowd(l, (int) a[0], (int) a[2], hour) + SnowCover.of(l).wear(l, (int) a[0], (int) a[2]))));
            }
            runs.add(c);
        }
        return runs;
    }

    private static String name(ServerLevel l, java.util.UUID u) {
        var cache = l.getServer().services().nameToIdCache();
        return cache == null ? "?" : cache.get(u).map(g -> g.name()).orElse("?");
    }

    static boolean shares(ServerPlayer p) {
        return Records.of(p.level()).best.getOrDefault(p.getUUID() + "_hidden", 0) == 0;
    }

    static void tell(ServerPlayer p) {
        var b = Wire.sheet();
        b.writeNbt(picture(p));
        Wire.send(p, TELL, b);
    }

    // ---- Orders --------------------------------------------------------------------------
    static void order(ServerPlayer p, CompoundTag t) {
        ServerLevel l = p.level();
        Order o = LiftService.named(Order.values(), t.getStringOr("Order", ""), null);
        if (o == null) {
            return;
        }
        if (o == Order.HELP) {
            Rescue.call(p);
            return;
        }
        if (o == Order.SHARE) {
            Records.of(l).best.put(p.getUUID() + "_hidden", shares(p) ? 1 : 0);
            Records.of(l).setDirty();
            tell(p);
            return;
        }
        // Orders are given from a control desk, not from the telephone.
        int[] at = Tags.ints(t, "Desk");
        BlockPos desk = at.length < 3 ? null : new BlockPos(at[0], at[1], at[2]);
        if (desk == null || desk.distToCenterSqr(p.position()) > 144 || !(l.getBlockState(desk).getBlock() instanceof ControlDesk)) {
            return;
        }
        Resort d = resort(l, p);
        if (o == Order.RUN) {
            if (d == null || !p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) && !p.isCreative()) {
                Mountain.info(p, "Only the piste patrol may do this");
                return;
            }
            for (Resort.Path q : d.ready().paths) {
                if (q.index == t.getIntOr("Run", 0)) {
                    Records.of(l).best.merge(run(d, q), 1, (a, b) -> 1 - a);
                    Records.of(l).setDirty();
                }
            }
            tell(p);
            return;
        }
        int[] id = Tags.ints(t, "Id");
        int done = 0;
        for (Ropeway w : new ArrayList<>(lifts(l, d, p.getX(), p.getZ()))) {
            boolean all = o == Order.OPEN_ALL || o == Order.CLOSE_ALL;
            if (!all && (id.length < 3 || !w.id.equals(new BlockPos(id[0], id[1], id[2]))) || !LiftNetwork.mayRun(p, w)) {
                continue;
            }
            String no = LiftNetwork.change(l, w, n -> apply(l, n, o, t.getStringOr("Who", "")));
            if (no != null) {
                Mountain.info(p, no);
            }
            done++;
        }
        if (done == 0) {
            Mountain.info(p, "You may not run this lift");
        }
        tell(p);
    }

    private static void apply(ServerLevel l, Ropeway n, Order o, String who) {
        LiftService s = n.service;
        switch (o) {
            case OPEN, OPEN_ALL -> {
                s.mode = Mode.OPEN;
                s.stopped = false;
            }
            case SLOW -> s.mode = Mode.SLOWED;
            case CLOSE, CLOSE_ALL -> s.mode = Mode.CLOSED;
            case MAINTENANCE -> s.mode = Mode.MAINTENANCE;
            case STOP -> s.stopped = !s.stopped;
            case STAFF -> {
                ServerPlayer h = l.getServer().getPlayerList().getPlayerByName(who);
                if (h != null && !s.staff.remove(h.getUUID())) {
                    s.staff.add(h.getUUID());
                }
            }
            case REPAIR -> {
                s.fault = Fault.NONE;
                s.wear = 0;
            }
            default -> {
            }
        }
    }

    static void clear() {
        BOARDED.clear();
    }
}
