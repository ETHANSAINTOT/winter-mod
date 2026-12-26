package fr.mountain;

import static java.lang.Math.*;
import static fr.mountain.Alps.*;

/** The slow fields that choose a landscape, and how much of each there is at a place. */
final class Climates {
    private Climates() {
    }

    // ---- Seasons -----------------------------------------------------------
    /** No snow lies below the first, and all the ground above the second is white but for its cliffs. */
    static final int LOWEST = 1200, HIGHEST = 3200;
    /** Country around the arrival that is laid out on purpose: winter on one side, summer on the other. */
    private static final double HOME = 17000;

    /**
     * Season of a region, 0 for summer to 1 for winter. It changes over thousands of blocks: nobody walks
     * from a ski run into a meadow in flower.
     */
    static double season(long s, double x, double z) {
        double n = grad(s + 940, x, z, 11500) + .3 * grad(s + 941, x, z, 3900), w = smooth((n + .24) / .48);
        double r = hypot(x, z);
        if (r < HOME) {
            int[] d = Resort.DIR[(int) ((hash(s + 942, 0, 0) * .5 + .4999) * 4) & 3];
            double u = x * d[0] + z * d[1] + 520 * grad(s + 943, x, z, 2700);
            w = mix(w, smooth((u + 4900) / 2600), smooth((HOME - r) / 3500));
        }
        return w;
    }

    /** The same, held in the season of the resort when there is one around. */
    static double winter(long s, double x, double z) {
        double w = season(s, x, z), sum = 0, acc = 0;
        int a = floorDiv((int) floor(x), Resort.CELL), b = floorDiv((int) floor(z), Resort.CELL);
        for (int k = 0; k < 4; k++) {
            Resort d = Lattice.cell(s, a + (k & 1), b + (k >> 1));
            if (d.absent || d.kind == Resort.Kind.TITAN) {
                continue;
            }
            double near = d.influence(x, z);
            sum += near;
            acc += d.summerKind() ? 0 : near;
        }
        return sum <= 0 ? w : sum > 1 ? acc / sum : w * (1 - sum) + acc;
    }

    /** Altitude the snow comes down to around a place. */
    static double line(long s, double x, double z) {
        double w = winter(s, x, z);
        return max(LOWEST, min(HIGHEST, 3170 - 1900 * w + 90 * grad(s + 944, x, z, 520)));
    }

    // ---- Climates ---------------------------------------------------------
    static double[] climate(long s, int x, int z, double river, double macro) {
        double wx = x + 70 * grad(s + 101, x, z, 420) + 22 * grad(s + 102, x, z, 130);
        double wz = z + 70 * grad(s + 103, x, z, 420) + 22 * grad(s + 104, x, z, 130);
        double c = .85 * grad(s + 110, wx, wz, 1050) + .4 * grad(s + 111, wx, wz, 390) + .6 * (smooth(river / 330) - .45);
        double t = .95 * grad(s + 112, wx, wz, 1400) + .35 * grad(s + 113, wx, wz, 480);
        double k = .95 * grad(s + 114, wx, wz, 1250) + .35 * grad(s + 115, wx, wz, 450);
        double e = .8 * grad(s + 116, wx, wz, 640) + .35 * grad(s + 117, wx, wz, 200);
        double v = 1.1 * grad(s + 118, wx, wz, 720) + .25 * grad(s + 119, wx, wz, 160);
        double u = 1.1 * grad(s + 107, wx, wz, 860) + .25 * grad(s + 108, wx, wz, 190);
        // Warmer down in the lowlands, colder on the high chains.
        t += max(-.75, min(.55, (1550 - macro) / 2100));
        c += max(-.1, min(.5, (macro - 2050) / 2300));
        double line = line(s, x, z);
        return new double[] {c, t, k, e, wx, wz, v, u, macro, macro < 760 ? Atlas.fire(s, x, z) : 0,
            smooth((macro + 40 - line) / 520 + .5), line};
    }

    /** Share of every natural landscape at a point; they add up to one. */
    static double[] weights(double[] p) {
        double[] w = new double[Relief.Biome.COUNT];
        double sum = 0, least = 1e9;
        for (int i = 0; i < Relief.Biome.BASE; i++) {
            Relief.Biome b = Relief.Biome.NATURAL[i];
            double d = Relief.sq((p[0] - b.c) * b.wc) + Relief.sq((p[1] - b.t) * b.wt) + Relief.sq((p[2] - b.k) * b.wk)
                + Relief.sq((p[3] - b.e) * b.we);
            // A landscape out of its season gives way to the nearest one that belongs there.
            d += 1.25 * abs(p[10] - b.cold()) * (b == Relief.Biome.SPRING_THAW ? 2 : 1);
            least = min(least, d);
            w[i] = d;
        }
        for (int i = 0; i < Relief.Biome.BASE; i++) {
            sum += w[i] = exp((least - w[i]) / .045);
        }
        for (int i = 0; i < Relief.Biome.BASE; i++) {
            w[i] /= sum;
        }
        for (int i = Relief.Biome.BASE; i < Relief.Biome.LOW; i++) {
            Relief.Biome b = Relief.Biome.NATURAL[i];
            if (abs(b.lean) == 2) {
                double share = smooth((b.lean / 2 * p[7] - .03) / .11), whole = w[b.parent.ordinal()];
                if (share > 0 && whole > 0) {
                    w[i] = whole * share;
                    w[b.parent.ordinal()] = whole * (1 - share);
                }
                continue;
            }
            // A lone variant takes half of its parent, a pair takes a third each.
            boolean pair = b.parent == Relief.Biome.PASTURE || b.parent == Relief.Biome.LARCHES || b.parent == Relief.Biome.LAKE_DISTRICT
                || b.parent == Relief.Biome.NORDIC_PLATEAU || b.parent == Relief.Biome.RIDGES;
            double share = smooth((b.lean * p[6] - (pair ? .13 : -.04)) / .11);
            double whole = w[b.parent.ordinal()];
            if (share <= 0 || whole <= 0) {
                continue;
            }
            w[i] = whole * share;
            w[b.parent.ordinal()] = whole * (1 - share);
        }
        double low = smooth((690 - p[8]) / 300), fire = min(1, p[9]);
        if (low > 0 || fire > 0) {
            double keep = (1 - low) * (1 - fire), all = 0;
            for (int i = 0; i < Relief.Biome.LOW; i++) {
                w[i] *= keep;
            }
            for (int i = Relief.Biome.LOW; i < Relief.Biome.COUNT - 1; i++) {
                Relief.Biome b = Relief.Biome.NATURAL[i];
                all += w[i] = exp(-(Relief.sq(p[6] - b.c) + Relief.sq(p[7] - b.t)) / .05);
            }
            for (int i = Relief.Biome.LOW; i < Relief.Biome.COUNT - 1; i++) {
                w[i] *= low * (1 - fire) / all;
            }
            w[Relief.Biome.VOLCANO.ordinal()] = fire;
        }
        return w;
    }

    static Relief.Biome strongest(double[] w) {
        int best = 0;
        for (int i = 1; i < w.length; i++) {
            if (w[i] > w[best]) {
                best = i;
            }
        }
        return Relief.Biome.NATURAL[best];
    }
}
