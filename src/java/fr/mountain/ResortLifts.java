package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Places the lifts of a resort, and finds room for its sled on rails. */
final class ResortLifts {
    private final Resort resort;

    ResortLifts(Resort resort) {
        this.resort = resort;
    }

    private Coaster.Site site;
    volatile Coaster coaster;
    private volatile boolean coasterPlanned;

    /** Looks for a clear and even slope beside everything else for the sled on rails, on the sunny side if it can. */
    void findCoaster() {
        double least = 1e18;
        List<double[]> busy = new ArrayList<>();
        for (Resort.Path p : resort.paths) {
            for (int k = 0; k < p.x.length; k++) {
                busy.add(new double[] {p.x[k], p.z[k], p.half + 7});
            }
        }
        for (Resort.Pad p : resort.pads) {
            busy.add(new double[] {p.x(), p.z(), p.r() + 8});
        }
        for (Resort.Crag q : resort.crags) {
            busy.add(new double[] {q.x(), q.z(), q.half() + 16});
        }
        for (Resort.Lift l : resort.lifts) {
            for (double t = 0; t <= 1; t += .02) {
                busy.add(new double[] {mix(l.x1(), l.x2(), t), mix(l.z1(), l.z2(), t), 14});
            }
        }
        for (int v = 2; v >= 0; v--) {
            for (int beside = -1; beside <= 1; beside += 2) {
                for (double u = 40; u < 420; u += 20) {
                    for (double foot = resort.radius - 30; foot > resort.radius * .45; foot -= 45) {
                        int f = resort.villages[v][2], up = (f + 2) & 3;
                        double fx = Resort.DIR[f][0], fz = Resort.DIR[f][1];
                        double x = resort.cx + fx * foot - fz * u * beside, z = resort.cz + fz * foot + fx * u * beside;
                        if (hypot(x - resort.cx, z - resort.cz) > resort.radius - 24) {
                            continue;
                        }
                        for (int side = -1; side <= 1; side += 2) {
                            var s = new Coaster.Site((int) floor(x), (int) floor(resort.shape.broad(x, z)), (int) floor(z), up, side);
                            double cost = (2 - v) * 60 + u * .15 + (resort.radius - foot) * .12;
                            double rise = resort.shape.broad(s.worldX(Coaster.reach(), 20), s.worldZ(Coaster.reach(), 20)) - s.y();
                            if (rise < 44 || rise > 126) {
                                continue;
                            }
                            for (double a = 0; a <= Coaster.reach() && cost < least; a += 16) {
                                for (double b = 0; b <= Coaster.breadth(); b += 15) {
                                    double e = abs(resort.shape.mount(s.worldX(a, b), s.worldZ(a, b)) - s.y() - rise * a / Coaster.reach());
                                    cost += max(0, e - 3) * 1.2;
                                }
                            }
                            if (cost >= least) {
                                continue;
                            }
                            boolean free = true;
                            for (double[] o : busy) {
                                double dx = o[0] - s.x(), dz = o[1] - s.z(), a = dx * Resort.DIR[up][0] + dz * Resort.DIR[up][1],
                                    b = (dx * Resort.DIR[up][1] - dz * Resort.DIR[up][0]) * side;
                                if (Coaster.covers(a, b, o[2])) {
                                    free = false;
                                    break;
                                }
                            }
                            // The land itself, flattened around the station as it will be.
                            if (free && Coaster.fits(s, (px, pz) -> 1 + mix(s.y(), resort.shape.mount(px, pz),
                                smooth((hypot(px - s.x(), pz - s.z()) - 12) / 14)))) {
                                least = cost;
                                site = s;
                            }
                        }
                    }
                }
            }
        }
        if (site == null) {
            return;
        }
        resort.pads.add(new Resort.Pad(site.x() + .5, site.z() + .5, 12, site.y(), 14, 1));
        resort.structs.add(new Resort.Struct("coaster", site.x(), site.y(), site.z(), site.dir(), site.side(), resort.name, 14));
    }

