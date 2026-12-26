package fr.mountain;

import static java.lang.Math.*;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** A cable from high on the mountain to the village, and a harness under it. Worked out from the seed alone, on both sides. */
final class Zipline {
    static final String HARNESS = "zipline_harness";
    /** Height of the cable over the deck it leaves from, and of the cable over the rider. */
    static final double MAST = 5.6, HANG = 2.7;
    /** Least room under the rider, away from the two ends. */
    private static final double ROOM = 8;
    /** Half width of the mound under a deck, and length of its banks. */
    private static final double EDGE = 3, FADE = 5;

    /** One point per metre of cable, from the top to the bottom. */
    final double[] x, y, z;
    final String name;
    final int[] from, to;
    final int dir;

    private Zipline(String name, int[] from, int[] to) {
        this.name = name;
        this.from = from;
        this.to = to;
        dir = ResortDraft.facing(to[0] - from[0], to[2] - from[2]);
        double flat = hypot(to[0] - from[0], to[2] - from[2]);
        int n = (int) flat + 1;
        x = new double[n];
        y = new double[n];
        z = new double[n];
        for (int k = 0; k < n; k++) {
            double t = k / (n - 1.0);
            x[k] = Alps.mix(from[0], to[0], t) + .5;
            y[k] = Alps.mix(from[1], to[1], t) + 1 + MAST - flat * .08 * t * (1 - t);
            z[k] = Alps.mix(from[2], to[2], t) + .5;
        }
    }

    double length() {
        return x.length - 1;
    }

    double nearest(double px, double pz) {
        double dx = x[x.length - 1] - x[0], dz = z[z.length - 1] - z[0];
        return max(0, min(1, ((px - x[0]) * dx + (pz - z[0]) * dz) / (dx * dx + dz * dz))) * length();
    }

    double[] at(double s) {
        s = max(0, min(length() - 1e-6, s));
        int i = (int) s;
        double t = s - i;
        return new double[] {Alps.mix(x[i], x[i + 1], t), Alps.mix(y[i], y[i + 1], t), Alps.mix(z[i], z[i + 1], t), y[i + 1] - y[i]};
    }

    // ---- Planning ------------------------------------------------------------------------
    private static final String[] NAMES = {"Eagle Flight", "Valley Zip Line", "Falcon Line"};

    /** The longest cable that clears the mountain on each face that may have one. */
    static void plan(Resort d) {
        // Embankments of the runs and trails stand above the natural slope.
        Map<Long, Double> raised = new java.util.HashMap<>();
        for (Resort.Path p : d.paths) {
            for (double s = 0; s < p.length(); s += 4) {
                double[] q = p.point(s);
                double r = p.half + 7;
                for (double a = -r; a <= r; a += 3) {
                    for (double b = -r; b <= r; b += 3) {
                        raised.merge(Resort.key((int) floor((q[0] + a) / 4), (int) floor((q[2] + b) / 4)), q[1], Math::max);
                    }
                }
            }
        }
        int most = d.summerKind() ? 2 : 1;
        for (int v = 0; v < 3 && d.zips.size() < most; v++) {
            int[] w = d.villages[v];
            double fx = Resort.DIR[w[2]][0], fz = Resort.DIR[w[2]][1];
            Zipline best = null;
            for (int side = -1; side <= 1; side += 2) {
                for (double u = 84; u <= 212; u += 16) {
                    double ex = d.cx + fx * (d.radius - 26) - fz * u * side, ez = d.cz + fz * (d.radius - 26) + fx * u * side;
                    if (d.draft.crowded(ex, ez, null, -4) && d.draft.crowded(ex, ez, null, 6)) {
                        continue;
                    }
                    int[] foot = {(int) floor(ex), (int) floor(max(d.yb, d.shape.bare(ex, ez))), (int) floor(ez)};
                    for (double t = .2; t < .7; t += .05) {
                        for (double o = .25; o <= 1.8; o += .25) {
                            double sx = d.cx + fx * d.radius * t - fz * u * side * o, sz = d.cz + fz * d.radius * t + fx * u * side * o;
                            if (d.draft.crowded(sx, sz, null, 7)) {
                                continue;
                            }
                            var line = new Zipline(NAMES[(d.zips.size() + floorMod(d.i + d.j, 3)) % 3],
                                new int[] {(int) floor(sx), (int) floor(d.shape.mount(sx, sz)) + 5, (int) floor(sz)}, foot);
                            if ((best == null || line.length() > best.length()) && line.free(d, raised)) {
                                best = line;
                            }
                        }
                    }
                }
            }
            if (best == null || best.length() < 180) {
                continue;
            }
            d.zips.add(best);
            for (int e = 0; e < 2; e++) {
                int[] p = e == 0 ? best.from : best.to;
                d.pads.add(new Resort.Pad(p[0] + .5, p[2] + .5, EDGE, p[1], FADE, 3));
                d.structs.add(new Resort.Struct(e == 0 ? "zip_top" : "zip_foot", p[0], p[1], p[2], best.dir, d.zips.size() - 1, best.name, 8));
            }
        }
    }

