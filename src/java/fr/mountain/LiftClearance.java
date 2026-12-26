package fr.mountain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import fr.mountain.LiftTrack.Spot;

/** Does everything pass? Sweeps the outline of the vehicles along the track and reports the blocks in the way. */
final class LiftClearance {
    private static final double MARGIN = .2;
    private static final int LIMIT = 24;

    /** Blocks in the way, another lift crossed at the same height, and the metres that could not be looked at. */
    record Report(List<BlockPos> blocks, String crossed, int unseen) {
        boolean clear() {
            return blocks.isEmpty() && crossed == null;
        }
    }

    private LiftClearance() {
    }

    static Report check(Level l, Ropeway w, Iterable<Ropeway> others) {
        List<BlockPos> found = new ArrayList<>();
        int unseen = sweep(l, w, 0, w.track.length, found);
        String crossed = null;
        for (Ropeway o : others) {
            if (!o.id.equals(w.id) && crosses(w, o)) {
                crossed = o.name;
                break;
            }
        }
        return new Report(found, crossed, unseen);
    }

    /** One stretch of the track; returns the metres lying in chunks that are not loaded. */
    static int sweep(Level l, Ropeway w, double from, double to, List<BlockPos> found) {
        int unseen = 0;
        double half = w.width() / 2 + MARGIN;
        double low = switch (w.kind.family) {
            case TOW -> .75;
            case BELT, RAIL -> .55;
            default -> .3;
        };
        double high = switch (w.kind.family) {
            case BELT -> 2;
            case RAIL -> 2.9;
            default -> w.hang() - .35;
        };
        Set<BlockPos> seen = new HashSet<>();
        for (double q = from; q <= to && found.size() < LIMIT; q += .9) {
            if (w.kind.motion == LiftKind.Motion.JIG_BACK && q > w.track.top && q < w.track.back) {
                // The two cabins never go round: each keeps to its own track.
                continue;
            }
            Spot s = w.floor(0, q);
            if (!l.isLoaded(BlockPos.containing(s.x(), s.y(), s.z()))) {
                unseen++;
                continue;
            }
            double floor = s.y();
            if (w.kind.family == LiftKind.Family.TOW) {
                floor = ground(l, s.x(), s.y() + w.hang(), s.z());
                if (Double.isNaN(floor) || s.y() + w.hang() - floor < 2.2) {
                    add(found, seen, BlockPos.containing(s.x(), (Double.isNaN(floor) ? s.y() + w.hang() - 1 : floor) - .01, s.z()));
                    continue;
                }
                high = Math.min(2.2, s.y() + w.hang() - floor - .3);
            }
            double yaw = Math.toRadians(s.yaw()), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
            int across = Math.max(1, (int) Math.ceil(2 * half / .9)), up = Math.max(1, (int) Math.ceil((high - low) / .9));
            for (int i = 0; i <= across; i++) {
                double k = -half + 2 * half * i / across;
                for (int j = 0; j <= up; j++) {
                    BlockPos p = BlockPos.containing(s.x() + rx * k, floor + low + (high - low) * j / up, s.z() + rz * k);
                    if (!seen.contains(p) && solid(l, p, floor + low, floor + high) && reaches(l, p, s, rx, rz, half)) {
                        add(found, seen, p);
                    }
                }
            }
        }
        return unseen;
    }

    private static void add(List<BlockPos> found, Set<BlockPos> seen, BlockPos p) {
        if (seen.add(p) && found.size() < LIMIT) {
            found.add(p);
        }
    }

    /** Does the shape of a block, often thinner than the block, really stand between the two sides of the vehicles? */
    private static boolean reaches(Level l, BlockPos p, Spot s, double rx, double rz, double half) {
        var box = l.getBlockState(p).getCollisionShape(l, p).bounds().move(p);
        double low = 1e9, high = -1e9;
        for (int k = 0; k < 4; k++) {
            double side = ((k & 1) == 0 ? box.minX : box.maxX) - s.x(), along = ((k & 2) == 0 ? box.minZ : box.maxZ) - s.z(), at = side * rx + along * rz;
            low = Math.min(low, at);
            high = Math.max(high, at);
        }
        return high > -half + .01 && low < half - .01;
    }

    /** Plants, gates and signs give way; everything one bumps into between two heights does not. A few layers of snow stay below. */
    static boolean solid(Level l, BlockPos p, double low, double high) {
        BlockState s = l.getBlockState(p);
        if (s.isAir() || s.getBlock() instanceof Support || s.getBlock() instanceof LiftGate) {
            return false;
        }
        var shape = s.getCollisionShape(l, p);
        return !shape.isEmpty() && p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) > low && p.getY() + shape.min(net.minecraft.core.Direction.Axis.Y) < high;
    }

    /** The ground under the cable of a drag lift, NaN when there is none within ten blocks. */
    static double ground(Level l, double x, double cable, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = (int) Math.floor(cable - .6);
        for (int y = top; y > top - 11; y--) {
            p.set(Math.floor(x), y, Math.floor(z));
            var shape = l.getBlockState(p).getCollisionShape(l, p);
            if (!shape.isEmpty()) {
                return y + shape.max(net.minecraft.core.Direction.Axis.Y);
            }
        }
        return Double.NaN;
    }

    /** Do the vehicles of two lifts meet somewhere? A line may pass over another one, not through it. */
    static boolean crosses(Ropeway a, Ropeway b) {
        LiftTrack p = a.track, q = b.track;
        double near = (a.width() + b.width()) / 2 + .6;
        if (p.maxX + near < q.minX || q.maxX + near < p.minX || p.maxZ + near < q.minZ || q.maxZ + near < p.minZ) {
            return false;
        }
        for (int i = 1; i < p.x.length; i++) {
            if (!q.near(p.x[i], p.z[i], near + 3)) {
                continue;
            }
            for (int j = 1; j < q.x.length; j++) {
                if (Math.abs(p.x[i] - q.x[j]) > 6 || Math.abs(p.z[i] - q.z[j]) > 6 || !meet(p, i, q, j, near)) {
                    continue;
                }
                double top = p.y[i], other = q.y[j];
                if (top > other - b.hang() - 1 && other > top - a.hang() - 1) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Flat distance between two short pieces of track. */
    private static boolean meet(LiftTrack p, int i, LiftTrack q, int j, double near) {
        for (int n = 0; n <= 3; n++) {
            double x = Alps.mix(p.x[i - 1], p.x[i], n / 3.0), z = Alps.mix(p.z[i - 1], p.z[i], n / 3.0);
            double dx = q.x[j] - q.x[j - 1], dz = q.z[j] - q.z[j - 1], d = dx * dx + dz * dz;
            double t = d < 1e-9 ? 0 : Alps.clamp(((x - q.x[j - 1]) * dx + (z - q.z[j - 1]) * dz) / d);
            if (d < 100 && Math.hypot(x - q.x[j - 1] - dx * t, z - q.z[j - 1] - dz * t) < near) {
                return true;
            }
        }
        return false;
    }
}
