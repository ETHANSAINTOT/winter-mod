package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;

/** Draws the runs of a resort, the courses of its stadiums and the ways between them. */
final class ResortRuns {
    private final Resort resort;

    ResortRuns(Resort resort) {
        this.resort = resort;
    }

    void piste(int face, double angle, double target, int color, int number, int[] v, double stadium) {
        double a = atan2(Resort.DIR[face][1], Resort.DIR[face][0]) + angle, from = 48;
        // On a very steep mountain the easier runs start from the middle station.
        if (color < 3 && resort.draft.steep() > .5) {
            from = resort.radius * .44;
            a = atan2(Resort.DIR[face][1], Resort.DIR[face][0]) + signum(angle) * (.3 + .45 * abs(angle));
        }
        double u = max(-70, min(70, (resort.draft.random.nextDouble() - .5) * 160)), r = from, o = a;
        double gx = v[0] - Resort.DIR[face][0] * 70 + Resort.DIR[face][1] * u,
            gz = v[1] - Resort.DIR[face][1] * 70 - Resort.DIR[face][0] * u;
        double max = color == 0 ? .34 : color == 1 ? .46 : color == 2 ? .62 : resort.draft.steep() > .5 ? 1.15 : .85;
        double[][] p = resort.draft.pick(9, 18,
            () -> ResortDraft.relax(
                resort.draft.join(resort.draft.march(resort.cx + r * cos(o), resort.cz + r * sin(o), target,
                    color == 0 ? 260 : color == 1 ? 190 : color == 2 ? 150 : 90, face,
                    color == 0 ? .2 : .13, .93, stadium, color == 3 ? .1 : .22, angle), gx, gz),
                3),
            q -> resort.draft.heights(q, 5, max, .02, resort.yb));
        resort.draft.add(Resort.Type.RUN, resort.draft.pisteName(), number, color, p, resort.draft.heights(p, 5, max, .02, resort.yb));
    }

    int bikes;

    /** A dirt track for mountain bikes: short legs, banked turns, jumps, down to the village. */
    void bike(int face, double angle, int color, int number, int[] v) {
        double a = atan2(Resort.DIR[face][1], Resort.DIR[face][0]) + angle, r = resort.radius * .22, target = new double[] {.13, .19, .27, .36}[color],
            max = target * 1.7 + .08;
        double u = max(-40, min(40, angle * 60)), gx = v[0] - Resort.DIR[face][0] * 46 + Resort.DIR[face][1] * u,
            gz = v[1] - Resort.DIR[face][1] * 46 - Resort.DIR[face][0] * u;
        double[][] p = resort.draft.pick(8, 14,
            () -> ResortDraft.relax(resort.draft.join(resort.draft.march(resort.cx + r * cos(a), resort.cz + r * sin(a), target, 110 - 18 * color, face,
                .16, .93, 0, .3, angle), gx, gz), 3),
            q -> resort.draft.heights(q, 3, max, .02, resort.yb));
        Resort.Path path = resort.draft.add(Resort.Type.BIKE,
            Resort.BIKE_NAMES[floorMod(resort.draft.names++ * 5 + resort.i * 3 + resort.j, Resort.BIKE_NAMES.length)], number, color, p,
            resort.draft.heights(p, 3, max, .02, resort.yb));
        dress(path, 210);
    }

    /** Height of the slope across the width of a course. */
    private double even(double q, double u, double half, int f) {
        double sum = 0;
        for (int k = -1; k <= 1; k++) {
            double w = u + k * half * .7;
            sum += resort.shape.mount(resort.cx + Resort.DIR[f][0] * q - Resort.DIR[f][1] * w, resort.cz + Resort.DIR[f][1] * q + Resort.DIR[f][0] * w) / 3;
        }
        return sum;
    }

    /** A course takes the slope it finds, within what its kind allows. */
    private static double pitch(Resort.Type type, double slope, double drop, double length) {
        return switch (type) {
            case JUMP, AIR -> 1;
            case SPEED -> max(.8, min(1.6, -drop / klY(length)));
            default -> max(slope * .75, min(slope * 1.6, drop / length));
        };
    }

    private static double profile(Resort.Type type, double pitch, double s) {
        return switch (type) {
            case JUMP -> jumpY(s);
            case SPEED -> klY(s) * pitch;
            case AIR -> airY(s);
            default -> -pitch * s;
        };
    }

