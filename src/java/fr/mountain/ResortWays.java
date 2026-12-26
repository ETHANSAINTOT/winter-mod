package fr.mountain;

import static java.lang.Math.*;
import java.util.*;

/**
 * Nothing stands alone on a mountain: every start, station, deck and wall is joined to the runs, the trails
 * and the lifts. Skiers get a groomed way down to it, walkers a path; both look for the gentlest ground.
 */
final class ResortWays {
    private static final int STEP = 6, MOST = 400000;
    private final Resort resort;
    /** Height of what can already be reached, cell by cell, and what a way would rather go around. */
    private final Map<Long, Double> open = new HashMap<>(), blocked = new HashMap<>(), ground = new HashMap<>();

    ResortWays(Resort resort) {
        this.resort = resort;
    }

    /** How a way is used: groomed and never uphill towards a place, or away from it, or on foot. */
    private enum Use {
        TO, FROM, WALK
    }

    // ---- What is there -------------------------------------------------------------------
    private static long cell(double x, double z) {
        return Resort.key((int) floor(x / STEP), (int) floor(z / STEP));
    }

    private void disc(Map<Long, Double> to, double x, double z, double r, double v) {
        for (double a = -r; a <= r; a += STEP / 2.0) {
            for (double b = -r; b <= r; b += STEP / 2.0) {
                if (a * a + b * b <= r * r) {
                    to.merge(cell(x + a, z + b), v, to == blocked ? Math::max : (p, q) -> q);
                }
            }
        }
    }

    private void path(Map<Long, Double> to, Resort.Path p, double r, double v) {
        for (double s = 0; s < p.length(); s += 5) {
            double[] q = p.point(s);
            disc(to, q[0], q[2], r, to == blocked ? v : q[1]);
        }
    }

    private void survey() {
        blocked.clear();
        for (Resort.Path p : resort.paths) {
            if (p.type.straight()) {
                // Its banks count too: high above the slope or deep in it, they are walls.
                for (double s = 0; s < p.length(); s += 5) {
                    double[] q = p.point(s);
                    disc(blocked, q[0], q[2], p.half + 5 + min(44, max(0, abs(q[1] - resort.shape.mount(q[0], q[2])) - 3) * 1.3), 60);
                }
            } else if (p.type.water()) {
                path(blocked, p, p.half + 4, 40);
            } else if (p.type == Resort.Type.LUGE || p.type == Resort.Type.BIKE) {
                path(blocked, p, p.half + 2, 14);
            }
        }
        for (Resort.Pad p : resort.pads) {
            if (p.r() < 60) {
                disc(blocked, p.x(), p.z(), p.r() + 3, 30);
            }
        }
        for (Resort.Crag q : resort.crags) {
            disc(blocked, q.x() - Resort.DIR[q.dir()][0] * 10, q.z() - Resort.DIR[q.dir()][1] * 10, q.half() + 8, 60);
        }
    }

    /** The villages and the summit, where every lift and every run begins or ends. */
    private void towns() {
        for (Resort.Pad p : resort.pads) {
            if (p.r() >= 60) {
                disc(open, p.x(), p.z(), p.r() - 4, p.y());
            }
        }
    }

    // ---- Looking for a way ---------------------------------------------------------------
    private double land(double x, double z) {
        return ground.computeIfAbsent(cell(x, z), k -> resort.shape.mount(x, z));
    }

    private record Node(int a, int b, double cost) {
    }

