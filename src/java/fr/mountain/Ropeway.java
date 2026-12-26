package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import fr.mountain.LiftTrack.Head;
import fr.mountain.LiftTrack.Role;
import fr.mountain.LiftTrack.Spot;
import fr.mountain.LiftTrack.Stop;

/**
 * A lift: its supports, its track and the fleet travelling on it. Where a vehicle is depends only on the game
 * clock, so that both sides agree without a single packet and hundreds of chairs cost nothing; a real entity
 * exists only under somebody who rides.
 */
public final class Ropeway {
    /** Which side of a cabin opens, seen by somebody looking the way it goes. */
    static final String[] DOORS = {"Right", "Left", "Both sides", "Front"};
    private static final int FORMAT = 2, GROUPS = 2;
    /** From the middle of a mast to the nearest side of a vehicle. */
    private static final double ROOM = 3;

    /** A place in a vehicle, in its own frame: to the right, up, forward. */
    record Seat(double right, double up, double forward, boolean backwards) {
    }

    final BlockPos id;
    final boolean resort;
    final Head[] heads;
    LiftKind kind = LiftKind.CHAIR;
    int seats = 4, color, doors;
    double gap = 26;
    /** Bubble on the chairs, gallery over a carpet, second track of a funicular, a single cabin on a cable car. */
    boolean cover;
    /** Cruising speed in blocks per tick. */
    double speed = LiftKind.CHAIR.speed;
    String name = "";
    LiftService service = new LiftService();
    LiftService.Halt halt = LiftService.Halt.NONE;
    boolean powered, obstructed;
    /** Built at once from a kit: its stations suit these vehicles alone, and it can be taken down in one go. */
    boolean kit;
    LiftClock clock = new LiftClock();
    /** Number of the fleet: riders keep to the one they boarded while the next one leaves the garage. */
    int fleet;
    /** Goes up with every change sent to the clients. */
    int version;
    /** The fleet being withdrawn, and what its clock read when that began. */
    Ropeway former;
    private double withdrawn;

    // Derived once.
    LiftTrack track;
    int count, group = 1;
    double gauge, zone;
    private double spread;

    Ropeway(BlockPos id, Head[] heads, boolean resort) {
        this.id = id;
        this.heads = heads;
        this.resort = resort;
    }

    // ---- Dimensions ----------------------------------------------------------------------
    /** Vehicle i of a chondola is a cabin once in four. */
    boolean cabin(int i) {
        return kind == LiftKind.MIXED ? i % 4 == 3 : kind.family == LiftKind.Family.CABIN;
    }

    double width() {
        return kind == LiftKind.MIXED ? Math.max(width(0), width(3)) : width(0);
    }

    double width(int i) {
        return switch (kind.family) {
            case TOW -> .7 * seats;
            case BELT -> 1;
            case CHAIR -> .52 * seats + .25;
            case CABIN -> {
                if (!cabin(i)) {
                    yield .52 * seats + .25;
                }
                yield seats <= 6 ? 1.9 : seats <= 8 ? 2.2 : seats <= 10 ? 2.5 : seats <= 20 ? 2.7 : seats <= 40 ? 3.1 : seats <= 80 ? 3.9 : seats <= 120 ? 4.6 : 5.4;
            }
            case RAIL -> kind == LiftKind.INCLINED_LIFT ? 2.2 : 2.8;
        };
    }

    double depth() {
        return kind == LiftKind.MIXED ? depth(3) : depth(0);
    }

    double depth(int i) {
        return switch (kind.family) {
            case TOW, BELT, CHAIR -> 1;
            case CABIN -> {
                if (!cabin(i)) {
                    yield 1;
                }
                if (kind == LiftKind.CABLE_CAR) {
                    yield Math.max(3.4, Math.ceil(seats / (double) decks() / Math.floor((width(i) - .5) / .62)) * .72 + .8);
                }
                yield seats <= 4 ? 1.7 : seats <= 8 ? 2.2 : seats <= 10 ? 2.6 : seats <= 20 ? 3.5 : 4.6;
            }
            case RAIL -> Math.max(3, Math.ceil(seats / 4.0) * .72 + 1.6);
        };
    }

