package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;

/** Canyons and rivers of a resort, their ways in and out. */
final class ResortWaters {
    private final Resort resort;

    ResortWaters(Resort resort) {
        this.resort = resort;
    }

    /** Splits a gully into pools, slides, jumps and abseils that follow the mountain down. */
    void canyon(double[][] p, String title) {
        p = ResortDraft.relax(ResortDraft.unloop(p, 22), 2);
        // Stops short of any other stream: two beds at different levels would wall each other in.
        search: for (int k = p.length / 4; k < p.length; k++) {
            for (Resort.Path o : resort.paths) {
                if (o.type.water()) {
                    for (int q = 0; q < o.x.length; q++) {
                        if (hypot(p[k][0] - o.x[q], p[k][1] - o.z[q]) < 30) {
                            p = Arrays.copyOf(p, max(12, min(p.length, k)));
                            break search;
                        }
                    }
                }
            }
        }
        double[] y = resort.draft.heights(p, 3, 1.4, 0, -999);
        Resort.Path path = resort.draft.add(Resort.Type.CANYON, title, 0, 0, p, y);
        int n = (int) path.length() + 1;
        path.level = new float[n];
        path.stage = new byte[n];
        double w = y[0] - 6;
        int s = 0, turn = resort.draft.random.nextInt(3), anchors = 0;
        byte last = Resort.POOL_STAGE;
        while (s < n) {
            // Pool, then a way down chosen by how far the bed is above the target depth.
            int pool = 8 + resort.draft.random.nextInt(5) + (last == Resort.JUMP_STAGE ? 3 : 0);
            for (int k = 0; k < pool && s < n; k++, s++) {
                path.level[s] = (float) w;
                path.stage[s] = Resort.POOL_STAGE;
            }
            if (s >= n - 16) {
                break;
            }
            double want = path.point(s + 14)[1] - 13, over = w - want;
            byte next;
            int len, drop;
            if (over < 4) {
                next = Resort.WALK_STAGE;
                len = 12 + resort.draft.random.nextInt(8);
                drop = 2;
            } else if (over > 24 && anchors < 5 || over > 34) {
                next = Resort.ABSEIL_STAGE;
                len = 1;
                drop = (int) min(over > 60 ? 56 : 38, over + 2);
                anchors++;
            } else if (turn++ % 2 == 0) {
                next = Resort.SLIDE_STAGE;
                len = (int) (12 + min(14, over));
                drop = (int) (len * .62);
            } else {
                next = Resort.JUMP_STAGE;
                len = 1;
                drop = (int) max(5, min(12, over));
            }
            for (int k = 1; k <= len && s < n; k++, s++) {
                path.level[s] = (float) (w - drop * (double) k / len);
                path.stage[s] = next;
            }
            double[] q = path.point(s - 1.5);
            if (next == Resort.ABSEIL_STAGE || next == Resort.JUMP_STAGE) {
                // The anchor stands on the dry ledge at the lip.
                int side = 2;
                resort.structs.add(new Resort.Struct(next == Resort.ABSEIL_STAGE ? "abseil_anchor" : "ski_jump",
                    (int) floor(path.point(s - 3)[0] - q[4] * side),
                    (int) w, (int) floor(path.point(s - 3)[2] + q[3] * side),
                    ResortDraft.facing(q[3], q[4]), drop, title, 4));
            }
            w -= drop;
            last = next;
        }
        for (; s < n; s++) {
            path.level[s] = (float) w;
            path.stage[s] = Resort.POOL_STAGE;
        }
        double[] q = path.point(0);
        resort.structs
            .add(new Resort.Struct("canyon_entry", (int) floor(q[0] - q[3] * 7 - q[4] * 6), -999, (int) floor(q[2] - q[4] * 7 + q[3] * 6),
                ResortDraft.facing(q[3], q[4]), resort.paths.size() - 1, title, 5));
    }