    /** The sled on rails of this resort, or null. */
    Coaster coaster() {
        if (!coasterPlanned && site != null) {
            synchronized (site) {
                if (!coasterPlanned) {
                    coaster = Coaster.plan(resort.seed, site);
                    coasterPlanned = true;
                }
            }
        }
        return coaster;
    }

    /** The same without waiting for it. */
    Coaster coasterLater() {
        if (!coasterPlanned && site != null && !asked) {
            asked = true;
            java.util.concurrent.CompletableFuture.runAsync(this::coaster);
        }
        return coaster;
    }

    private boolean asked;

    /** The lift of a stadium lands above all its starts, and a groomed way goes from there to each of them. */
    Resort.Lift stadium(int[] v, double half, String name, List<Resort.Path> lanes) {
        int d = v[2], u = (int) half + 40;
        double fx = Resort.DIR[d][0], fz = Resort.DIR[d][1], first = 1e9, high = 0, least = 1e18, tx = 0, tz = 0;
        for (Resort.Path p : lanes) {
            first = min(first, (p.x[0] - resort.cx) * fx + (p.z[0] - resort.cz) * fz);
            high = max(high, p.y[0]);
        }
        double x = v[0] - fx * 66 - fz * u, z = v[1] - fz * 66 + fx * u;
        for (double q = first - 24; q > 84; q -= 12) {
            for (double w = half + 26; w < half + 130; w += 12) {
                double qx = resort.cx + fx * q - fz * w, qz = resort.cz + fz * q + fx * w, top = resort.shape.broad(qx, qz), len = hypot(qx - x, qz - z);
                double cost = (first - q) * .35 + abs(w - u) * .25 + max(0, high + 7 - top) * 30 + max(0, top - high - 30) * .8
                    + abs(resort.shape.mount(qx, qz) - top) * 3;
                for (double s = 20; s < len && cost < least; s += 12) {
                    double t = s / len;
                    cost += max(0, resort.shape.mount(mix(qx, x, t), mix(qz, z, t)) - mix(top, resort.yb, t) - 8) * .6;
                }
                if (cost < least) {
                    least = cost;
                    tx = qx;
                    tz = qz;
                }
            }
        }
        boolean calm = resort.kind == Resort.Kind.NORDIC || resort.kind == Resort.Kind.FAMILY || resort.kind == Resort.Kind.BEGINNER;
        raise(name, calm ? LiftKind.FIXED_CHAIR : LiftKind.CHAIR, 4, 14, v, u, -66, tx, tz);
        Resort.Lift made = resort.lifts.get(resort.lifts.size() - 1);
        resort.ways.starts(made, lanes);
        return made;
    }

