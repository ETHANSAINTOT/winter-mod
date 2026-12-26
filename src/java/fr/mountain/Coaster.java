package fr.mountain;

import java.util.List;
import java.util.function.DoubleBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Sled on rails: a chain pulls it straight up beside the runs, then it winds down with a full loop half-way and comes back to its
 * station by itself. Like the lifts, the track is worked out from the seed alone, on the server and on the client.
 */
final class Coaster {
    /** Name of the hidden thing one sits on. */
    static final String SLED = "coaster_sled";
    /** Shape of the circuit in metres: half length of the station, climb, one swing of the descent, its reach, the loop. */
    private static final double STATION = 8, SWING = 84, CLIMB = 3 * SWING - STATION, REACH = 16, TURN = 7, LOOP = 9;
    /** Steepest climb and descent, least slope kept everywhere on the way down, and in the loop so that it passes over itself. */
    private static final double[][] STEEP = {{.62, .46}, {.75, .46}, {.9, .52}, {1.05, .58}};
    private static final double LEAST = .05, LOOP_LEAST = .085;
    /** Posts under the track: the first one, and how far apart they stand. */
    static final int FIRST_POST = (int) (2 * STATION) + 4, POST = 8;
    /** Height of the rails above what lies under them. */
    private static final double CLEAR = 1.1, SEAT = .45;

    /** Where a resort keeps room for one: middle of the station, the way up, and the side on which it comes down. */
    record Site(int x, int y, int z, int dir, int side) {
        double worldX(double a, double b) {
            int[] g = Resort.DIR[dir];
            return x + .5 + g[0] * a + g[1] * side * b;
        }

        double worldZ(double a, double b) {
            int[] g = Resort.DIR[dir];
            return z + .5 + g[1] * a - g[0] * side * b;
        }
    }

    /** A place on the track. */
    record Spot(double x, double y, double z, double yaw, double slope, double bend) {
    }

    final Site site;
    /** One point per metre. */
    final double[] x, y, z;
    /** Distance at which the chain lets go. */
    final int top;

    private Coaster(Site site, double[] x, double[] y, double[] z, int top) {
        this.site = site;
        this.x = x;
        this.y = y;
        this.z = z;
        this.top = top;
    }

    // ---- Circuit -------------------------------------------------------------------------
    /** Ground covered beside the station: along the slope and across it. */
    static boolean covers(double a, double b, double margin) {
        return a > -STATION - TURN - margin && a < CLIMB + TURN + margin && b > -margin && b < 2 * TURN + 2 * REACH + margin;
    }

    static double reach() {
        return CLIMB + TURN;
    }

    static double breadth() {
        return 2 * TURN + 2 * REACH;
    }

    /** The circuit seen from above, one point about every metre; the loop takes the indices of `loop`. */
    private static double[][] shape(int[] marks) {
        java.util.ArrayList<double[]> p = new java.util.ArrayList<>();
        for (double a = -STATION; a < CLIMB; a++) {
            p.add(new double[]{a, 0});
        }
        marks[0] = p.size();
        for (double q = 0; q < Math.PI; q += 1 / TURN) {
            p.add(new double[]{CLIMB + TURN * Math.sin(q), TURN * (1 - Math.cos(q))});
        }
        boolean looped = false;
        for (double a = CLIMB; a > -STATION; ) {
            double w = 2 * Math.PI / SWING, phase = (CLIMB - a) * w, b = 2 * TURN + REACH * (1 - Math.cos(phase)), across = REACH * w * Math.sin(phase);
            p.add(new double[]{a, b});
            if (!looped && phase > 3 * Math.PI) {
                // Half-way, at the far end of a swing: once round before going on.
                looped = true;
                marks[1] = p.size();
                for (double q = 1 / LOOP; q < 2 * Math.PI; q += 1 / LOOP) {
                    p.add(new double[]{a - LOOP * Math.sin(q), b - LOOP * (1 - Math.cos(q))});
                }
                marks[2] = p.size();
            }
            a -= 1 / Math.sqrt(1 + across * across);
        }
        marks[3] = p.size();
        for (double q = 0; q < Math.PI; q += 1 / TURN) {
            p.add(new double[]{-STATION - TURN * Math.sin(q), TURN * (1 + Math.cos(q))});
        }
        p.add(new double[]{-STATION, 0});
        return p.toArray(new double[0][]);
    }

