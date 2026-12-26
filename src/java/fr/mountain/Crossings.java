package fr.mountain;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.Fluids;
import static fr.mountain.Relief.Biome.*;

/** Footbridges, waterfalls, shafts and piers, placed chunk by chunk. */
final class Crossings {
    private Crossings() {
    }

    // ---- Water and bridges ------------------------------------------------
    /** Footbridges over the gorges, straight across whichever way the river runs. */
    static void bridges(WorldGenLevel level, int x0, int z0, long seed) {
        int ci = Math.floorDiv(x0 + 8, Atlas.NODE), cj = Math.floorDiv(z0 + 8, Atlas.NODE);
        for (int i = ci - 2; i <= ci + 2; i++) {
            for (int j = cj - 2; j <= cj + 2; j++) {
                var r = Atlas.reach(seed, i, j);
                if (r == null || !r.wet || x0 + 60 < r.x0 || x0 - 44 > r.x1 || z0 + 60 < r.z0 || z0 - 44 > r.z1) {
                    continue;
                }
                for (double f : new double[] {.3, .52, .74}) {
                    int k = (int) (f * (r.x.length - 2));
                    int rx = (int) r.x[k], rz = (int) r.z[k];
                    if (Math.abs(rx - x0 - 8) > 52 || Math.abs(rz - z0 - 8) > 52 || Lattice.at(seed, rx, rz) != null) {
                        continue;
                    }
                    boolean along = Math.abs(r.x[k + 1] - r.x[k]) < Math.abs(r.z[k + 1] - r.z[k]);
                    int ax = along ? 1 : 0, az = 1 - ax;
                    int y = Math.min(Landmarks.ground(seed, rx - 18 * ax, rz - 18 * az),
                        Landmarks.ground(seed, rx + 18 * ax, rz + 18 * az));
                    int a = 0, c = 0;
                    while (a > -40 && Landmarks.ground(seed, rx + a * ax, rz + a * az) < y - 1) {
                        a--;
                    }
                    while (c < 40 && Landmarks.ground(seed, rx + c * ax, rz + c * az) < y - 1) {
                        c++;
                    }
                    if (c - a < 8 || c - a > 64 || y - Landmarks.ground(seed, rx, rz) < 9) {
                        continue;
                    }
                    for (int q = a - 1; q <= c + 1; q++) {
                        double t = (q - a) / (double) (c - a);
                        int deck = y - (int) Math.round(2.5 * Math.sin(Math.PI * Math.max(0, Math.min(1, t))));
                        for (int w = -1; w <= 1; w++) {
                            BlockPos p = new BlockPos(rx + q * ax + w * az, deck, rz + q * az + w * ax);
                            if (p.getX() < x0 || p.getX() >= x0 + 16 || p.getZ() < z0 || p.getZ() >= z0 + 16) {
                                continue;
                            }
                            boolean end = q < a || q > c;
                            level.setBlock(p, end ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.SPRUCE_SLAB.defaultBlockState(), 2);
                            if (w != 0) {
                                level.setBlock(p.above(),
                                    end ? Blocks.SPRUCE_LOG.defaultBlockState()
                                        : Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS,
                                            along ? Direction.Axis.X : Direction.Axis.Z),
                                    2);
                            }
                            if (w != 0 && end) {
                                level.setBlock(p.above(2), Blocks.LANTERN.defaultBlockState(), 2);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Sources on the rim of each cirque: water spills over the tiers when the chunk wakes up. */
    static void cascades(WorldGenLevel level, int x0, int z0, long seed) {
        int size = Landscapes.CIRQUE_CELL;
        int ci = Math.floorDiv(x0 + 8, size), cj = Math.floorDiv(z0 + 8, size);
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                double qx = (i + .5 + .3 * Alps.hash(seed + 143, i, j)) * size, qz = (j + .5 + .3 * Alps.hash(seed + 144, i, j)) * size;
                double mouth = Alps.hash(seed + 145, i, j) * Math.PI;
                for (int k = -1; k <= 1; k++) {
                    double a = mouth + Math.PI + k * .38;
                    int x = (int) Math.round(qx + 275.5 * Math.cos(a)), z = (int) Math.round(qz + 275.5 * Math.sin(a));
                    if (x < x0 || x >= x0 + 16 || z < z0 || z >= z0 + 16) {
                        continue;
                    }
                    var rim = Alps.sample(seed, x, z);
                    int inner = Landmarks.ground(seed, (int) Math.round(qx + 262 * Math.cos(a)), (int) Math.round(qz + 262 * Math.sin(a)));
                    if (Lattice.at(seed, x, z) != null || rim.biome() != CIRQUE || rim.ground() - inner < 25) {
                        continue;
                    }
                    BlockPos p = new BlockPos(x, rim.ground(), z);
                    level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
                    level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2);
                    level.scheduleTick(p, Fluids.WATER, 1);
                }
            }
        }
    }

    /** The great karst shafts are fitted with ladders from the rim to the bottom, with a ledge to rest on every twelve metres. */
    static void shafts(WorldGenLevel level, int x0, int z0, long seed) {
        for (int[] q : Relief.shafts(seed, x0 + 8, z0 + 8)) {
            // Out from the middle until the wall: the ladder hangs there.
            for (int side = 0; side < 4; side += q[2] > 5 ? 1 : 2) {
                int gx = q[0], gz = q[1], s = 0;
                int low = Landmarks.ground(seed, gx, gz);
                if (Alps.sample(seed, gx, gz).feature() != Relief.LAPIAZ_PIT) {
                    continue;
                }
                while (s < 20 && Landmarks.ground(seed, gx + Landmarks.STEP[side][0], gz + Landmarks.STEP[side][1]) < low + 20) {
                    gx += Landmarks.STEP[side][0];
                    gz += Landmarks.STEP[side][1];
                    s++;
                }
                int foot = Landmarks.ground(seed, gx, gz),
                    top = Landmarks.ground(seed, gx + Landmarks.STEP[side][0], gz + Landmarks.STEP[side][1]);
                if (top - foot < 10 || s >= 20) {
                    continue;
                }
                Landmarks.ladder(level, x0, z0, new int[] {gx, gz, foot + 1, top, (side + 2) & 3});
                for (int y = foot + 12; y < top - 4; y += 12) {
                    for (int w : new int[] {-1, 1}) {
                        BlockPos p = new BlockPos(gx + Landmarks.STEP[side][1] * w, y, gz + Landmarks.STEP[side][0] * w);
                        if (p.getX() < x0 || p.getX() >= x0 + 16 || p.getZ() < z0 || p.getZ() >= z0 + 16
                            || !level.getBlockState(p).isAir()) {
                            continue;
                        }
                        level.setBlock(p, w < 0 ? Blocks.SPRUCE_SLAB.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
                        if (w > 0) {
                            level.setBlock(p.above(), Blocks.LANTERN.defaultBlockState(), 2);
                        }
                    }
                }
                break;
            }
        }
    }

    static void piers(WorldGenLevel level, int x0, int z0, long seed) {
        int ci = Math.floorDiv(x0 + 8, Tarns.LAKE_CELL), cj = Math.floorDiv(z0 + 8, Tarns.LAKE_CELL);
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                double[] lk = Tarns.lake(seed, i, j, false);
                if (lk.length == 0 || Alps.hash(seed + 410, i, j) < -.1 || Lattice.at(seed, (int) lk[0], (int) lk[1]) != null) {
                    continue;
                }
                double a = Alps.hash(seed + 411, i, j) * Math.PI, ca = Math.cos(a), sa = Math.sin(a);
                int level0 = (int) lk[3];
                for (int t = 0; t < 12; t++) {
                    double r = lk[2] * .85 + 3 - t;
                    for (int w = 0; w < 2; w++) {
                        int x = (int) Math.round(lk[0] + ca * r - sa * w), z = (int) Math.round(lk[1] + sa * r + ca * w);
                        if (x < x0 || x >= x0 + 16 || z < z0 || z >= z0 + 16) {
                            continue;
                        }
                        BlockPos p = new BlockPos(x, level0 + 1, z);
                        level.setBlock(p, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
                        level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2);
                        if (t % 3 == 0) {
                            for (int y = level0; y > level0 - 6; y--) {
                                BlockPos q = new BlockPos(x, y, z);
                                if (!level.getFluidState(q).isEmpty()) {
                                    level.setBlock(q,
                                        Blocks.SPRUCE_FENCE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true), 2);
                                } else if (level.getBlockState(q).isAir()) {
                                    level.setBlock(q, Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
                                } else {
                                    break;
                                }
                            }
                        }
                        if (t == 11 && w == 0) {
                            level.setBlock(p.above(), Blocks.LANTERN.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
    }
}
