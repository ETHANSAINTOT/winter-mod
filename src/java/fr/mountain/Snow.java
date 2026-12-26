package fr.mountain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What lies under the skis: eight kinds of snow, chosen from the weather, the sun, the hour, and who came before. */
final class Snow {
    /** Friction, bite of the edges, unevenness, and how deep the skis sink (0 on the surface). */
    enum Quality {
        GROOMED("Fresh groomed", .034, 1, .04, 0),
        HARD("Hard snow", .022, .74, .1, 0),
        ICE("Ice", .011, .32, .14, 0),
        POWDER("Powder", .05, .62, .06, 1),
        SPRING("Spring snow", .062, .86, .14, .25),
        HEAVY("Heavy snow", .115, .6, .32, .6),
        CHOPPED("Chopped snow", .06, .72, .55, .3),
        MOGULS("Moguls", .05, .7, 1, .1);
        final String label;
        final double friction, grip, bumps, depth;

        Quality(String label, double friction, double grip, double bumps, double depth) {
            this.label = label;
            this.friction = friction;
            this.grip = grip;
            this.bumps = bumps;
            this.depth = depth;
        }
    }

    /** Everything the verdict depends on. Air in °C, sun from -1 (north face) to 1, snow in centimetres, wear 0 to 100. */
    record Look(boolean run, double air, double noon, double sun, double hour, double fresh, double wear, double slope, double wind, boolean raining) {
    }

    private Snow() {
    }

    static Quality judge(Look k) {
        double skin = k.air + k.sun * 5;
        if (k.raining && k.air > 1) {
            return Quality.HEAVY;
        }
        if (k.fresh > (k.run ? 6 : 9)) {
            if (skin > 2.5) {
                return Quality.HEAVY;
            }
            return k.wear > 80 && k.slope > .28 ? Quality.MOGULS : k.wear > 34 ? Quality.CHOPPED : Quality.POWDER;
        }
        if (k.wear > 70 && k.slope > .28) {
            return Quality.MOGULS;
        }
        // Melted yesterday, frozen again overnight: rock hard until the sun is on it.
        boolean thawed = k.noon + k.sun * 5 > 2.5;
        if (thawed && skin < -1.5 && k.hour >= 3 && k.hour < 11) {
            return k.wear > 45 || k.hour < 8 && !k.run ? Quality.ICE : Quality.HARD;
        }
        if (skin > 8) {
            return Quality.HEAVY;
        }
        if (skin > 2.5) {
            return Quality.SPRING;
        }
        if (k.wear > 40) {
            return Quality.CHOPPED;
        }
        if (!k.run && k.wind > 62) {
            return Quality.HARD;
        }
        if (k.run) {
            return skin < -16 || k.wear > 24 && skin < -7 ? Quality.HARD : Quality.GROOMED;
        }
        return Quality.POWDER;
    }

    /** The snow at a place; the slope is given as the rise per block towards east and south. */
    static Quality at(Level l, double x, double y, double z, boolean run, double east, double south) {
        if (!Settings.rules.livingSnow || l.dimension() != Mountain.WORLD) {
            return run ? Quality.GROOMED : Quality.POWDER;
        }
        BlockPos p = BlockPos.containing(x, y, z);
        SnowCover cover = SnowCover.of(l);
        Weather.State s = Weather.at(l, x, z);
        double hour = Weather.hour(l), warmth = Weather.warmth(l, p);
        // The light of the day, stronger on the slopes that fall away to the south.
        double light = Math.max(0, Math.sin((hour - 6) / 12 * Math.PI)) * (1 - s.rain()) * (1 - .5 * s.fog());
        double sun = Math.max(-1, Math.min(1, -south * 1.8 + .15)) * light;
        // The wind strips one side of a ridge and loads the other.
        double a = Weather.heading(l, x, z), lee = -(east * Math.cos(a) + south * Math.sin(a));
        double fresh = cover.fresh(l, p.getX(), p.getZ(), run);
        if (!run && s.wind() > 40) {
            fresh *= 1 + Math.max(-.7, Math.min(.7, lee * 1.4));
        }
        double wear = Math.min(100, cover.wear(l, p.getX(), p.getZ()) + (run ? crowd(l, p.getX(), p.getZ(), hour) : 0));
        double air = Weather.temperature(y, warmth, hour, s), noon = Weather.temperature(y, warmth, 14, s);
        return judge(new Look(run, air, noon, sun, hour, fresh, wear, Math.hypot(east, south), Weather.wind(l, x, y, z), s.rain() > .3));
    }

    /** Has a machine smoothed this snow: on a run, after a groomer, or on the apron of a station? */
    static boolean prepared(Level l, double x, double y, double z) {
        BlockPos p = BlockPos.containing(x, y - .2, z);
        for (BlockPos b : new BlockPos[]{p, p.above(), p.below()}) {
            var s = l.getBlockState(b);
            if (!s.isAir()) {
                return s.is(Mountain.piste) || s.is(Mountain.groomed) || SnowCover.of(l).packed(p.getX(), p.getZ());
            }
        }
        return SnowCover.of(l).packed(p.getX(), p.getZ());
    }

    /** The run of a resort crossing a column, or null. */
    static Resort.Path run(Level l, int x, int z) {
        if (Terrain.seed == 0 || l.dimension() != Mountain.WORLD) {
            return null;
        }
        Resort d = Lattice.at(Terrain.seed, x, z);
        if (d == null || d.absent || !d.isReady()) {
            return null;
        }
        for (var n : d.near(x, z)) {
            if (n.path.type.snow() && n.d < n.path.half + 2) {
                return n.path;
            }
        }
        return null;
    }

    /** Skiers one does not see: every run wears out through the day, the popular ones much faster. */
    static double crowd(Level l, int x, int z, double hour) {
        Resort.Path p = run(l, x, z);
        if (p == null || p.type != Resort.Type.RUN || hour < 9 || hour > 21) {
            return 0;
        }
        double fame = .5 + .5 * Alps.hash(Terrain.seed + 611, p.index, p.number);
        double open = Math.min(17, hour) - 9, patch = .7 + .6 * Math.abs(Alps.noise(Terrain.seed + 613, x, z, 38));
        return open * (1.5 + 7.5 * fame * fame) * patch * (p.color == 3 ? 1.25 : 1);
    }

    /** Top of what one stands on in a column near a height, or NaN when there is nothing. */
    static double height(Level l, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos((int) Math.floor(x), (int) Math.floor(y + 2.6), (int) Math.floor(z));
        for (int k = 0; k < 7; k++, p.move(0, -1, 0)) {
            VoxelShape s = l.getBlockState(p).getCollisionShape(l, p);
            if (!s.isEmpty()) {
                return p.getY() + s.max(net.minecraft.core.Direction.Axis.Y);
            }
        }
        return Double.NaN;
    }

    /** Rise per block towards east and south around a point, smoothed over the steps of the blocks. */
    static double[] gradient(Level l, double x, double y, double z) {
        double r = 2.6, e = height(l, x + r, y, z), w = height(l, x - r, y, z), s = height(l, x, y, z + r), n = height(l, x, y, z - r);
        double here = height(l, x, y, z);
        return new double[]{slope(e, w, here, r), slope(s, n, here, r)};
    }

    private static double slope(double a, double b, double here, double r) {
        double v = !Double.isNaN(a) && !Double.isNaN(b) ? (a - b) / (2 * r) : !Double.isNaN(a) && !Double.isNaN(here) ? (a - here) / r : !Double.isNaN(b) && !Double.isNaN(here) ? (here - b) / r : 0;
        return Math.max(-1.6, Math.min(1.6, v));
    }
}
