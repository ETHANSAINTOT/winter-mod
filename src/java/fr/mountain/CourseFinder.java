package fr.mountain;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import static fr.mountain.Mountain.*;

/** Finds the course that belongs to a start, and tells when somebody crosses a gate. */
final class CourseFinder {
    private CourseFinder() {
    }

    /** Mountains around a point, nearest first. */
    static List<Resort> around(long seed, int x, int z) {
        Set<Resort> set = new HashSet<>();
        int ci = Math.floorDiv(x + Resort.CELL / 2, Resort.CELL), cj = Math.floorDiv(z + Resort.CELL / 2, Resort.CELL);
        for (int i = ci - 4; i <= ci + 4; i++) {
            for (int j = cj - 4; j <= cj + 4; j++) {
                Resort d = Lattice.cell(seed, i, j);
                if (!d.absent) {
                    set.add(d);
                }
            }
        }
        List<Resort> l = new ArrayList<>(set);
        l.sort(Comparator.comparingDouble(d -> Math.hypot(d.cx - x, d.cz - z) - d.radius));
        return l;
    }

    static List<BlockPos> builtIn(BlockPos start) {
        long seed = Terrain.seed;
        Resort d = Lattice.at(seed, start.getX(), start.getZ());
        if (d == null) {
            return null;
        }
        for (var n : d.near(start.getX() + .5, start.getZ() + .5)) {
            for (var spots : d.courses.routes(n.path)) {
                if (spots.get(0).x() != start.getX() || spots.get(0).z() != start.getZ()) {
                    continue;
                }
                List<BlockPos> points = new ArrayList<>();
                for (var s : spots.subList(1, spots.size())) {
                    points.add(new BlockPos(s.x(), Alps.sample(seed, s.x(), s.z()).ground() + 1, s.z()));
                }
                return points;
            }
        }
        return null;
    }

    /** The course of the resort whose start stands there, or null. */
    static Resort.Path courseAt(BlockPos start) {
        Resort d = Lattice.at(Terrain.seed, start.getX(), start.getZ());
        if (d != null) {
            for (var n : d.near(start.getX() + .5, start.getZ() + .5)) {
                for (var spots : d.courses.routes(n.path)) {
                    if (spots.get(0).x() == start.getX() && spots.get(0).z() == start.getZ()) {
                        return n.path;
                    }
                }
            }
        }
        return null;
    }

    // Parametric segment/plane intersection keeps fast racers and jumps accurate.
    static double crossing(Vec3 a, Vec3 b, BlockPos mat, Direction dir, boolean forwardOnly) {
        return crossing(a, b, mat, dir, forwardOnly, 0, 0);
    }

    /** side 0 for an arch, else the side of the pole to pass on; wide is the width of the gate itself. */
    static double crossing(Vec3 a, Vec3 b, BlockPos mat, Direction dir, boolean forwardOnly, int side, int wide) {
        boolean z = dir.getAxis() == Direction.Axis.Z;
        double delta = z ? b.z - a.z : b.x - a.x;
        if (Math.abs(delta) < 1e-8 || forwardOnly && delta * dir.getAxisDirection().getStep() <= 0) {
            return -1;
        }
        double t = ((z ? mat.getZ() : mat.getX()) + .5 - (z ? a.z : a.x)) / delta;
        if (t <= 0 || t > 1) {
            return -1;
        }
        Vec3 contact = a.lerp(b, t);
        double lateral = z ? contact.x - mat.getX() - .5 : contact.z - mat.getZ() - .5;
        double height = contact.y - mat.getY();
        if (height < -1.6 || height > 4.6) {
            return -1;
        }
        if (side == 0) {
            return Math.abs(lateral) < 3.2 ? t : -1;
        }
        // Shoulder into the pole is fine, the wrong side is not.
        Direction right = dir.getClockWise();
        lateral *= z ? right.getStepX() : right.getStepZ();
        return side > 0 ? lateral > wide - .75 && lateral < wide + 10 ? t : -1 : lateral < .75 && lateral > -10 ? t : -1;
    }

    /** Which gear counts on which path. */
    static boolean fits(Resort.Type t, String gear) {
        return switch (t) {
            case RUN -> !gear.isEmpty() && !gear.equals("raft") && !Ride.flies(gear) && (!Machine.is(gear) || gear.endsWith("bike"));
            case LUGE -> gear.equals("sled");
            case NORDIC_TRACK -> gear.contains("skis");
            case BIKE -> gear.endsWith("bike");
            case RAFT -> gear.equals("raft");
            case CANYON -> gear.isEmpty();
            case TRAIL -> gear.isEmpty() || gear.endsWith("bike");
            default -> false;
        };
    }
}