    int decks() {
        return kind == LiftKind.CABLE_CAR && seats > 60 ? 2 : 1;
    }

    /** Height of the cable above the floor of a vehicle. */
    double hang() {
        return switch (kind.family) {
            case TOW -> 3.2;
            case BELT, RAIL -> kind.family == LiftKind.Family.BELT ? -.05 : -.45;
            case CHAIR -> 3.1;
            // Whole blocks from one kind to the next: every wheel then sits at the same place in its block.
            case CABIN -> kind == LiftKind.CABLE_CAR ? decks() == 2 ? 7.1 : 5.1 : kind.rope == LiftKind.Rope.MONO ? 3.1 : 4.1;
        };
    }

    /** Distance between two vehicles at which they still fit one behind the other in the stations. */
    double leastGap() {
        double slow = switch (kind.motion) {
            case FIXED, ONE_WAY -> kind.speed;
            default -> kind.family == LiftKind.Family.CHAIR ? LiftTrack.SLOW_CHAIR : kind.family == LiftKind.Family.TOW ? .14 : LiftTrack.SLOW_CABIN;
        };
        double least = Math.ceil((depth() + .6) / slow * kind.speed);
        return kind.family == LiftKind.Family.BELT ? 1.5 : Math.max(kind.family == LiftKind.Family.TOW ? 5 : 8, least);
    }

    Ropeway build() {
        seats = kind.fit(seats);
        speed = Math.max(kind.speed * .4, Math.min(kind.limit, speed));
        double half = width() / 2;
        gauge = switch (kind.family) {
            case TOW -> 2.4;
            case BELT -> 0;
            case RAIL -> half + .5;
            // Two blocks and a half of air between a mast and the side of the vehicles.
            default -> half + ROOM;
        };
        double shortest = 1e9;
        for (int i = 1; i < heads.length; i++) {
            // Between two stations the level part is shared; towards a pylon most of the way may stay level.
            double share = heads[i].station() && heads[i - 1].station() ? .4 : .64;
            shortest = Math.min(shortest, share * Math.hypot(heads[i].x() - heads[i - 1].x(), heads[i].z() - heads[i - 1].z()));
        }
        zone = Math.min(kind.usualZone(), shortest);
        track = new LiftTrack(kind, heads, gauge, zone, cover);
        group = 1;
        switch (kind.motion) {
            case JIG_BACK -> count = kind == LiftKind.CABLE_CAR && cover ? 1 : 2;
            case SHUTTLE -> count = 1;
            case PULSED -> {
                gap = Math.max(80, Math.min(320, gap));
                group = (int) Math.round(640 / gap);
                spread = (depth() + .8) / LiftTrack.SLOW_CABIN;
                group = Math.max(1, Math.min(group, (int) (track.period / GROUPS / spread / 2)));
                count = GROUPS * group;
            }
            default -> {
                gap = Math.max(leastGap(), Math.min(200, gap));
                count = Math.max(1, (int) Math.floor(track.period * kind.speed / gap));
            }
        }
        return this;
    }

    // ---- Moving --------------------------------------------------------------------------
    /** Time after which every vehicle is back where it was. */
    double period() {
        return kind.motion == LiftKind.Motion.JIG_BACK || kind.motion == LiftKind.Motion.SHUTTLE ? 2 * climb() + 2 * (halts() - 1) * LiftTrack.DWELL : track.period;
    }

    private double climb() {
        return track.time(track.top);
    }

    private int halts() {
        int n = 0;
        for (Stop s : track.stops) {
            n += s.up() ? 1 : 0;
        }
        return Math.max(2, n);
    }

    private double offset(int i) {
        return kind.motion == LiftKind.Motion.PULSED ? (i / group) * track.period / GROUPS + (i % group) * spread : i * track.period / count;
    }

    /** Distance of vehicle i along the track. */
    double distance(int i, double now) {
        double c = clock.at(now);
        if (kind.motion != LiftKind.Motion.JIG_BACK && kind.motion != LiftKind.Motion.SHUTTLE) {
            return track.distance(LiftTrack.mod(c + offset(i), track.period));
        }
        double d = halfway(LiftTrack.mod(c, period()));
        // The second car goes down its own track while the first one climbs.
        return i == 0 ? d : track.back + d / track.top * (track.length - track.back);
    }