    /** A straight course on the main face; picks the stretch of slope closest to the wanted drop. */
    private Resort.Path lane(Resort.Type type, String name, double u, double length, double slope, int[] v) {
        int f = v[2];
        double fx = Resort.DIR[f][0], fz = Resort.DIR[f][1], best = 1e18, v0 = 0, fall = slope;
        u = round(u);
        // The stretch of slope that asks for the least earthwork: neither a trench at the start nor a wall at the finish.
        for (double q = resort.radius * .24; q <= resort.radius - 122 - length; q += 8) {
            double top = even(q, u, type.half, f), drop = top - even(q + length, u, type.half, f), pitch = pitch(type, slope, drop, length);
            double cost = abs(drop - slope * length) * .4 + (resort.radius - q - length) * .05, worst = 0;
            for (int k = 1; k <= 6; k++) {
                double e = abs(even(q + length * k / 6, u, type.half, f) - top - profile(type, pitch, length * k / 6));
                cost += e * .7;
                worst = max(worst, e);
            }
            cost += max(0, worst - 4) * 3;
            // And from its finish a gentle way must lead to the village, without swinging across the other courses.
            cost += max(0, (top + profile(type, pitch, length) - resort.yb) / (resort.radius - 46 - q - length) - .45) * 400;
            if (cost < best) {
                best = cost;
                v0 = q;
                fall = pitch;
            }
        }
        v0 = round(v0);
        double ya = floor(even(v0, u, type.half, f)), steep = fall;
        int n = (int) (length / 4) + 1;
        double[][] p = new double[n][];
        double[] y = new double[n];
        for (int k = 0; k < n; k++) {
            double s = k * length / (n - 1),
                w = type == Resort.Type.CROSS ? (22 * sin(2 * PI * s / 150) + 6 * sin(2 * PI * s / 53)) * smooth(s / 40) : 0;
            p[k] = new double[] {resort.cx + fx * (v0 + s) - fz * (u + w) + .5, resort.cz + fz * (v0 + s) + fx * (u + w) + .5};
            y[k] = ya + profile(type, steep, s);
        }
        Resort.Path path = resort.draft.add(type, name, 0, 2, p, y);
        path.dir = f;
        // Flat start area above the line.
        resort.pads.add(new Resort.Pad(resort.cx + fx * (v0 - 9) - fz * u + .5, resort.cz + fz * (v0 - 9) + fx * u + .5, type.half + 3,
            (int) ya, 26, 0));
        resort.structs.add(new Resort.Struct("start_hut", (int) floor(resort.cx + fx * (v0 - 8) - fz * (u + type.half)), (int) ya,
            (int) floor(resort.cz + fz * (v0 - 8) + fx * (u + type.half)), f, path.index, name, 4));
        runout(path, v0 + length, u, v);
        return path;
    }

    /** From the end of a course down to the village, so that nobody has to stop on an embankment. */
    private void runout(Resort.Path from, double at, double u, int[] v) {
        int f = v[2];
        double fx = Resort.DIR[f][0], fz = Resort.DIR[f][1], goal = resort.radius - 46;
        double[] e = from.point(from.length());
        // A winding course does not end on its axis.
        u = -(e[0] - .5 - resort.cx) * fz + (e[2] - .5 - resort.cz) * fx;
        double drop = e[1] - resort.yb, far = goal - at;
        if (far < 12) {
            return;
        }
        // Too steep to be groomed straight down: swing out and back.
        double swing = drop / far < .6 ? 0 : sqrt(max(0, ResortShape.sq(drop / .6) - far * far)) * .55;
        int n = max(4, (int) ((far + swing * 2) / 6));
        double[][] p = new double[n + 1][];
        double sign = u >= 0 ? 1 : -1, home = max(-64, min(64, u * .6));
        for (int k = 0; k <= n; k++) {
            double t = k / (double) n, w = mix(u, home, smooth(t)) + sign * swing * sin(PI * t);
            p[k] = new double[] {resort.cx + fx * (at + far * t) - fz * w + .5, resort.cz + fz * (at + far * t) + fx * w + .5};
        }
        double[] y = new double[n + 1], left = new double[n + 1];
        for (int k = n - 1; k >= 0; k--) {
            left[k] = left[k + 1] + hypot(p[k][0] - p[k + 1][0], p[k][1] - p[k + 1][1]);
        }
        y[0] = e[1];
        for (int k = 1; k <= n; k++) {
            double ds = left[k - 1] - left[k], steep = (y[k - 1] - resort.yb) / max(1, left[k - 1]);
            // Follow the ground when it is near, but always keep enough slope in hand to finish at the village.
            y[k] = max(resort.yb,
                min(y[k - 1] - min(.9, steep * .55) * ds,
                    max(y[k - 1] - max(.62, min(.95, steep * 1.35)) * ds, resort.shape.mount(p[k][0], p[k][1]))));
        }
        y[n] = resort.yb;
        resort.draft.add(Resort.Type.RUN, T.pack("Back from %s", from.name), 0, 1, p, y);
    }

