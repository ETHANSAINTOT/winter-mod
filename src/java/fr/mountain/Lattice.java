package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** The big mountains by cell of a large grid: which one covers a place, which one is the nearest. Laid out from the seed alone. */
final class Lattice {
    private Lattice() {
    }

    // ---- Lattice -----------------------------------------------------------
    /** The mountains known of one seed; the next world gets a memory of its own. */
    private record Memory(long seed, ConcurrentHashMap<Long, Resort> all) {
    }

    private static volatile Memory memory = new Memory(0, new ConcurrentHashMap<>());

    private static ConcurrentHashMap<Long, Resort> all(long seed) {
        Memory m = memory;
        if (m.seed != seed) {
            synchronized (Lattice.class) {
                m = memory;
                if (m.seed != seed) {
                    memory = m = new Memory(seed, new ConcurrentHashMap<>());
                }
            }
        }
        return m.all;
    }

    static Resort cell(long seed, int i, int j) {
        var all = all(seed);
        boolean giant = giant(seed, i, j);
        if (giant) {
            i = corner(seed, i, true);
            j = corner(seed, j, false);
        }
        long key = ((long) i << 32) | (j & 0xffffffffL);
        Resort d = all.get(key);
        if (d != null) {
            return d;
        }
        if (all.size() > 400) {
            all.clear();
        }
        Resort n = new Resort(seed, i, j, giant), old = all.putIfAbsent(key, n);
        return old == null ? n : old;
    }

    /** The mountain covering a column, or null. */
    static Resort at(long seed, int x, int z) {
        Resort d = cell(seed, floorDiv(x + Resort.CELL / 2, Resort.CELL), floorDiv(z + Resort.CELL / 2, Resort.CELL));
        return !d.absent && hypot(x - d.cx, z - d.cz) < d.radius + Resort.EDGE ? d : null;
    }

    /** Where travellers arrive: the resort of the high plateau, at about 1500 m whatever the seed. */
    static Resort gateway(long seed) {
        return cell(seed, 0, 0);
    }

    public static Resort nearest(long seed, int x, int z, Resort.Kind kind) {
        int ci = floorDiv(x + Resort.CELL / 2, Resort.CELL), cj = floorDiv(z + Resort.CELL / 2, Resort.CELL);
        Resort best = null;
        double bd = 1e18;
        for (int a = ci - 4; a <= ci + 4; a++) {
            for (int b = cj - 4; b <= cj + 4; b++) {
                Resort d = cell(seed, a, b);
                if (d.absent || (kind == null ? d.kind == Resort.Kind.TITAN : d.kind != kind)) {
                    continue;
                }
                double q = hypot(x - d.villages[0][0], z - d.villages[0][1]);
                if (q < bd) {
                    bd = q;
                    best = d;
                }
            }
        }
        return best;
    }

    /** Zero on and beside a big mountain, one well away from all of them: keeps their feet clear of other peaks. */
    static double clear(long seed, int x, int z) {
        int a = floorDiv(x, Resort.CELL), b = floorDiv(z, Resort.CELL);
        double k = 1;
        for (int p = 0; p < 2; p++) {
            for (int q = 0; q < 2; q++) {
                Resort d = cell(seed, a + p, b + q);
                if (!d.absent) {
                    k = min(k, smooth((hypot(x - d.cx, z - d.cz) - d.radius - 120) / 620));
                }
            }
        }
        return k;
    }