    /** From station to station and back, with a halt at each of them. */
    private double halfway(double c) {
        double half = period() / 2;
        boolean back = c >= half;
        c -= back ? half : 0;
        List<Double> at = new ArrayList<>();
        for (Stop s : track.stops) {
            if (s.up()) {
                at.add(s.distance());
            }
        }
        for (int k = 0; k + 1 < at.size(); k++) {
            int from = back ? at.size() - 1 - k : k, to = back ? from - 1 : from + 1;
            if (c < LiftTrack.DWELL) {
                return at.get(from);
            }
            c -= LiftTrack.DWELL;
            double a = track.time(at.get(from)), b = track.time(at.get(to)), leg = Math.abs(b - a);
            if (c < leg) {
                return track.distance(a + Math.signum(b - a) * c);
            }
            c -= leg;
        }
        return at.get(back ? 0 : at.size() - 1);
    }

    /** Where the floor of vehicle i is. */
    Spot at(int i, double now) {
        return floor(i, distance(i, now));
    }

    Spot floor(int i, double q) {
        Spot s = track.at(q);
        boolean turned = i == 1 && kind.motion == LiftKind.Motion.JIG_BACK;
        return new Spot(s.x(), s.y() - hang(), s.z(), s.yaw() + (turned ? 180 : 0), turned ? -s.slope() : s.slope(), q);
    }

    /** Has this vehicle left the garage yet? */
    boolean shown(int i, double now) {
        if (former == null || !kind.loop()) {
            return true;
        }
        return clock.at(now) + offset(i) >= track.period - 1e-6 || i == 0;
    }

    /** Is this vehicle of a withdrawn fleet still on the line? */
    private boolean left(int i, double now, double since) {
        return LiftTrack.mod(since + offset(i), track.period) + clock.at(now) - since < track.period;
    }

    boolean travels(int i, double now) {
        return i >= 0 && i < count && shown(i, now);
    }

    /** Vehicles of the former fleet still on their way to the garage. */
    boolean formerTravels(int i, double now) {
        return former != null && i >= 0 && i < former.count && former.left(i, now, withdrawn);
    }

    /** The line a rider belongs to, or null once that fleet is gone. */
    Ropeway carrying(int number) {
        return number == fleet ? this : former != null && former.fleet == number ? former : null;
    }

    /** Forget the old fleet once its last vehicle is in the garage. */
    boolean settle(double now) {
        if (former == null || former.clock.at(now) - withdrawn < former.track.period) {
            return false;
        }
        former = null;
        return true;
    }

    /** The next fleet follows the present one out of the garage. */
    void replace(Ropeway old, long now) {
        fleet = old.fleet + 1;
        clock = old.clock.restart(now);
        if (kind.loop() && old.kind.loop()) {
            former = old;
            withdrawn = old.clock.at(now);
        }
    }

    /** Other settings, same vehicles: the fleet being withdrawn goes on its way. */
    void adopt(Ropeway old) {
        former = old.former;
        withdrawn = old.withdrawn;
    }

    boolean sameFleet(Ropeway o) {
        return kind == o.kind && seats == o.seats && color == o.color && doors == o.doors && cover == o.cover && Math.abs(gap - o.gap) < 1e-6;
    }

    /** Pace the clocks of both fleets; stopping takes a moment, an emergency stop much less. */
    void pace(long now, double wanted) {
        double rate = wanted / kind.speed;
        if (Math.abs(rate - clock.target()) < 1e-6) {
            return;
        }
        int ramp = halt == LiftService.Halt.EMERGENCY ? 14 : 60;
        clock.pace(now, rate, ramp);
        if (former != null) {
            former.clock.pace(now, wanted / former.kind.speed, ramp);
        }
    }

    boolean moving(double now) {
        return clock.rate(now) > .02;
    }

