package fr.mountain;

import static java.lang.Math.*;
import static fr.mountain.Alps.*;

/** Height each landscape gives to the ground over its valley floor. */
final class Landscapes {
    private Landscapes() {
    }

    // ---- Landscapes ------------------------------------------------------
    /** Passages: a web of corridors, some fifteen blocks wide, where ledges and terraces turn into ramps. */
    static double pass(long s, double x, double z) {
        double a = abs(noise(s + 280, x, z, 150) + .18 * noise(s + 281, x, z, 37));
        double b = abs(noise(s + 282, x, z, 190) + .18 * noise(s + 283, x, z, 41));
        return smooth((.13 - min(a, b * 1.2)) / .06);
    }

    static double relief(Relief.Biome b, long s, int x, int z, double wx, double wz, double base, double macro) {
        return switch (b) {
            case PASTURE ->
                18 + 28 * Relief.fbm(s + 120, wx, wz, 300, 3) + 36 * Relief.sq(1 - abs(noise(s + 121, wx, wz, 560)))
                    + 5 * noise(s + 122, x, z, 47);
            case LARCHES -> 5 + 7 * Relief.fbm(s + 123, wx, wz, 260, 2) + 3 * noise(s + 124, x, z, 35);
            case SNOW_FOREST -> 14 + 20 * Relief.fbm(s + 125, wx, wz, 220, 3) + 3 * noise(s + 129, x, z, 23);
            case NORDIC_PLATEAU -> max(3, macro + 11 + 7 * Relief.fbm(s + 126, wx, wz, 240, 2) - base) + 2 * noise(s + 127, x, z, 30);
            case LAKE_DISTRICT -> 7 + 11 * abs(Relief.fbm(s + 128, wx, wz, 120, 2)) + 3 * noise(s + 129, x, z, 28);
            case POWDER_BOWLS -> {
                double[] c = Relief.cells(s + 130, wx, wz, 250, .9);
                double bowl = pow(1 - clamp((c[1] - c[0]) / 150), 1.5);
                double r = 18 + 94 * bowl + 8 * Relief.fbm(s + 131, x, z, 80, 2);
                double n = abs(noise(s + 132, wx, wz, 70) + .4 * noise(s + 133, x, z, 23));
                if (n < .06) {
                    r -= 28 * smooth(1 - n / .06) * bowl;
                }
                yield r;
            }
            case NEEDLES -> {
                double r = 30 + 24 * Relief.fbm(s + 134, wx, wz, 170, 2) + 22 * Relief.sq(1 - abs(noise(s + 135, wx, wz, 210)));
                int ci = floorDiv(x, NEEDLE), cj = floorDiv(z, NEEDLE);
                for (int i = ci - 1; i <= ci + 1; i++) {
                    for (int j = cj - 1; j <= cj + 1; j++) {
                        double[] n = needle(s, i, j);
                        double d = hypot(x - n[0], z - n[1]);
                        d += 2.5 * noise(s + 140, x, z, 9) * min(1, d / 6);
                        r = max(r, n[2] - n[3] * d);
                    }
                }
                yield r;
            }
            case GLACIER -> 60 + 9 * Relief.fbm(s + 141, wx, wz, 380, 2) + 5 * noise(s + 142, x, z, 70);
            case CIRQUE -> {
                double[] c = Relief.cells(s + 143, x, z, CIRQUE_CELL, .6);
                double r = c[0] + 34 * grad(s + 148, x, z, 110) + 11 * grad(s + 149, x, z, 34), ang = atan2(z - c[3], x - c[2]);
                double mouth = hash(s + 145, (int) c[4], (int) c[5]) * PI;
                double open = smooth((cos(ang - mouth) - .55) / .3);
                double v;
                if (r < 125) {
                    v = 7 + 3 * noise(s + 146, x, z, 30);
                } else if (r < 275) {
                    // Three tiers: a sloping ledge then a sheer step of 49 blocks.
                    double t = (r - 125) / 150 * 165, f = t / 55 - floor(t / 55);
                    v = 7 + 55 * floor(t / 55) + (f < .75 ? 6 * f / .75 : 6 + 49 * smooth((f - .75) / .25));
                } else {
                    v = 172 - (r - 275) * .22 + 10 * Relief.fbm(s + 147, x, z, 120, 2) * smooth((r - 275) / 20);
                }
                yield mix(max(v, 7), 7 + max(0, r - 125) * .18, open);
            }
            case LIMESTONE_GORGES -> max(5, macro + 4 + 8 * Relief.fbm(s + 150, wx, wz, 260, 2) - base);
            case KARST -> max(4, macro + 18 + 6 * Relief.fbm(s + 160, wx, wz, 250, 2) - base);
            case RIDGES -> {
                double r1 = 1 - abs(noise(s + 170, wx, wz, 250)), r2 = 1 - abs(noise(s + 171, wx * 1.3, wz * 1.3, 90));
                yield 22 + 80 * pow(r1, 2.4) + 22 * r1 * r2 * r2 + 7 * Relief.fbm(s + 172, x, z, 60, 2);
            }
            case FLOWERS -> 9 + 13 * Relief.fbm(s + 200, wx, wz, 240, 2) + 1.5 * noise(s + 201, x, z, 31);
            case CHERRIES -> {
                double r = 12 + 24 * Relief.fbm(s + 202, wx, wz, 230, 2), f = r / 4 - floor(r / 4);
                yield 4 * (floor(r / 4) + mix(smooth((f - .7) / .3), f, pass(s, x, z)));
            }
            case GOLDEN_WOOD -> 10 + 18 * Relief.fbm(s + 203, wx, wz, 210, 3) + 2 * noise(s + 204, x, z, 27);
            case BEECHES -> 12 + 26 * Relief.fbm(s + 205, wx, wz, 180, 3) + 3 * noise(s + 206, x, z, 21);
            case TUNDRA ->
                max(3, macro + 7 + 5 * Relief.fbm(s + 207, wx, wz, 260, 2) - base) + 2.4 * smooth((noise(s + 208, x, z, 13) - .2) / .4);
            case PINES -> 16 + 34 * Relief.fbm(s + 209, wx, wz, 170, 3) + 12 * Relief.sq(1 - abs(noise(s + 210, wx, wz, 110)));
            case DOLOMITES -> {
                double r = 26 + 16 * Relief.fbm(s + 211, wx, wz, 190, 2);
                double[] c = Relief.cells(s + 212, wx, wz, 150, .8);
                double k = hash(s + 213, (int) c[4], (int) c[5]) * .5 + .5, rad = 26 + 26 * k, top = 130 + 150 * k;
                double d = c[0] + 5 * noise(s + 214, x, z, 12) + 3 * noise(s + 215, x, z, 5);
                // Three storeys: a scree apron, a wide wall, then the tower itself.
                r += 34 * smooth((rad + 42 - d) / 40) + top * .42 * smooth((rad + 7 - d) / 5) + top * .58 * smooth((rad * .62 - d) / 6);
                yield r;
            }
            case ICE_TOWERS -> {
                double[] c = Relief.cells(s + 216, x, z, 13, .8);
                double tower = hash(s + 217, (int) c[4], (int) c[5]) * .5 + .5, k = smooth((noise(s + 218, wx, wz, 90) + .35) / .4);
                yield 58 + 9 * Relief.fbm(s + 141, wx, wz, 380, 2)
                    + k * (c[1] - c[0] < 1.7 ? -9 : 15 * tower * tower) * (1 - pass(s, x, z));
            }
            case OCHRE -> {
                double r = 34 + 46 * Relief.fbm(s + 219, wx, wz, 200, 3), f = r / 17 - floor(r / 17);
                r = 17 * (floor(r / 17) + (f < .7 ? .18 * f / .7 : .18 + .82 * smooth((f - .7) / .3)));
                double[] c = Relief.cells(s + 220, x, z, 30, .8);
                double k = hash(s + 221, (int) c[4], (int) c[5]);
                // Fairy chimneys with a wider cap.
                if (k > .1) {
                    r += (10 + 16 * k) * smooth((2.6 + 1.6 * k - c[0]) / 1.4);
                }
                yield max(3, r);
            }
            case BASALT_ORGANS -> {
                double[] c = Relief.cells(s + 222, x, z, 5.2, .55);
                double qx = c[2], qz = c[3],
                    rise = 22 + 70 * pow(1 - abs(noise(s + 223, qx, qz, 210)), 2.6) + 12 * noise(s + 224, qx, qz, 60);
                double f = rise / 26 - floor(rise / 26);
                double k = pass(s, qx, qz);
                yield 26 * (floor(rise / 26) + mix(smooth((f - .72) / .22), f, k))
                    + 4 * (1 - .85 * k) * hash(s + 225, (int) c[4], (int) c[5]) + 2;
            }
            case SPRING_THAW -> 14 + 24 * Relief.fbm(s + 290, wx, wz, 240, 3) + 2 * noise(s + 291, x, z, 31);
            case FROZEN_LAKES -> max(3, macro + 8 + 7 * Relief.fbm(s + 292, wx, wz, 230, 2) - base) + 2 * noise(s + 293, x, z, 27);
            case STONE_PINES -> 20 + 34 * Relief.fbm(s + 294, wx, wz, 210, 3) + 12 * Relief.sq(1 - abs(noise(s + 295, wx, wz, 140)));
            case CORNICES -> {
                // Long slopes combed by the wind, that break off short on the sheltered side.
                double n = noise(s + 296, wx, wz, 260), saw = n > 0 ? pow(1 - n, 1.3) : smooth((.14 + n) / .14);
                double lee = n > 0 ? pow(1 - n, 1.3) : pow(1 + n, 2.2);
                yield 24 + 66 * mix(saw, lee, pass(s, x, z)) + 2.4 * noise(s + 297, x * .4 + z, z * .4 - x * .25, 17);
            }
            case ICE_GULLIES -> 30 + 26 * Relief.fbm(s + 298, wx, wz, 170, 2) + 128 * ridges(s + 299, wx, wz, 250, 4);
            case LAVENDER -> 8 + 11 * Relief.fbm(s + 300, wx, wz, 320, 2);
            case BLUEBERRIES -> 20 + 44 * Relief.fbm(s + 301, wx, wz, 280, 3) + 4 * noise(s + 302, x, z, 45);
            case BOULDERS -> {
                double[] c = Relief.cells(s + 303, x, z, 19, .8);
                double k = hash(s + 305, (int) c[4], (int) c[5]) * .5 + .5, rad = 1.8 + 5.4 * k * k;
                yield 14 + 14 * Relief.fbm(s + 304, wx, wz, 210, 2) + (k > .3 && c[0] < rad ? 1.15 * sqrt(rad * rad - c[0] * c[0]) : 0);
            }
            case PEAT_BOG -> 3.4 + 1.3 * noise(s + 226, x, z, 16);
            case HOT_SPRINGS -> 14 + 15 * Relief.fbm(s + 227, wx, wz, 170, 2);
            case RHODODENDRONS ->
                16 + 34 * Relief.fbm(s + 240, wx, wz, 250, 3) + 10 * Relief.sq(1 - abs(noise(s + 241, wx, wz, 130)))
                    + 2 * noise(s + 242, x, z, 19);
            case CLOUD_FOREST ->
                18 + 40 * Relief.fbm(s + 243, wx, wz, 190, 3) + 26 * pow(1 - abs(noise(s + 244, wx, wz, 150)), 2)
                    + 3 * noise(s + 245, x, z, 21);
            case HOARFROST -> 14 + 20 * Relief.fbm(s + 125, wx, wz, 220, 3) + 3 * noise(s + 129, x, z, 23);
            case SALT_FLATS -> max(2, macro + 9 - base) + .5 * noise(s + 246, x, z, 26);
            case PENITENTS -> {
                // Blades of hard snow, leaning on each other in rows.
                double[] c = Relief.cells(s + 247, x * .55 + z * .2, z * 1.2 - x * .3, 3.4, .8);
                yield 56 + 9 * Relief.fbm(s + 141, wx, wz, 380, 2)
                    + 5.5 * smooth((.95 - c[0]) / .8) * smooth((noise(s + 248, wx, wz, 80) + .55) / .4);
            }
            case MORAINES ->
                9 + 30 * pow(1 - abs(noise(s + 249, wx, wz, 270)), 3.2) + 7 * Relief.fbm(s + 250, x, z, 46, 2)
                    + 3 * noise(s + 251, x, z, 17);
            case STONE_PILLARS -> {
                double r = 9 + 7 * Relief.fbm(s + 252, wx, wz, 170, 2), best = 0;
                double[] c = Relief.cells(s + 253, x, z, 44, .85);
                double k = hash(s + 254, (int) c[4], (int) c[5]) * .5 + .5, rad = 6 + 9 * k,
                    top = (48 + 105 * k) * smooth((noise(s + 255, wx, wz, 260) + .62) / .4);
                double d = c[0] + 2.6 * noise(s + 256, x, z, 9) + 1.4 * noise(s + 257, x, z, 4);
                best = top * (.18 * smooth((rad + 7 - d) / 6) + .82 * smooth((rad - d) / 2.2));
                yield r + best;
            }
            case RAINBOW -> 24 + 100 * pow(1 - abs(noise(s + 258, wx, wz, 330)), 1.7) + 18 * Relief.fbm(s + 259, wx, wz, 120, 2);
            case COASTAL_PINES -> 8 + 17 * Relief.fbm(s + 260, wx, wz, 170, 3) + 2 * noise(s + 261, x, z, 23);
            case MAQUIS -> 12 + 27 * Relief.fbm(s + 262, wx, wz, 150, 3) + 5 * noise(s + 263, x, z, 14);
            case CHESTNUTS -> 10 + 22 * Relief.fbm(s + 264, wx, wz, 200, 3) + 2 * noise(s + 265, x, z, 25);
            case VINEYARDS -> {
                double r = 12 + 30 * Relief.fbm(s + 266, wx, wz, 210, 2), f = r / 3 - floor(r / 3);
                yield 3 * (floor(r / 3) + mix(smooth((f - .72) / .25), f, pass(s, x, z)));
            }
            case VOLCANO -> 3 + 15 * pow(1 - abs(noise(s + 267, wx, wz, 70)), 3) + 4 * noise(s + 268, x, z, 16);
            default -> 8;
        };
    }

