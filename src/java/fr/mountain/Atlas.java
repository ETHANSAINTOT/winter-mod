package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The large scale of the world, in metres above the sea: one high continent, its coasts, islands that are
 * mountains standing in the water, mountain chains, and the rivers that drain all of it. Every river runs
 * from node to node of a jittered lattice, always to the lowest neighbour, down to a lake or to the sea.
 * Nothing repeats and nothing depends on where the player comes from: only on the seed.
 */
final class Atlas {
    /** Marks a column without water. */
    static final int DRY = -999;
    static final int SEABED = -124, SPAWN = 1500, NODE = 640, ISLE = 2100;
    static final double SPAWN_REACH = 5200;

    // ---- Continent -----------------------------------------------------------
    /** Above zero is land. */
    static double continent(long s, double x, double z) {
        double wx = x + 430 * grad(s + 900, x, z, 2600), wz = z + 430 * grad(s + 901, x, z, 2600);
        double c = .31 + .7 * grad(s + 902, wx, wz, 13500) + .33 * grad(s + 903, wx, wz, 4100) + .15 * grad(s + 904, wx, wz, 1700)
            + .055 * grad(s + 905, x, z, 640) + .02 * grad(s + 906, x, z, 210);
        double r = x * x + z * z;
        // Whatever the seed, travellers arrive inland.
        return r < SPAWN_REACH * SPAWN_REACH ? c + max(0, .55 - c) * smooth(1.25 - sqrt(r) / SPAWN_REACH * 1.25) : c;
    }

    private static double land(double c) {
        if (c <= 0) {
            return max(SEABED + 4, c < -.05 ? -26 + (c + .05) * 430 : c * 520);
        }
        if (c < .1) {
            return 1700 * c;
        }
        if (c < .36) {
            return 170 + (c - .1) * 4100;
        }
        if (c < .64) {
            return 1236 + (c - .36) * 1500;
        }
        return 1656 + min(360, (c - .64) * 700);
    }

    /** Sheer or sandy: which kind of shore this is, 0 beach to 1 cliff. */
    static double sheer(long s, double x, double z) {
        return smooth((grad(s + 910, x, z, 780) + .35 * grad(s + 911, x, z, 240) - .02) / .2);
    }

    /** Bare elevation before resorts and rivers. */
    static double raw(long s, double x, double z) {
        double c = continent(s, x, z), h = land(c), r = hypot(x, z);
        if (c > .2) {
            double in = smooth((c - .2) / .28);
            h += in * 300 * grad(s + 907, x, z, 3100);
            double home = smooth(1.35 - r / 3600);
            double chain = smooth((grad(s + 908, x, z, 7600) + .12) / .4) * in * (1 - home);
            if (chain > 0) {
                double crest = 1
                    - min(1, abs(grad(s + 909, x + 280 * grad(s + 912, x, z, 1900), z + 280 * grad(s + 913, x, z, 1900), 5400)));
                h += chain * 2000 * pow(crest, 1.8);
            }
            h = mix(h, SPAWN + 90 * grad(s + 914, x, z, 900), home);
        }
        if (c < .05) {
            h = max(h, isle(s, x, z));
        }
        return shore(h, s, x, z);
    }

    /** Beaches lie flat on both sides of the water line, cliffs drop straight into it. */
    private static double shore(double h, long s, double x, double z) {
        if (h <= -70 || h >= 420) {
            return h;
        }
        double k = sheer(s, x, z);
        double sand = abs(h) < 34 ? h * abs(h) / 34 : h;
        double cliff = h + (h > 0 ? (46 + 34 * grad(s + 915, x, z, 150)) * smooth(h / 5) * smooth((420 - h) / 330)
            : -16 * smooth(-h / 5) * smooth((70 + h) / 50));
        return mix(sand, cliff, k);
    }

    /** Island of a cell: x, z, radius, height, 1 for a volcano; empty when the sea is open there. */
    private static final ConcurrentHashMap<Long, double[]> ISLES = new ConcurrentHashMap<>();

    static double[] island(long s, int i, int j) {
        long key = (s * 31 + i) * 1_000_003L + j;
        double[] a = ISLES.get(key);
        if (a != null) {
            return a;
        }
        if (ISLES.size() > 20000) {
            ISLES.clear();
        }
        double x = (i + .5 + .27 * hash(s + 930, i, j)) * ISLE, z = (j + .5 + .27 * hash(s + 931, i, j)) * ISLE,
            q = hash(s + 932, i, j) * .5 + .5;
        a = Tarns.NONE;
        if (continent(s, x, z) < -.03 && hash(s + 933, i, j) > -.72) {
            double radius = 170 + 900 * q * q, height = (90 + 1500 * pow(hash(s + 934, i, j) * .5 + .5, 1.4)) * pow(radius / 700, .75);
            boolean fire = radius > 330 && hash(s + 935, i, j) > .15;
            a = new double[] {x, z, radius, fire ? max(300, height * .9) : height, fire ? 1 : 0};
        }
        ISLES.put(key, a);
        return a;
    }