    // ---- Stations ------------------------------------------------------------------------
    /** Length of track, on either side of the middle of a station, along which one gets on and off. */
    double reach() {
        return switch (kind.motion) {
            case JIG_BACK, SHUTTLE -> 1.2;
            case FIXED -> Math.min(zone, 3.5);
            case ONE_WAY -> 1.5;
            default -> Math.max(3, zone - 5);
        };
    }

    /** The station where a vehicle at this distance can be boarded, or null. */
    Stop boarding(double q) {
        for (Stop s : track.stops) {
            double d = q - s.distance();
            boolean last = kind.motion == LiftKind.Motion.ONE_WAY && s.head() == heads.length - 1;
            if (!last && d >= (stopping() ? -reach() : 0) && d <= reach()) {
                return s;
            }
        }
        return null;
    }

    /** The station a vehicle at this distance is about to reach, close enough to get off. */
    Stop alighting(double q) {
        for (Stop s : track.stops) {
            double d = s.distance() - q;
            if (d >= (stopping() ? -reach() : 0) && d <= reach()) {
                return s;
            }
        }
        return null;
    }

    private boolean stopping() {
        return kind.motion == LiftKind.Motion.JIG_BACK || kind.motion == LiftKind.Motion.SHUTTLE;
    }

    /** Doors and bars: 1 wide open in the stations, 0 on the way. */
    double open(double q) {
        double away = stopping() ? 1e9 : track.clear(q);
        for (Stop s : track.stops) {
            away = Math.min(away, Math.abs(s.distance() - q));
        }
        return Math.max(0, Math.min(1, stopping() ? (1.4 - away) / 1.2 : (reach() + 3 - away) / 2.5));
    }

    /** Vehicles whose distance lies within reach of a point of the track, without looking at the others. */
    List<Integer> around(double q, double reach, double now) {
        List<Integer> out = new ArrayList<>();
        if (stopping() || kind.motion == LiftKind.Motion.PULSED) {
            for (int i = 0; i < count; i++) {
                double d = Math.abs(distance(i, now) - q);
                if (Math.min(d, stopping() ? d : track.length - d) <= reach) {
                    out.add(i);
                }
            }
            return out;
        }
        double step = track.period / count, c = clock.at(now);
        double a = q - reach < 0 ? track.time(track.length + q - reach) - track.period : track.time(q - reach);
        double b = q + reach > track.length ? track.period + track.time(q + reach - track.length) : track.time(q + reach);
        int k = (int) Math.ceil((a - c) / step), last = (int) Math.floor((b - c) / step);
        for (int n = 0; k <= last && n < count; k++, n++) {
            out.add(Math.floorMod(k, count));
        }
        return out;
    }

    boolean near(double px, double pz, double margin) {
        return track.near(px, pz, margin);
    }

    // ---- Places --------------------------------------------------------------------------
    int places() {
        return seats;
    }

    Seat seat(int i, int k) {
        double w = width(i), d = depth(i);
        switch (kind.family) {
            case TOW:
                return new Seat(seats == 1 ? 0 : k * .7 - .35, 0, 0, false);
            case BELT:
                return new Seat(0, 0, 0, false);
            case CHAIR:
                return new Seat(-(seats - 1) * .26 + k * .52, -.18, -.05, false);
            case RAIL:
                return grid(k, seats, w - .9, d - 1.4, .1);
            default:
                if (!cabin(i)) {
                    return new Seat(-(seats - 1) * .26 + k * .52, -.18, -.05, false);
                }
                if (seats <= 10) {
                    int row = seats / 2;
                    double f = row == 1 ? 0 : (k % row) / (double) (row - 1) - .5;
                    return new Seat(f * (w - .75), -.17, k < row ? d / 2 - .42 : -d / 2 + .42, k < row);
                }
                int decks = decks(), first = (seats + decks - 1) / decks;
                // Both decks fill together, each on a grid of its own.
                int deck = decks == 1 ? 0 : k < 2 * (seats - first) ? k % 2 : 0, at = decks == 1 ? k : k < 2 * (seats - first) ? k / 2 : k - (seats - first);
                return grid(at, deck == 0 ? first : seats - first, w - .8, d - .8, deck == 0 ? .1 : 2.62);
        }
    }