    /** Ski jump from its top at zero: in-run, table, landing, outrun. */
    public static final int TAKEOFF = 62, K_POINT = 40, HILL_SIZE = 50, TRAP_IN = 150, TRAP_OUT = 250;

    public static double jumpY(double s) {
        if (s < 50) {
            return -.55 * s;
        }
        if (s < TAKEOFF) {
            double u = s - 50;
            return -27.5 - .55 * u + .45 / 24 * u * u;
        }
        double lip = -31.4, u = s - TAKEOFF;
        if (u < 10) {
            return lip - 3.5 - .2 * u - .0225 * u * u;
        }
        double land = lip - 7.75;
        if (u < 68) {
            return land - .65 * (u - 10);
        }
        double low = land - .65 * 58, v = u - 68;
        if (v < 40) {
            return low - .65 * v + .65 / 80 * v * v;
        }
        return low - 13 - .03 * (v - 40);
    }

    public static double klY(double s) {
        if (s < TRAP_IN) {
            return -.7 * s;
        }
        double a = -.7 * TRAP_IN;
        if (s < TRAP_OUT) {
            return a - .28 * (s - TRAP_IN);
        }
        double b = a - .28 * (TRAP_OUT - TRAP_IN), u = s - TRAP_OUT;
        if (u < 90) {
            return b - .28 * u + .28 / 180 * u * u;
        }
        return b - 12.6 - .02 * (u - 90);
    }

    /** Big air: one enormous kicker. */
    public static double airY(double s) {
        if (s < 70) {
            return -.62 * s;
        }
        if (s < 84) {
            double u = s - 70;
            return -43.4 - .62 * u + 1.27 / 28 * u * u;
        }
        double lip = -43.2;
        if (s < 100) {
            return lip - 6;
        }
        if (s < 150) {
            return lip - 6 - .62 * (s - 100);
        }
        double u = s - 150;
        return lip - 37 - (u < 40 ? .62 * u - .62 / 80 * u * u : 12.4 + .02 * (u - 40));
    }

    /** Courses in front of the main village. */
    Object[][] mainStadium() {
        return switch (resort.kind) {
            case FREESTYLE ->
                new Object[][] {{Resort.Type.PARK, "Snowpark XL", 430, .3}, {Resort.Type.PIPE, "Superpipe", 190, .24},
                    {Resort.Type.AIR, "Big Air", 260, .3},
                    {Resort.Type.CROSS, "Boardercross", 440, .31}, {Resort.Type.SLALOM, "Parallel Slalom", 300, .27},
                    {Resort.Type.PARK, "Beginner Snowpark", 330, .24}};
            case GLACIER ->
                new Object[][] {{Resort.Type.SPEED, "Speed Skiing", 430, .4}, {Resort.Type.GIANT_SLALOM, "Glacier Super-G", 560, .4},
                    {Resort.Type.SLALOM, "Serac Slalom", 390, .38}, {Resort.Type.PARK, "Summer Park", 380, .3}};
            case NORDIC -> new Object[][] {{Resort.Type.JUMP, "K 40 Ski Jump", 240, .42}, {Resort.Type.SLALOM, "Nordic Slalom", 330, .26},
                {Resort.Type.JUMP, "Training Ski Jump", 240, .42}};
            case BEGINNER -> new Object[][] {{Resort.Type.SLALOM, "Duckling Slalom", 180, .17}, {Resort.Type.PARK, "Pocket Park", 200, .16}};
            case FAMILY -> new Object[][] {{Resort.Type.SLALOM, "Bear Cub Slalom", 300, .22}, {Resort.Type.PARK, "Mini Park", 300, .2},
                {Resort.Type.GIANT_SLALOM, "Family Giant Slalom", 330, .24}};
            case FREERIDE -> new Object[][] {{Resort.Type.SPEED, "Speed Skiing", 430, .4}, {Resort.Type.CROSS, "Couloir Cross", 440, .36},
                {Resort.Type.AIR, "Big Air", 260, .34}};
            default -> new Object[][] {{Resort.Type.GIANT_SLALOM, "Giant Slalom", 420, .35}, {Resort.Type.SLALOM, "Slalom", 390, .34},
                {Resort.Type.CROSS, "Boardercross", 440, .33},
                {Resort.Type.PARK, "Snowpark", 420, .32}, {Resort.Type.JUMP, "K 40 Ski Jump", 240, .42}};
        };
    }