    /** Broad uplift away from the valleys: ordinary massifs climb to a thousand blocks. */
    static double uplift(long s, int x, int z, double wx, double wz, double river) {
        double far = smooth((river - 70) / 330);
        if (far > 0) {
            far *= Lattice.clear(s, x, z);
        }
        if (far <= 0) {
            return 0;
        }
        double broad = .5 + .5 * grad(s + 105, wx, wz, 1300), crest = ridges(s + 106, wx, wz, 620, 4);
        return far * (250 * smooth(broad * 1.3) + 620 * crest * crest * smooth(broad * 1.5));
    }

    public static final int NEEDLE = 100, CIRQUE_CELL = 560;

    /** Granite needle of a grid cell: x, z, summit above base, steepness. */
    static double[] needle(long s, int i, int j) {
        return new double[] {(i + .5 + .38 * hash(s + 136, i, j)) * NEEDLE, (j + .5 + .38 * hash(s + 137, i, j)) * NEEDLE,
            80 + 70 * (hash(s + 138, i, j) * .5 + .5), 2.4 + 2 * (hash(s + 139, i, j) * .5 + .5)};
    }

    // ---- Column ------------------------------------------------------------
    static double blend(long s, int x, int z, double[] w, double[] p, double base, double river) {
        double r = 0, used = 0, lift = 0, macro = p[8];
        // The sea bed is only rolling; landscapes gain their full height away from the shore.
        double full = smooth((macro + 6) / 230);
        if (macro < -30) {
            return 3 + 6 * Relief.fbm(s + 270, x, z, 130, 3);
        }
        for (Relief.Biome b : Relief.Biome.NATURAL) {
            double v = w[b.ordinal()];
            if (v < .02) {
                continue;
            }
            r += v * relief(b, s, x, z, p[4], p[5], base, macro);
            used += v;
            lift += v * b.uplift;
        }
        return mix(1.5 + 2 * noise(s + 271, x, z, 60) + (p[9] > 0 ? 5 * p[9] : 0),
            r / used + lift / used * uplift(s, x, z, p[4], p[5], river), full);
    }
}