    /** Nobody stays at the bottom of a gully: level with the last pool at first, then over the ground down to the camp. */
    void out(Resort.Path from, int face, double aim, int[] v) {
        double[] e = from.point(from.length());
        double w = floor(from.levelAt(from.length())) + .2;
        double x = e[0] + e[3] * 2, z = e[2] + e[4] * 2;
        double[][] p = null;
        double least = 1e18;
        for (int n = 0; n < 8 && least > 60; n++) {
            double[][] q = resort.draft.march(x, z, .3, 110, face, .3, .93, 0, .1, aim);
            double cost = resort.draft.tangle(q, 8, false);
            if (cost < least) {
                least = cost;
                p = q;
            }
        }
        if (p.length < 3) {
            p = new double[][] {{x, z}, {x + e[3] * 6, z + e[4] * 6}};
        }
        resort.runPlans.link(p, w, v, from);
        resort.structs.add(
            new Resort.Struct("canyon_exit", (int) floor(x - e[4] * 4), -999, (int) floor(z + e[3] * 4), ResortDraft.facing(-e[3], -e[4]),
                resort.paths.size() - 1, from.name, 28));
    }

    /** Iron rungs out of the last pool of a canyon: foot x, z, first and last height, side of the wall; null where the banks are low. */
    static int[] rungs(long seed, Resort.Path canyon) {
        if (!canyon.sought) {
            canyon.rungs = climb(seed, canyon);
            canyon.sought = true;
        }
        return canyon.rungs;
    }

    private static int[] climb(long seed, Resort.Path canyon) {
        double[] e = canyon.point(canyon.length());
        int ex = (int) floor(e[0]), ez = (int) floor(e[2]);
        int[] best = null;
        double least = 1e9;
        // Everything a swimmer can reach from the pool on foot.
        Map<Long, Integer> seen = new HashMap<>();
        Deque<int[]> open = new ArrayDeque<>();
        open.add(new int[] {ex, ez, tread(seed, ex, ez)});
        while (!open.isEmpty() && seen.size() < 1400) {
            int[] c = open.poll();
            int x = c[0], z = c[1], foot = c[2];
            if (seen.putIfAbsent(Resort.key(x, z), foot) != null) {
                continue;
            }
            double far = hypot(x - ex, z - ez);
            if (far > 26) {
                continue;
            }
            boolean roofed = Alps.sample(seed, x, z).deck() > -900;
            for (int k = 0; k < 4; k++) {
                int mx = Resort.DIR[k][0], mz = Resort.DIR[k][1], top = tread(seed, x + mx, z + mz);
                if (top <= foot + 1 && top >= foot - 3) {
                    open.add(new int[] {x + mx, z + mz, top});
                }
                if (roofed || top < foot + 2 || top > foot + 60) {
                    continue;
                }
                // The ledge above has to lead somewhere.
                double rough = 0;
                int last = top;
                for (int q = 2; q <= 12; q++) {
                    int h = tread(seed, x + mx * q, z + mz * q);
                    rough += max(0, h - last - 1) * 9 + max(0, last - h - 3) * 4;
                    last = h;
                }
                double cost = (top - foot) + far * .8 + rough;
                if (cost < least) {
                    least = cost;
                    best = new int[] {x, z, foot + 1, top, k};
                }
            }
        }
        return best;
    }

    private static int tread(long seed, int x, int z) {
        Alps.Column c = Alps.sample(seed, x, z);
        return max(c.ground(), c.water());
    }

    /** Side of a river, 1 or -1, where a base finds the most room. */
    private double bank(double[] q) {
        double[] room = new double[2];
        for (int k = 0; k < 2; k++) {
            double s = k == 0 ? 1 : -1, x = q[0] + s * q[4] * 23, z = q[2] - s * q[3] * 23;
            room[k] = 60;
            for (Resort.Path o : resort.paths) {
                if (o.type.water()) {
                    for (int i = 0; i < o.x.length; i++) {
                        room[k] = min(room[k], hypot(o.x[i] - x, o.z[i] - z));
                    }
                }
            }
            for (Resort.Pad o : resort.pads) {
                room[k] = min(room[k], hypot(o.x() - x, o.z() - z) - o.r());
            }
        }
        return room[1] > room[0] + 6 ? -1 : 1;
    }