    /** Rows and columns in proportion to the floor, so that nobody stands where somebody else does. */
    private static Seat grid(int k, int n, double w, double d, double up) {
        int across = Math.max(1, (int) Math.round(Math.sqrt(n * w / d))), along = (int) Math.ceil(n / (double) across);
        double right = across == 1 ? 0 : (k % across / (double) (across - 1) - .5) * w;
        double forward = along == 1 ? 0 : (k / across / (double) (along - 1) - .5) * d;
        return new Seat(right, up, forward, false);
    }

    boolean standing(int i) {
        return kind.family == LiftKind.Family.TOW || kind.family == LiftKind.Family.BELT || kind.family == LiftKind.Family.RAIL || cabin(i) && seats > 10;
    }

    /** People an hour in one direction, all seats taken. */
    int hourly() {
        double each = switch (kind.motion) {
            case JIG_BACK -> 2 * seats;
            case SHUTTLE -> seats;
            default -> count * seats;
        };
        return (int) (each * 72000 / period() * clock.target() * service.flow / 100);
    }

    /** Ticks from the lower station to the upper one at the present cruising speed. */
    double ride() {
        return climb() / Math.max(.1, speed / kind.speed);
    }

    double drop() {
        return Math.abs(heads[heads.length - 1].y() - heads[0].y());
    }

    /** May one get on here? Not above the last station served, nor where the vehicles come down empty. */
    boolean serves(Stop s) {
        return service.last == 0 || s.head() < service.last || s.head() == service.last && !s.up();
    }

    int stations() {
        int n = 0;
        for (Head h : heads) {
            n += h.station() ? 1 : 0;
        }
        return n;
    }

    // ---- Saving --------------------------------------------------------------------------
    CompoundTag save() {
        CompoundTag n = new CompoundTag();
        ListTag l = new ListTag();
        int[] roles = new int[heads.length];
        for (int i = 0; i < heads.length; i++) {
            l.add(DoubleTag.valueOf(heads[i].x()));
            l.add(DoubleTag.valueOf(heads[i].y()));
            l.add(DoubleTag.valueOf(heads[i].z()));
            roles[i] = heads[i].role().ordinal();
        }
        n.putInt("Format", FORMAT);
        n.putBoolean("Resort", resort);
        n.put("Heads", l);
        n.putIntArray("Roles", roles);
        n.putIntArray("Id", new int[]{id.getX(), id.getY(), id.getZ()});
        n.putString("Car", kind.name());
        n.putInt("Seats", seats);
        n.putInt("Color", color);
        n.putInt("Doors", doors);
        n.putBoolean("Cover", cover);
        n.putDouble("Speed", speed);
        n.putDouble("Gap", gap);
        n.putString("Name", name);
        n.putBoolean("Powered", powered);
        n.putBoolean("Kit", kit);
        n.putBoolean("Obstructed", obstructed);
        n.putString("Halt", halt.name());
        n.put("Clock", clock.save());
        n.put("Service", service.save());
        n.putInt("Fleet", fleet);
        n.putInt("Version", version);
        if (former != null) {
            n.put("Former", former.save());
            n.putDouble("Withdrawn", withdrawn);
        }
        return n;
    }

