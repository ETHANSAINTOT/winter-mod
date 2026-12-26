package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;

/** Cuts the runs, waters, pads and walls of a resort into the ground, column by column. */
final class ResortCarver {
    private final Resort resort;

    ResortCarver(Resort resort) {
        this.resort = resort;
    }

    // ---- Carving -------------------------------------------------------------
    static final int[] KICKERS = {140, 195, 330, 380};
    public static final int[] RAILS = {40, 82, 126, 172}, RAIL_LENGTH = {10, 12, 8, 14};

    /** Shape of a course above its base line, at s from the start and lat from its axis. */
    static double shape(Resort.Near n) {
        double s = n.s, lat = n.lat;
        switch (n.path.type) {
            case SLALOM, GIANT_SLALOM:
                return .5 * sin(2 * PI * s / 47) * smooth(s / 20);
            case CROSS: {
                double y = .9 * sin(2 * PI * s / 9)
                    * (smooth((s - 60) / 6) * smooth((110 - s) / 6) + smooth((s - 230) / 6) * smooth((280 - s) / 6));
                for (int k : KICKERS) {
                    double u = s - k;
                    if (u >= 0 && u < 20) {
                        y += u < 7 ? 2.2 * u / 7 : u < 12 ? 2.2 : 2.2 * (1 - (u - 12) / 8);
                    }
                }
                return y + max(-3, min(3, -lat * n.bend * 70));
            }
            case PARK: {
                double len = n.path.length();
                if (lat < -9) {
                    double[] at = {50, 105, 165, 235, 300}, size = {2, 3, 4.5, 3.5, 5};
                    for (int i = 0; i < at.length; i++) {
                        double v = s - at[i], h = size[i], ramp = 3 * h, land = 2.2 * h;
                        if (at[i] > len - 60 || v < 0) {
                            continue;
                        }
                        if (v < ramp) {
                            return h * v / ramp;
                        }
                        if (v < ramp + 6) {
                            return h;
                        }
                        if (v < ramp + 6 + land) {
                            return h * (1 - (v - ramp - 6) / land);
                        }
                    }
                    return 0;
                }
                if (lat > 9) {
                    return .85 * sin(2 * PI * s / 7) * cos(2 * PI * lat / 7) * smooth((s - 12) / 8) * smooth((len - 20 - s) / 10);
                }
                return 0;
            }
            case PIPE: {
                double w = abs(lat);
                return (w <= 4 ? 0 : 5.5 * ResortShape.sq(min(1, (w - 4) / 7))) * smooth((s - 14) / 8)
                    * smooth((n.path.length() - 14 - s) / 8);
            }
            case BIKE: {
                // Banked turns, then a jump or a pair of rollers on every straight.
                double berm = max(-1.1, min(1.1, -lat * n.bend * 22));
                if (s < 24 || s > n.path.length() - 34) {
                    return berm;
                }
                double u = s % 58, big = 1 + .45 * n.path.color, straight = smooth((.03 - abs(n.bend)) / .02);
                if ((int) (s / 58) % 2 == 0) {
                    return berm + straight * (u < 7 ? big * u / 7 : u < 11 ? big : u < 20 ? big * (20 - u) / 9 : 0);
                }
                return berm + straight * (u < 24 ? .5 - .5 * cos(2 * PI * u / 12) : 0);
            }
            case LUGE:
                return .28 * lat * lat * .5 + max(-2.4, min(2.4, -lat * n.bend * 34));
            default:
                return 0;
        }
    }

    static double half(Resort.Near n) {
        return n.path.type == Resort.Type.JUMP ? (n.s < ResortRuns.TAKEOFF ? 3.5 : n.s < 130 ? 15 : 20) : n.path.half;
    }

    /** What a big mountain makes of a column. */
    static final class Cut {
        double h;
        Surface skin = Surface.NATURAL;
        Relief.Biome biome;
        int water = Atlas.DRY, lip = Atlas.DRY, marker, snow, feature, deck = -999, color, number;
        boolean wild = true;
        double heat;
        Resort.Near on;
    }