    /** Joins a place to the nearest thing that can be reached; true when there is nothing left to do. */
    private boolean join(String name, double x, double y, double z, double clear, Use use) {
        Long home = cell(x, z);
        if (open.containsKey(home) && abs(open.get(home) - y) < 4) {
            return true;
        }
        Map<Long, Double> cost = new HashMap<>();
        Map<Long, Long> from = new HashMap<>();
        var queue = new PriorityQueue<Node>(Comparator.comparingDouble(Node::cost));
        int a0 = (int) floor(x / STEP), b0 = (int) floor(z / STEP);
        queue.add(new Node(a0, b0, 0));
        cost.put(home, 0.0);
        long goal = Long.MIN_VALUE;
        int seen = 0;
        while (!queue.isEmpty() && seen++ < MOST) {
            Node n = queue.poll();
            long key = Resort.key(n.a, n.b);
            if (n.cost > cost.get(key) + 1e-9) {
                continue;
            }
            double nx = (n.a + .5) * STEP, nz = (n.b + .5) * STEP;
            // A way that is skied must really go down, whatever has been dug at its other end.
            if (open.containsKey(key) && abs(open.get(key) - land(nx, nz)) < 40
                && (use == Use.WALK || (use == Use.TO ? open.get(key) - y : y - open.get(key)) > -1.5)) {
                goal = key;
                break;
            }
            double h = n.a == a0 && n.b == b0 ? y : land(nx, nz);
            for (int da = -2; da <= 2; da++) {
                for (int db = -2; db <= 2; db++) {
                    if (abs(da) + abs(db) != 3 && (max(abs(da), abs(db)) != 1)) {
                        continue;
                    }
                    double qx = nx + da * STEP, qz = nz + db * STEP, far = hypot(qx - resort.cx, qz - resort.cz);
                    if (far > resort.radius + 110) {
                        continue;
                    }
                    long to = Resort.key(n.a + da, n.b + db);
                    double ds = hypot(da, db) * STEP, slope = (land(qx, qz) - h) / ds;
                    // Outwards from a place one skis to, the way climbs.
                    double down = use == Use.TO ? slope : use == Use.FROM ? -slope : 0;
                    double price = use == Use.WALK ? 1 + 5 * slope * slope + 30 * max(0, abs(slope) - .5)
                        : 1 + (down < .02 ? 1.5 + 14 * (.02 - down) : 0) + 24 * max(0, down - .3);
                    double wall = hypot(qx - x, qz - z) < clear ? 0 : blocked.getOrDefault(to, 0.0);
                    double c = n.cost + ds * price + wall;
                    if (c < cost.getOrDefault(to, 1e18)) {
                        cost.put(to, c);
                        from.put(to, key);
                        queue.add(new Node(n.a + da, n.b + db, c));
                    }
                }
            }
        }
        if (goal == Long.MIN_VALUE) {
            return false;
        }
        List<double[]> line = new ArrayList<>();
        for (Long k = goal; k != null; k = from.get(k)) {
            line.add(new double[] {((int) (k >> 32) + .5) * STEP, ((int) (long) k + .5) * STEP});
        }
        double end = open.get(goal);
        line.set(line.size() - 1, new double[] {x, z});
        if (line.size() < 2) {
            line.add(0, new double[] {x + 3, z});
        }
        if (use == Use.FROM) {
            Collections.reverse(line);
        }
        boolean walk = use == Use.WALK;
        draw(name, ResortDraft.relax(line.toArray(new double[0][]), 3), use == Use.FROM ? y : end, use == Use.FROM ? end : y, walk);
        return true;
    }

    private void draw(String name, double[][] p, double first, double last, boolean walk) {
        int n = p.length;
        double[] y = new double[n];
        for (int k = 0; k < n; k++) {
            double sum = 0, count = 0;
            for (int q = max(0, k - 2); q <= min(n - 1, k + 2); q++, count++) {
                sum += resort.shape.mount(p[q][0], p[q][1]);
            }
            y[k] = sum / count;
        }
        double down = walk ? .62 : .5, up = walk ? .55 : .04;
        // Between what both ends allow; where they disagree the slope is shared out evenly.
        double[] s = new double[n];
        for (int k = 1; k < n; k++) {
            s[k] = s[k - 1] + hypot(p[k][0] - p[k - 1][0], p[k][1] - p[k - 1][1]);
        }
        for (int k = 0; k < n; k++) {
            double left = s[n - 1] - s[k], lo = max(first - down * s[k], last - up * left), hi = min(first + up * s[k], last + down * left);
            y[k] = lo > hi ? Alps.mix(first, last, s[k] / max(1, s[n - 1])) : max(lo, min(hi, y[k]));
        }
        for (int k = 1; k < n; k++) {
            double d = s[k] - s[k - 1];
            y[k] = max(y[k - 1] - down * 1.1 * d, min(y[k - 1] + up * 1.1 * d, y[k]));
        }
        for (int k = n - 2; k >= 0; k--) {
            double d = s[k + 1] - s[k];
            y[k] = max(y[k + 1] - up * 1.1 * d, min(y[k + 1] + down * 1.1 * d, y[k]));
        }
        Resort.Path way = resort.draft.add(walk ? Resort.Type.TRAIL : Resort.Type.TOW, T.pack("Way to %s", name), walk ? 10 : 0, 0, p, y);
        path(open, way, walk ? 2 : 3, 0);
    }

