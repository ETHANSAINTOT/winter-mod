package fr.mountain;

import static java.lang.Math.*;
import static fr.mountain.Alps.*;

/**
 * Regional landscapes laid over the drainage basins of each sector. As in the
 * overworld, four slow climate fields (massiveness, heat, karst, erosion) pick
 * a landscape and neighbouring landscapes blend over a couple of hundred blocks.
 * Everything is a pure function of the seed and absolute coordinates.
 */
public final class Relief {
    /** Thirteen climates, their variants, then the landscapes imposed by water and big mountains. */
    public enum Biome {
        //          key                   summer  C     T     K     E    wC  wT  wK  wE  lakes uplift
        PASTURE("alpine_pasture", true, -.05, .35, 0, -.25, 1, 1, .2, 1, .22, .6),
        LARCHES("larch_valley", true, -.55, .25, 0, 0, 1, .8, .2, .4, .18, .15),
        SNOW_FOREST("snowy_forest", false, -.35, -.35, 0, 0, 1, 1, .2, .4, .14, .4),
        NORDIC_PLATEAU("nordic_plateau", false, 0, -.42, -.2, -.42, 1, 1, .5, 1, .2, .3),
        POWDER_BOWLS("powder_bowls", false, .32, -.32, 0, .12, 1, 1, .3, .8, .04, 1),
        NEEDLES("granite_needles", false, .55, -.05, -.42, .35, 1, .6, 1, 1, 0, 1.35),
        GLACIER("glacier", false, .58, -.48, 0, -.2, 1, 1, .3, .8, .12, 1.1),
        CIRQUE("glacial_cirque", true, .3, .18, .45, .1, 1, .7, 1, .6, 0, .5),
        LIMESTONE_GORGES("limestone_gorges", true, -.12, .38, .45, .2, 1, 1, 1, .6, 0, .3),
        KARST("karst_pavement", true, .08, -.1, .45, -.22, 1, 1, 1, .8, .08, .35),
        RIDGES("windswept_ridges", true, .36, .3, -.3, .36, 1, 1, .7, 1, .08, 1.25),
        LAKE_DISTRICT("lake_district", true, -.25, 0, -.3, -.36, 1, .6, .7, 1, .7, .12),
        // Where the snow line crosses the ground: the only one that stands between the two seasons.
        SPRING_THAW("spring_thaw", true, 0, 0, 0, 0, .3, .3, .2, .3, .3, .5),
        FLOWERS("flower_meadow", true, PASTURE, 1, .16, .3),
        CHERRIES("cherry_valley", true, PASTURE, -1, .05, .25),
        GOLDEN_WOOD("golden_larch_wood", true, LARCHES, 1, .12, .35),
        BEECHES("beech_wood", true, LARCHES, -1, .1, .3),
        TUNDRA("alpine_tundra", false, NORDIC_PLATEAU, 1, .2, .25),
        PINES("misty_pine_forest", true, LARCHES, -2, .12, .5),
        DOLOMITES("dolomites", true, CIRQUE, 1, 0, .8),
        ICE_TOWERS("ice_towers", false, GLACIER, 1, 0, .9),
        OCHRE("ochre_canyon", true, LIMESTONE_GORGES, 1, 0, .25),
        BASALT_ORGANS("basalt_organs", true, RIDGES, 1, .05, .5),
        PEAT_BOG("peat_bog", true, LAKE_DISTRICT, 1, .15, .06),
        HOT_SPRINGS("hot_springs", true, LAKE_DISTRICT, -1, 0, .06),
        // A third generation takes over where another noise says so.
        RHODODENDRONS("rhododendron_heath", true, PASTURE, 2, .1, .5),
        CLOUD_FOREST("cloud_forest", true, LARCHES, 2, .05, .55),
        HOARFROST("hoarfrost_forest", false, SNOW_FOREST, -2, .1, .4),
        SALT_FLATS("salt_flats", true, LAKE_DISTRICT, 2, 0, .05),
        PENITENTS("snow_penitentes", false, GLACIER, 2, 0, .7),
        MORAINES("glacial_moraine", true, CIRQUE, 2, .3, .4),
        STONE_PILLARS("stone_pillars", true, LIMESTONE_GORGES, 2, .04, .15),
        RAINBOW("rainbow_mountains", true, RIDGES, 2, 0, .45),
        // The fifth version brings four more winters and three more summers.
        FROZEN_LAKES("frozen_lakes", false, NORDIC_PLATEAU, -1, .75, .15),
        STONE_PINES("snowy_stone_pines", false, SNOW_FOREST, 1, .08, .5),
        CORNICES("wind_cornices", false, POWDER_BOWLS, 1, 0, .9),
        ICE_GULLIES("ice_gullies", false, NEEDLES, 1, 0, 1.2),
        LAVENDER("lavender_plateau", true, PASTURE, -2, .02, .2),
        BLUEBERRIES("blueberry_moor", true, RIDGES, -1, .12, .6),
        BOULDERS("boulder_garden", true, KARST, 1, .06, .4),
        // Lowlands between the shore and the high country, and the burning islands.
        COASTAL_PINES("coastal_pines", true, 1, 1),
        MAQUIS("coastal_maquis", true, -1, 1),
        VINEYARDS("terraced_vineyards", true, 1, -1),
        CHESTNUTS("chestnut_grove", true, -1, -1),
        VOLCANO("volcano", true, 0, 0),
        TORRENT("mountain_torrent", true),
        ALPINE_LAKE("alpine_lake", true),
        BEACH("beach", true),
        SEA_CLIFFS("sea_cliffs", true),
        COASTAL_WATERS("coastal_waters", true),
        DEEP_SEA("deep_sea", true),
        WHITE_WATER("white_water_river", true),
        CLUE("slot_canyon", true),
        SUMMER("sunny_slope", true),
        SKI_AREA("ski_area", false),
        FREESTYLE("freestyle_ski_area", false),
        GLACIER_AREA("glacier_ski_area", false),
        NORDIC("nordic_ski_area", false),
        FAMILY("family_ski_area", false),
        FREERIDE("freeride_area", false),
        BEGINNERS("beginner_ski_area", false),
        FOOTHILLS("foothills", true),
        GRASSLAND("alpine_grassland", true),
        SCREE("scree", true),
        ETERNAL_SNOW("eternal_snow", false),
        ROOF("roof_of_the_world", false);