    /** Every resort has its own mix of lifts: the way up, the hamlet, the stadium, the beginners, the sunny side. */
    void layLifts(int m, int h, int w, double stadium, double annexe) {
        int turn = floorMod(resort.i * 3 + resort.j, 3);
        LiftKind up = switch (resort.kind) {
            case CLASSIC -> new LiftKind[] {LiftKind.GONDOLA, LiftKind.TRI_CABLE, LiftKind.FUNITEL}[turn];
            case FREESTYLE -> turn == 0 ? LiftKind.FUNITEL : LiftKind.GONDOLA;
            case GLACIER -> LiftKind.CABLE_CAR;
            case BEGINNER -> LiftKind.PULSED;
            case FAMILY -> turn == 0 ? LiftKind.PULSED : LiftKind.GONDOLA;
            case FREERIDE -> turn == 0 ? LiftKind.BI_CABLE : LiftKind.CABLE_CAR;
            default -> LiftKind.GONDOLA;
        };
        String title = switch (up) {
            case CABLE_CAR -> "%s Cable Car";
            case TRI_CABLE, BI_CABLE -> "%s Tricable";
            case FUNITEL -> "%s Funitel";
            default -> "%s Gondola";
        };
        int seats = up == LiftKind.GONDOLA ? resort.kind == Resort.Kind.FAMILY ? 6 : resort.kind == Resort.Kind.CLASSIC ? 10 : 8
            : up == LiftKind.CABLE_CAR && resort.kind == Resort.Kind.FREERIDE ? 40 : up.usualSeats();
        lift(T.pack(title, resort.name), up, seats, turn == 0 ? 14 : 11, resort.villages[0], -34, -66,
            resort.villagePlans.crown(-8, -26)[0], resort.villagePlans.crown(-8, -26)[1]);
        LiftKind side = switch (resort.kind) {
            case FREERIDE, NORDIC, FAMILY, BEGINNER -> LiftKind.FIXED_CHAIR;
            case CLASSIC -> turn == 2 ? LiftKind.MIXED : LiftKind.CHAIR;
            default -> LiftKind.CHAIR;
        };
        // Whichever side it comes from, the second lift never lands on the first one, nor under its cables.
        int[] far = (h - m & 3) == 1 ? resort.villagePlans.crown(14, 26) : resort.villagePlans.crown(-42, -26);
        lift(
            T.pack(side == LiftKind.MIXED ? "%s Combi Lift" : "%s Chairlift",
                Resort.RUN_NAMES[floorMod(resort.i + resort.j, Resort.RUN_NAMES.length)]),
            side,
            side == LiftKind.MIXED ? 6
                : resort.kind == Resort.Kind.FREERIDE ? 2 : side == LiftKind.FIXED_CHAIR ? 4 : resort.kind == Resort.Kind.FREESTYLE ? 8 : 6,
            floorMod(resort.i + resort.j * 2, 3) == 0 ? 1 : 11, resort.villages[1], -30, -66, far[0], far[1]);
        if (resort.kind == Resort.Kind.BEGINNER) {
            // The snow garden: carpets and a rope for the smallest, side by side in front of the school.
            tow("Beginners' Carpet", LiftKind.CARPET, 1, 3, resort.villages[0], 90, .2, stadium + 14);
            tow("Snow Garden Carpet", LiftKind.CARPET, 1, 5, resort.villages[0], 70, .16, stadium + 34);
            tow("Teddy Rope Tow", LiftKind.ROPE_TOW, 1, 4, resort.villages[0], 90, .2, stadium + 54);
            tow("Snowflake Drag Lift", LiftKind.BUTTON_REEL, 1, 1, resort.villages[1], 150, .3, annexe + 16);
            return;
        }
        // The sunny side: an old funicular climbs to the balcony where the paths start.
        if (resort.kind == Resort.Kind.CLASSIC || resort.kind == Resort.Kind.GLACIER) {
            railway(T.pack("%s Funicular", resort.name), LiftKind.FUNICULAR, resort.kind == Resort.Kind.GLACIER ? 160 : 80,
                resort.villages[2]);
        }
        // Beginners and short climbs back: surface lifts on a track of their own.
        tow("Beginners' Carpet", LiftKind.CARPET, 1, 3, resort.villages[0], 110, .24, stadium + 20);
        tow(T.pack("%s Drag Lift", Resort.RUN_NAMES[floorMod(resort.i * 5 + resort.j + 7, Resort.RUN_NAMES.length)]),
            switch (resort.kind) {
                case GLACIER -> LiftKind.T_BAR;
                case FREESTYLE, CLASSIC -> LiftKind.DETACHABLE_PLATTER;
                case FREERIDE -> LiftKind.PLATTER;
                case NORDIC -> LiftKind.ROPE_TOW;
                default -> LiftKind.BUTTON_REEL;
            },
            resort.kind == Resort.Kind.GLACIER ? 2 : 1, turn == 0 ? 4 : 5, resort.villages[1],
            resort.kind == Resort.Kind.NORDIC ? 150 : 280, .5, annexe + 16);
    }