    Cut carve(int x, int z, double natural, Relief.Biome wildBiome, int wildSnow, double wildHeat) {
        resort.ready();
        double px = x + .5, pz = z + .5, r = hypot(px - resort.cx, pz - resort.cz);
        double in = resort.shape.inside(px, pz, r);
        Cut c = new Cut();
        double body = resort.shape.mount(px, pz);
        c.h = mix(natural, body, in);
        c.biome = wildBiome;
        c.snow = wildSnow;
        c.heat = wildHeat;
        boolean green = resort.shape.summer(px, pz);
        double t = (c.h - resort.yb) / (resort.yp - resort.yb);
        if (in > .5) {
            if (resort.kind == Resort.Kind.TITAN) {
                double n = c.h + 190 * grad(resort.seed + 520, x, z, 330) + 50 * grad(resort.seed + 521, x, z, 60);
                c.snow = (int) max(Climates.LOWEST, min(Climates.HIGHEST,
                    Climates.line(resort.seed, x, z) + 90 * grad(resort.seed + 523, x, z, 260) + 40 * grad(resort.seed + 524, x, z, 50)));
                boolean cold = c.h >= c.snow;
                c.biome = n >= 4300 ? Relief.Biome.ROOF
                    : c.h >= Climates.HIGHEST || n >= 3000 || cold && n >= 2450 ? Relief.Biome.ETERNAL_SNOW
                        : cold ? Relief.Biome.SNOW_FOREST
                            : n < 1950 ? Relief.Biome.FOOTHILLS : n < 2550 ? Relief.Biome.GRASSLAND : Relief.Biome.SCREE;
                if (c.biome == Relief.Biome.SNOW_FOREST && grad(resort.seed + 525, x, z, 62) > -.2) {
                    c.feature = Relief.GROVE;
                }
            } else {
                c.biome = green ? Relief.Biome.SUMMER : resort.kind.biome;
                c.snow = green ? Climates.HIGHEST : Climates.LOWEST;
            }
        }
        if (c.biome.domain() && t < .72 && grad(resort.seed + 525, x, z, 62) > .02 + .5 * t) {
            c.feature = Relief.GROVE;
        }
        List<Resort.Near> near = resort.near(px, pz);
        Resort.Near best = null;
        // Water first: the bed is cut and banked, everything else crosses above.
        for (Resort.Near n : near) {
            if (n.path.type.water() && (best == null || n.d - n.path.half < best.d - best.path.half)) {
                best = n;
            }
        }
        if (best != null) {
            water(c, best, x, z);
        }
        boolean wet = c.water > Atlas.DRY;
        // Runs and trails blend by their distance; a course overrides whatever crosses it.
        double sum = 0, acc = 0, k = 0;
        Resort.Near top = null;
        double rank = 1e9;
        for (Resort.Near n : near) {
            Resort.Type ty = n.path.type;
            if (ty.water()) {
                continue;
            }
            // Past its finish a course is only a bank, and the way back to the village goes down it.
            double hw = ty.straight() && n.s > n.path.length() - .05 && n.d > 1 ? 0 : half(n), y = n.y + (n.d < hw + 2 ? shape(n) : shapeEdge(n, hw));
            double gap = n.d - hw, fade = n.path.reach - n.path.half;
            if (gap >= fade) {
                continue;
            }
            double w = gap <= 0 ? 1 : ResortShape.sq(1 - gap / fade);
            double weight = w * w
                * (ty == Resort.Type.TRAIL ? .02 : ty == Resort.Type.BIKE ? .5
                    : ty == Resort.Type.TOW && gap <= 0 ? 30 : ty == Resort.Type.RUN || ty == Resort.Type.TOW || ty == Resort.Type.NORDIC_TRACK ? 1 : gap <= 0 ? 1e4 : 3)
                * (gap <= 0 ? 1 + (hw - n.d) / max(1, hw) * 4 : 1);
            sum += weight;
            acc += weight * y;
            k = max(k, gap <= 0 ? 1 : smooth(1 - gap / fade));
            double order = gap
                + (ty.straight() ? -200
                    : ty == Resort.Type.LUGE ? -100 : ty == Resort.Type.TRAIL ? n.path.number == 9 && n.s < 120 ? -50 : 20 : 0);
            if (gap <= 0 && order < rank) {
                rank = order;
                top = n;
            }
        }
        if (sum > 0 && !wet) {
            double y = acc / sum;
            boolean trail = top != null && top.path.type == Resort.Type.TRAIL;
            c.h = mix(c.h, y, k);
            if (k > .55) {
                c.wild = k < .8 && !trail;
            }
            if (best != null && best.d < best.path.half + 8 && trail) {
                c.feature = 0;
            }
        }
        if (top != null) {
            if (wet) {
                if (top.path.type == Resort.Type.TRAIL || top.path.type == Resort.Type.BIKE || top.path.type == Resort.Type.RUN) {
                    c.deck = (int) floor(max(top.y, c.lip + (top.path.type == Resort.Type.RUN ? 2 : 1)));
                    c.marker = top.path.type == Resort.Type.RUN ? 9 : 8;
                }
            } else {
                skin(c, top, x, z);
            }
            c.on = top;
        }
        for (Resort.Pad p : resort.pads) {
            double d = hypot(px - p.x(), pz - p.z()) - p.r();
            if (d >= p.fade() || wet && d > 0) {
                continue;
            }
            if (top != null && d > 0 && top.path.type.straight()) {
                continue;
            }
            if (p.skin() == 0 && launched(near, p)) {
                continue;
            }
            double q = d <= 0 ? 1 : smooth(1 - d / p.fade());
            // Snow comes down into a village on a slope: its square never cuts off the end of a course.
            double ramp = p.r() < 60 || sum <= 0 || wet || resort.summerKind() ? p.y() : max(p.y(), mix(p.y(), acc / sum, k));
            if (ramp > p.y() + .7) {
                c.h = mix(c.h, ramp, q);
                if (d <= 0) {
                    c.wild = false;
                    c.feature = 0;
                    if (top == null) {
                        c.skin = Surface.RUN;
                        c.marker = 0;
                    }
                }
                continue;
            }
            c.h = mix(c.h, p.y(), q);
            if (d <= 0) {
                c.h = p.y();
                c.wild = false;
                c.water = c.lip = Atlas.DRY;
                c.marker = 0;
                c.deck = -999;
                c.feature = 0;
                c.skin = p.skin() < 2 && resort.summerKind() ? Surface.VILLAGE : p.skin() == 0 ? Surface.RUN : p.skin() == 1 ? Surface.PLAZA : p.skin() == 2 ? Surface.VILLAGE : Surface.PAD;
                if (p.skin() == 1 && top != null && top.path.type == Resort.Type.RUN) {
                    c.skin = Surface.RUN;
                }
            } else if (q > .6) {
                c.wild = false;
            }
        }
        for (Resort.Crag q : resort.crags) {
            crag(c, q, px, pz);
        }
        // The way out of a pool goes through whatever has been built around it.
        if (c.water <= Atlas.DRY) {
            for (Resort.Near n : near) {
                if (n.path.type == Resort.Type.TRAIL && n.path.number == 9 && n.s < 120 && n.d <= n.path.half + .6) {
                    double[] q = n.path.point(max(0, n.s));
                    c.h = q[1];
                    c.skin = Surface.TRAIL;
                    c.wild = false;
                    c.feature = 0;
                    c.marker = 0;
                    c.deck = -999;
                    c.water = c.lip = Atlas.DRY;
                    c.on = n;
                    break;
                }
            }
        }
        return c;
    }

