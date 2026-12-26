package fr.mountain;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import static fr.mountain.Relief.Biome.*;

/** What stands on the heights: crosses, launch sites, observatories, old towers. */
final class SummitSites {
    private SummitSites() {
    }

    static void cross(Building b, String name, int y) {
        b.box(-1, 0, -1, 1, 0, 1, Blocks.COBBLESTONE);
        b.set(0, 1, 0, Blocks.MOSSY_COBBLESTONE);
        var rod = Blocks.LIGHTNING_ROD.weathering().unaffected().defaultBlockState();
        for (int h = 2; h <= 6; h++) {
            b.set(0, h, 0, rod.setValue(RodBlock.FACING, Direction.UP));
        }
        b.set(-1, 5, 0, rod.setValue(RodBlock.FACING, Direction.WEST));
        b.set(1, 5, 0, rod.setValue(RodBlock.FACING, Direction.EAST));
        b.post(0, 1, 1, 0, DyeColor.BLACK, "✝", name, Landmarks.altitude(y), "Summit book");
    }

    static void takeoff(Building b, String name) {
        // Green launch carpet down the slope, a windsock and a bench.
        for (int z = -2; z <= 10; z++) {
            for (int x = -2; x <= 2; x++) {
                b.onGround(x, 1, z, Math.abs(x) < 2 ? Blocks.CARPET.lime() : Blocks.CARPET.green());
                for (int h = 2; h < 6; h++) {
                    b.onGround(x, h, z, Blocks.AIR);
                }
            }
        }
        windsock(b, 4, -1);
        b.onGround(-4, 1, -2, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        b.onGround(-5, 1, -2, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        BlockPos p = b.at(-4, 0, -4);
        b.board(p.atY(b.ground(-4, -4) + 1), Building.N, 5, "↑", "Take-off", name, 0);
    }

    static void windsock(Building b, int x, int z) {
        for (int h = 1; h <= 3; h++) {
            b.onGround(x, h, z, Blocks.IRON_BARS);
        }
        b.onGround(x, 4, z, Mountain.blocks.get("windsock"));
    }

    static void target(Building b) {
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                double ring = Math.hypot(x, z);
                if (ring > 5.4) {
                    continue;
                }
                b.onGround(x, 0, z,
                    ring < 1 ? Blocks.WOOL.red() : ring < 2.5 ? Blocks.WOOL.white() : ring < 4 ? Blocks.WOOL.red() : Blocks.WOOL.lime());
                for (int h = 1; h < 4; h++) {
                    b.onGround(x, h, z, Blocks.AIR);
                }
            }
        }
        windsock(b, 8, 0);
    }