    private static double isle(long s, double x, double z) {
        int ci = (int) floor(x / ISLE), cj = (int) floor(z / ISLE);
        double h = -1e9;
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                double[] a = island(s, i, j);
                if (a.length == 0) {
                    continue;
                }
                double d = hypot(x - a[0], z - a[1]) / a[2];
                if (d > 1.9) {
                    continue;
                }
                d *= 1 + .34 * grad(s + 936, x, z, a[2] * .9) + .13 * grad(s + 937, x, z, a[2] * .3);
                double v = d < 1 ? a[3] * pow(1 - d, a[4] > 0 ? 1.15 : 1.32) : -150 * (d - 1);
                if (a[4] > 0) {
                    // Crater: the cone is cut off and hollowed.
                    double rim = .13, top = a[3] * pow(1 - rim, 1.15);
                    if (d < rim) {
                        v = top - 70 * smooth((rim - d) / .09);
                    }
                }
                h = max(h, v);
            }
        }
        return h;
    }

    /** How volcanic a place is: 0 to 1, over 1 inside the crater. */
    static double fire(long s, double x, double z) {
        int ci = (int) floor(x / ISLE), cj = (int) floor(z / ISLE);
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                double[] a = island(s, i, j);
                if (a.length == 0 || a[4] == 0) {
                    continue;
                }
                double d = hypot(x - a[0], z - a[1]) / a[2];
                if (d > 1.7) {
                    continue;
                }
                d *= 1 + .34 * grad(s + 936, x, z, a[2] * .9) + .13 * grad(s + 937, x, z, a[2] * .3);
                if (d < .075) {
                    return 2;
                }
                return smooth((1.25 - d) / .25);
            }
        }
        return 0;
    }

    /** Level of the lava in the crater around a point, -1 outside. */
    static double crater(long s, double x, double z) {
        int ci = (int) floor(x / ISLE), cj = (int) floor(z / ISLE);
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                double[] a = island(s, i, j);
                if (a.length > 0 && a[4] > 0 && hypot(x - a[0], z - a[1]) < a[2] * .2) {
                    return floor(a[3] * pow(.87, 1.15) - 62);
                }
            }
        }
        return -1;
    }

    /** Elevation of the country: resorts and giants rest on ground levelled for them. */
    static double macro(long s, double x, double z) {
        double h = raw(s, x, z);
        int a = floorDiv((int) floor(x), Resort.CELL), b = floorDiv((int) floor(z), Resort.CELL);
        double sum = 0, acc = 0;
        Resort d0 = Lattice.cell(s, a, b), d1 = Lattice.cell(s, a, b + 1), d2 = Lattice.cell(s, a + 1, b),
            d3 = Lattice.cell(s, a + 1, b + 1);
        for (int k = 0; k < 4; k++) {
            Resort d = k == 0 ? d0 : k == 1 ? d1 : k == 2 ? d2 : d3;
            // A giant fills several cells of the grid and counts once.
            if (d.absent || k > 0 && d.same(d0) || k > 1 && d.same(d1) || k > 2 && d.same(d2)) {
                continue;
            }
            double near = d.influence(x, z);
            sum += near;
            acc += near * d.yb;
        }
        return sum <= 0 ? h : sum > 1 ? acc / sum : h * (1 - sum) + acc;
    }

    // ---- Rivers -----------------------------------------------------------------
    static final int[][] AROUND = {{1, 0}, {1, 1}, {0, 1}, {-1, 0}, {-1, -1}, {0, -1}};

    /** level is where the water stands; lake is the radius of the lake there, 0 for none. */
    record Node(int i, int j, double x, double z, double e, boolean sea, boolean blocked) {
        /** Two threads may each have made their own copy of a node: only its place in the grid tells it apart. */
        boolean same(Node o) {
            return o != null && o.i == i && o.j == j;
        }
    }

    /** Reach of a river between two nodes. A null path is a node that drains nowhere. */
    static final class Reach {
        double[] x, z, s, half, mean, gorge, cut;
        int[] level;
        boolean wet;
        int acc;
        /** Boxes of eight segments, to skip the far ones. */
        double[] box;
        double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;

        double length() {
            return s[s.length - 1];
        }
    }

    static final class Lake {
        double x, z, r;
        int level;
    }

    /** What is known of one seed. A thread still busy with the world before writes into the memory of that one. */
    private static final class Memory {
        final long seed;
        final ConcurrentHashMap<Long, Node> nodes = new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long, Object> reaches = new ConcurrentHashMap<>(), lakes = new ConcurrentHashMap<>();

        Memory(long seed) {
            this.seed = seed;
        }

        private static void trim(ConcurrentHashMap<?, ?> m, int most) {
            if (m.size() > most) {
                m.clear();
            }
        }
    }

    private static final Object NOTHING = new Object();
    private static volatile Memory memory = new Memory(0);

    private static Memory memory(long s) {
        Memory m = memory;
        if (m.seed != s) {
            synchronized (Atlas.class) {
                m = memory;
                if (m.seed != s) {
                    memory = m = new Memory(s);
                }
            }
        }
        return m;
    }

    private static Memory trimmed(long s) {
        Memory m = memory(s);
        Memory.trim(m.nodes, 60000);
        Memory.trim(m.reaches, 9000);
        Memory.trim(m.lakes, 30000);
        return m;
    }

    private static long key(int i, int j) {
        return ((long) i << 32) | (j & 0xffffffffL);
    }

    static Node node(long s, int i, int j) {
        var nodes = memory(s).nodes;
        Node n = nodes.get(key(i, j));
        if (n != null) {
            return n;
        }
        double x = (i + .5 + .29 * hash(s + 920, i, j)) * NODE, z = (j + .5 + .29 * hash(s + 921, i, j)) * NODE;
        double m = macro(s, x, z);
        boolean blocked = Lattice.covered(s, (int) x, (int) z, (int) x, (int) z, 70), sea = m < -3;
        double e = blocked ? 1e6 : sea ? -1 : max(1, m - 44 + 80 * grad(s + 922, x, z, 1500) + 9 * hash(s + 923, i, j));
        n = new Node(i, j, x, z, e, sea && !blocked, blocked);
        nodes.put(key(i, j), n);
        return n;
    }

    static Node down(long s, Node n) {
        if (n.sea || n.blocked) {
            return null;
        }
        Node best = null;
        double b = n.e - 1;
        for (int[] o : AROUND) {
            Node m = node(s, n.i + o[0], n.j + o[1]);
            if (!m.blocked && m.e < b) {
                b = m.e;
                best = m;
            }
        }
        return best;
    }

    /** Number of nodes that drain through this one, counted up to a river of the largest class. */
    static int gathered(long s, Node n) {
        ArrayDeque<Node> todo = new ArrayDeque<>();
        todo.add(n);
        int c = 0;
        while (!todo.isEmpty() && c < 48) {
            Node m = todo.poll();
            c++;
            for (int[] o : AROUND) {
                Node u = node(s, m.i + o[0], m.j + o[1]);
                if (!u.blocked && !u.sea && m.same(down(s, u))) {
                    todo.add(u);
                }
            }
        }
        return c;
    }

    /** Lake on a node: always where the water has no way out, sometimes on a flat stretch of a river. */
    static Lake lake(long s, int i, int j) {
        var lakes = trimmed(s).lakes;
        Object o = lakes.get(key(i, j));
        if (o == null) {
            o = pond(s, node(s, i, j));
            lakes.put(key(i, j), o);
        }
        return o == NOTHING ? null : (Lake) o;
    }

    private static Object pond(long s, Node n) {
        if (n.sea || n.blocked || n.e < 12) {
            return NOTHING;
        }
        boolean sink = down(s, n) == null;
        double q = hash(s + 924, n.i, n.j) * .5 + .5;
        if (!sink && q < .62) {
            return NOTHING;
        }
        double r = sink ? 48 + 100 * q : 22 + 90 * (q - .62);
        double lo = 1e9, hi = -1e9;
        for (int k = 0; k < 8; k++) {
            double m = macro(s, n.x + (r + 50) * cos(k * PI / 4), n.z + (r + 50) * sin(k * PI / 4));
            lo = min(lo, m);
            hi = max(hi, m);
        }
        if (!sink && hi - lo > 34 || hi - lo > 120) {
            return NOTHING;
        }
        if (Lattice.covered(s, (int) (n.x - r), (int) (n.z - r), (int) (n.x + r), (int) (n.z + r), 40)) {
            return NOTHING;
        }
        Lake l = new Lake();
        l.x = n.x;
        l.z = n.z;
        l.r = r;
        l.level = (int) floor(min(n.e, lo - 3));
        return l.level < 4 ? NOTHING : l;
    }

    private static int stand(long s, Node n) {
        if (n.sea) {
            return 0;
        }
        Lake l = lake(s, n.i, n.j);
        return l != null ? l.level : (int) floor(n.e);
    }

    /** The reach that leaves a node, or null. */
    static Reach reach(long s, int i, int j) {
        var reaches = trimmed(s).reaches;
        Object o = reaches.get(key(i, j));
        if (o == null) {
            Reach r = flow(s, node(s, i, j));
            o = r == null ? NOTHING : r;
            reaches.put(key(i, j), o);
        }
        return o == NOTHING ? null : (Reach) o;
    }

    private static Reach flow(long s, Node a) {
        Node b = down(s, a);
        if (b == null) {
            return null;
        }
        Reach r = new Reach();
        r.acc = gathered(s, a);
        r.wet = r.acc >= 2;
        double dx = b.x - a.x, dz = b.z - a.z, len = hypot(dx, dz);
        int n = (int) (len / 6) + 1;
        double px = -dz / len, pz = dx / len;
        int from = stand(s, a), to = min(from, stand(s, b));
        r.x = new double[n + 1];
        r.z = new double[n + 1];
        r.s = new double[n + 1];
        r.half = new double[n + 1];
        r.mean = new double[n + 1];
        r.gorge = new double[n + 1];
        r.cut = new double[n + 1];
        r.level = new int[n + 1];
        double[] high = new double[n + 1];
        Random random = new Random(s * 31 + a.i * 7919L + a.j * 104729L);
        double phase = random.nextDouble() * 6, w = from, need = 1, big = .8 + 1.2 * sqrt(r.acc);
        for (int k = 0; k <= n; k++) {
            double t = k / (double) n, env = smooth(t * 4) * smooth((1 - t) * 4);
            double off = env
                * (105 * grad(s + 925, k * 6 + a.i * 777.0, a.j * 991.0, 230) + 34 * grad(s + 926, k * 6 + a.i * 777.0, a.j * 991.0, 75));
            r.x[k] = a.x + dx * t + px * off;
            r.z[k] = a.z + dz * t + pz * off;
            if (k > 0) {
                r.s[k] = r.s[k - 1] + hypot(r.x[k] - r.x[k - 1], r.z[k] - r.z[k - 1]);
            }
            double ground = macro(s, r.x[k], r.z[k]);
            double want = k < 5 ? from : k > n - 8 ? to : max(to, min(mix(from, to, (k - 4.0) / (n - 12)), ground - 9));
            if (w - want >= need) {
                w = floor(want);
                // The next step of the bed: ripples, a sill, or now and then a real fall.
                double q = random.nextDouble(), steep = (from - to) / len;
                need = q < .5 ? 1 : q < .82 ? 3 + 5 * random.nextDouble() + 14 * steep : 9 + 15 * random.nextDouble() + 26 * steep;
            }
            if (k > n - 8) {
                w = min(w, to);
            }
            r.level[k] = (int) w;
            high[k] = ground;
            r.half[k] = r.wet ? big * (.75 + .25 * t) * (1 + .4 * noise(s + 927, k + a.i * 777.0, a.j * 991.0, 7)) : 0;
            double deep = smooth((ground - w - 24) / 40);
            r.gorge[k] = deep * smooth((grad(s + 928, k * 6 + a.i * 777.0, a.j * 991.0, 210) + .05) / .3) * env;
        }
        for (int k = 0; k <= n; k++) {
            double sum = 0, deep;
            int c = 0;
            for (int q = max(0, k - 9); q <= min(n, k + 9); q++) {
                sum += r.level[q];
                c++;
            }
            r.mean[k] = sum / c;
            deep = 0;
            c = 0;
            for (int q = max(0, k - 26); q <= min(n, k + 26); q++) {
                deep += high[q] - r.level[q];
                c++;
            }
            r.cut[k] = 170 * (1 - exp(-max(6, deep / c) / 170));
        }
        int m = (n + 7) / 8;
        r.box = new double[m * 4];
        for (int g = 0; g < m; g++) {
            double x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;
            for (int k = g * 8; k <= min(n, g * 8 + 8); k++) {
                x0 = min(x0, r.x[k]);
                x1 = max(x1, r.x[k]);
                z0 = min(z0, r.z[k]);
                z1 = max(z1, r.z[k]);
            }
            r.box[g * 4] = x0;
            r.box[g * 4 + 1] = x1;
            r.box[g * 4 + 2] = z0;
            r.box[g * 4 + 3] = z1;
            r.x0 = min(r.x0, x0);
            r.x1 = max(r.x1, x1);
            r.z0 = min(r.z0, z0);
            r.z1 = max(r.z1, z1);
        }
        return r;
    }

    /** What the rivers do to a column. */
    static final class Flow {
        /** Valley floor, distance to the nearest river bed (dry gullies included). */
        double base, near = 900;
        /** Nearest running water. */
        Reach reach;
        int k;
        double d = 1e9, s, dirX, dirZ;
        Lake lake;
        double shore = 1e9;
    }

    private static double gap(double x, double z, double x0, double x1, double z0, double z1) {
        double a = max(0, max(x0 - x, x - x1)), b = max(0, max(z0 - z, z - z1));
        return a == 0 ? b : b == 0 ? a : sqrt(a * a + b * b);
    }

    static Flow flow(long s, double x, double z, double macro) {
        Flow f = new Flow();
        double cap = macro + 16, best = cap + 60;
        f.base = cap;
        if (macro < -20) {
            return f;
        }
        int ci = (int) floor(x / NODE), cj = (int) floor(z / NODE);
        for (int i = ci - 2; i <= ci + 2; i++) {
            for (int j = cj - 2; j <= cj + 2; j++) {
                Reach r = reach(s, i, j);
                if (r != null && gap(x, z, r.x0, r.x1, r.z0, r.z1) < 520) {
                    double d2 = 1e18, at = 0;
                    int seg = -1;
                    for (int g = 0; g * 4 < r.box.length; g++) {
                        double e = gap(x, z, r.box[g * 4], r.box[g * 4 + 1], r.box[g * 4 + 2], r.box[g * 4 + 3]);
                        if (e > 520 || e * e >= d2) {
                            continue;
                        }
                        for (int k = g * 8; k < min(r.x.length - 1, g * 8 + 8); k++) {
                            double bx = r.x[k + 1] - r.x[k], bz = r.z[k + 1] - r.z[k], qx = x - r.x[k], qz = z - r.z[k];
                            double t = max(0, min(1, (qx * bx + qz * bz) / (bx * bx + bz * bz)));
                            qx -= bx * t;
                            qz -= bz * t;
                            double e2 = qx * qx + qz * qz;
                            if (e2 < d2) {
                                d2 = e2;
                                seg = k;
                                at = t;
                            }
                        }
                    }
                    if (seg >= 0) {
                        // Beside the water the bed decides; further up the valley side follows the lie of the land.
                        double d = sqrt(d2), level = mix(r.level[seg], mix(r.mean[seg], r.mean[seg + 1], at), smooth(d / 34));
                        double side = macro - mix(r.cut[seg], r.cut[seg + 1], at) * (1 - smooth(d / 330)) + .05 * d + .0003 * d * d;
                        best = min(best, mix(level + 2 + .27 * d, side, smooth((d - 8) / 50)));
                        f.near = min(f.near, d + (r.wet ? 0 : 60));
                        if (r.wet && d - r.half[seg] < f.d - (f.reach == null ? 0 : f.reach.half[f.k])) {
                            f.d = d;
                            f.reach = r;
                            f.k = seg;
                            f.s = mix(r.s[seg], r.s[seg + 1], at);
                            double l = max(1e-6, r.s[seg + 1] - r.s[seg]);
                            f.dirX = (r.x[seg + 1] - r.x[seg]) / l;
                            f.dirZ = (r.z[seg + 1] - r.z[seg]) / l;
                        }
                    }
                }
                Lake l = lake(s, i, j);
                if (l != null) {
                    double e = hypot(x - l.x, z - l.z) - l.r;
                    best = min(best, mix(l.level + 3 + .2 * max(0, e),
                        macro - max(6, macro - l.level) * (1 - smooth(e / 260)) + .0004 * max(0, e) * e, smooth(e / 120)));
                    f.near = min(f.near, max(0, e));
                    if (e - l.r * .3 < f.shore && e < l.r * .5 + 12) {
                        double w = e - l.r * .26 * noise(s + 929, x, z, l.r * .6) - 3 * noise(s + 929, x, z, 9);
                        if (w < f.shore) {
                            f.shore = w;
                            f.lake = l;
                        }
                    }
                }
            }
        }
        // The valley side meets the high ground without a crease.
        double t = clamp(.5 + (best - cap) / 90);
        f.base = mix(best, cap, t) - 45 * t * (1 - t);
        return f;
    }
}
