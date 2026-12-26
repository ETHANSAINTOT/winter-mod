package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;

/** Lays out the villages of a resort and what stands on its summits. */
final class ResortVillages {
    private final Resort resort;

    ResortVillages(Resort resort) {
        this.resort = resort;
    }

    /** Streets run ROW blocks apart, STREET blocks in front of the houses. */
    static final int ROW0 = 8, ROW = 32, STREET = 13;

    private static int lot(String kind) {
        return switch (kind) {
            case "gym" -> 32;
            case "hotel" -> 27;
            case "tent" -> 26;
            case "village_restaurant", "town_hall", "shop" -> 24;
            case "helipad" -> 20;
            case "canyon_base" -> 24;
            default -> 23;
        };
    }

    /** Is this column in a street, a square or an alley of a village? */
    boolean street(int x, int z) {
        for (int v = 0; v < 3; v++) {
            int[] a = resort.villages[v];
            int d = a[2];
            double dx = x - a[0], dz = z - a[1], w = dx * Resort.DIR[d][0] + dz * Resort.DIR[d][1],
                u = -dx * Resort.DIR[d][1] + dz * Resort.DIR[d][0];
            int rows = v == 0 && !resort.summerKind() ? 4 : 3;
            if (abs(u) > 66 || w < -24 || w > ROW0 + (rows - 1) * ROW) {
                continue;
            }
            if (abs(u) <= 2 && w < ROW0 - STREET + 1) {
                return true;
            }
            for (int r = 0; r < rows; r++) {
                if (abs(w - (ROW0 + r * ROW - STREET)) <= 1.5) {
                    return true;
                }
            }
            // Two cross streets close the block.
            if (abs(abs(u) - 65) <= 1.5 && w > ROW0 - STREET) {
                return true;
            }
        }
        return false;
    }

