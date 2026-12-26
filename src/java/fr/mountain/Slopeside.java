package fr.mountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Equipment along the runs: snow guns, distance markers, warnings, gates, lights and the exploders of the ski patrol. It is laid out
 * once for a whole resort, then every chunk sets down its own share.
 */
final class Slopeside {
    /** Metres between two snow guns, two distance markers, two lights and two stakes. */
    private static final int GUNS = 90, MARKS = 100, LIGHTS = 26, STAKES = 36;

    /** One block to set on the finished ground. */
    record Piece(int x, int z, BlockState state) {
        String name() {
            return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        }
    }

    private Slopeside() {
    }

    static void build(WorldGenLevel level, int x0, int z0, long seed, Resort d) {
        List<Piece> mine = d.slopeside().get(key(x0 >> 4, z0 >> 4));
        if (mine == null) {
            return;
        }
        Building b = new Building(level, x0, z0, x0, 0, z0, 0, seed);
        for (Piece p : mine) {
            Alps.Column c = Alps.sample(seed, p.x, p.z);
            if (c.water() > c.ground() || c.marker() != 0) {
                continue;
            }
            BlockPos at = new BlockPos(p.x, c.ground() + 1, p.z);
            BlockState there = level.getBlockState(at);
            if (there.canBeReplaced() || there.getBlock() instanceof Layer) {
                b.raw(at, p.state);
            }
        }
        b.finish();
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 ^ cz & 0xffffffffL;
    }

    /** Everything for a resort, by chunk. */
    static Map<Long, List<Piece>> plan(Resort d) {
        List<Piece> out = new ArrayList<>();
        boolean lit = false;
        for (Resort.Path p : d.paths) {
            if (p.length() < 60) {
                continue;
            }
            if (p.type == Resort.Type.NORDIC_TRACK) {
                stakes(d, p, "blue_stake", out);
            }
            if (p.type != Resort.Type.RUN) {
                continue;
            }
            marks(d, p, out);
            warnings(d, p, out);
            if (p.color <= 2) {
                guns(d, p, out);
                stakes(d, p, "red_stake", out);
            } else {
                gate(d, p, out);
                exploder(d, p, out);
            }
            if (!lit && p.color <= 1) {
                // One easy run stays open after dark.
                lit = true;
                for (double s = 14; s < p.length() - 10; s += LIGHTS) {
                    int side = (int) (s / LIGHTS) % 2 * 2 - 1;
                    beside(d, p, s, side * (p.half + 2), "light_beacon", null, out);
                }
            }
        }
        Map<Long, List<Piece>> byChunk = new HashMap<>();
        for (Piece q : out) {
            byChunk.computeIfAbsent(key(q.x >> 4, q.z >> 4), k -> new ArrayList<>()).add(q);
        }
        return byChunk;
    }

    /** Sets something at a distance from the middle of a run, facing up the slope unless told otherwise. False when the place is taken. */
    private static boolean beside(Resort d, Resort.Path p, double s, double lat, String what, Direction face, List<Piece> out) {
        double[] q = p.point(s);
        double x = q[0] - q[4] * lat, z = q[2] + q[3] * lat;
        if (taken(d, p, x, z)) {
            return false;
        }
        Direction up = face != null ? face : direction(-q[3], -q[4]);
        BlockState st = Mountain.blocks.get(what).defaultBlockState();
        out.add(new Piece((int) Math.floor(x), (int) Math.floor(z), st.hasProperty(Fittings.FACE) ? st.setValue(Fittings.FACE, up) : st));
        return true;
    }

    private static Direction direction(double dx, double dz) {
        return Landmarks.FACE[ResortDraft.facing(dx, dz)];
    }

    /** On a run, a road, a building or in a stream. */
    private static boolean taken(Resort d, Resort.Path but, double x, double z) {
        for (Resort.Near n : d.near(x, z)) {
            if (n.d < n.path.half + (n.path == but ? .6 : 1.6)) {
                return true;
            }
        }
        for (Resort.Pad pad : d.pads) {
            if (Math.hypot(x - pad.x(), z - pad.z()) < pad.r() + 1) {
                return true;
            }
        }
        for (Resort.Lift l : d.lifts) {
            if (l.car().ground() && l.near((int) x, (int) z, 5)) {
                return true;
            }
        }
        return false;
    }

    /** Hundreds of metres left to the bottom, on the left of the run. */
    private static void marks(Resort d, Resort.Path p, List<Piece> out) {
        for (int left = MARKS; left < p.length() - 20; left += MARKS) {
            int n = left / MARKS;
            if (n > 20) {
                break;
            }
            int from = out.size();
            if (beside(d, p, p.length() - left, -p.half - 1.7, "kilometre_marker", null, out)) {
                Piece q = out.remove(from);
                out.add(new Piece(q.x, q.z, q.state.setValue(RunFittings.KILOMETRE, n)));
            }
        }
    }