    /** And the smaller set of the second village. */
    Object[][] smallStadium() {
        return switch (resort.kind) {
            case FREESTYLE -> new Object[][] {{Resort.Type.PARK, "Locals' Park", 400, .3}, {Resort.Type.SLALOM, "Riders' Slalom", 320, .28},
                {Resort.Type.PIPE, "Mini Pipe", 190, .22}};
            case GLACIER ->
                new Object[][] {{Resort.Type.GIANT_SLALOM, "Hamlet Giant Slalom", 420, .35}, {Resort.Type.PARK, "Crevasse Park", 360, .3}};
            case NORDIC ->
                new Object[][] {{Resort.Type.PARK, "Boreal Park", 300, .22}, {Resort.Type.GIANT_SLALOM, "Birch Giant Slalom", 330, .25}};
            case BEGINNER -> new Object[][] {{Resort.Type.SLALOM, "Penguin Slalom", 180, .16}};
            case FAMILY ->
                new Object[][] {{Resort.Type.SLALOM, "Snowflake Slalom", 300, .2}, {Resort.Type.CROSS, "Marmot Cross", 320, .22}};
            case FREERIDE -> new Object[][] {{Resort.Type.PARK, "Wild Park", 360, .32}, {Resort.Type.SLALOM, "Crest Slalom", 360, .36}};
            default ->
                new Object[][] {{Resort.Type.PARK, "Hamlet Park", 340, .27}, {Resort.Type.SLALOM, "Parallel Star Stadium", 330, .28}};
        };
    }

    /** Courses of each stadium. */
    final List<List<Resort.Path>> lanes = new ArrayList<>();

    /** Lanes of a stadium side by side; returns its half width. */
    double stadium(int[] v, Object[][] want) {
        List<Resort.Path> mine = new ArrayList<>();
        lanes.add(mine);
        double total = 0;
        for (Object[] o : want) {
            total += span((Resort.Type) o[0]) * 2 + 20;
        }
        double u = -total / 2;
        for (Object[] o : want) {
            Resort.Type t = (Resort.Type) o[0];
            u += span(t) + 10;
            mine.add(lane(t, (String) o[1], u, (Integer) o[2], (Double) o[3], v));
            u += span(t) + 10;
        }
        return total / 2 + 18;
    }

    private static double span(Resort.Type t) {
        return t == Resort.Type.CROSS ? 34 : t.half;
    }

    /** The sled run leaves from the lift of the second stadium and ends in the village it came from. */
    void luge(int[] v, int number, double stadium, Resort.Lift lift) {
        int face = v[2];
        double fx = Resort.DIR[face][0], fz = Resort.DIR[face][1], x = lift.x2() + fx * 8 - fz * 30, z = lift.z2() + fz * 8 + fx * 30;
        double[][] p = ResortDraft.relax(resort.draft.join(resort.draft.march(x, z, .17, 95, face, .3, .93, stadium, .1, .3),
            v[0] - fx * 52 - fz * 66, v[1] - fz * 52 + fx * 66), 4);
        resort.draft.add(Resort.Type.LUGE, "Sled Run", number, 0, p, resort.draft.heights(p, 4, .4, .05, resort.yb));
        resort.structs
            .add(new Resort.Struct("start_hut", (int) p[0][0] + 4, -999, (int) p[0][1] + 4, face, resort.paths.size() - 1, "Sled Run", 4));
    }

    /** Cross-country loop on the flat ground around the village. */
    void loop(int[] v, double r, int k) {
        int n = (int) (r * 2 * PI / 6);
        double[][] p = new double[n + 1][];
        double[] y = new double[n + 1];
        double ox = v[0] + Resort.DIR[v[2]][0] * 40, oz = v[1] + Resort.DIR[v[2]][1] * 40;
        for (int q = 0; q <= n; q++) {
            double a = q * 2 * PI / n, w = r * (1 + .16 * sin(3 * a + k) + .07 * sin(7 * a));
            p[q] = new double[] {ox + w * cos(a), oz + w * sin(a) * .8};
            y[q] = max(resort.yb, min(resort.yb + 16, resort.shape.mount(p[q][0], p[q][1])));
        }
        for (int s = 0; s < 14; s++) {
            for (int q = 0; q <= n; q++) {
                y[q] = (y[floorMod(q - 1, n)] + y[q] + y[floorMod(q + 1, n)]) / 3;
            }
        }
        resort.draft.add(Resort.Type.NORDIC_TRACK, T.pack("Nordic Loop %s", k + 1), k + 1, k, p, y);
        if (k == 0) {
            range(resort.paths.get(resort.paths.size() - 1), ox, oz);
        }
    }