    void village(int v) {
        int[] a = resort.villages[v];
        int d = a[2];
        boolean summer = resort.summerKind();
        double r = v == 0 ? 128 : 88;
        resort.pads.add(
            new Resort.Pad(a[0] + .5 + Resort.DIR[d][0] * (v == 0 ? 26 : 14), a[1] + .5 + Resort.DIR[d][1] * (v == 0 ? 26 : 14), r,
                resort.yb, 70, summer ? 2 : 1));
        String[][] rows;
        if (v == 0 && !summer) {
            rows = new String[][] {{"chalet_a", "town_hall", "shop", "hotel", "village_restaurant", "school"},
                {"first_aid", "chalet_a", "gym", "chalet_b", "chalet_c", "helipad"},
                {"chalet_b", "snowmobiles", "chalet_a", "hotel", "chalet_c", "garage"}, {"chalet_a", "chalet_c", "chalet_b", "chalet_a"}};
        } else if (summer) {
            rows = switch (resort.kind) {
                // A real village, open all summer long.
                case HIKING -> v == 0
                    ? new String[][] {{"hotel", "shop", "town_hall", "village_restaurant"}, {"chalet_a", "gym", "chalet_b", "helipad"},
                        {"chalet_c", "first_aid", "chalet_a", "chalet_b"}}
                    : new String[][] {{"chalet_b", "shop", "village_restaurant", v == 2 ? "canyon_base" : "bike_shop"},
                        {"chalet_a", "tent", "chalet_c", "helipad"}, {"tent", "chalet_a", "tent"}};
                case BIKE_PARK -> new String[][] {{"bike_shop", "shop", "village_restaurant", v == 0 ? "hotel" : "chalet_b"},
                    {"garage", "gym", "chalet_b", "helipad"}, {"tent", "tent", v == 0 ? "first_aid" : "chalet_a", "tent"}};
                default -> new String[][] {{"canyon_base", "shop", "raft_base", "village_restaurant"}, {"tent", "gym", "chalet_b", "helipad"},
                    {"chalet_c", "tent", v == 0 ? "first_aid" : "chalet_a", "tent"}};
            };
        } else {
            rows = new String[][] {{"chalet_b", "shop", "village_restaurant", "snowmobiles"}, {"chalet_a", "hotel", "chalet_c", "helipad"},
                {"chalet_c", "chalet_a", "chalet_b"}};
        }
        // No two resorts share a plan: a speciality in the back row, then every street dealt anew.
        String more = summer ? "" : switch (resort.kind) {
            case NORDIC, FREERIDE -> "snowmobiles";
            case FAMILY, FREESTYLE, BEGINNER -> "school";
            default -> "";
        };
        if (!more.isEmpty()) {
            for (String[] row : rows) {
                if (row != rows[0]) {
                    for (int k = 0; k < row.length; k++) {
                        if (row[k].equals("chalet_b")) {
                            row[k] = more;
                            break;
                        }
                    }
                }
            }
        }
        var deal = new java.util.Random(resort.seed * 31 + resort.i * 7919L + resort.j * 104729L + v);
        for (String[] row : rows) {
            java.util.Collections.shuffle(java.util.Arrays.asList(row), deal);
        }
        int c = 0;
        for (int row = 0; row < rows.length; row++) {
            double u = 0;
            for (String k : rows[row]) {
                u -= lot(k) / 2.0;
            }
            for (String k : rows[row]) {
                double m = u + lot(k) / 2.0, w = ROW0 + row * ROW;
                u += lot(k);
                int x = (int) round(a[0] + Resort.DIR[d][0] * w - Resort.DIR[d][1] * m),
                    z = (int) round(a[1] + Resort.DIR[d][1] * w + Resort.DIR[d][0] * m);
                resort.structs.add(new Resort.Struct(k, x, resort.yb, z, (d + 2) & 3, k.equals("raft_base") ? -2 : c, resort.name, 16));
                c++;
            }
            // Lamps, decorated firs and mulled-wine stalls along the street in front of the houses.
            for (int k = -5; k <= 5; k++) {
                double q = k * 11 + 5, w = ROW0 + row * ROW - STREET + (k % 2 == 0 ? 3 : -3);
                if (abs(q) < 4 && row == 0) {
                    continue;
                }
                String what = floorMod(k + row, 3) == 0 ? (summer ? "planter" : "fir") : "street_light";
                resort.structs.add(new Resort.Struct(what, (int) round(a[0] + Resort.DIR[d][0] * w - Resort.DIR[d][1] * q), resort.yb,
                    (int) round(a[1] + Resort.DIR[d][1] * w + Resort.DIR[d][0] * q), d, c++, "", 3));
            }
        }
        resort.structs.add(new Resort.Struct(summer ? "planter" : "bandstand",
            (int) round(a[0] - Resort.DIR[d][0] * 22 - Resort.DIR[d][1] * 13), resort.yb,
            (int) round(a[1] - Resort.DIR[d][1] * 22 + Resort.DIR[d][0] * 13), (d + 1) & 3, v, resort.name, 5));
        resort.structs.add(new Resort.Struct("place", a[0] - Resort.DIR[d][0] * 22, resort.yb, a[1] - Resort.DIR[d][1] * 22, (d + 2) & 3, v,
            resort.name, 8));
    }

