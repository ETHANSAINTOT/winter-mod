package fr.mountain;

import net.minecraft.core.*;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

/** Streets, squares and what furnishes them. */
final class VillageStreets {
    private VillageStreets() {
    }

    private static final Block[] CANVAS = {Blocks.WOOL.orange(), Blocks.WOOL.lightBlue(), Blocks.WOOL.lime(), Blocks.WOOL.yellow()};

    static void tent(Building b, int k) {
        for (int i = -1; i <= 1; i++) {
            int cx = i * 8;
            Block c = CANVAS[k + i + 1 & 3];
            for (int z = -3; z <= 3; z++) {
                for (int t = 0; t < 3; t++) {
                    for (int x = -2 + t; x <= 2 - t; x++) {
                        if (t < 2 && Math.abs(x) < 2 - t) {
                            b.set(cx + x, 1 + t, z, Blocks.AIR);
                        }
                    }
                    b.set(cx - 2 + t, 1 + t, z, c);
                    b.set(cx + 2 - t, 1 + t, z, c);
                }
            }
            for (int x = -1; x <= 1; x++) {
                for (int y = 1; y <= 2; y++) {
                    if (Math.abs(x) <= 2 - y) {
                        b.set(cx + x, y, -3, c);
                    }
                }
            }
            b.bed(cx, 1, -1, Building.N, Houses.BED[k + i + 1 & 3]);
            b.set(cx + 1, 1, 1, Blocks.LANTERN);
        }
        b.set(0, 1, 7, Blocks.CAMPFIRE);
        for (int x : new int[] {-2, 2}) {
            b.log(x, 1, 7, Blocks.SPRUCE_LOG, Direction.Axis.Z);
        }
        b.log(0, 1, 9, Blocks.SPRUCE_LOG, Direction.Axis.X);
        b.set(5, 1, 6, Blocks.BARREL);
        b.table(-6, 1, 6);
    }

    /** Streets cleared of snow, in worn paving. */
    static void streets(WorldGenLevel level, int x0, int z0, long seed, Resort d) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                if (!d.villagePlans.street(x, z)) {
                    continue;
                }
                int y = Landmarks.ground(seed, x, z);
                if (y != d.yb) {
                    continue;
                }
                level.setBlock(p.set(x, y, z), Mountain.blocks.get("cleared_paving").defaultBlockState(), 2);
                if (!level.getBlockState(p.set(x, y + 1, z)).isAir()) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    /** Fir in a tub, hung with lanterns. */
    static void fir(Building b) {
        b.set(0, 0, 0, Blocks.COARSE_DIRT);
        for (int y = 1; y <= 7; y++) {
            b.set(0, y, 0, Blocks.SPRUCE_LOG);
        }
        var leaf = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = 2; y <= 8; y++) {
            int r = y == 8 ? 0 : y % 2 == 0 ? 2 - (y > 5 ? 1 : 0) : 1;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if ((x != 0 || z != 0 || y == 8) && Math.abs(x) + Math.abs(z) <= r + (r > 1 ? 1 : 0)) {
                        b.set(x, y, z, leaf);
                    }
                }
            }
        }
        for (int[] o : new int[][] {{2, 1}, {-2, -1}, {1, -2}, {-1, 2}}) {
            b.lamp(o[0], 1, o[1]);
        }
        b.set(0, 9, 0, Blocks.SHROOMLIGHT);
    }

    static void planter(Building b) {
        for (int x = -1; x <= 1; x++) {
            b.set(x, 1, 0, Blocks.GRASS_BLOCK);
            b.set(x, 2, 0, x == 0 ? Blocks.RED_TULIP : x < 0 ? Blocks.OXEYE_DAISY : Blocks.CORNFLOWER);
            for (int s : new int[] {-1, 1}) {
                b.set(x, 1, s, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING,
                    s > 0 ? Building.S : Building.N));
            }
        }
        for (int s : new int[] {-2, 2}) {
            b.set(s, 1, 0, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING,
                s > 0 ? Building.E : Building.W));
        }
    }

    static void streetlight(Building b) {
        b.set(0, 1, 0, Blocks.STONE_BRICK_WALL);
        for (int y = 2; y <= 4; y++) {
            b.set(0, y, 0, Blocks.SPRUCE_FENCE);
        }
        b.set(0, 5, 0, Mountain.blocks.get("street_lamp"));
    }

    /** Village square: fountain, notice board and a map of the area. */
    static void square(Building b, Resort d, int v) {
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                if (Math.hypot(x, z) < 7.5) {
                    b.set(x, 0, z, Mountain.blocks.get("cleared_paving"));
                }
            }
        }
        b.walls(-2, 1, -2, 2, 1, 2, Blocks.STONE_BRICKS);
        b.box(-1, 0, -1, 1, 0, 1, Blocks.STONE_BRICKS);
        b.box(-1, 1, -1, 1, 1, 1, Blocks.WATER);
        b.set(0, 1, 0, Blocks.STONE_BRICKS);
        b.set(0, 2, 0, Blocks.CHISELED_STONE_BRICKS);
        b.set(0, 3, 0, Blocks.STONE_BRICK_WALL);
        b.set(0, 4, 0, Blocks.LANTERN);
        for (int[] o : new int[][] {{-5, -3}, {5, -3}, {-5, 3}, {5, 3}}) {
            b.stairs(o[0], 1, o[1], Blocks.SPRUCE_STAIRS, o[0] < 0 ? Building.W : Building.E);
        }
        int n = 0;
        for (var p : d.paths) {
            if (p.type == Resort.Type.RUN) {
                n++;
            }
        }
        b.board(-3, 1, 5, Building.S, 5, "i", d.name, d.kind.label + (n > 0 ? " • " + T.pack("%s runs", n) : ""), 0);
        b.board(3, 1, 5, Building.S, 5, "▲", "Summit", Landmarks.altitude(d.yp), 0);
        b.chest(0, 1, -4, Building.N, "welcome");
        b.set(-4, 1, -5, Mountain.blocks.get("terminal"));
        b.set(4, 1, -5, Outbuildings.facing("event_board", Direction.NORTH));
        for (int x : new int[] {-6, 6}) {
            b.set(x, 1, 0, Outbuildings.facing("bench", x < 0 ? Direction.EAST : Direction.WEST));
            b.set(x, 1, -1, Mountain.blocks.get("waste_bin"));
        }
        b.set(0, 1, 5, Outbuildings.facing("brazier", Direction.SOUTH));
    }
}