    /** Shooting range of the biathlon, outside the first loop, where the ground is the most even. */
    private void range(Resort.Path loop, double ox, double oz) {
        double least = 1e18;
        int[] best = null;
        for (double at = loop.length() * .3; at < loop.length() * .7; at += 8) {
            double[] q = loop.point(at);
            int out = ResortDraft.facing(q[0] - ox, q[2] - oz);
            double far = loop.half + 22;
            int x = (int) floor(q[0] + Resort.DIR[out][0] * far), z = (int) floor(q[2] + Resort.DIR[out][1] * far);
            double mx = q[0] + Resort.DIR[out][0] * (far - 8), mz = q[2] + Resort.DIR[out][1] * (far - 8);
            if (resort.draft.crowded(mx, mz, loop, 12)) {
                continue;
            }
            double cost = abs(resort.shape.mount(x, z) - q[1]) * 2 + abs(resort.shape.mount(mx, mz) - q[1])
                + (1 - abs(-q[4] * Resort.DIR[out][0] + q[3] * Resort.DIR[out][1])) * 30;
            if (cost < least) {
                least = cost;
                best = new int[] {x, (int) floor(q[1]), z, (out + 2) & 3, (int) mx, (int) mz};
            }
        }
        if (best == null) {
            return;
        }
        resort.pads.add(new Resort.Pad(best[4] + .5, best[5] + .5, 12, best[1], 12, 1));
        resort.structs.add(new Resort.Struct("biathlon", best[0], best[1], best[2], best[3], 0, resort.name, 24));
    }

    /** Benches, signs, cairns and shelters along a trail. */
    void dress(Resort.Path p, double every) {
        int n = 0;
        for (double s = 40; s < p.length() - 30; s += every, n++) {
            double[] q = p.point(s);
            double sx = -q[4] * 3.4, sz = q[3] * 3.4;
            String what = n % 4 == 1 ? "bench" : n % 4 == 3 ? "cairn" : "waymark";
            resort.structs.add(new Resort.Struct(what, (int) floor(q[0] + sx), -999, (int) floor(q[2] + sz), ResortDraft.facing(-sx, -sz),
                (int) s, p.name, 3));
        }
    }

    void link(double[][] p, double start, int[] v, Resort.Path from) {
        int f = v[2], side = resort.draft.random.nextBoolean() ? 18 : -18;
        p = ResortDraft.relax(ResortDraft.unloop(resort.draft.join(p, v[0] - Resort.DIR[f][0] * 34 + Resort.DIR[f][1] * side,
            v[1] - Resort.DIR[f][1] * 34 - Resort.DIR[f][0] * side), 16), 2);
        int n = p.length;
        double[] y = new double[n];
        for (int k = 0; k < n; k++) {
            y[k] = max(resort.yb, (resort.shape.mount(p[max(0, k - 1)][0], p[max(0, k - 1)][1]) + resort.shape.mount(p[k][0], p[k][1])
                + resort.shape.mount(p[min(n - 1, k + 1)][0], p[min(n - 1, k + 1)][1])) / 3);
        }
        y[0] = start;
        y[n - 1] = resort.yb;
        // Reachable from both ends: no step is ever steeper than a stair.
        for (int k = 1; k < n; k++) {
            double d = hypot(p[k][0] - p[k - 1][0], p[k][1] - p[k - 1][1]);
            y[k] = max(y[k - 1] - .62 * d, min(y[k - 1] + .5 * d, y[k]));
        }
        for (int k = n - 2; k >= 0; k--) {
            double d = hypot(p[k][0] - p[k + 1][0], p[k][1] - p[k + 1][1]);
            y[k] = max(y[k + 1] - .62 * d, min(y[k + 1] + .7 * d, y[k]));
        }
        y[0] = start;
        resort.draft.add(Resort.Type.TRAIL, T.pack("Back from %s", from.name), 9, 1, p, y);
    }
}
