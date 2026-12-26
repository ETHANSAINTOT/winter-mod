package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import fr.mountain.LiftTrack.Head;
import fr.mountain.LiftTrack.Role;

/** Draws the line of a resort lift over the relief: where the pylons stand, how high, and what they hold. */
final class LiftPlanner {
    /** Tallest tree of the woods the line may cross. */
    private static final int TREES = 9;

    private LiftPlanner() {
    }

    /** Free air wanted between the floor of a vehicle and the ground. */
    private static double air(LiftKind k) {
        return switch (k) {
            case FIXED_CHAIR -> 8;
            case CHAIR, MIXED -> 11;
            case GONDOLA, PULSED -> 14;
            case FUNITEL, BI_CABLE -> 18;
            case TRI_CABLE -> 28;
            case CABLE_CAR -> 24;
            default -> 1.8;
        };
    }

    private static double spacing(LiftKind k) {
        return switch (k) {
            case CABLE_CAR, BI_CABLE -> 190;
            case TRI_CABLE -> 260;
            case FUNITEL -> 90;
            case GONDOLA, PULSED -> 64;
            case ROPE_TOW, PLATTER, DETACHABLE_PLATTER, BUTTON_REEL, T_BAR -> 30;
            case CARPET -> 5;
            case FUNICULAR, INCLINED_LIFT, RACK_RAILWAY -> 24;
            default -> 52;
        };
    }

    /** Height of the cable above the floor block of a station. */
    static double dock(LiftKind k, double hang) {
        return switch (k.family) {
            case TOW -> 5.25;
            case BELT -> 1;
            case RAIL -> .6;
            default -> 1.15 + hang;
        };
    }

    /** Steepest cable between two pylons, and steepest rails. */
    private static final double STEEP = 1.35;

    static double steepest(LiftKind k) {
        return switch (k) {
            case RACK_RAILWAY -> .5;
            case FUNICULAR, INCLINED_LIFT -> 1.1;
            case CARPET -> .33;
            default -> STEEP;
        };
    }

    /** What a line is drawn over: a mountain of the mod, or whatever ground somebody builds on. */
    interface Land {
        /** Height of the first free block above everything that stands there, trees apart. */
        double top(double x, double z);

        /** May a pylon stand here? */
        default boolean free(int x, int z) {
            return true;
        }
    }

    /** The line of one lift as it is being drawn: supports by distance from the lower station, and what lies below. */
    private static final class Draft {
        final Land land;
        final Resort.Lift l;
        final double length, dx, dz, half, hang, zone;
        final List<double[]> at = new ArrayList<>();
        /** Highest thing under each stretch of three blocks, once looked up. */
        final double[] top;
        /** Way out of both stations, along the building; null when the line leaves at too much of an angle for that. */
        final int[] axis;
        double first;

        Draft(Land land, Resort.Lift l, Ropeway sample) {
            this.land = land;
            this.l = l;
            length = l.length();
            dx = (l.x2() - l.x1()) / length;
            dz = (l.z2() - l.z1()) / length;
            half = sample.gauge + sample.width() / 2 + .5;
            hang = sample.hang();
            zone = l.car().usualZone();
            axis = LiftPlanner.axis(l);
            top = new double[(int) (length / 3) + 2];
            java.util.Arrays.fill(top, Double.NaN);
        }

        /** Where the line passes: straight out of the stations, the small remaining angle is taken by the first and last pylons. */
        double[] point(double s) {
            double x1 = l.x1() + .5, z1 = l.z1() + .5, x2 = l.x2() + .5, z2 = l.z2() + .5;
            if (axis == null) {
                return new double[] {x1 + dx * s, z1 + dz * s};
            }
            if (s <= first) {
                return new double[] {x1 + axis[0] * s, z1 + axis[1] * s};
            }
            if (s >= length - first) {
                return new double[] {x2 - axis[0] * (length - s), z2 - axis[1] * (length - s)};
            }
            double f = (s - first) / (length - 2 * first);
            return new double[] {Alps.mix(x1 + axis[0] * first, x2 - axis[0] * first, f),
                Alps.mix(z1 + axis[1] * first, z2 - axis[1] * first, f)};
        }

        /** Highest ground, bridge or roof under the full width of the line. */
        double top(double s) {
            int i = Math.max(0, Math.min(top.length - 1, (int) Math.round(s / 3)));
            if (Double.isNaN(top[i])) {
                double best = -1e9;
                double[] at = point(i * 3);
                for (int k = -1; k <= 1; k++) {
                    double x = at[0] - dz * half * k, z = at[1] + dx * half * k;
                    best = Math.max(best, land.top(x, z));
                }
                top[i] = best;
            }
            return top[i];
        }

        double top(double from, double to) {
            double best = top(from);
            for (double s = from; s < to; s += 3) {
                best = Math.max(best, top(s));
            }
            return Math.max(best, top(to));
        }
    }

