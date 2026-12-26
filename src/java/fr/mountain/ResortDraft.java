package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;

/** Tools shared by the planners of a resort: lines that find their way down a slope, their heights, and what is free around them. */
final class ResortDraft {
    private final Resort resort;

    ResortDraft(Resort resort) {
        this.resort = resort;
    }

    Random random;
    int names;

    double rnd(double a, double b) {
        return a + (b - a) * random.nextDouble();
    }

    String pisteName() {
        return Resort.RUN_NAMES[floorMod(names++ * 5 + resort.i * 3 + resort.j, Resort.RUN_NAMES.length)];
    }

    /** Walks down the mountain at a given steepness, zigzagging within the bounds of a face. */
    double[][] march(double x, double z, double target, double leg, int face, double spread, double stop, double stadium,
        double wiggle, double aim) {
        List<double[]> out = new ArrayList<>();
        double head = Double.NaN, left = leg * rnd(.4, 1);
        int sign = random.nextBoolean() ? 1 : -1;
        double phase = rnd(0, 6);
        // The longer it circles in a hollow without getting further out, the harder it is pulled over the edge.
        double far = 0;
        int since = 0;
        for (int n = 0; n < 2600; n++) {
            out.add(new double[] {x, z});
            double r = hypot(x - resort.cx, z - resort.cz);
            if (r > resort.radius * stop || resort.shape.broad(x, z) < resort.yb + 3) {
                break;
            }
            double gx = (resort.shape.field(x + 14, z) - resort.shape.field(x - 14, z)) / 28,
                gz = (resort.shape.field(x, z + 14) - resort.shape.field(x, z - 14)) / 28, g = hypot(gx, gz);
            // Down the slope, with a constant pull outwards that carries the line over shallow hollows.
            double ox = (x - resort.cx) / max(1, r), oz = (z - resort.cz) / max(1, r),
                pull = ((target >= 3 ? .8 : .3) + max(0, min(4, (since - 40) * .04))) * max(g, .12);
            if (r > far + 3) {
                far = r;
                since = 0;
            } else {
                since++;
            }
            double fall = atan2(-gz + pull * oz, -gx + pull * ox);
            double off = resort.shape.bearing(x, z, face), drift = off - aim * (1 - .55 * smooth(r / resort.radius * 2.6 - 1.6));
            left -= 6;
            if (left < 0) {
                sign = -sign;
                left = leg * rnd(.7, 1.3);
            }
            // Stay on the face, and out of the stadium in its middle.
            double tangent = signum(sin(fall + PI / 2 - atan2(z - resort.cz, x - resort.cx)));
            if (tangent == 0) {
                tangent = 1;
            }
            if (abs(drift) > max(spread, 26 / max(1, r))) {
                sign = (int) (-signum(drift) * tangent);
            }
            if (stadium > 0 && r > resort.radius * .3) {
                double u = r * sin(off);
                if (abs(u) < stadium) {
                    sign = (int) ((u == 0 ? 1 : signum(u)) * tangent);
                }
            }
            double alpha = target >= g ? 0 : acos(target / g);
            double want = fall + sign * alpha + wiggle * sin(phase + n * .21);
            if (Double.isNaN(head)) {
                head = want;
            }
            double turn = atan2(sin(want - head), cos(want - head));
            head += max(-.24, min(.24, turn));
            x += 6 * cos(head);
            z += 6 * sin(head);
        }
        return out.toArray(new double[0][]);
    }

    /** Extends a line along the foot of the mountain to a goal. */
    double[][] join(double[][] p, double gx, double gz) {
        double[] e = p[p.length - 1];
        double r0 = hypot(e[0] - resort.cx, e[1] - resort.cz), a0 = atan2(e[1] - resort.cz, e[0] - resort.cx),
            r1 = hypot(gx - resort.cx, gz - resort.cz),
            a1 = atan2(gz - resort.cz, gx - resort.cx);
        double da = atan2(sin(a1 - a0), cos(a1 - a0)), len = hypot(da * r0, r1 - r0);
        int n = max(2, (int) (len / 6));
        double[][] out = Arrays.copyOf(p, p.length + n);
        for (int k = 1; k <= n; k++) {
            double t = k / (double) n, r = mix(r0, r1, t), a = a0 + da * smooth(t);
            out[p.length + k - 1] = new double[] {resort.cx + r * cos(a), resort.cz + r * sin(a)};
        }
        return out;
    }

    /** Cuts out every detour that brings a line back to where it has already been. */
    static double[][] unloop(double[][] p, double gap) {
        List<double[]> out = new ArrayList<>();
        for (int k = 0; k < p.length; k++) {
            out.add(p[k]);
            for (int q = p.length - 1; q > k + 5; q--) {
                if (hypot(p[k][0] - p[q][0], p[k][1] - p[q][1]) < gap) {
                    k = q - 1;
                    break;
                }
            }
        }
        return out.toArray(new double[0][]);
    }

    static double[][] relax(double[][] p, int passes) {
        for (int k = 0; k < passes; k++) {
            double[][] q = new double[p.length][];
            for (int i = 0; i < p.length; i++) {
                q[i] = i == 0 || i == p.length - 1 ? p[i]
                    : new double[] {(p[i - 1][0] + 2 * p[i][0] + p[i + 1][0]) / 4, (p[i - 1][1] + 2 * p[i][1] + p[i + 1][1]) / 4};
            }
            p = q;
        }
        return p;
    }