    /** One face of a summer mountain: canyons, river, bike runs, crags, trails and their lifts. */
    void summit(int[] v, int k) {
        int f = v[2];
        double a = atan2(Resort.DIR[f][1], Resort.DIR[f][0]);
        boolean waters = resort.kind == Resort.Kind.WHITE_WATER || resort.kind == Resort.Kind.HIKING && k == 2;
        double[] at = resort.kind == Resort.Kind.WHITE_WATER ? new double[] {-.5, .02, .5} : waters ? new double[] {-.42, .34} : new double[0];
        for (double o : at) {
            double q = a + o, r = resort.radius * .24;
            double[][] p = resort.draft
                .pick(14, 14,
                    () -> ResortDraft
                        .relax(resort.draft.march(resort.cx + r * cos(q), resort.cz + r * sin(q), 3, 200, f, .16, .77, 0, .42, o), 2),
                    z -> {
                        double[] y = resort.draft.heights(z, 3, 1.4, 0, -999);
                        y[0] += resort.draft.tangle(z, 22, true);
                        return y;
                    });
            resort.waterPlans.canyon(p, Resort.CANYON_NAMES[floorMod(resort.draft.names++ * 3 + resort.i + k, Resort.CANYON_NAMES.length)]);
            resort.waterPlans.out(resort.paths.get(resort.paths.size() - 1), f, o, v);
        }
        if (waters) {
            resort.waterPlans.raft(f, a, v);
        }
        // Runs for mountain bikes: the whole mountain in a park, one face of a summer resort.
        int[] lines = resort.kind == Resort.Kind.BIKE_PARK ? k == 0 ? new int[] {0, 1, 2, 3} : k == 1 ? new int[] {1, 2, 3} : new int[] {0, 2}
            : resort.kind == Resort.Kind.HIKING && k == 1 ? new int[] {0, 1, 2} : new int[0];
        for (int n = 0; n < lines.length; n++) {
            resort.runPlans.bike(f, (n - (lines.length - 1) / 2.0) * 1.25 / lines.length + .06, lines[n], ++resort.runPlans.bikes, v);
        }
        crags(f, a, new String[] {"Beginners' Slab", "Great Wall", "The Pillar", "Sunny Slab"}, 3);
        trails(f, a, v, Resort.TRAIL_NAMES);
        double r = resort.radius * .2, o = a + .24;
        switch (resort.kind) {
            case HIKING -> {
                if (k == 0) {
                    int[] to = crown(-8, -26);
                    resort.liftPlans.lift("Panorama Cable Car", LiftKind.CABLE_CAR, LiftKind.CABLE_CAR.usualSeats(), 11, v, -34, -66, to[0], to[1]);
                } else {
                    resort.liftPlans.lift(k == 1 ? "Meadow Chairlift" : "Lake Gondola", k == 1 ? LiftKind.CHAIR : LiftKind.PULSED,
                        k == 1 ? 4 : LiftKind.PULSED.usualSeats(), 5, v, -34, -60, resort.cx + r * cos(o), resort.cz + r * sin(o));
                }
            }
            case BIKE_PARK -> resort.liftPlans.lift(k == 0 ? "Bikers' Chairlift" : k == 1 ? "Bikers' Gondola" : "Back Side Chairlift",
                k == 1 ? LiftKind.GONDOLA : k == 0 ? LiftKind.CHAIR : LiftKind.FIXED_CHAIR, k == 1 ? 8 : 4, k == 1 ? 14 : 1, v, -34, -60,
                resort.cx + r * cos(o), resort.cz + r * sin(o));
            default -> resort.liftPlans.lift("Canyon Gondola", LiftKind.GONDOLA, 6, 5, v, -34, -60, resort.cx + r * cos(o), resort.cz + r * sin(o));
        }
        flight(f, a, v);
    }

    /** The quiet side of a ski resort: tracks for skins and snowshoes, frozen falls to climb, and a lift of its own. */
    void touring(int[] v) {
        int f = v[2];
        double a = atan2(Resort.DIR[f][1], Resort.DIR[f][0]), r = resort.radius * .2, o = a - .05;
        crags(f, a, new String[] {"Blue Icefall", "Frozen Organ", "Crystal Curtain", "Blue Icefall"},
            resort.kind == Resort.Kind.BEGINNER ? 1 : resort.kind == Resort.Kind.FAMILY || resort.kind == Resort.Kind.NORDIC ? 2 : 3);
        trails(f, a, v, Resort.TOURING_NAMES);
        LiftKind car = switch (resort.kind) {
            case GLACIER -> LiftKind.TRI_CABLE;
            case FREERIDE, NORDIC, BEGINNER -> LiftKind.FIXED_CHAIR;
            case FREESTYLE, FAMILY -> LiftKind.CHAIR;
            default -> LiftKind.GONDOLA;
        };
        resort.liftPlans.lift(car.family == LiftKind.Family.CHAIR ? "Back Bowl Chairlift" : "Back Bowl Gondola", car,
            car == LiftKind.FIXED_CHAIR ? 2 : car == LiftKind.CHAIR ? 4 : car == LiftKind.GONDOLA ? 6 : car.usualSeats(), 5, v, -34, -60,
            resort.cx + r * cos(o), resort.cz + r * sin(o));
        flight(f, a, v);
    }