    /** Largest angle between a line and its stations, as a slope: a pylon can turn a cable by a few degrees, rails by less. */
    static double lean(LiftKind k) {
        return k.family == LiftKind.Family.RAIL ? .05 : .13;
    }

    /** The direction both stations of a lift are built along, or null when the line lies across the grid. */
    static int[] axis(Resort.Lift l) {
        double dx = l.x2() - l.x1(), dz = l.z2() - l.z1();
        int[] a = Resort.DIR[ResortDraft.facing(dx, dz)];
        return Math.abs(dx * a[1] - dz * a[0]) <= lean(l.car()) * Math.abs(dx * a[0] + dz * a[1]) ? a : null;
    }

    static Head[] plan(long seed, Resort resort, Resort.Lift l) {
        return plan((x, z) -> Math.max(resort.roof(x, z), Alps.sample(seed, (int) Math.floor(x), (int) Math.floor(z)).top() + 1), l);
    }

    /** Nearest place to a distance along the line where a pylon may stand. */
    private static double foot(Draft p, double s) {
        for (int k = 0; k <= 12; k++) {
            double t = s + (k % 2 == 0 ? -2 : 2) * ((k + 1) / 2);
            double[] at = p.point(t);
            if (t > p.zone + 3 && t < p.length - p.zone - 3 && p.land.free((int) Math.floor(at[0]), (int) Math.floor(at[1]))) {
                return t;
            }
        }
        return s;
    }

    static Head[] plan(Land land, Resort.Lift l) {
        Ropeway sample = new Ropeway(null, new Head[] {new Head(0, 0, 0, Role.END), new Head(0, 0, 100, Role.END)}, true);
        LiftKind kind = l.car();
        sample.kind = kind;
        sample.seats = l.seats();
        sample.build();
        Draft p = new Draft(land, l, sample);
        double dock = dock(kind, p.hang);
        boolean flying = !kind.ground() && kind.family != LiftKind.Family.TOW;
        double first = flying ? p.zone + (spacing(kind) > 100 ? 18 : 9)
            : kind.family == LiftKind.Family.RAIL ? p.zone + 4 : kind.family == LiftKind.Family.TOW ? 10 : spacing(kind) * .5;
        p.first = first;
        int n = Math.max(1, (int) Math.round((p.length - 2 * first) / spacing(kind)));
        p.at.add(new double[] {0, l.y1() + dock});
        for (int k = 0; k <= n; k++) {
            double s = first + (p.length - 2 * first) * k / n;
            s = kind.ground() ? s : foot(p, s);
            double above = flying ? p.hang + (k == 0 || k == n ? 3 : air(kind))
                : kind.family == LiftKind.Family.TOW ? 5.4 : kind == LiftKind.CARPET ? .06 : .6;
            p.at.add(new double[] {s, p.top(s - 2, s + 2) + above});
        }
        p.at.add(new double[] {p.length, l.y2() + dock});
        if (kind == LiftKind.CARPET) {
            smooth(p);
        } else if (kind.ground()) {
            grade(p);
        } else {
            raise(p, kind);
        }
        Head[] heads = new Head[p.at.size()];
        for (int k = 0; k < heads.length; k++) {
            double[] c = p.at.get(k);
            Role role = k == 0 || k == heads.length - 1 ? Role.END : Role.PYLON;
            if (role == Role.PYLON && flying) {
                double[] a = p.at.get(k - 1), b = p.at.get(k + 1);
                // In a hollow the cable pulls upwards: the rollers hold it down.
                role = (b[1] - c[1]) / (b[0] - c[0]) > (c[1] - a[1]) / (c[0] - a[0]) + .08 ? Role.COMPRESSION : Role.PYLON;
            }
            double[] at = p.point(c[0]);
            if (role != Role.END && !kind.ground()) {
                // A mast is made of whole blocks: the cables pass exactly in its middle.
                at[0] = Math.floor(at[0]) + .5;
                at[1] = Math.floor(at[1]) + .5;
            }
            if (role != Role.END && !kind.ground()) {
                // Whole blocks upwards too: arms and rollers meet the masts at the same place everywhere.
                c[1] = Math.ceil(c[1] - .25) + .25;
            }
            heads[k] = new Head(at[0], c[1], at[1], role);
        }
        return heads;
    }