    private static void warn(Resort d, Resort.Path p, double s, double lat, int kind, List<Piece> out) {
        int from = out.size();
        if (s > 4 && beside(d, p, s, lat, "warning_sign", null, out)) {
            Piece q = out.remove(from);
            out.add(new Piece(q.x, q.z, q.state.setValue(RunFittings.WARNING, kind)));
        }
    }

    /** Slow down before the bottom, and wherever another run comes in. */
    private static void warnings(Resort d, Resort.Path p, List<Piece> out) {
        for (int side = -1; side <= 1; side += 2) {
            warn(d, p, p.length() - 55, side * (p.half + 1.7), 2, out);
        }
        double free = 60;
        for (double s = 60; s < p.length() - 70; s += 6) {
            double[] q = p.point(s);
            boolean met = false;
            for (Resort.Near n : d.near(q[0], q[2])) {
                met |= n.path != p && n.path.type == Resort.Type.RUN && n.d < n.path.half + p.half * .5;
            }
            if (met && s >= free) {
                warn(d, p, s - 24, p.half + 1.7, 0, out);
                warn(d, p, s - 24, -p.half - 1.7, 0, out);
            }
            if (met) {
                free = s + 90;
            }
        }
    }

    /** A gun, then a lance on the other side; one in three is at work whenever it is cold enough. */
    private static void guns(Resort d, Resort.Path p, List<Piece> out) {
        int k = 0;
        for (double s = 45; s < p.length() - 30; s += GUNS, k++) {
            int side = k % 2 * 2 - 1;
            double[] q = p.point(s);
            int from = out.size();
            // Towards the middle of the run.
            Direction in = direction(q[4] * side, -q[3] * side);
            if (beside(d, p, s, side * (p.half + 3), k % 2 == 0 ? "snow_gun" : "snow_lance", in, out) && k % 3 == 0) {
                Piece g = out.remove(from);
                out.add(new Piece(g.x, g.z, g.state.setValue(Fittings.ON, true)));
            }
        }
    }

    private static void stakes(Resort d, Resort.Path p, String what, List<Piece> out) {
        for (double s = 18; s < p.length() - 12; s += STAKES) {
            beside(d, p, s, p.half + 1.2, what, null, out);
        }
    }

    /** Head of a hard run: a rope from one edge to the other, four gates in the middle, and the danger of the day. */
    private static void gate(Resort d, Resort.Path p, List<Piece> out) {
        for (double s = 8; s < 180 && s < p.length() * .4; s += 2) {
            double[] q = p.point(s);
            boolean along = Math.abs(q[4]) > Math.abs(q[3]);
            // Only where the run follows the grid closely enough for a straight rope.
            if (Math.max(Math.abs(q[3]), Math.abs(q[4])) < .93 || shared(d, p, q)) {
                continue;
            }
            int cx = (int) Math.floor(q[0]), cz = (int) Math.floor(q[2]), wide = (int) Math.ceil(p.half) + 1;
            for (int k = -wide; k <= wide; k++) {
                BlockState st = k >= -2 && k < 2 ? Mountain.blocks.get("run_gate").defaultBlockState().setValue(Fittings.FACE, direction(q[3], q[4])) : Mountain.blocks.get("rope").defaultBlockState();
                out.add(new Piece(along ? cx + k : cx, along ? cz : cz + k, st));
            }
            warn(d, p, s + 2, p.half + 2.6, 4, out);
            warn(d, p, s + 2, -p.half - 2.6, 1, out);
            return;
        }
    }

    private static boolean shared(Resort d, Resort.Path p, double[] q) {
        for (int side = -1; side <= 1; side++) {
            double lat = side * (p.half + 2);
            for (Resort.Near n : d.near(q[0] - q[4] * lat, q[2] + q[3] * lat)) {
                if (n.path != p && n.d < n.path.half + .5) {
                    return true;
                }
            }
        }
        for (Resort.Pad pad : d.pads) {
            if (Math.hypot(q[0] - pad.x(), q[2] - pad.z()) < pad.r() + p.half + 2) {
                return true;
            }
        }
        return false;
    }

    private static void exploder(Resort d, Resort.Path p, List<Piece> out) {
        for (int side = -1; side <= 1; side += 2) {
            double[] q = p.point(p.length() * .32);
            if (beside(d, p, p.length() * .32, side * (p.half + 9), "avalanche_exploder", direction(q[4] * side, -q[3] * side), out)) {
                return;
            }
        }
    }

    /** Is there a run so near that a pylon standing here needs padding? */
    static boolean padded(Resort d, int x, int z) {
        for (Resort.Near n : d.near(x + .5, z + .5)) {
            if (n.path.type.snow() && n.path.type != Resort.Type.TOW && n.d < n.path.half + 7) {
                return true;
            }
        }
        return false;
    }
}
