package fr.mountain;

import java.util.ArrayList;
import java.util.List;

/**
 * The way the vehicles of a lift follow: a fine polyline with the distance and the passing time of every point.
 * It is level in the stations, sags between two pylons and never changes once it is built.
 */
final class LiftTrack {
    /** Pace inside the stations of a detachable lift, in blocks per tick. */
    static final double SLOW_CHAIR = .07, SLOW_CABIN = .05;
    /** How hard vehicles are launched and braked, in blocks per tick squared. */
    static final double PUSH = .012, GENTLE = .005;
    /** Time spent at the platform by the vehicles that stop. */
    static final int DWELL = 240;

    enum Role { END, STATION, PYLON, COMPRESSION }

    /** A support: where the cable passes, and what holds it there. */
    record Head(double x, double y, double z, Role role) {
        boolean station() {
            return role == Role.END || role == Role.STATION;
        }
    }

    /** A place along the track: heading in degrees, slope as rise over run, distance from the lower wheel. */
    record Spot(double x, double y, double z, double yaw, double slope, double distance) {
        double flat(double px, double pz) {
            return Math.hypot(px - x, pz - z);
        }
    }

    /** Where a vehicle is level with a station: which support, on the way up or back, at what distance. */
    record Stop(int head, boolean up, double distance) {
    }

    private record Point(double x, double y, double z) {
        double to(Point o) {
            return Math.sqrt((x - o.x) * (x - o.x) + (y - o.y) * (y - o.y) + (z - o.z) * (z - o.z));
        }

        Point mix(Point o, double f) {
            return new Point(x + (o.x - x) * f, y + (o.y - y) * f, z + (o.z - z) * f);
        }

        Point move(double dx, double dz, double by) {
            return new Point(x + dx * by, y, z + dz * by);
        }
    }

    final double[] x, y, z, s, t;
    final double length, period, gauge, zone;
    /** Distance at which the way up ends and the way back begins. */
    final double top, back;
    final List<Stop> stops = new ArrayList<>();
    /** First point of the second track when nothing joins it to the first one, or -1. */
    final int cut;
    /** Distances at which a vehicle passes a pylon, on the way up then on the way back. */
    final double[] pylons;
    final double minX, maxX, minY, maxY, minZ, maxZ;

    LiftTrack(LiftKind kind, Head[] heads, double gauge, double zone, boolean twin) {
        this.gauge = gauge;
        this.zone = zone;
        int n = heads.length;
        double[][] in = new double[n][], out = new double[n][];
        for (int i = 0; i < n; i++) {
            in[i] = direction(heads, Math.max(0, i - 1));
            out[i] = direction(heads, Math.min(n - 2, i));
        }
        List<Point> p = new ArrayList<>();
        List<Integer> marks = new ArrayList<>(), posts = new ArrayList<>();
        side(kind, heads, in, out, false, twin, p, marks, posts);
        int up = p.size() - 1;
        boolean loop = kind.loop();
        int down = up;
        if (loop) {
            wheel(p, heads[n - 1], p.get(up));
            down = p.size() - 1;
        }
        if (loop || kind.motion == LiftKind.Motion.JIG_BACK) {
            List<Point> other = new ArrayList<>();
            List<Integer> seen = new ArrayList<>(), passed = new ArrayList<>();
            side(kind, heads, in, out, true, twin, other, seen, passed);
            if (!loop) {
                down = p.size();
            }
            int base = p.size() - (loop ? 1 : 0);
            p.addAll(loop ? other.subList(1, other.size()) : other);
            for (int k : seen) {
                marks.add(base + k);
            }
            for (int k : passed) {
                posts.add(base + k);
            }
            if (loop) {
                wheel(p, heads[0], p.get(p.size() - 1));
            }
        }
        int m = p.size();
        x = new double[m];
        y = new double[m];
        z = new double[m];
        s = new double[m];
        t = new double[m];
        cut = !loop && down > up ? down : -1;
        double lx = 1e9, hx = -1e9, ly = 1e9, hy = -1e9, lz = 1e9, hz = -1e9;
        for (int i = 0; i < m; i++) {
            Point q = p.get(i);
            x[i] = q.x;
            y[i] = q.y;
            z[i] = q.z;
            // The two tracks of a lift in balance are not joined: a token distance keeps them apart.
            s[i] = i == 0 ? 0 : s[i - 1] + (i == cut ? 1 : p.get(i - 1).to(q));
            lx = Math.min(lx, q.x);
            hx = Math.max(hx, q.x);
            ly = Math.min(ly, q.y);
            hy = Math.max(hy, q.y);
            lz = Math.min(lz, q.z);
            hz = Math.max(hz, q.z);
        }
        minX = lx;
        maxX = hx;
        minY = ly;
        maxY = hy;
        minZ = lz;
        maxZ = hz;
        length = s[m - 1];
        top = s[up];
        back = s[down];
        int stations = 0;
        for (Head h : heads) {
            stations += h.station() ? 1 : 0;
        }
        for (int k = 0; k < marks.size(); k++) {
            boolean rising = k < stations;
            int order = rising ? k : 2 * stations - 1 - k;
            stops.add(new Stop(station(heads, order), rising, s[marks.get(k)]));
        }
        pylons = posts.stream().mapToDouble(k -> s[k]).toArray();
        for (int i = 1; i < m; i++) {
            t[i] = t[i - 1] + (s[i] - s[i - 1]) / pace(kind, (s[i] + s[i - 1]) / 2);
        }
        period = t[m - 1];
    }