    /** Lays the track over the finished ground; null where the slope does not lend itself to it. */
    static Coaster plan(long seed, Site s) {
        return plan(s, (x, z) -> under(seed, x, z));
    }

    /** Would a track fit here, over this ground? */
    static boolean fits(Site s, DoubleBinaryOperator ground) {
        return plan(s, ground) != null;
    }

    private static Coaster plan(Site s, DoubleBinaryOperator ground) {
        int[] marks = new int[4];
        double[][] p = shape(marks);
        int n = p.length;
        double[] x = new double[n], z = new double[n], floor = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = s.worldX(p[i][0], p[i][1]);
            z[i] = s.worldZ(p[i][0], p[i][1]);
            floor[i] = ground.applyAsDouble(x[i], z[i]) + CLEAR;
        }
        for (double[] steep : STEEP) {
            double[] y = profile(floor, marks, s.y + 1 + SEAT, steep[0], steep[1]);
            if (y != null) {
                return new Coaster(s, x, y, z, marks[0]);
            }
        }
        return null;
    }

    /** Steepest a climb may be, once the gentler ones have been tried. */
    static double steepest() {
        return STEEP[STEEP.length - 1][0];
    }

    /** Heights of the track over the floor, or null when it cannot leave the station or come back to it. */
    private static double[] profile(double[] floor, int[] marks, double level, double up, double down) {
        int n = floor.length;
        double[] y = floor.clone();
        int start = (int) (2 * STATION), top = marks[0];
        for (int pass = 0; pass < 6; pass++) {
            for (int i = 1; i < n - 1; i++) {
                y[i] = Math.max(floor[i], (y[i - 1] + 2 * y[i] + y[i + 1]) / 4);
            }
            for (int i = 0; i < start; i++) {
                y[i] = level;
            }
            y[n - 1] = level;
            // Up: never down again, never too steep for the chain.
            for (int i = start; i <= top; i++) {
                y[i] = Math.max(y[i], y[i - 1]);
            }
            for (int i = top - 1; i >= start; i--) {
                y[i] = Math.max(y[i], y[i + 1] - up);
            }
            // Down: always some slope left, never too much of it.
            for (int i = n - 2; i > top; i--) {
                y[i] = Math.max(y[i], y[i + 1] + (i >= marks[1] && i < marks[2] ? LOOP_LEAST : LEAST));
            }
            y[top] = Math.max(y[top], y[top + 1]);
            for (int i = top + 1; i < n; i++) {
                y[i] = Math.max(y[i], y[i - 1] - down);
            }
        }
        // The descent may have raised the summit: the climb follows it, without a kink.
        for (int i = top - 1; i >= start; i--) {
            y[i] = Math.max(y[i], y[i + 1] - up);
        }
        boolean fits = Math.abs(y[start] - level) < .7 && y[n - 1] - level < .4 && y[top] - level > 24;
        return fits ? y : null;
    }

    /** Highest thing on the ground under a sled. */
    private static double under(long seed, double x, double z) {
        double most = -999;
        for (int k = 0; k < 5; k++) {
            int qx = (int) Math.floor(x + (k == 1 ? 1 : k == 2 ? -1 : 0)), qz = (int) Math.floor(z + (k == 3 ? 1 : k == 4 ? -1 : 0));
            Alps.Column c = Alps.sample(seed, qx, qz);
            most = Math.max(most, Math.max(c.ground(), c.water()) + 1);
        }
        return most;
    }

    double length() {
        return x.length - 1;
    }

    Spot at(double s) {
        s = Math.max(0, Math.min(length() - 1e-6, s));
        int i = (int) s, j = i + 1, h = Math.max(0, i - 1), k = Math.min(x.length - 1, j + 1);
        double t = s - i;
        double ax = x[j] - x[h], az = z[j] - z[h], bx = x[k] - x[i], bz = z[k] - z[i], dx = ax + (bx - ax) * t, dz = az + (bz - az) * t, d = Math.max(1e-6, Math.hypot(dx, dz));
        double slope = ((y[j] - y[h]) * (1 - t) + (y[k] - y[i]) * t) / d;
        return new Spot(x[i] + (x[j] - x[i]) * t, y[i] + (y[j] - y[i]) * t, z[i] + (z[j] - z[i]) * t, Math.toDegrees(Math.atan2(-dx, dz)), slope, (ax * bz - az * bx) / (Math.hypot(ax, az) * Math.hypot(bx, bz) + 1e-6) / 1.5);
    }

    /** Distance along the track of the point nearest to a place. */
    double nearest(double px, double py, double pz) {
        int best = 0;
        double least = 1e18;
        for (int i = 0; i < x.length; i++) {
            double d = (x[i] - px) * (x[i] - px) + (y[i] - py) * (y[i] - py) * 2 + (z[i] - pz) * (z[i] - pz);
            if (d < least) {
                least = d;
                best = i;
            }
        }
        return best;
    }

    static Coaster near(Level l, double x, double z) {
        Resort d = l.dimension() == Mountain.WORLD && Terrain.seed != 0 ? Lattice.at(Terrain.seed, (int) Math.floor(x), (int) Math.floor(z)) : null;
        return d == null ? null : d.ready().liftPlans.coaster();
    }

    // ---- Riding --------------------------------------------------------------------------
    /** Takes a place at the start, once the sled in front has gone far enough. */
    static void board(ServerPlayer p, BlockPos desk) {
        ServerLevel l = p.level();
        if (Zipline.board(p, desk)) {
            return;
        }
        Coaster c = near(l, desk.getX(), desk.getZ());
        if (c == null || desk.distToCenterSqr(c.x[0], c.y[0], c.z[0]) > 400) {
            Mountain.info(p, "No track starts here");
            return;
        }
        if (p.isPassenger()) {
            return;
        }
        Spot s = c.at(3);
        if (l.getEntitiesOfClass(Ride.class, new AABB(s.x, s.y, s.z, s.x, s.y, s.z).inflate(9), r -> r.gear().equals(SLED)).stream().anyMatch(r -> c.nearest(r.getX(), r.getY(), r.getZ()) < 12)) {
            Mountain.info(p, "Wait for the sled in front to leave");
            return;
        }
        Ride r = Ride.create(l, new ItemStack(Mountain.sled), s.x, s.y, s.z, (float) s.yaw);
        l.addFreshEntity(r);
        p.startRiding(r, true, true);
        Mountain.info(p, "Forward: release the brake • Back: brake");
        l.playSound(null, p.blockPosition(), Noise.of("block.chain.place"), SoundSource.BLOCKS, 1, .8f);
    }

    /** On the server: takes the sled away once it is back, or abandoned. */
    static void watch(ServerLevel l, Ride r) {
        if (r.getFirstPassenger() instanceof ServerPlayer p) {
            Coaster c = near(l, r.getX(), r.getZ());
            if (c != null && r.tickCount > 400 && r.distanceToSqr(c.x[c.x.length - 1], c.y[c.x.length - 1], c.z[c.x.length - 1]) < 4) {
                p.stopRiding();
                BlockPos out = c.exit();
                p.teleportTo(out.getX() + .5, out.getY(), out.getZ() + .5);
                r.discard();
                Contest.enter(p, "coaster_" + c.site.x + "_" + c.site.z, "Alpine coaster", null, Contest.Event.COASTER, r.tickCount * 5, SLED, List.of());
                Logbook.score(p, "speed", 40);
                Logbook.grant(p, "coaster");
            }
        } else if (r.tickCount > 20) {
            r.discard();
        }
    }

    private BlockPos exit() {
        return BlockPos.containing(site.worldX(-5, -2.5), site.y + 1, site.worldZ(-5, -2.5));
    }

    // ---- Building ------------------------------------------------------------------------
    /** Platform along the track, a roof over both, the desk where one gets on. */
    static void station(Building b, Site s) {
        // Local x grows to the west of the way up; the sleds come down on the other side.
        int out = -s.side;
        b.plot(-6, -10, 6, 10, 4, 8, Blocks.SNOW_BLOCK);
        b.box(-1, 0, -10, 1, 0, 10, Blocks.GRAVEL);
        for (int k = 2; k <= 5; k++) {
            b.box(out * k, 0, -7, out * k, 0, 7, Blocks.SPRUCE_PLANKS);
        }
        for (int z = -7; z <= 7; z += 7) {
            for (int x : new int[]{out * 5, -out * 2}) {
                b.box(x, 1, z, x, 4, z, Blocks.STRIPPED_SPRUCE_LOG);
            }
        }
        b.box(-6, 5, -8, 6, 5, 8, Mountain.blocks.get("lauze_roof_slab"));
        for (int z = -6; z <= 6; z++) {
            if (z != 0) {
                b.set(out * 5, 1, z, Mountain.blocks.get("ornate_railing"));
            }
        }
        b.set(out * 2, 1, 2, Mountain.blocks.get("coaster_desk").defaultBlockState().setValue(Fittings.FACE, out > 0 ? Direction.EAST : Direction.WEST));
        b.set(out * 4, 1, 6, Mountain.blocks.get("bench").defaultBlockState().setValue(Fittings.FACE, Direction.NORTH));
        b.set(out * 4, 1, -6, Mountain.blocks.get("ski_rack").defaultBlockState());
        b.lamp(out * 4, 4, 3);
        b.lamp(out * 4, 4, -3);
        b.board(out * 6, 1, 0, out > 0 ? Building.E : Building.W, 5, "★", "Alpine coaster", "Click the desk to get on", 0);
    }

    /** Posts under the track, one every eight metres. */
    void posts(WorldGenLevel level, int x0, int z0, long seed) {
        if (!close(x0, z0, 16)) {
            return;
        }
        BlockState post = Mountain.blocks.get("pylon_tube").defaultBlockState();
        for (int i = FIRST_POST; i < x.length - 6; i += POST) {
            int px = (int) Math.floor(x[i]), pz = (int) Math.floor(z[i]);
            if (px < x0 || px >= x0 + 16 || pz < z0 || pz >= z0 + 16 || crossed(i)) {
                continue;
            }
            for (int h = Landmarks.ground(seed, px, pz) + 1; h + 1 < y[i] - .2; h++) {
                level.setBlock(new BlockPos(px, h, pz), post, 2);
            }
        }
    }

    /** Does the track also pass under this point? */
    private boolean crossed(int i) {
        for (int k = 0; k < x.length; k++) {
            if (Math.abs(k - i) > 12 && y[k] < y[i] && Math.hypot(x[k] - x[i], z[k] - z[i]) < 2.2) {
                return true;
            }
        }
        return false;
    }

    private boolean close(int x0, int z0, double margin) {
        double a = (x0 + 8 - site.x) * Resort.DIR[site.dir][0] + (z0 + 8 - site.z) * Resort.DIR[site.dir][1];
        double b = ((x0 + 8 - site.x) * Resort.DIR[site.dir][1] - (z0 + 8 - site.z) * Resort.DIR[site.dir][0]) * site.side;
        return covers(a, b, margin + 8);
    }

    /** Cuts the trees that would whip the riders. */
    void clear(WorldGenLevel level, int x0, int z0) {
        if (close(x0, z0, 16)) {
            prune(level, x0, z0, x, y, z);
        }
    }

    /** The same along any line given by its points. */
    static void prune(WorldGenLevel level, int x0, int z0, double[] x, double[] y, double[] z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < x.length; i += 2) {
            if (x[i] < x0 - 10 || x[i] > x0 + 26 || z[i] < z0 - 10 || z[i] > z0 + 26) {
                continue;
            }
            for (int a = -3; a <= 3; a++) {
                for (int b = -3; b <= 3; b++) {
                    int px = (int) Math.floor(x[i]) + a, pz = (int) Math.floor(z[i]) + b;
                    if (px < x0 - 8 || px >= x0 + 24 || pz < z0 - 8 || pz >= z0 + 24) {
                        continue;
                    }
                    for (int h = (int) y[i] - 8; h <= y[i] + 14; h++) {
                        BlockState s = level.getBlockState(p.set(px, h, pz));
                        // Snow that lay on the branches goes with them.
                        boolean hanging = s.is(Blocks.SNOW) && level.getBlockState(p.below()).isAir();
                        if (hanging || h < (int) y[i] + 14 && s.is(BlockTags.LEAVES) || h < (int) y[i] + 14 && s.is(BlockTags.OVERWORLD_NATURAL_LOGS)) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
    }

    /** Where one asks for a sled. */
    static final class Desk extends Fittings.Fixed {
        Desk() {
            super(Fittings.metal().lightLevel(s -> 5), true, 3, 0, 4, 13, 15, 12);
        }

        public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) {
                board(sp, p);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Feet of the rider on the rail, for the tests. */
    Vec3 point(double s) {
        Spot q = at(s);
        return new Vec3(q.x, q.y, q.z);
    }
}