    Resort.Path add(Resort.Type type, String name, int number, int color, double[][] p, double[] y) {
        double[] x = new double[p.length], z = new double[p.length];
        for (int k = 0; k < p.length; k++) {
            x[k] = p[k][0];
            z[k] = p[k][1];
        }
        Resort.Path path = new Resort.Path(resort.paths.size(), type, name, number, color, x, y, z);
        resort.paths.add(path);
        return path;
    }

    /** Heights along a line: the mountain smoothed, never uphill, never steeper than max. */
    double[] heights(double[][] p, int window, double max, double min, int end) {
        int n = p.length;
        double[] raw = new double[n], y = new double[n];
        for (int k = 0; k < n; k++) {
            raw[k] = resort.shape.mount(p[k][0], p[k][1]);
        }
        for (int k = 0; k < n; k++) {
            double a = 0;
            int c = 0;
            for (int q = max(0, k - window); q <= min(n - 1, k + window); q++) {
                a += raw[q];
                c++;
            }
            y[k] = a / c;
        }
        y[0] = raw[0];
        // Down from the top the line lags above a steep face, up from the bottom it digs in below: share the difference.
        double[] a = y.clone(), b = y.clone();
        for (int k = 1; k < n; k++) {
            double ds = hypot(p[k][0] - p[k - 1][0], p[k][1] - p[k - 1][1]);
            a[k] = max(a[k - 1] - max * ds, min(a[k - 1] - min * ds, a[k]));
        }
        for (int k = n - 2; k >= 0; k--) {
            double ds = hypot(p[k][0] - p[k + 1][0], p[k][1] - p[k + 1][1]);
            b[k] = max(b[k + 1] + min * ds, min(b[k + 1] + max * ds, b[k]));
        }
        for (int k = 1; k < n; k++) {
            double t = k / (double) (n - 1);
            y[k] = mix(a[k], b[k], t < .12 ? .5 * smooth(t / .12) : t > .85 ? .5 + .5 * smooth((t - .85) / .15) : .5);
        }
        max *= 1.2;
        for (int k = 1; k < n; k++) {
            double ds = hypot(p[k][0] - p[k - 1][0], p[k][1] - p[k - 1][1]);
            y[k] = max(y[k - 1] - max * ds, min(y[k - 1] - min * ds, y[k]));
            if (end > -900) {
                y[k] = max(end, y[k]);
            }
        }
        return y;
    }

    double steep() {
        return (resort.yp - resort.yb) / (double) resort.radius;
    }

    /** Tries several lines and keeps the one that needs the least earthwork; stops early on a good one. */
    double[][] pick(int tries, double fine, java.util.function.Supplier<double[][]> make,
        java.util.function.Function<double[][], double[]> level) {
        double[][] best = null;
        double least = 1e18;
        for (int n = 0; n < tries && least > fine; n++) {
            double[][] p = make.get();
            double[] y = level.apply(p);
            double worst = 0;
            for (int k = 0; k < p.length; k += 2) {
                worst = max(worst, abs(y[k] - resort.shape.mount(p[k][0], p[k][1])));
            }
            if (worst < least) {
                least = worst;
                best = p;
            }
        }
        return best;
    }

    /** Penalty for a line that comes back on itself or runs into a stream already laid out. */
    double tangle(double[][] p, double gap, boolean self) {
        double cost = 0;
        for (int k = 0; k < p.length; k += 2) {
            for (Resort.Pad o : resort.pads) {
                if (hypot(p[k][0] - o.x(), p[k][1] - o.z()) < o.r() + (self ? 14 : 3)) {
                    cost += self ? 90 : 10;
                }
            }
            if (self) {
                for (int q = k + 8; q < p.length; q += 2) {
                    if (hypot(p[k][0] - p[q][0], p[k][1] - p[q][1]) < gap) {
                        cost += 40;
                    }
                }
            }
            for (Resort.Path o : resort.paths) {
                if (o.type.water()) {
                    for (int q = 0; q < o.x.length; q += 2) {
                        if (hypot(p[k][0] - o.x[q], p[k][1] - o.z[q]) < gap) {
                            cost += self ? 60 : 15;
                            break;
                        }
                    }
                }
            }
        }
        return cost;
    }

    static int facing(double dx, double dz) {
        int best = 0;
        double b = -9;
        for (int d = 0; d < 4; d++) {
            double q = dx * Resort.DIR[d][0] + dz * Resort.DIR[d][1];
            if (q > b) {
                b = q;
                best = d;
            }
        }
        return best;
    }

    boolean crowded(double x, double z, Resort.Path but, double margin) {
        for (Resort.Path p : resort.paths) {
            if (p != but) {
                for (int k = 0; k < p.x.length; k++) {
                    if (hypot(x - p.x[k], z - p.z[k]) < p.half + margin) {
                        return true;
                    }
                }
            }
        }
        for (Resort.Pad p : resort.pads) {
            if (hypot(x - p.x(), z - p.z()) < p.r() + margin) {
                return true;
            }
        }
        for (Resort.Crag q : resort.crags) {
            if (hypot(x - q.x(), z - q.z()) < q.half() + margin + 14) {
                return true;
            }
        }
        return false;
    }
}