    /** Rails ask for an even slope: the top station goes where the ground between is the smoothest. */
    void railway(String title, LiftKind car, int seats, int[] v) {
        int d = v[2];
        double fx = Resort.DIR[d][0], fz = Resort.DIR[d][1], least = 1e18, tx = 0, tz = 0;
        double x = v[0] - fx * 66 + fz * 84, z = v[1] - fz * 66 - fx * 84;
        for (double far = .3; far < .78; far += .03) {
            for (double u = -84 - resort.radius * .05; u <= -84 + resort.radius * .05; u += 8) {
                double qx = resort.cx + fx * resort.radius * far - fz * u, qz = resort.cz + fz * resort.radius * far + fx * u,
                    len = hypot(qx - x, qz - z),
                    top = resort.shape.broad(qx, qz), pitch = (top - resort.yb) / len;
                if (len < 360 || hypot(qx - resort.cx, qz - resort.cz) < 130 || abs(u + 84) > len * .046) {
                    continue;
                }
                double cost = max(0, pitch - LiftPlanner.steepest(car) * .8) * 4000 - (top - resort.yb) * .12
                    + abs(resort.shape.mount(qx, qz) - top) * 5,
                    before = 0;
                for (double s = 24; s < len - 12 && cost < least; s += 12) {
                    double over = resort.shape.mount(x + (qx - x) * s / len, z + (qz - z) * s / len) - resort.yb - pitch * s;
                    cost += over > 0 ? over * .5 + max(0, over - before - 4) * 6 : -over * .12;
                    cost += max(0, pitch + (over - before) / 12 - LiftPlanner.steepest(car)) * 90;
                    before = over;
                }
                for (Resort.Pad o : resort.pads) {
                    if (hypot(qx - o.x(), qz - o.z()) < o.r() + 30) {
                        cost += 400;
                    }
                }
                for (Resort.Path o : resort.paths) {
                    for (int s = 0; s < o.x.length; s += 2) {
                        if (hypot(qx - o.x[s], qz - o.z[s]) < o.half + 20) {
                            cost += 200;
                            break;
                        }
                    }
                }
                if (cost < least) {
                    least = cost;
                    tx = qx;
                    tz = qz;
                }
            }
        }
        // Too rugged for rails: no railway at all rather than an absurd one.
        if (least < 400) {
            lift(title, car, seats, 14, v, -84, -66, tx, tz);
        }
    }

    /** A surface lift straight up the slope beside the courses, where it disturbs the least. */
    private void tow(String name, LiftKind car, int seats, int color, int[] v, double length, double steepest, double from) {
        int d = v[2], n = (int) (length / 6);
        double fx = Resort.DIR[d][0], fz = Resort.DIR[d][1], least = 1e18, foot = resort.radius - 62;
        double[][] line = null;
        double[] level = null;
        for (int side = -1; side <= 1; side += 2) {
            for (double u = from; u < from + 170; u += 14) {
                for (double q = foot; q > resort.radius * .35 + length; q -= 40) {
                    double[][] p = new double[n + 1][];
                    for (int k = 0; k <= n; k++) {
                        double at = q - length + length * k / n;
                        p[k] = new double[] {resort.cx + fx * at - fz * u * side + .5, resort.cz + fz * at + fx * u * side + .5};
                    }
                    double[] y = resort.draft.heights(p, 4, steepest, .03, resort.yb);
                    double cost = (foot - q) * .4 + (u - from) * .05 + (y[0] - y[n] < length * .08 ? 60 : 0);
                    for (int k = 0; k <= n && cost < least; k += 2) {
                        {
                            double e = max(0, abs(y[k] - resort.shape.mount(p[k][0], p[k][1])) - 2);
                            cost += e * e * (k == 0 || k >= n - 1 ? 5 : 1);
                        }
                        for (Resort.Pad o : resort.pads) {
                            if (hypot(p[k][0] - o.x(), p[k][1] - o.z()) < o.r() + 12) {
                                cost += 60;
                            }
                        }
                        for (Resort.Lift o : resort.lifts) {
                            if (o.near((int) p[k][0], (int) p[k][1], 24)) {
                                cost += 90;
                                break;
                            }
                        }
                        for (Resort.Path o : resort.paths) {
                            for (int s = 0; s < o.x.length; s += 2) {
                                if (abs(p[k][0] - o.x[s]) < 40 && hypot(p[k][0] - o.x[s], p[k][1] - o.z[s]) < o.half + 10) {
                                    cost += 25;
                                    break;
                                }
                            }
                        }
                    }
                    if (cost < least) {
                        least = cost;
                        line = p;
                        level = y;
                    }
                }
            }
        }
        if (line == null) {
            return;
        }
        resort.draft.add(Resort.Type.TOW, name, 0, 0, line, level);
        int[] a = {(int) floor(line[n][0]), (int) floor(level[n]), (int) floor(line[n][1])},
            b = {(int) floor(line[0][0]), (int) floor(level[0]), (int) floor(line[0][1])};
        resort.pads.add(new Resort.Pad(a[0] + .5, a[2] + .5, 9, a[1], 12, 0));
        resort.pads.add(new Resort.Pad(b[0] + .5, b[2] + .5, 9, b[1], 14, 0));
        resort.lifts.add(new Resort.Lift(name, car, seats, color, a[0], a[1], a[2], b[0], b[1], b[2]));
        int f = ResortDraft.facing(b[0] - a[0], b[2] - a[2]);
        resort.structs.add(new Resort.Struct("lift_station", a[0], a[1], a[2], f, resort.lifts.size() * 2 - 2, name, 28));
        resort.structs.add(new Resort.Struct("lift_station", b[0], b[1], b[2], (f + 2) & 3, resort.lifts.size() * 2 - 1, name, 28));
    }