    // ---- What has to be joined -------------------------------------------------------------
    /** From the top of a stadium's lift to each of its starts, along the slope above them. */
    void starts(Resort.Lift lift, List<Resort.Path> lanes) {
        survey();
        open.clear();
        disc(open, lift.x2() + .5, lift.z2() + .5, 17, lift.y2() - 2);
        var order = new ArrayList<>(lanes);
        order.sort(Comparator.comparingDouble(p -> hypot(p.x[0] - lift.x2(), p.z[0] - lift.z2())));
        for (Resort.Path p : order) {
            start(p);
        }
    }

    private boolean start(Resort.Path p) {
        double back = p.type.straight() ? 10 + p.half : 1, x = p.x[0], z = p.z[0], dx = p.x[1] - x, dz = p.z[1] - z, l = max(1e-6, hypot(dx, dz));
        return join(p.name, x - dx / l * back, floor(p.y[0]), z - dz / l * back, p.type.straight() ? p.half + 12 : 16, Use.TO);
    }

    /** Called when everything stands: whatever is still on its own gets a way. */
    void finish() {
        survey();
        open.clear();
        towns();
        boolean snow = !resort.summerKind();
        List<Resort.Path> alone = new ArrayList<>();
        for (Resort.Path p : resort.paths) {
            boolean run = p.type == Resort.Type.RUN && !open.containsKey(cell(p.x[0], p.z[0])) && !p.name.startsWith("Back from");
            if (run && p.number > 0 || p.type == Resort.Type.LUGE || p.type == Resort.Type.BIKE || p.type.water()) {
                alone.add(p);
            } else if (p.type == Resort.Type.RUN || p.type == Resort.Type.TRAIL && p.number < 9 || p.type == Resort.Type.NORDIC_TRACK) {
                path(open, p, p.half - 1, 0);
            }
        }
        // Lifts come from a village: their top stations are open to everybody.
        for (Resort.Lift l : resort.lifts) {
            double r = hypot(l.x2() - resort.cx, l.z2() - resort.cz);
            if (r > 60 && l.car().family != LiftKind.Family.BELT) {
                int top = l.y2() - (l.car().family == LiftKind.Family.CHAIR ? 2 : 0);
                join(l.name(), l.x2() + .5, top, l.z2() + .5, 22, snow ? Use.FROM : Use.WALK);
                disc(open, l.x2() + .5, l.z2() + .5, 16, top);
            }
        }
        alone.sort(Comparator.comparingDouble(p -> -p.y[0]));
        for (Resort.Path p : alone) {
            if (p.type.water()) {
                double[] q = p.point(4);
                double off = p.half + 5;
                double x = q[0] - q[4] * off, z = q[2] + q[3] * off;
                join(p.name, x, resort.shape.mount(x, z), z, 14, Use.WALK);
            } else if (p.type == Resort.Type.BIKE) {
                join(p.name, p.x[0], p.y[0], p.z[0], 14, Use.WALK);
            } else {
                start(p);
                if (p.type == Resort.Type.RUN) {
                    path(open, p, p.half - 1, 0);
                }
            }
        }
        for (Zipline q : resort.zips) {
            int[] back = Resort.DIR[q.dir];
            join(q.name, q.from[0] + .5 - back[0] * 5, q.from[1], q.from[2] + .5 - back[1] * 5, 11, Use.WALK);
            join(q.name, q.to[0] + .5 + back[0] * 5, q.to[1], q.to[2] + .5 + back[1] * 5, 11, Use.WALK);
        }
        for (Resort.Crag q : resort.crags) {
            join(q.name(), q.x() + Resort.DIR[q.dir()][0] * 9, q.y(), q.z() + Resort.DIR[q.dir()][1] * 9, q.half() + 10, Use.WALK);
        }
        for (Resort.Struct s : List.copyOf(resort.structs)) {
            switch (s.kind()) {
                case "coaster", "takeoff", "restaurant", "ski_chalet", "biathlon" -> {
                    double y = s.y() == -999 ? resort.shape.mount(s.x(), s.z()) : s.y();
                    join(s.kind().equals("takeoff") ? "Take-off" : s.kind().equals("coaster") ? "Sled on rails" : s.name(), s.x() + .5, y, s.z() + .5, 18, Use.WALK);
                }
                default -> {
                }
            }
        }
        open.clear();
        blocked.clear();
        ground.clear();
    }
}