        public final String key;
        public final boolean summer;
        double c, t, k, e, wc, wt, wk, we, lakes, uplift;
        /** Variants take over their parent where a separate noise leans to their side. */
        Biome parent;
        int lean;

        Biome(String key, boolean summer, double c, double t, double k, double e, double wc, double wt, double wk, double we, double lakes,
            double uplift) {
            this.key = key;
            this.summer = summer;
            this.c = c;
            this.t = t;
            this.k = k;
            this.e = e;
            this.wc = wc;
            this.wt = wt;
            this.wk = wk;
            this.we = we;
            this.lakes = lakes;
            this.uplift = uplift;
        }

        Biome(String key, boolean summer, Biome parent, int lean, double lakes, double uplift) {
            this.key = key;
            this.summer = summer;
            this.parent = parent;
            this.lean = lean;
            this.lakes = lakes;
            this.uplift = uplift;
        }

        Biome(String key, boolean summer) {
            this.key = key;
            this.summer = summer;
        }

        /** Lowland biome, placed by its corner in a pair of noises. */
        Biome(String key, boolean summer, int a, int b) {
            this.key = key;
            this.summer = summer;
            c = a * .3;
            t = b * .3;
            uplift = .12;
        }

        static final int BASE = 13, COUNT = 45, LOW = 40;
        static final Biome[] NATURAL = java.util.Arrays.copyOf(values(), COUNT);

        /** How cold it has to be: 0 for summer, 1 for winter, a half for the thaw between them. */
        double cold() {
            return this == SPRING_THAW ? .5 : summer ? 0 : 1;
        }

        public boolean domain() {
            return ordinal() >= SKI_AREA.ordinal() && ordinal() <= BEGINNERS.ordinal();
        }

        public boolean belt() {
            return ordinal() >= FOOTHILLS.ordinal();
        }

        public static Biome byKey(String key) {
            for (Biome b : values()) {
                if (b.key.equals(key)) {
                    return b;
                }
            }
            return null;
        }
    }

    /** ground is fractional; water is the lake or pool surface, Atlas.DRY without. */
    public record Land(double h, Biome biome, int water, int snow, double heat, boolean karst, int feature) {
    }

    public static final int CANYON = 1, CREVASSE = 2, LAPIAZ_PIT = 3, BOULDER = 4, RIM = 5, GROVE = 6, LAVA = 7;

    static double sq(double v) {
        return v * v;
    }

    static double fbm(long s, double x, double z, double scale, int oct) {
        double a = 0, amp = 1, n = 0;
        for (int i = 0; i < oct; i++) {
            a += amp * noise(s + i * 7919, x, z, scale);
            n += amp;
            amp *= .5;
            scale *= .5;
        }
        return a / n * 1.45;
    }