    /** A belt lies on the average of the snow under it; what sticks out is shaved off when the ground is built. */
    private static void smooth(Draft p) {
        for (int k = 1; k + 1 < p.at.size(); k++) {
            double s = p.at.get(k)[0], sum = 0, low = 1e9, high = -1e9;
            for (int q = -4; q <= 4; q++) {
                double y = p.top(s + q * 3);
                sum += y;
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
            // Snow layers round off the steps of a slope: half a block more than on the flat.
            p.at.get(k)[1] = sum / 9 + .1 + Math.min(.5, (high - low) * .25);
        }
    }

    /** Deepest cutting dug for a railway. */
    private static final double CUT = 14;

    /** Rails bend gently: seen from the straight line between the stations, bumps are widened, then rounded off. */
    private static void grade(Draft p) {
        List<double[]> at = p.at;
        int n = at.size();
        double[] first = at.get(0), last = at.get(n - 1);
        double pitch = (last[1] - first[1]) / (last[0] - first[0]);
        double[] over = new double[n], wide = new double[n];
        for (int k = 1; k + 1 < n; k++) {
            over[k] = -1e9;
            for (double s = Math.max(p.zone, at.get(k - 1)[0]); s <= Math.min(p.length - p.zone, at.get(k + 1)[0]); s += 3) {
                over[k] = Math.max(over[k],
                    p.top(s) + .6 - Math.min(CUT, (Math.min(s, p.length - s) - p.zone) * .5) - first[1] - pitch * (s - first[0]));
            }
        }
        for (int k = 0; k < n; k++) {
            wide[k] = Math.max(over[k], Math.max(over[Math.max(0, k - 1)], over[Math.min(n - 1, k + 1)]));
        }
        for (int k = 1; k + 1 < n; k++) {
            at.get(k)[1] = first[1] + pitch * (at.get(k)[0] - first[0]) + (wide[k - 1] + 2 * wide[k] + wide[k + 1]) / 4;
        }
        // Hollows are crossed on a viaduct. Averages only ever pull a point towards its neighbours: this settles.
        for (int pass = 0; pass < 40; pass++) {
            for (int k = 1; k + 1 < n; k++) {
                at.get(k)[1] = Math.max(at.get(k)[1], (at.get(k - 1)[1] + at.get(k + 1)[1]) / 2 - 2.2);
            }
        }
    }

    /** Pylons grow until everything passes. Where that would send the cable steeply down into a station, one more pylon is planted on the way. */
    private static void raise(Draft p, LiftKind kind) {
        List<double[]> base = new ArrayList<>();
        for (double[] c : p.at) {
            base.add(c.clone());
        }
        for (int tries = 0;; tries++) {
            for (int pass = 0; pass < 14; pass++) {
                clear(p, kind);
                gentle(p.at, STEEP);
            }
            int n = p.at.size(), span = -1;
            double[] a = p.at.get(n - 2), b = p.at.get(n - 1), c = p.at.get(0), d = p.at.get(1);
            if (n > 3 && a[1] - b[1] > .6 * (b[0] - a[0]) && a[0] - p.at.get(n - 3)[0] > 50) {
                span = n - 3;
            } else if (n > 3 && kind.family != LiftKind.Family.TOW && d[1] - c[1] > EXIT * (d[0] - p.zone) && p.at.get(2)[0] - d[0] > 40) {
                span = 1;
            }
            if (span < 0 || tries > 12) {
                return;
            }
            // Closer to the station than to the next pylon: it is the first bump that calls for it.
            double s = foot(p, Alps.mix(p.at.get(span)[0], p.at.get(span + 1)[0], span == 1 ? .4 : .6));
            base.add(span + 1, new double[] {s, p.top(s - 2, s + 2) + p.hang + air(kind)});
            p.at.clear();
            for (double[] q : base) {
                p.at.add(q.clone());
            }
        }
    }

    /** Steepest way out of the lower station: beyond, the vehicles would leave through its roof. */
    private static final double EXIT = .75;

    /** Between two supports the cable never gets steeper than this: the lower one grows. */
    private static void gentle(List<double[]> at, double steep) {
        for (int k = at.size() - 2; k > 0; k--) {
            double[] a = at.get(k), b = at.get(k + 1);
            a[1] = Math.max(a[1], b[1] - steep * (b[0] - a[0]));
        }
        for (int k = 1; k + 1 < at.size(); k++) {
            double[] a = at.get(k - 1), b = at.get(k);
            b[1] = Math.max(b[1], a[1] - steep * (b[0] - a[0]));
        }
    }

    /** Raises the pylons until every vehicle passes over the ground, the woods and the roofs, on both tracks. */
    private static void clear(Draft p, LiftKind kind) {
        boolean tow = kind.family == LiftKind.Family.TOW;
        for (int k = 0; k + 1 < p.at.size(); k++) {
            double[] a = p.at.get(k), b = p.at.get(k + 1);
            double span = b[0] - a[0], sag = LiftTrack.sag(kind, span);
            for (double s = a[0] + 1.5; s < b[0]; s += 3) {
                double end = Math.min(s, p.length - s);
                if (end < p.zone + 3) {
                    continue;
                }
                double f = (s - a[0]) / span, y = a[1] + (b[1] - a[1]) * f - 4 * f * (1 - f) * sag;
                double need = tow ? end < 16 ? 2.8 : 3.6 : p.hang + Math.min(TREES * .5, .4 + (end - p.zone - 3) * .26);
                double lack = p.top(s) + need - y;
                if (lack > 0) {
                    // The nearer support does most of the work; the stations never move.
                    if (k > 0) {
                        a[1] += lack * Math.min(1, 1.3 - f);
                    }
                    if (k + 2 < p.at.size()) {
                        b[1] += lack * Math.min(1, .3 + f);
                    }
                }
            }
        }
    }
}