    static void exit(Building b, int drop, String name) {
        int edge = 1;
        while (edge < 14 && b.ground(0, edge) >= b.oy - 6) {
            edge++;
        }
        b.clear(-2, 1, -2, 2, 5, edge + 3);
        var slab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int z = -1; z <= edge + 2; z++) {
            for (int x = -1; x <= 1; x++) {
                b.set(x, 0, z, slab);
            }
        }
        for (int z = -1; z <= edge + 1; z++) {
            for (int x : new int[] {-1, 1}) {
                b.set(x, 1, z, Blocks.SPRUCE_FENCE);
            }
        }
        for (int h = 1; h <= 3; h++) {
            b.set(-2, h, -2, Blocks.SPRUCE_FENCE);
        }
        b.set(-2, 4, -2, Blocks.WOOL.orange());
        b.set(-2, 4, -1, Blocks.WOOL.orange());
        b.board(2, 1, -2, Building.N, 5, "▼", "Base jump", T.pack("%s m of air", drop), 0);
    }

    static void barriers(Building b) {
        // Rows of snow fences across the slope, one every nine blocks downhill.
        for (int row = 0; row < 4; row++) {
            for (int x = -7; x <= 7; x++) {
                int z = row * 9 + (row % 2) * 2;
                for (int h = 1; h <= 3; h++) {
                    b.onGround(x, h, z, Blocks.SPRUCE_FENCE);
                }
            }
        }
    }

    static void observatory(Building b, int y) {
        b.plot(-4, -4, 4, 5, 5, 10, Blocks.STONE_BRICKS);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.hypot(x, z);
                if (d > 4.4) {
                    continue;
                }
                b.set(x, 0, z, Blocks.POLISHED_DEEPSLATE);
                for (int h = 1; h <= 4; h++) {
                    b.set(x, h, z, d > 3.4 ? Blocks.CONCRETE.white() : Blocks.AIR);
                }
                for (int h = 5; h <= 8; h++) {
                    double s = Math.sqrt(x * x + z * z + (h - 4) * (h - 4) * 1.6);
                    if (s < 4.4 && s > 3.3) {
                        b.set(x, h, z, x == 0 && z < 0 ? Blocks.STAINED_GLASS.lightBlue() : Blocks.QUARTZ_BLOCK);
                    } else if (s <= 3.3) {
                        b.set(x, h, z, Blocks.AIR);
                    }
                }
            }
        }
        b.door(0, 1, 4, Building.S, Blocks.SPRUCE_DOOR);
        b.set(0, 1, 0, Blocks.LODESTONE);
        for (int k = 0; k < 3; k++) {
            b.set(0, 2 + k, -k,
                Blocks.LIGHTNING_ROD.weathering().unaffected().defaultBlockState().setValue(RodBlock.FACING, k == 2 ? Direction.NORTH : Direction.UP));
        }
        b.set(-2, 1, -1, Blocks.LECTERN);
        b.set(-3, 1, 0, Blocks.BOOKSHELF);
        b.set(-3, 2, 0, Blocks.BOOKSHELF);
        b.set(3, 1, 0, Blocks.CARTOGRAPHY_TABLE);
        b.chest(2, 1, -2, Building.W, "mountain_hut");
        b.set(-2, 1, 2, Blocks.LANTERN);
        b.sign(-1, 2, 5, Building.S, DyeColor.LIGHT_BLUE, "Observatory", "of the peaks", Landmarks.altitude(y), "Starry night");
    }

    static void cairn(Building b) {
        b.box(-1, 0, -1, 1, 0, 1, Blocks.COBBLESTONE);
        b.set(0, 1, 0, Blocks.MOSSY_COBBLESTONE);
        b.set(1, 1, 0, Blocks.COBBLESTONE_SLAB);
        b.set(0, 1, -1, Blocks.COBBLESTONE_SLAB);
        b.set(0, 2, 0, Blocks.COBBLESTONE);
        b.set(0, 3, 0, Blocks.COBBLESTONE_WALL);
    }

    /** What is left of a watchtower of the old Pyrenean marches; its cellar still holds something. */
    static void ruin(Building b, String name) {
        b.plot(-4, -4, 4, 4, 3, 5, Blocks.COBBLESTONE);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.hypot(x, z);
                if (d > 4.5) {
                    continue;
                }
                b.set(x, 0, z, b.hash(x, z) > .3 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
                if (d < 3.4) {
                    continue;
                }
                int h = (int) (7 + 4 * Alps.noise(b.seed + 88, x + b.ox, z + b.oz, 5) + (x < 0 ? 4 : -2));
                for (int y = 1; y <= h; y++) {
                    double q = b.hash(x * 31 + y, z);
                    b.set(x, y, z, q > .45 ? Blocks.CRACKED_STONE_BRICKS
                        : q > 0 ? Blocks.STONE_BRICKS : q > -.5 ? Blocks.MOSSY_STONE_BRICKS : Blocks.COBBLESTONE);
                }
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int x = -1; x <= 1; x++) {
                if (y < 3 || x == 0) {
                    b.set(x, y, 4, Blocks.AIR);
                    b.set(x, y, 3, Blocks.AIR);
                }
            }
        }
        for (int y = 4; y <= 5; y++) {
            b.set(-4, y, 0, Blocks.AIR);
        }
        // Broken spiral stair and the cellar.
        int[][] turn = {{2, -1}, {1, -2}, {0, -3}, {-1, -2}, {-2, -1}, {-3, 0}, {-2, 1}, {-1, 2}};
        for (int k = 0; k < turn.length; k++) {
            b.slab(turn[k][0], 1 + k / 2, turn[k][1], Blocks.STONE_BRICK_SLAB, k % 2 == 1);
        }
        b.walls(-3, -5, -3, 3, -1, 3, Blocks.STONE_BRICKS);
        b.box(-3, -5, -3, 3, -5, 3, Blocks.STONE_BRICKS);
        b.clear(-2, -4, -2, 2, -1, 2);
        for (int y = -4; y <= 0; y++) {
            b.facing(2, y, 2, Blocks.LADDER, Building.N);
        }
        b.set(2, 0, 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        b.chest(-2, -4, -2, Building.S, "mountain_hut");
        b.set(0, -4, -2, Blocks.COBWEB);
        b.set(2, -4, -2, Blocks.LANTERN);
        b.set(-2, -4, 1, Blocks.BARREL);
        for (int k = 0; k < 14; k++) {
            int x = (int) (b.hash(k, 3) * 9), z = (int) (b.hash(k, 4) * 9);
            if (Math.hypot(x, z) > 5) {
                b.onGround(x, 1, z, Blocks.MOSSY_COBBLESTONE);
            }
        }
        b.board(2, 1, 6, Building.S, 5, "i", T.pack("%s Tower", name), "13th century", 0);
    }
}