    /** Over the ground everywhere, and never across a lift. */
    private boolean free(Resort d, Map<Long, Double> raised) {
        if (from[1] - to[1] < length() * .12) {
            return false;
        }
        double az = (to[0] - from[0]) / length(), ax = (to[2] - from[2]) / length();
        for (Resort.Lift l : d.lifts) {
            if (!l.car().ground() && (l.near(from[0], from[2], 16) || l.near(to[0], to[2], 16)
                || cross(l.x1(), l.z1(), l.x2(), l.z2(), from[0], from[2], to[0], to[2]))) {
                return false;
            }
        }
        // Coarsely first, since most lines are refused; then every other metre, on both sides of the rider.
        for (int step : new int[] {9, 2}) {
            for (int k = 4; k < x.length - 6; k += step) {
                double room = min(ROOM, .8 + min(k, x.length - k) * .11);
                for (int side = step == 9 ? 0 : -1; side <= (step == 9 ? 0 : 1); side++) {
                    double px = x[k] - ax * side * 2, pz = z[k] + az * side * 2;
                    if (y[k] - HANG - max(land(d, px, pz), step == 9 ? -999 : max(roof(d, px, pz), k > 5 && k < x.length - 9 ? raised.getOrDefault(Resort.key((int) floor(px / 4), (int) floor(pz / 4)), -999.0) : -999)) < room) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Top of a building already placed there; those that follow the ground are all low. */
    private static double roof(Resort d, double px, double pz) {
        double top = -999;
        for (Resort.Struct s : d.structs) {
            if (s.y() != -999 && s.reach() >= 8 && max(abs(s.x() - px), abs(s.z() - pz)) < s.reach() * .62 + 1) {
                top = max(top, s.y() + (s.kind().equals("hotel") || s.kind().equals("town_hall") ? 26 : 16));
            }
        }
        return top;
    }

    /** The mountain with both decks levelled, and the walls raised for climbing. */
    private double land(Resort d, double px, double pz) {
        // Down there the mountain already gives way to the country around it.
        double h = hypot(px - d.cx, pz - d.cz) > d.radius - 150 ? d.shape.bare(px, pz) : d.shape.mount(px, pz);
        for (int[] e : new int[][] {from, to}) {
            h = Alps.mix(h, e[1], Alps.smooth(1 - (hypot(px - e[0] - .5, pz - e[2] - .5) - EDGE) / FADE));
        }
        for (Resort.Crag q : d.crags) {
            if (hypot(px - q.x(), pz - q.z()) < q.half() + 50) {
                h = max(h, q.y() + q.height() + 4);
            }
        }
        return h;
    }

    private static boolean cross(double ax, double az, double bx, double bz, double cx, double cz, double dx, double dz) {
        return turn(ax, az, bx, bz, cx, cz) != turn(ax, az, bx, bz, dx, dz) && turn(cx, cz, dx, dz, ax, az) != turn(cx, cz, dx, dz, bx, bz);
    }

    private static boolean turn(double ax, double az, double bx, double bz, double cx, double cz) {
        return (bx - ax) * (cz - az) - (bz - az) * (cx - ax) > 0;
    }

    /** The cable a place belongs to, or null. */
    static Zipline near(Level l, double px, double pz) {
        Resort d = l.dimension() == Mountain.WORLD && Terrain.seed != 0 ? Lattice.at(Terrain.seed, (int) floor(px), (int) floor(pz)) : null;
        if (d == null) {
            return null;
        }
        Zipline best = null;
        double least = 24;
        for (Zipline k : d.ready().zips) {
            double[] q = k.at(k.nearest(px, pz));
            double far = hypot(q[0] - px, q[2] - pz);
            if (far < least) {
                least = far;
                best = k;
            }
        }
        return best;
    }

    // ---- Riding --------------------------------------------------------------------------
    /** Who hangs in which harness: nobody unclips over the void. */
    private static final Map<Ride, ServerPlayer> HELD = new WeakHashMap<>();

    /** Clips a rider on at the top; false when no cable leaves from here. */
    static boolean board(ServerPlayer p, BlockPos desk) {
        ServerLevel l = p.level();
        Zipline k = near(l, desk.getX(), desk.getZ());
        if (k == null || hypot(desk.getX() - k.from[0], desk.getZ() - k.from[2]) > 8) {
            return false;
        }
        if (p.isPassenger()) {
            return true;
        }
        double[] s = k.at(1);
        // One rider at a time on the first stretch.
        double[] a = k.at(60);
        if (!l.getEntitiesOfClass(Ride.class, new AABB(s[0], s[1], s[2], a[0], a[1], a[2]).inflate(4), r -> r.gear().equals(HARNESS)).isEmpty()) {
            Mountain.info(p, "Wait for the rider in front to get away");
            return true;
        }
        float yaw = (float) toDegrees(atan2(-(k.to[0] - k.from[0]), k.to[2] - k.from[2]));
        Ride r = Ride.create(l, new ItemStack(Mountain.harness), s[0], s[1] - HANG, s[2], yaw);
        l.addFreshEntity(r);
        p.startRiding(r, true, true);
        HELD.put(r, p);
        Mountain.info(p, "Sprint: tuck in • Back: brake");
        l.playSound(null, p.blockPosition(), Noise.of("block.chain.place"), SoundSource.BLOCKS, 1, 1.2f);
        return true;
    }

    static void watch(ServerLevel l, Ride r) {
        ServerPlayer held = HELD.get(r);
        Zipline k = near(l, r.getX(), r.getZ());
        if (held == null || k == null || held.isRemoved() || !held.isAlive() || held.level() != l || held.distanceToSqr(r) > 100) {
            r.discard();
            return;
        }
        if (k.nearest(r.getX(), r.getZ()) > k.length() - 2.5) {
            held.stopRiding();
            held.teleportTo(k.to[0] + .5 + Resort.DIR[k.dir][0] * 2, k.to[1] + 1, k.to[2] + .5 + Resort.DIR[k.dir][1] * 2);
            held.resetFallDistance();
            HELD.remove(r);
            r.discard();
            Mountain.info(held, T.pack("%s m in %s s", (int) k.length(), r.tickCount / 20));
            Logbook.score(held, "flight", 20 + (int) (k.length() / 20));
            Logbook.grant(held, "zipline");
        } else if (!r.isVehicle()) {
            // The harness only opens on the deck.
            held.resetFallDistance();
            held.startRiding(r, true, true);
        }
    }

    // ---- Building ------------------------------------------------------------------------
    static void deck(Building b, Resort.Struct s, boolean top) {
        b.plot(-3, -3, 3, 3, 4, 6, Blocks.STONE);
        b.box(-3, 0, -3, 3, 0, 3, Blocks.SPRUCE_PLANKS);
        for (int x : new int[] {-2, 2}) {
            b.box(x, 1, 0, x, 7, 0, Blocks.STRIPPED_SPRUCE_LOG);
            b.box(x, 1, top ? -3 : 3, x, 1, top ? -3 : 3, Blocks.SPRUCE_FENCE);
            b.lamp(x, 1, top ? -2 : 2);
        }
        for (int x = -2; x <= 2; x++) {
            b.log(x, 7, 0, Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X);
        }
        if (top) {
            b.set(3, 1, 0, Mountain.blocks.get("coaster_desk").defaultBlockState().setValue(Fittings.FACE, Direction.WEST));
        }
        b.board(-3, 1, top ? -1 : 1, top ? Building.N : Building.S, 5, "★", s.name(), top ? "Click the desk to clip on" : "End of the zip line", 0);
    }
}
