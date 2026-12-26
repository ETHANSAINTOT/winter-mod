package fr.mountain;

import static java.lang.Math.*;
import static fr.mountain.Alps.*;
import java.util.concurrent.ConcurrentHashMap;

/** Small lakes of the wild country, one at most per cell. */
final class Tarns {
    private Tarns() {
    }

    // ---- Lakes -----------------------------------------------------------
    static final ConcurrentHashMap<Long, double[]> LAKES = new ConcurrentHashMap<>();
    static final double[] NONE = {};
    static final int LAKE_CELL = 180;

    /** Lake of a cell: x, z, radius, water level; empty when the cell has none. */
    static double[] lake(long s, int i, int j, boolean cirque) {
        long key = (s * 31 + i) * 1_000_003L + j * 2 + (cirque ? 1 : 0);
        double[] cached = LAKES.get(key);
        if (cached != null) {
            return cached;
        }
        if (LAKES.size() > 20000) {
            LAKES.clear();
        }
        double[] out = NONE;
        double size = cirque ? Landscapes.CIRQUE_CELL : LAKE_CELL;
        double qx = (i + .5 + (cirque ? .3 : .35) * hash(s + (cirque ? 143 : 190), i, j)) * size;
        double qz = (j + .5 + (cirque ? .3 : .35) * hash(s + (cirque ? 144 : 191), i, j)) * size;
        int x = (int) floor(qx), z = (int) floor(qz);
        double m = Atlas.macro(s, x, z);
        var b = m < 40 ? null : Atlas.flow(s, x, z, m);
        if (b != null && b.near > (cirque ? 120 : 85) && Lattice.at(s, x, z) == null) {
            double[] p = Climates.climate(s, x, z, b.near, m), w = Climates.weights(p);
            Relief.Biome best = Climates.strongest(w);
            boolean ok = cirque ? w[Relief.Biome.CIRQUE.ordinal()] > .62 && hash(s + 148, i, j) > -.3
                : hash(s + 192, i, j) * .5 + .5 < best.lakes;
            if (ok) {
                double level = floor(b.base + max(2, Landscapes.blend(s, x, z, w, p, b.base, b.near))) - 1;
                double radius = cirque ? 34 + 8 * hash(s + 149, i, j)
                    : best == Relief.Biome.LAKE_DISTRICT || best == Relief.Biome.FROZEN_LAKES ? 22 + 24 * (hash(s + 193, i, j) * .5 + .5)
                        : 14 + 18 * (hash(s + 193, i, j) * .5 + .5);
                out = new double[] {qx, qz, radius, level};
            }
        }
        LAKES.put(key, out);
        return out;
    }

    static double[] nearestLake(long s, int x, int z) {
        int i = floorDiv(x, LAKE_CELL), j = floorDiv(z, LAKE_CELL);
        double[] found = null;
        double best = 1e9;
        for (int a = i - 1; a <= i + 1; a++) {
            for (int b = j - 1; b <= j + 1; b++) {
                double[] lk = lake(s, a, b, false);
                if (lk.length == 0) {
                    continue;
                }
                double d = hypot(x - lk[0], z - lk[1]) / lk[2];
                if (d < best) {
                    best = d;
                    found = lk;
                }
            }
        }
        int ci = floorDiv(x, Landscapes.CIRQUE_CELL), cj = floorDiv(z, Landscapes.CIRQUE_CELL);
        for (int a = ci - 1; a <= ci + 1; a++) {
            for (int b = cj - 1; b <= cj + 1; b++) {
                double[] lk = lake(s, a, b, true);
                if (lk.length == 0) {
                    continue;
                }
                double d = hypot(x - lk[0], z - lk[1]) / lk[2];
                if (d < best) {
                    best = d;
                    found = lk;
                }
            }
        }
        return best < 1.6 ? found : null;
    }
}