    private static int station(Head[] heads, int order) {
        for (int i = 0; i < heads.length; i++) {
            if (heads[i].station() && order-- == 0) {
                return i;
            }
        }
        return 0;
    }

    private static double[] direction(Head[] h, int i) {
        double dx = h[i + 1].x - h[i].x, dz = h[i + 1].z - h[i].z, l = Math.max(1e-6, Math.hypot(dx, dz));
        return new double[]{dx / l, dz / l};
    }

    /** One of the two tracks, from the lower wheel to the upper one or back. */
    private void side(LiftKind kind, Head[] h, double[][] in, double[][] out, boolean back, boolean twin, List<Point> p, List<Integer> marks, List<Integer> posts) {
        int n = h.length;
        double side = back ? -1 : 1;
        List<Point> way = new ArrayList<>();
        List<Integer> stations = new ArrayList<>(), pillars = new ArrayList<>();
        List<Boolean> level = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double wx = in[i][0] + out[i][0], wz = in[i][1] + out[i][1], l = Math.max(1e-6, Math.hypot(wx, wz));
            wx /= l;
            wz /= l;
            double k = side * offset(kind, twin) / Math.max(.6, wx * in[i][0] + wz * in[i][1]);
            Point c = new Point(h[i].x - wz * k, h[i].y, h[i].z + wx * k);
            if (h[i].station()) {
                if (i > 0) {
                    way.add(c.move(in[i][0], in[i][1], -zone));
                    level.add(false);
                }
                stations.add(way.size());
                way.add(c);
                level.add(i > 0);
                if (i < n - 1) {
                    way.add(c.move(out[i][0], out[i][1], zone));
                    level.add(true);
                }
            } else {
                pillars.add(way.size());
                way.add(c);
                level.add(false);
            }
        }
        int m = way.size();
        for (int q = 0; q < m; q++) {
            int i = back ? m - 1 - q : q;
            if (q > 0) {
                int before = back ? i + 1 : i - 1;
                boolean flat = level.get(Math.max(i, before));
                span(p, way.get(before), way.get(i), flat || kind.ground() ? 0 : sag(kind, way.get(before).to(way.get(i))), flat ? 1 : 3);
            } else {
                p.add(way.get(i));
            }
            if (stations.contains(i)) {
                marks.add(p.size() - 1);
            }
            if (pillars.contains(i)) {
                posts.add(p.size() - 1);
            }
        }
        if (kind.motion == LiftKind.Motion.JIG_BACK && kind.ground() && !twin) {
            passing(p, side);
        }
    }

    private double offset(LiftKind kind, boolean twin) {
        if (kind.motion == LiftKind.Motion.ONE_WAY || kind.motion == LiftKind.Motion.SHUTTLE) {
            return 0;
        }
        return kind.ground() && !twin ? 0 : gauge;
    }

    /** Single track with a loop half-way, where the two cars of a funicular pass each other. */
    private void passing(List<Point> p, double side) {
        double total = 0;
        for (int i = 1; i < p.size(); i++) {
            total += p.get(i).to(p.get(i - 1));
        }
        List<Point> bent = new ArrayList<>();
        double at = 0;
        for (int i = 0; i < p.size(); i++) {
            Point a = p.get(Math.max(0, i - 1)), b = p.get(i), c = p.get(Math.min(p.size() - 1, i + 1));
            at += i == 0 ? 0 : a.to(b);
            double away = Math.abs(at - total / 2), half = Math.min(18, total / 6);
            double k = gauge * Alps.smooth((half + 12 - away) / 12);
            double dx = c.x - a.x, dz = c.z - a.z, l = Math.max(1e-6, Math.hypot(dx, dz));
            // The way back is walked the other way round: the same side of the hill is then on the other hand.
            double hand = side * (side < 0 ? -1 : 1);
            bent.add(new Point(b.x - dz / l * k * hand, b.y, b.z + dx / l * k * hand));
        }
        p.clear();
        p.addAll(bent);
    }

    /** A taut carrying rope hangs less than the single cable of a chairlift. */
    static double sag(LiftKind kind, double d) {
        double k = switch (kind.rope) {
            case MONO, DOUBLE -> .022;
            case TWO -> .018;
            case THREE -> .014;
            default -> 0;
        };
        return kind.family == LiftKind.Family.TOW ? Math.min(.8, d * .012) : Math.min(d * d * .0001 + d * .006, d * k);
    }

    private static void span(List<Point> out, Point a, Point b, double sag, double step) {
        double d = a.to(b);
        int k = Math.max(1, (int) Math.ceil(d / step));
        for (int q = 1; q <= k; q++) {
            double f = q / (double) k;
            Point r = a.mix(b, f);
            out.add(new Point(r.x, r.y - 4 * f * (1 - f) * sag, r.z));
        }
    }

    /** Half a turn round a wheel: up by the right-hand track, back by the left-hand one. */
    private static void wheel(List<Point> out, Head c, Point from) {
        double a = Math.atan2(from.z - c.z, from.x - c.x), r = Math.hypot(from.x - c.x, from.z - c.z);
        int k = Math.max(8, (int) Math.ceil(Math.PI * r));
        for (int q = 1; q <= k; q++) {
            double b = a - Math.PI * q / k;
            out.add(new Point(c.x + r * Math.cos(b), c.y, c.z + r * Math.sin(b)));
        }
    }

    /** Speed at a distance along the track. */
    private double pace(LiftKind kind, double q) {
        switch (kind.motion) {
            case FIXED, ONE_WAY -> {
                return kind.speed;
            }
            case JIG_BACK, SHUTTLE -> {
                return Math.min(kind.speed, Math.sqrt(.0009 + 2 * GENTLE * stop(q)));
            }
            default -> {
                double slow = kind.family == LiftKind.Family.CHAIR ? SLOW_CHAIR : kind.family == LiftKind.Family.TOW ? .14 : SLOW_CABIN;
                double free = Math.max(0, clear(q) - Math.max(1, zone - 6));
                return Math.min(kind.speed, Math.sqrt(slow * slow + 2 * PUSH * free));
            }
        }
    }

    private double stop(double q) {
        double best = 1e9;
        for (Stop k : stops) {
            best = Math.min(best, Math.abs(k.distance - q));
        }
        return best;
    }

    /** Distance to the nearest station, the turn round its wheel included. */
    double clear(double q) {
        if (q >= top && q <= back) {
            return 0;
        }
        double best = Math.min(q, length - q);
        for (Stop k : stops) {
            best = Math.min(best, Math.abs(k.distance - q));
        }
        return best;
    }

    // ---- Reading -----------------------------------------------------------------------
    static double mod(double a, double b) {
        double r = a % b;
        return r < 0 ? r + b : r;
    }

    private static int find(double[] v, double q) {
        int lo = 0, hi = v.length - 1;
        while (hi - lo > 1) {
            int m = (lo + hi) >>> 1;
            if (v[m] <= q) {
                lo = m;
            } else {
                hi = m;
            }
        }
        return lo;
    }

    private static double read(double[] from, double[] to, double q) {
        int i = find(from, q);
        double d = from[i + 1] - from[i];
        return to[i] + (d <= 0 ? 0 : Math.max(0, Math.min(1, (q - from[i]) / d)) * (to[i + 1] - to[i]));
    }

    double distance(double time) {
        return read(t, s, time);
    }

    double time(double distance) {
        return read(s, t, distance);
    }

    Spot at(double q) {
        q = Math.max(0, Math.min(length, q));
        int i = find(s, q);
        double d = s[i + 1] - s[i], f = d <= 0 ? 0 : (q - s[i]) / d;
        // The heading comes from a stretch of track ahead and behind, to turn smoothly round the wheels.
        double a = bound(q - .7, q), b = bound(q + .7, q);
        double ax = read(s, x, a), ay = read(s, y, a), az = read(s, z, a), bx = read(s, x, b), by = read(s, y, b), bz = read(s, z, b);
        double run = Math.hypot(bx - ax, bz - az);
        return new Spot(x[i] + (x[i + 1] - x[i]) * f, y[i] + (y[i + 1] - y[i]) * f, z[i] + (z[i + 1] - z[i]) * f,
                Math.toDegrees(Math.atan2(ax - bx, bz - az)), run < 1e-6 ? 0 : (by - ay) / run, q);
    }

    /** Closed loops run on past their ends, the others stop there. */
    private double bound(double q, double from) {
        if (cut < 0 && back > top) {
            return mod(q, length);
        }
        return from <= top || back >= length ? Math.max(0, Math.min(top, q)) : Math.max(back, Math.min(length, q));
    }

    boolean near(double px, double pz, double margin) {
        return px > minX - margin && px < maxX + margin && pz > minZ - margin && pz < maxZ + margin;
    }
}