    /** Walls to climb half-way up, clear of everything else. */
    private void crags(int f, double a, String[] titles, int most) {
        int n = 0;
        // First where the ground in front is even, then wherever there is room.
        for (int pass = 0; pass < 15 * 3; pass++) {
            double o = new double[] {-.62, -.05, .66, .2, -.25}[pass % 15 / 3], t = new double[] {.7, .55, .42}[pass % 3];
            {
                if (n >= most) {
                    break;
                }
                double q = a + o, x = resort.cx + resort.radius * t * cos(q), z = resort.cz + resort.radius * t * sin(q);
                int half = 18 + n * 4, height = n == 0 ? 16 : n == 1 ? 30 : 46;
                if (resort.draft.crowded(x, z, null, half + 16)) {
                    continue;
                }
                double low = 1e9, up = -1e9, sum = 0;
                for (int s = -1; s <= 1; s++) {
                    double g = resort.shape.mount(x + Resort.DIR[f][0] * 8 - Resort.DIR[f][1] * half * s * .8,
                        z + Resort.DIR[f][1] * 8 + Resort.DIR[f][0] * half * s * .8);
                    low = min(low, g);
                    up = max(up, g);
                    sum += g / 3;
                }
                if (up - low > 12 + 14 * (pass / 15)) {
                    continue;
                }
                int y = (int) floor(sum);
                resort.crags.add(new Resort.Crag((int) floor(x), y, (int) floor(z), f, half, height, titles[n] + " • " + resort.name));
                resort.structs
                    .add(new Resort.Struct("crag", (int) floor(x), y, (int) floor(z), f, resort.crags.size() - 1, titles[n], half + 4));
                n++;
            }
        }
    }

    /** Two ways on foot from the summit to the camp, through the crags' level. */
    private void trails(int f, double a, int[] v, String[] names) {
        for (int t = 0; t < 2; t++) {
            double q = a + (t == 0 ? .2 : -.2);
            int w = t;
            double[][] p = resort.draft.pick(6, 14,
                () -> ResortDraft.relax(
                    resort.draft.join(
                        resort.draft.march(resort.cx + 52 * cos(q), resort.cz + 52 * sin(q), .24 + .05 * w, 130 - 30 * w, f, .17, .93, 0,
                            .3, w == 0 ? .14 : -.14),
                        v[0] - Resort.DIR[f][0] * 40 + Resort.DIR[f][1] * (w == 0 ? 30 : -30),
                        v[1] - Resort.DIR[f][1] * 40 - Resort.DIR[f][0] * (w == 0 ? 30 : -30)),
                    1),
                z -> resort.draft.heights(z, 2, .85, -.6, resort.yb));
            Resort.Path trail = resort.draft.add(Resort.Type.TRAIL,
                names[floorMod(resort.draft.names++ + resort.i, names.length)], t + 1, t, p,
                resort.draft.heights(p, 2, .85, -.6, resort.yb));
            resort.runPlans.dress(trail, 170);
        }
    }

    /** Where paragliders leave, and where they aim to land. */
    private void flight(int f, double a, int[] v) {
        resort.structs.add(
            new Resort.Struct("takeoff", (int) (resort.cx + resort.radius * .3 * cos(a + .12)), -999,
                (int) (resort.cz + resort.radius * .3 * sin(a + .12)), f, 0, resort.name, 14));
        resort.structs
            .add(new Resort.Struct("target", v[0] + Resort.DIR[f][0] * 105, -999, v[1] + Resort.DIR[f][1] * 105, f, 0, resort.name, 9));
    }

    /** A place on the summit, seen from the main village: so far towards it, so far to the side. */
    int[] crown(int a, int b) {
        int m = resort.villages[0][2];
        return new int[] {resort.cx + Resort.DIR[m][0] * a - Resort.DIR[m][1] * b, resort.cz + Resort.DIR[m][1] * a + Resort.DIR[m][0] * b};
    }

    /** Summit: cross, viewpoint, restaurant, launch sites. */
    void top() {
        int m = resort.villages[0][2];
        int[] inn = crown(-34, 10), view = crown(14, 0), drop = crown(-20, 38);
        resort.structs.add(new Resort.Struct("restaurant", inn[0], resort.yp, inn[1], m, 3, resort.name, 16));
        resort.structs.add(new Resort.Struct("cross", resort.cx, resort.yp, resort.cz, m, 0, resort.name, 3));
        resort.structs.add(new Resort.Struct("orientation_table", view[0], resort.yp, view[1], m, 0, resort.name, 4));
        resort.structs.add(new Resort.Struct("heli_drop", drop[0], resort.yp, drop[1], m, 0, resort.name, 5));
        for (int d = 0; d < 4; d++) {
            resort.structs.add(new Resort.Struct("summit", resort.cx + Resort.DIR[d][0] * 44 - Resort.DIR[d][1] * 7, resort.yp,
                resort.cz + Resort.DIR[d][1] * 44 + Resort.DIR[d][0] * 7, d, d, resort.name, 4));
        }
    }
}