    /** Nearest and second nearest points of a jittered grid: f1, f2, px, pz, i, j. */
    static double[] cells(long s, double x, double z, double size, double jitter) {
        int ci = (int) floor(x / size), cj = (int) floor(z / size);
        double f1 = 1e9, f2 = 1e9, px = 0, pz = 0;
        int bi = 0, bj = 0;
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                double qx = (i + .5 + jitter * .5 * hash(s, i, j)) * size, qz = (j + .5 + jitter * .5 * hash(s + 1, i, j)) * size;
                double d = hypot(x - qx, z - qz);
                if (d < f1) {
                    f2 = f1;
                    f1 = d;
                    px = qx;
                    pz = qz;
                    bi = i;
                    bj = j;
                } else if (d < f2) {
                    f2 = d;
                }
            }
        }
        return new double[] {f1, f2, px, pz, bi, bj};
    }

    /** base and river come from the drainage basins; wet is false where water is not allowed. */
    public static Land sample(long s, int x, int z, double base, double river, double macro, boolean wet) {
        double[] p = Climates.climate(s, x, z, river, macro), w = Climates.weights(p);
        double wx = p[4], wz = p[5];
        Biome best = Climates.strongest(w);
        double h = base + max(2, Landscapes.blend(s, x, z, w, p, base, river));
        int water = Atlas.DRY, feature = 0;
        double poud = w[Biome.POWDER_BOWLS.ordinal()], glac = w[Biome.GLACIER.ordinal()];
        double gorge = w[Biome.LIMESTONE_GORGES.ordinal()], karst = w[Biome.KARST.ordinal()];
        // Rock bands across the powder bowls: drops of eight to ten blocks.
        if (poud > .3) {
            double v = h / 13, f = v - floor(v);
            double band = f < .72 ? .22 * f / .72 : .22 + .78 * smooth((f - .72) / .28);
            h = mix(h, 13 * (floor(v) + band), smooth((poud - .3) / .3) * .85 * (1 - Landscapes.pass(s, x, z)));
        }
        // Crevasses split the glacier across its flow.
        if (glac > .55) {
            double c = abs(noise(s + 180, x + z * .35, z, 38));
            // They pinch out every so often: whoever falls in can walk out at the end.
            double open = smooth((noise(s + 181, x, z, 42) + .25) / .45);
            if (c < .032 && open > 0) {
                h -= 11 * open * smooth(1 - c / .032) * smooth((glac - .55) / .15);
                if (open > .3) {
                    feature = CREVASSE;
                }
            }
        }
        // Karst plateau: parallel grooves, dolines and the odd shaft.
        if (karst > .55) {
            double a = hash(s + 161, 0, 0) * PI, u = x * cos(a) + z * sin(a), v = -x * sin(a) + z * cos(a);
            double g = abs(noise(s + 162, u, v * .18, 6));
            if (g < .08) {
                h -= 1.5 + 2 * smooth(1 - g / .08);
            }
            double[] c = cells(s + 163, x, z, 64, .8);
            double rad = 5 + 6 * (hash(s + 164, (int) c[4], (int) c[5]) * .5 + .5);
            if (c[0] < rad) {
                h -= 7 * (1 - sq(c[0] / rad));
            }
            double pit = hash(s + 165, (int) c[4], (int) c[5]);
            if (pit > .72 && c[0] < 2.6) {
                h -= 34;
                feature = LAPIAZ_PIT;
            }
            // Great shafts: base jump underground, three hundred metres straight down.
            if (pit < -.82 && c[0] < 11 + 1.5 * noise(s + 166, x, z, 7)) {
                h = max(12, floor(macro) - 260) + c[0] * .7;
                feature = LAPIAZ_PIT;
            }
        }
        // Limestone slot canyons with stepped pools: the canyoning playground.
        if (gorge > .5) {
            double n = abs(noise(s + 151, wx, wz, 200) + .35 * noise(s + 152, wx, wz, 64));
            // Every couple of hundred blocks the walls lean back into a slope one can climb.
            double way = smooth((noise(s + 155, x, z, 125) - .3) / .22);
            if (way > 0 && n < .7) {
                double low = 6 * (int) floor((h - 30 - 24 * (noise(s + 153, x, z, 230) * .5 + .5)) / 6);
                h = mix(h, min(h, low + max(0, n * 105 - 7) * .62), way * smooth((gorge - .5) / .2));
            }
            if (n < .07) {
                double q = 1 - n / .07, k = smooth((gorge - .5) / .2);
                double floor = h - 30 - 24 * (noise(s + 153, x, z, 230) * .5 + .5);
                int step = 6 * (int) floor(floor / 6);
                double cut = max(step, h - 48 * smooth(q * 2.4));
                h = mix(h, cut, k);
                feature = CANYON;
                if (wet && k > .98 && q > .38 && river > 140) {
                    water = step + 3;
                    h = min(h, step + (hash(s + 154, x, z) > .93 ? 1.6 : 0));
                    if (h > step + .5) {
                        feature = BOULDER;
                    }
                }
            }
        }
        Biome biome = best;
        if (wet && water == Atlas.DRY && w[Biome.PEAT_BOG.ordinal()] > .7) {
            // Peat bog: steps of three blocks with dark pools on each tread.
            double v = h / 3, f = v - floor(v);
            int level = 3 * (int) floor(v);
            h = level + 3 * smooth((f - .8) / .2);
            if (f > .12 && f < .72 && noise(s + 228, x, z, 11) > .12) {
                water = level;
                h = level - 1 - (noise(s + 229, x, z, 6) > .2 ? 1 : 0);
            }
        }
        if (wet && water == Atlas.DRY && w[Biome.HOT_SPRINGS.ordinal()] > .72 && river > 60) {
            // Travertine basins: every cell is a level pool behind its rim.
            double[] c = cells(s + 230, x, z, 13, .7);
            int qx = (int) c[2], qz = (int) c[3];
            double cm = Atlas.macro(s, qx, qz);
            var cb = Atlas.flow(s, qx, qz, cm);
            double[] cp = Climates.climate(s, qx, qz, cb.near, cm);
            int level = 2 * (int) floor((cb.base + max(2, Landscapes.blend(s, qx, qz, Climates.weights(cp), cp, cb.base, cb.near))) / 2);
            if (c[1] - c[0] < 1.5) {
                h = level + 1;
                feature = RIM;
            } else {
                water = level;
                h = level - 1.6;
            }
        }
        // Lakes: an even surface, a shelving bed and a moraine where needed.
        if (wet && water == Atlas.DRY) {
            double[] lk = Tarns.nearestLake(s, x, z);
            if (lk != null) {
                double d = hypot(x - lk[0], z - lk[1]) / (lk[2] * (1 + .22 * noise(s + 194, x, z, 22)));
                int level = (int) lk[3];
                if (d < 1) {
                    double bed = level - 1 - (2 + lk[2] * .16) * (1 - d * d);
                    h = min(h, bed);
                    water = level;
                    biome = Biome.ALPINE_LAKE;
                } else {
                    double rim = (d - 1) * lk[2];
                    if (rim < 8) {
                        h = max(h, mix(level + 1.4, h, smooth(rim / 8)));
                    }
                }
            }
        }
        if (wet && water == Atlas.DRY && w[Biome.SALT_FLATS.ordinal()] > .75 && noise(s + 272, x, z, 34) > .3) {
            // A film of water over the salt: the sky lies on the ground.
            water = (int) floor(h);
            h = water - .6;
        }
        double lava = p[9] > 1 ? Atlas.crater(s, x, z) : -1;
        if (lava > 0) {
            water = (int) lava;
            h = lava - 4;
            feature = LAVA;
        }
        // Never below 1200 m, always above 3200 m; in between the season of the region decides.
        double line = p[11] + 45 * noise(s + 195, x, z, 90);
        if (best == Biome.SPRING_THAW) {
            // Patches: the snow holds in the hollows and has gone from the humps.
            line += 170 * noise(s + 196, x, z, 26) + 60 * noise(s + 197, x, z, 8);
        } else if (!best.summer) {
            line -= 170;
        }
        int snow = (int) max(Climates.LOWEST, min(Climates.HIGHEST, line));
        // Glades and woods of the winter landscapes: trees only root where the snow is thin.
        double wood = switch (best) {
            case SNOW_FOREST, HOARFROST, STONE_PINES -> -.35;
            case POWDER_BOWLS -> .42;
            case NORDIC_PLATEAU -> .4;
            case TUNDRA, FROZEN_LAKES -> .62;
            default -> 9;
        };
        if (feature == 0 && wood < 9 && h < 2350 && water == Atlas.DRY && grad(s + 231, x, z, 54) > wood) {
            feature = GROVE;
        }
        return new Land(h, biome, water, snow, p[1], p[2] > .22, feature);
    }

    /** Shafts of the karst whose cell is near a point: x, z, radius. */
    static java.util.List<int[]> shafts(long s, int x, int z) {
        var out = new java.util.ArrayList<int[]>();
        int ci = floorDiv(x, 64), cj = floorDiv(z, 64);
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                double pit = hash(s + 165, i, j);
                if (pit <= .72 && pit >= -.82) {
                    continue;
                }
                double qx = (i + .5 + .5 * .8 * hash(s + 163, i, j)) * 64, qz = (j + .5 + .5 * .8 * hash(s + 164, i, j)) * 64;
                out.add(new int[] {(int) floor(qx), (int) floor(qz), pit > 0 ? 2 : 11});
            }
        }
        return out;
    }

}