    /** Past the starting line the slope of the course takes over from its flat start area. */
    private static boolean launched(List<Resort.Near> near, Resort.Pad p) {
        for (Resort.Near n : near) {
            if (n.s > .5 && n.path.type.straight() && hypot(n.path.x[0] - p.x(), n.path.z[0] - p.z()) < 10) {
                return true;
            }
        }
        return false;
    }

    private static double shapeEdge(Resort.Near n, double hw) {
        if (n.path.type == Resort.Type.PIPE) {
            return 5.5;
        }
        double keep = n.d, sign = n.lat;
        n.d = hw;
        n.lat = signum(sign) * hw;
        double y = shape(n);
        n.d = keep;
        n.lat = sign;
        return y;
    }

    private void skin(Cut c, Resort.Near n, int x, int z) {
        Resort.Type ty = n.path.type;
        Resort.Path p = n.path;
        double s = n.s;
        c.color = p.color;
        c.number = p.number;
        c.wild = false;
        if (ty == Resort.Type.TRAIL) {
            c.skin = Surface.TRAIL;
            return;
        }
        if (ty == Resort.Type.BIKE) {
            c.skin = Surface.BIKE_TRACK;
            c.feature = 0;
            return;
        }
        // The gullies of a giant are never groomed.
        if (resort.kind == Resort.Kind.TITAN) {
            if (c.h > 2600) {
                c.snow = -999;
            }
            return;
        }
        if (c.feature == Relief.GROVE) {
            c.feature = 0;
        }
        c.skin = ty == Resort.Type.LUGE || ty == Resort.Type.SPEED || ty == Resort.Type.JUMP && s < ResortRuns.TAKEOFF
            || ty == Resort.Type.AIR && s < 84 ? Surface.INRUN
                : Surface.RUN;
        if (c.biome == Relief.Biome.SUMMER && ty != Resort.Type.NORDIC_TRACK) {
            c.biome = resort.kind.biome;
        }
        if (ty == Resort.Type.JUMP) {
            double u = s - ResortRuns.TAKEOFF;
            if (abs(u - ResortRuns.K_POINT) < .5) {
                c.skin = Surface.K_LINE;
            } else if (abs(u - ResortRuns.HILL_SIZE) < .5) {
                c.skin = Surface.HS_LINE;
            }
        }
        // Piste markers on both edges, numbered down to the valley.
        double hw = half(n);
        if (resort.kind != Resort.Kind.TITAN && ty == Resort.Type.RUN && n.d > hw - 1.05 && s > 30 && s < p.length() - 40) {
            int step = n.lat > 0 ? 0 : 18;
            double[] q = p.point(round((s - step) / 36) * 36 + step);
            double off = (hw - .5) * signum(n.lat);
            if ((int) floor(q[0] - q[4] * off) == x && (int) floor(q[2] + q[3] * off) == z) {
                c.marker = n.lat > 0 ? 1 : 2;
                c.number = max(1, min(12, (int) ceil((p.length() - s) / p.length() * 12)));
            }
        }
        if ((ty == Resort.Type.CROSS || ty == Resort.Type.SPEED || ty == Resort.Type.PIPE) && n.d > hw - 1 && ((int) s) % 8 == 0) {
            c.marker = 3;
        }
    }