    /** True when a rectangle touches any big mountain. */
    static boolean covered(long seed, int x0, int z0, int x1, int z1, int margin) {
        for (int a = floorDiv(x0 - Resort.CELL / 2, Resort.CELL); a <= floorDiv(x1 + Resort.CELL * 3 / 2, Resort.CELL); a++) {
            for (int b = floorDiv(z0 - Resort.CELL / 2, Resort.CELL); b <= floorDiv(z1 + Resort.CELL * 3 / 2, Resort.CELL); b++) {
                Resort d = cell(seed, a, b);
                double qx = max(x0, min(x1, d.cx)), qz = max(z0, min(z1, d.cz));
                if (!d.absent && hypot(qx - d.cx, qz - d.cz) < d.radius + Resort.EDGE + margin) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Which cells of four by four belong to giants: the seed slides the pattern, but never onto the origin. */
    private static boolean giant(long seed, int i, int j) {
        if (!slot(seed, i, j)) {
            return false;
        }
        int a = corner(seed, i, true), b = corner(seed, j, false);
        return hash(seed + 532, a, b) > -.4 || tallest(seed, a, b);
    }

    private static boolean slot(long seed, int i, int j) {
        int a = (int) ((hash(seed + 530, 0, 0) * .5 + .4999) * 4), b = (int) ((hash(seed + 531, 0, 0) * .5 + .4999) * 4);
        if (a >= 2 && b >= 2) {
            a -= 2;
        }
        return floorMod(i + a, 4) >= 2 && floorMod(j + b, 4) >= 2;
    }

    private static int corner(long seed, int i, boolean x) {
        int a = (int) ((hash(seed + 530, 0, 0) * .5 + .4999) * 4), b = (int) ((hash(seed + 531, 0, 0) * .5 + .4999) * 4);
        if (a >= 2 && b >= 2) {
            a -= 2;
        }
        int o = x ? a : b;
        return floorDiv(i + o, 4) * 4 + 2 - o;
    }

    /** The giant nearest to the origin is the roof of the world. */
    static boolean tallest(long seed, int i, int j) {
        int bi = 0, bj = 0;
        double bd = 1e18;
        for (int a = -4; a <= 4; a++) {
            for (int b = -4; b <= 4; b++) {
                if (slot(seed, a, b) && corner(seed, a, true) == a && corner(seed, b, false) == b) {
                    double q = hypot(a + .5, b + .5);
                    if (q < bd - 1e-9) {
                        bd = q;
                        bi = a;
                        bj = b;
                    }
                }
            }
        }
        return bi == i && bj == j;
    }

    /** What stands in the cells around the origin, worked out once a seed. */
    private record Deal(long seed, Map<Long, Resort.Kind> kinds) {
    }

    private static volatile Deal deal;

    /** Every kind of resort is found within a few cells of the origin, each in its own season. */
    static Resort.Kind dealt(long seed, int i, int j) {
        Deal d = deal;
        if (d == null || d.seed != seed) {
            deal = d = new Deal(seed, deal(seed));
        }
        return d.kinds.get(((long) i << 32) | (j & 0xffffffffL));
    }

    private static Map<Long, Resort.Kind> deal(long seed) {
        Map<Long, Resort.Kind> out = new HashMap<>();
        var random = new Random(seed ^ 0x5eedL);
        List<Resort.Kind> winter = new ArrayList<>(Resort.Kind.WINTER), summer = new ArrayList<>(Resort.Kind.SUMMER);
        Collections.shuffle(winter, random);
        Collections.shuffle(summer, random);
        // Travellers arrive at 1500 m: no glacier there.
        if (winter.get(0) == Resort.Kind.GLACIER) {
            Collections.swap(winter, 0, 1);
        }
        List<int[]> cells = new ArrayList<>();
        for (int i = -5; i <= 5; i++) {
            for (int j = -5; j <= 5; j++) {
                cells.add(new int[] {i, j});
            }
        }
        cells.sort(Comparator.comparingInt((int[] c) -> c[0] * c[0] + c[1] * c[1]).thenComparingInt(c -> c[0] * 16 + c[1]));
        for (int[] c : cells) {
            if (giant(seed, c[0], c[1])) {
                continue;
            }
            double w = Climates.season(seed, c[0] * Resort.CELL, c[1] * Resort.CELL);
            List<Resort.Kind> l = w >= .8 ? winter : w <= .2 ? summer : List.of();
            if (l.isEmpty() || (c[0] != 0 || c[1] != 0) && Resort.around(seed, c[0] * Resort.CELL, c[1] * Resort.CELL, 1250) < 650) {
                continue;
            }
            out.put(((long) c[0] << 32) | (c[1] & 0xffffffffL), l.remove(0));
        }
        return out;
    }
}