    void lift(String name, LiftKind car, int seats, int color, int[] v, int u, int back, double tx, double tz) {
        int d = v[2];
        int x = v[0] + Resort.DIR[d][0] * back - Resort.DIR[d][1] * u, z = v[1] + Resort.DIR[d][1] * back + Resort.DIR[d][0] * u;
        if (hypot(tx - resort.cx, tz - resort.cz) >= 60 && !car.ground()) {
            // Half-way up, the top station looks around for a shoulder: never at the foot of a cliff the line would have to jump.
            double least = 1e18, bx = tx, bz = tz;
            // It looks further away when every place nearby has a ridge in front of it.
            for (int reach = 3; reach <= 8 && (reach == 3 || least > 110); reach += 5) {
                for (int a = -reach; a <= reach; a++) {
                    for (int b = -reach; b <= reach; b++) {
                        double qx = tx + a * 22, qz = tz + b * 22, len = hypot(qx - x, qz - z), top = resort.shape.broad(qx, qz),
                            cost = hypot(a, b) * 3 + abs(resort.shape.bare(qx, qz) - top) * 2;
                        // The line should leave its stations straight.
                        double ahead = abs((qx - x) * Resort.DIR[d][0] + (qz - z) * Resort.DIR[d][1]),
                            aside = abs((qz - z) * Resort.DIR[d][0] - (qx - x) * Resort.DIR[d][1]);
                        if (aside < ahead * .6) {
                            cost += max(0, aside - ahead * LiftPlanner.lean(car) * .9) * 8;
                        }
                        for (double s = 20; s < 180 && s < len; s += 10) {
                            cost += max(0, resort.shape.bare(qx + (x - qx) * s / len, qz + (z - qz) * s / len) - top - 6) * 1.5;
                        }
                        for (Resort.Pad o : resort.pads) {
                            if (hypot(qx - o.x(), qz - o.z()) < o.r() + 26) {
                                cost += 300;
                            }
                        }
                        for (Resort.Path o : resort.paths) {
                            if (cost < least && (o.type.straight() || o.type == Resort.Type.LUGE)) {
                                for (int s = 0; s < o.x.length; s += 2) {
                                    if (hypot(qx - o.x[s], qz - o.z[s]) < o.half + 34) {
                                        cost += 200;
                                        break;
                                    }
                                }
                            }
                        }
                        if (cost < least) {
                            least = cost;
                            bx = qx;
                            bz = qz;
                        }
                    }
                }
            }
            tx = bx;
            tz = bz;
        }
        raise(name, car, seats, color, v, u, back, tx, tz);
    }