    /** Beds, falls, slides and banks of a canyon or a river. */
    private void water(Cut c, Resort.Near n, int x, int z) {
        Resort.Path p = n.path;
        boolean canyon = p.type == Resort.Type.CANYON;
        int stage = p.stageAt(n.s);
        double level = p.levelAt(n.s), up = p.levelAt(n.s - 1);
        double half = canyon ? (stage == Resort.POOL_STAGE ? 4 : stage == Resort.SLIDE_STAGE ? 2.3 : 3)
            : stage == Resort.CALM ? 7 : stage == Resort.RAPID ? 5.2 : stage == Resort.GORGE ? 4.2 : 5.6;
        if (!canyon && n.s > p.length() - 46) {
            half += 16 * smooth((n.s - p.length() + 46) / 30);
        }
        half += .6 * noise(resort.seed + 530, x, z, 9);
        double gap = n.d - half;
        int w = (int) floor(level + 1e-4);
        if (gap <= 0) {
            c.wild = false;
            c.skin = canyon ? Surface.CLUE : Surface.BED;
            c.feature = 0;
            c.biome = canyon ? Relief.Biome.CLUE : Relief.Biome.WHITE_WATER;
            c.snow = 9999;
            double bowl = 1 - ResortShape.sq(n.d / half);
            if (stage == Resort.SLIDE_STAGE) {
                c.skin = Surface.SLIDE;
                c.h = level + .12 * n.d * n.d;
                return;
            }
            double depth = canyon ? stage == Resort.POOL_STAGE ? 2.4 + 3.4 * bowl : 1 : 1.4 + 2.2 * bowl;
            boolean boulder = !canyon && stage == Resort.RAPID && hash(resort.seed + 531, x, z) > .92 && n.d > 1.4
                || canyon && stage == Resort.WALK_STAGE && hash(resort.seed + 531, x, z) > .8;
            c.h = w - depth;
            if (boulder) {
                c.h = w + (hash(resort.seed + 532, x, z) > .2 ? 1 : 0);
                c.feature = Relief.BOULDER;
                return;
            }
            c.water = w;
            c.lip = w;
            // A fall hangs from the upper pool on its wet half; the other half stays dry rock for the rope.
            int above = (int) floor(up + 1e-4);
            if (above > w && (!canyon || n.lat < 1)) {
                c.lip = above;
            }
            if (canyon && (stage == Resort.JUMP_STAGE || stage == Resort.ABSEIL_STAGE) && n.lat >= 1) {
                c.water = w;
                c.lip = w;
            }
            return;
        }
        if (canyon) {
            double wall = level + 1 + gap * (3.1 + .9 * noise(resort.seed + 533, x, z, 14)) + (gap > 5 ? 2 : 0);
            if (stage == Resort.POOL_STAGE && gap < 1.6) {
                wall = level + 1;
            }
            boolean cut = c.h > wall;
            c.h = cut ? mix(wall, c.h, smooth((gap - 9) / 20)) : max(c.h, level + 1.2 - max(0, gap - 3) * 1.1);
            if (cut && gap < 14) {
                c.feature = Relief.CANYON;
                c.biome = Relief.Biome.CLUE;
                c.snow = 9999;
            }
            // A warm biome on both banks, or the pools would freeze from their edges.
            else if (gap < 11) {
                c.biome = Relief.Biome.CLUE;
            }
            c.wild &= gap > 9;
        } else {
            double steep = stage == Resort.GORGE ? 2.6 : .42, wall = level + 1 + gap * steep;
            c.h = c.h > wall ? mix(wall, c.h, smooth((gap - 6) / 27)) : max(c.h, level + 1.2 - max(0, gap - 4) * .8);
            if (gap < 16) {
                c.biome = Relief.Biome.WHITE_WATER;
                c.snow = 9999;
            }
            if (stage == Resort.GORGE && gap < 10) {
                c.feature = Relief.CANYON;
            }
            c.wild &= gap > 2;
        }
    }