    void raft(int f, double a, int[] v) {
        double from = a + .72;
        // A spiral across the face, losing a few metres every hundred.
        int n = (int) (1.36 * resort.radius * .86 / 6);
        double[][] p = new double[n + 1][];
        double phase = resort.draft.rnd(0, 6);
        for (int k = 0; k <= n; k++) {
            double t = k / (double) n, q = from - 1.36 * t,
                w = resort.radius * mix(.79, .955, t) + 22 * sin(phase + t * 17) * smooth(t * 8) * smooth((1 - t) * 8)
                    + 9 * sin(phase + t * 41);
            p[k] = new double[] {resort.cx + w * cos(q), resort.cz + w * sin(q)};
        }
        double[] y = resort.draft.heights(p, 9, .5, .004, resort.yb - 10);
        Resort.Path path = resort.draft.add(Resort.Type.RAFT, T.pack("%s River", resort.name), 0, 0, p, y);
        int m = (int) path.length() + 1;
        path.level = new float[m];
        path.stage = new byte[m];
        double w = y[0] - 3;
        byte[] cycle = {Resort.CALM, Resort.RAPID, Resort.CALM, Resort.DROP, Resort.RAPID, Resort.GORGE, Resort.DROP, Resort.CALM,
            Resort.RAPID, Resort.DROP};
        int c = 0, s = 0;
        while (s < m) {
            byte kind = cycle[c++ % cycle.length];
            int len = kind == Resort.DROP ? 1
                : kind == Resort.CALM ? 34 + resort.draft.random.nextInt(20) : 40 + resort.draft.random.nextInt(30);
            double want = path.point(s + len)[1] - 3, over = max(0, w - want);
            double drop = kind == Resort.DROP ? min(4, max(1, round(over * .5)))
                : kind == Resort.CALM ? 0 : kind == Resort.RAPID ? min(8, round(over)) : min(5, round(over * .7));
            for (int k = 1; k <= len && s < m; k++, s++) {
                path.level[s] = (float) floor(w - drop * k / len + 1e-6);
                path.stage[s] = kind;
            }
            w -= drop;
        }
        double[] q = path.point(8), e = path.point(path.length() - 12);
        double qs = bank(q), es = bank(e);
        q[3] *= qs;
        q[4] *= qs;
        e[3] *= -es;
        e[4] *= -es;
        resort.pads.add(new Resort.Pad(q[0] + q[4] * 22, q[2] - q[3] * 22, 11, (int) path.level[8] + 1, 20, 2));
        resort.structs
            .add(new Resort.Struct("raft_base", (int) floor(q[0] + q[4] * 23), (int) path.level[8] + 1, (int) floor(q[2] - q[3] * 23),
                ResortDraft.facing(-q[4], q[3]), resort.paths.size() - 1, "Rafting start", 30));
        resort.pads.add(new Resort.Pad(e[0] - e[4] * 22, e[2] + e[3] * 22, 11, (int) path.levelAt(path.length() - 12) + 1, 20, 2));
        resort.structs.add(new Resort.Struct("raft_base", (int) floor(e[0] - e[4] * 23), (int) path.levelAt(path.length() - 12) + 1,
            (int) floor(e[2] + e[3] * 23), ResortDraft.facing(e[4], -e[3]), -1, "Rafting finish", 30));
        resort.liftPlans.lift("Torrent Chairlift", LiftKind.CHAIR, 4, 3, v, 34, -60, q[0] + q[4] * 44, q[2] - q[3] * 44);
        // From the take-out a path leads back to the camp.
        double ex = e[0] - e[4] * 30, ez = e[2] + e[3] * 30;
        resort.runPlans.link(new double[][] {{e[0] - e[4] * 16, e[2] + e[3] * 16}, {ex, ez}}, (int) path.levelAt(path.length() - 12) + 1, v,
            path);
    }
}