    /** Both stations of a lift, the ground they stand on, and the snow from the village to its gates. */
    private void raise(String name, LiftKind car, int seats, int color, int[] v, int u, int back, double tx, double tz) {
        int d = v[2], ya = resort.yb;
        int x = v[0] + Resort.DIR[d][0] * back - Resort.DIR[d][1] * u, z = v[1] + Resort.DIR[d][1] * back + Resort.DIR[d][0] * u;
        // Beyond the flat ground of the village the station stands on the slope as it is.
        if (abs(u) > 110) {
            ya = (int) max(resort.yb, min(resort.yb + 24, resort.shape.broad(x, z)));
        }
        int ty = (int) floor(hypot(tx - resort.cx, tz - resort.cz) < 60 ? resort.yp : resort.shape.broad(tx, tz));
        int hx = (int) floor(tx), hz = (int) floor(tz);
        resort.pads.add(new Resort.Pad(x + .5, z + .5, 18, ya, car.ground() ? 18 : 32, 1));
        if (ty != resort.yp) {
            resort.pads.add(new Resort.Pad(hx + .5, hz + .5, 19, ty, 26, 1));
        }
        // Two blocks above the snow at the top: riders leave a chair down a ramp.
        int rise = car.family == LiftKind.Family.CHAIR ? 2 : 0;
        resort.lifts.add(new Resort.Lift(name, car, seats, color, x, ya, z, hx, ty + rise, hz));
        // Groomed snow from the village square to the gates: nobody walks to a chairlift in the grass.
        if (!resort.summerKind() && car.family != LiftKind.Family.RAIL) {
            double[][] way = {{x + .5, z + .5}, {v[0] + Resort.DIR[d][0] * (back + 4) + .5, v[1] + Resort.DIR[d][1] * (back + 4) + .5},
                {v[0] - Resort.DIR[d][0] * 30 + .5, v[1] - Resort.DIR[d][1] * 30 + .5}};
            List<double[]> p = new ArrayList<>();
            for (int k = 0; k < 2; k++) {
                for (int q = 0; q < 8; q++) {
                    p.add(new double[] {mix(way[k][0], way[k + 1][0], q / 8.0), mix(way[k][1], way[k + 1][1], q / 8.0)});
                }
            }
            p.add(way[2]);
            double[] level = new double[p.size()];
            for (int k = 0; k < level.length; k++) {
                level[k] = mix(ya, resort.yb, min(1, k / 8.0));
            }
            resort.draft.add(Resort.Type.TOW, name, 0, 0, p.toArray(new double[0][]), level);
        }
        int f = ResortDraft.facing(hx - x, hz - z);
        resort.structs.add(new Resort.Struct("lift_station", x, ya, z, f, resort.lifts.size() * 2 - 2, name, 28));
        resort.structs.add(new Resort.Struct("lift_station", hx, ty + rise, hz, (f + 2) & 3, resort.lifts.size() * 2 - 1, name, 28));
    }

    /** Kinds of lift found in the resorts. */
    static final List<LiftKind> LIFTS = List.of(LiftKind.CHAIR, LiftKind.GONDOLA, LiftKind.CABLE_CAR, LiftKind.TRI_CABLE, LiftKind.FUNITEL,
        LiftKind.PULSED, LiftKind.BI_CABLE, LiftKind.MIXED,
        LiftKind.FIXED_CHAIR, LiftKind.FUNICULAR, LiftKind.RACK_RAILWAY, LiftKind.CARPET, LiftKind.DETACHABLE_PLATTER, LiftKind.PLATTER,
        LiftKind.BUTTON_REEL, LiftKind.T_BAR, LiftKind.ROPE_TOW);
    private final Map<Resort.Lift, LiftTrack.Head[]> cables = new ConcurrentHashMap<>();

    /** Supports of a lift, stations included. */
    LiftTrack.Head[] cable(Resort.Lift l) {
        var c = cables.get(l);
        if (c == null) {
            c = LiftPlanner.plan(resort.seed, resort, l);
            cables.put(l, c);
        }
        return c;
    }
}