    /** A flat-footed rock wall set into the slope, its top joined back to the mountain. */
    private void crag(Cut c, Resort.Crag q, double px, double pz) {
        double dx = px - q.x() - .5, dz = pz - q.z() - .5;
        double v = dx * Resort.DIR[q.dir()][0] + dz * Resort.DIR[q.dir()][1],
            u = -dx * Resort.DIR[q.dir()][1] + dz * Resort.DIR[q.dir()][0];
        double out = abs(u) - q.half();
        if (out > 26 || v > 34 || v < -60) {
            return;
        }
        int top = q.y() + wall(q, (int) round(u));
        if (v >= .5) {
            // Landing in front of the wall.
            double d = max(max(0, out), max(0, v - 9));
            double k = smooth(1 - d / 25);
            c.h = mix(c.h, q.y(), k);
            if (d <= 0) {
                c.h = q.y();
                c.skin = Surface.GRAVEL_PAD;
                c.wild = false;
                c.feature = 0;
                c.water = c.lip = Atlas.DRY;
            }
        } else {
            double d = max(max(0, out) * 1.6, max(0, -v - 7));
            if (out <= 0 && v > -7) {
                c.h = top;
                c.skin = v > -1.6 ? Surface.CRAG_WALL : Surface.NATURAL;
                c.wild = false;
                c.feature = Relief.CANYON;
                c.water = c.lip = Atlas.DRY;
            } else if (d < 52) {
                c.h = mix(max(c.h, q.y()), max(c.h, mix(c.h, top, smooth(1 - d / 52))), 1);
            }
        }
    }

    /** Height of the wall along its width: three to five sectors of different heights. */
    public static int wall(Resort.Crag q, int u) {
        int sector = floorDiv(u + q.half(), 8);
        return (int) round(q.height() * (.72 + .28 * (hash(q.x() * 31L + q.z(), sector, 7) * .5 + .5)));
    }
}