    static Ropeway load(CompoundTag n) {
        ListTag l = n.getListOrEmpty("Heads");
        int[] i = Tags.ints(n, "Id"), roles = Tags.ints(n, "Roles");
        if (l.size() < 6 || l.size() % 3 != 0 || i.length < 3) {
            return null;
        }
        Head[] h = new Head[l.size() / 3];
        for (int k = 0; k < h.length; k++) {
            boolean end = k == 0 || k == h.length - 1;
            Role role = end ? Role.END : k < roles.length ? Role.values()[Math.floorMod(roles[k], Role.values().length)] : Role.PYLON;
            h[k] = new Head(l.getDoubleOr(k * 3, 0), l.getDoubleOr(k * 3 + 1, 0), l.getDoubleOr(k * 3 + 2, 0), role);
            // A damaged save must not turn into an endless cable.
            if (!(Math.abs(h[k].x()) < 3.2e7 && Math.abs(h[k].z()) < 3.2e7 && Math.abs(h[k].y()) < 1e4) || k > 0 && Math.hypot(h[k].x() - h[k - 1].x(), h[k].z() - h[k - 1].z()) > 4000) {
                return null;
            }
        }
        Ropeway r = new Ropeway(new BlockPos(i[0], i[1], i[2]), h, n.getBooleanOr("Resort", false));
        r.kind = LiftKind.of(n.getStringOr("Car", ""));
        r.seats = n.getIntOr("Seats", 0);
        r.color = Math.floorMod(n.getIntOr("Color", 0), 16);
        r.doors = Math.floorMod(n.getIntOr("Doors", 0), DOORS.length);
        r.gap = n.getDoubleOr("Gap", 0);
        r.name = n.getStringOr("Name", "");
        r.powered = n.getBooleanOr("Powered", false);
        r.kit = n.getBooleanOr("Kit", false);
        r.speed = n.getDoubleOr("Speed", 0);
        if (n.getIntOr("Format", 0) < 2) {
            // Lifts of version 3 kept the time itself; a bubble was a kind of door.
            r.cover = r.kind == LiftKind.CHAIR && r.doors > 0;
            r.service.mode = n.getBooleanOr("Running", false) ? LiftService.Mode.OPEN : LiftService.Mode.CLOSED;
            boolean runs = n.getBooleanOr("Running", false) && !r.powered;
            r.clock = new LiftClock(n.getLongOr("Since", 0), runs ? r.speed / r.kind.speed : 0);
        } else {
            r.cover = n.getBooleanOr("Cover", false);
            r.obstructed = n.getBooleanOr("Obstructed", false);
            r.halt = LiftService.named(LiftService.Halt.values(), n.getStringOr("Halt", ""), LiftService.Halt.NONE);
            r.clock = LiftClock.load(n.getCompoundOrEmpty("Clock"));
            r.service = LiftService.load(n.getCompoundOrEmpty("Service"));
            r.fleet = n.getIntOr("Fleet", 0);
            r.version = n.getIntOr("Version", 0);
        }
        r.build();
        if (n.contains("Former")) {
            r.former = load(n.getCompoundOrEmpty("Former"));
            r.withdrawn = n.getDoubleOr("Withdrawn", 0);
        }
        return r;
    }

    /** Same supports, same settings, nothing shared: for a change that may still be refused. */
    Ropeway copy(Head[] supports) {
        CompoundTag n = save();
        n.remove("Former");
        Ropeway r = load(n), out = new Ropeway(id, supports, resort);
        out.kind = r.kind;
        out.seats = r.seats;
        out.color = r.color;
        out.doors = r.doors;
        out.cover = r.cover;
        out.gap = r.gap;
        out.speed = r.speed;
        out.name = r.name;
        out.powered = r.powered;
        out.kit = r.kit;
        out.obstructed = r.obstructed;
        out.halt = r.halt;
        out.clock = r.clock;
        out.service = r.service;
        out.fleet = r.fleet;
        out.version = r.version;
        return out;
    }

    // ---- Resorts -------------------------------------------------------------------------
    private static final Map<Resort.Lift, Ropeway> LIFTS = new ConcurrentHashMap<>();

    /** The lifts of the resorts follow the same rules, from the plan of their mountain. */
    static Ropeway of(Resort d, Resort.Lift l) {
        return LIFTS.computeIfAbsent(l, k -> {
            Ropeway r = new Ropeway(new BlockPos(l.x1(), l.y1(), l.z1()), d.liftPlans.cable(l), true);
            r.kind = l.car();
            r.service.wind = r.kind.wind;
            r.seats = l.seats();
            r.color = l.color();
            r.name = l.name();
            r.doors = 2;
            r.gap = r.kind.usualGap();
            r.speed = r.kind.speed + (r.kind.limit - r.kind.speed) * .5;
            r.clock = new LiftClock(0, r.speed / r.kind.speed);
            return r.build();
        });
    }

    static void forget() {
        LIFTS.clear();
    }
}
