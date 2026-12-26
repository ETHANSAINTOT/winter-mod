package fr.mountain;

import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

/** Along the shore and on the islands. */
final class SeaSites {
    private SeaSites() {
    }

    /** Striped tower on the cliff, spiral stairs inside, a glass lantern room and the keeper's cottage. */
    static void lighthouse(Building b, String name) {
        b.plot(-5, -5, 12, 6, 6, 34, Blocks.STONE);
        for (int y = 0; y <= 24; y++) {
            double r = 4.6 - y * .055;
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = Math.hypot(x, z);
                    if (d > r) {
                        continue;
                    }
                    if (y == 0 || y == 24) {
                        b.set(x, y, z, Blocks.POLISHED_ANDESITE);
                    } else {
                        b.set(x, y, z, d > r - 1.1 ? (y / 4 % 2 == 0 ? Blocks.CONCRETE.white() : Blocks.CONCRETE.red()) : Blocks.AIR);
                    }
                }
            }
        }
        int[][] turn = {{2, 0}, {2, 1}, {1, 2}, {0, 2}, {-1, 2}, {-2, 1}, {-2, 0}, {-2, -1}, {-1, -2}, {0, -2}, {1, -2}, {2, -1}};
        for (int k = 0; k < 46; k++) {
            int[] t = turn[k % 12];
            b.slab(t[0], 1 + k / 2, t[1], Blocks.STONE_BRICK_SLAB, k % 2 == 1);
            if (k > 40) {
                b.set(t[0], 24, t[1], Blocks.AIR);
            }
        }
        b.box(0, 1, 0, 0, 24, 0, Blocks.STONE_BRICKS);
        for (int y = 5; y <= 20; y += 5) {
            b.set(0, y, 4, Blocks.GLASS_PANE);
            b.set(0, y, -4, Blocks.GLASS_PANE);
            b.set(0, y + 1, 1, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH));
        }
        // Gallery and lantern room.
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                double d = Math.hypot(x, z);
                if (d <= 5.3 && d > 3.4) {
                    b.set(x, 24, z, Blocks.POLISHED_ANDESITE);
                    if (d > 4.4) {
                        b.set(x, 25, z, Blocks.IRON_BARS);
                    }
                }
                if (d <= 3.2 && d > 2.2) {
                    for (int y = 25; y <= 28; y++) {
                        b.set(x, y, z, y == 28 ? Blocks.CONCRETE.red() : Blocks.GLASS);
                    }
                }
                if (d <= 3.6) {
                    b.set(x, 29, z, Blocks.CONCRETE.red());
                }
                if (d <= 2.2) {
                    b.set(x, 30, z, Blocks.CONCRETE.red());
                }
                if (d <= 1) {
                    b.set(x, 31, z, Blocks.CONCRETE.red());
                }
            }
        }
        b.set(0, 25, 0, Blocks.IRON_BLOCK);
        b.set(0, 26, 0, Blocks.SEA_LANTERN);
        b.set(0, 27, 0, Blocks.SEA_LANTERN);
        b.set(0, 32, 0, Blocks.LIGHTNING_ROD.weathering().unaffected());
        b.set(0, 25, 3, Blocks.AIR);
        b.set(0, 26, 3, Blocks.AIR);
        b.door(0, 1, 4, Building.S, Blocks.SPRUCE_DOOR);
        // Cottage.
        b.box(6, 0, -4, 12, 0, 4, Blocks.OAK_PLANKS);
        b.walls(6, 1, -4, 12, 3, 4, Blocks.CONCRETE.white());
        b.corners(6, 1, -4, 12, 3, 4, Blocks.STONE_BRICKS);
        b.clear(7, 1, -3, 11, 3, 3);
        b.front(6, 12, -4, 4, 4, 1, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.CONCRETE.white());
        b.door(9, 1, 4, Building.S, Blocks.OAK_DOOR);
        for (int z : new int[] {-2, 1}) {
            b.set(12, 2, z, Blocks.GLASS_PANE);
        }
        b.set(7, 2, 4, Blocks.GLASS_PANE);
        b.set(11, 2, 4, Blocks.GLASS_PANE);
        b.bed(7, 1, -2, Building.N, Blocks.BED.blue());
        b.chest(11, 1, -3, Building.S, "chalet");
        b.set(11, 1, -1, Blocks.CARTOGRAPHY_TABLE);
        b.set(11, 1, 1, Blocks.BARREL);
        b.facing(8, 1, -3, Blocks.FURNACE, Building.S);
        b.lamp(9, 4, 0);
        b.sign(2, 2, 5, Building.S, DyeColor.RED, "Lighthouse", name, Landmarks.altitude(b.oy + 26), "");
    }

    /** Bathing huts on stilts, parasols, and a jetty that runs out to deeper water. */
    static void beach(Building b, String name) {
        for (int k = -1; k <= 1; k++) {
            int x = k * 7;
            Block paint = Sites.BRIGHT[Math.floorMod(b.ox + k * 2, Sites.BRIGHT.length)];
            for (int dx : new int[] {-2, 2}) {
                for (int dz : new int[] {-10, -6}) {
                    for (int y = 0; y > -7; y--) {
                        b.set(x + dx, y, dz, Blocks.STRIPPED_OAK_LOG);
                    }
                }
            }
            b.clear(x - 2, 1, -10, x + 2, 7, -4);
            b.box(x - 2, 1, -10, x + 2, 1, -5, Blocks.OAK_PLANKS);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -10; dz <= -7; dz++) {
                    boolean wall = Math.abs(dx) == 2 || dz == -10 || dz == -7;
                    for (int y = 2; y <= 4; y++) {
                        b.set(x + dx, y, dz, wall ? (dx & 1) == 0 ? paint : Blocks.CONCRETE.white() : Blocks.AIR);
                    }
                }
            }
            b.front(x - 2, x + 2, -10, -7, 5, 1, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.CONCRETE.white());
            b.door(x, 2, -7, Building.S, Blocks.OAK_DOOR);
            b.stairs(x, 1, -4, Blocks.OAK_STAIRS, Building.N);
            b.stairs(x, 0, -3, Blocks.OAK_STAIRS, Building.N);
            b.set(x - 2, 2, -5, Blocks.OAK_FENCE);
            b.set(x + 2, 2, -5, Blocks.OAK_FENCE);
            if (k == 0) {
                b.chest(x + 1, 2, -9, Building.S, "beach");
                b.set(x - 1, 2, -9, Blocks.CRAFTING_TABLE);
            } else {
                b.bed(x - 1, 2, -8, Building.N, Blocks.BED.white());
                b.set(x + 1, 2, -9, Blocks.BARREL);
            }
            b.lamp(x, 4, -9);
            // Parasol and deck chairs.
            int px = x + 3;
            for (int h = 1; h <= 3; h++) {
                b.onGround(px, h, 1, Blocks.OAK_FENCE);
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    var p = b.at(px + dx, 0, 1 + dz);
                    b.put(p.atY(b.ground(px, 1) + 4), ((dx + dz) % 2 == 0 ? wool(paint) : Blocks.WOOL.white()).defaultBlockState());
                }
            }
            b.onGround(px - 1, 1, 2, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
            b.onGround(px + 1, 1, 2, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        }
        // Jetty, only where it meets water.
        int end = 0;
        for (int z = 3; z <= 21; z++) {
            if (b.ground(0, z) < 1) {
                end = z;
            }
        }
        if (end > 8) {
            for (int z = 2; z <= 21; z++) {
                for (int x = -1; x <= 1; x++) {
                    b.set(x, 3 - b.oy, z, Blocks.SPRUCE_PLANKS);
                    for (int h = 1; h < 4; h++) {
                        b.set(x, 3 - b.oy + h, z, Blocks.AIR);
                    }
                    if (x != 0 && z % 4 == 0) {
                        for (int y = 2; y > -12; y--) {
                            var p = b.at(x, y - b.oy, z);
                            if (p.getY() <= b.ground(x, z)) {
                                break;
                            }
                            b.put(p,
                                p.getY() <= 0 ? Blocks.SPRUCE_FENCE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true)
                                    : Blocks.SPRUCE_FENCE.defaultBlockState());
                        }
                    }
                    if (x != 0 && z % 8 == 4) {
                        b.set(x, 4 - b.oy, z, Blocks.SPRUCE_FENCE);
                        b.set(x, 5 - b.oy, z, Blocks.LANTERN);
                    }
                }
            }
        }
        b.board(b.at(-4, 0, 0).atY(b.ground(-4, 0) + 1), Building.S, 5, "☀", "Beach", name, 0);
    }

    private static Block wool(Block c) {
        return c == Blocks.CONCRETE.red() ? Blocks.WOOL.red()
            : c == Blocks.CONCRETE.yellow() ? Blocks.WOOL.yellow()
                : c == Blocks.CONCRETE.lightBlue() ? Blocks.WOOL.lightBlue()
                    : c == Blocks.CONCRETE.lime() ? Blocks.WOOL.lime() : c == Blocks.CONCRETE.orange() ? Blocks.WOOL.orange() : Blocks.WOOL.pink();
    }

    /** Station on the flank of a volcano: twin domes, instruments, and a lookout over the crater. */
    static void volcanology(Building b, String name) {
        b.plot(-9, -5, 9, 6, 6, 9, Blocks.BASALT);
        for (int k = -1; k <= 1; k += 2) {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    for (int y = 0; y <= 5; y++) {
                        double s = Math.sqrt(x * x + z * z + y * y * 1.05);
                        int X = x + k * 5;
                        if (s > 4.7 || k < 0 && X > 0 || k > 0 && X < 0) {
                            continue;
                        }
                        if (y == 0) {
                            b.set(X, 0, z, Blocks.SMOOTH_STONE);
                        } else {
                            b.set(X, y, z,
                                s > 3.7 ? (Math.floorMod(x + z + y, 3) == 0 ? Blocks.STAINED_GLASS.lightBlue() : Blocks.CONCRETE.white())
                                    : Blocks.AIR);
                        }
                    }
                }
            }
        }
        b.clear(-1, 1, -1, 1, 2, 1);
        b.box(-1, 0, -1, 1, 0, 1, Blocks.SMOOTH_STONE);
        b.set(-5, 1, 3, Blocks.AIR);
        b.door(-5, 1, 4, Building.S, Blocks.IRON_DOOR);
        b.set(-4, 2, 5, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACING, Direction.SOUTH));
        b.set(-6, 1, 3, Blocks.STONE_PRESSURE_PLATE);
        b.set(-5, 1, 3, Blocks.STONE_PRESSURE_PLATE);
        b.set(-7, 1, 0, Blocks.LECTERN);
        b.set(-7, 1, 1, Blocks.JUKEBOX);
        b.set(-7, 1, -1, Blocks.OBSERVER);
        b.set(-6, 1, -2, Blocks.CARTOGRAPHY_TABLE);
        b.chest(-4, 1, -3, Building.S, "observatory");
        b.lamp(-5, 4, 0);
        b.bed(7, 1, 0, Building.E, Blocks.BED.orange());
        b.bed(7, 1, 2, Building.E, Blocks.BED.orange());
        b.set(5, 1, -3, Blocks.BLAST_FURNACE);
        b.set(4, 1, -3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.lamp(5, 4, 0);
        for (int y = 1; y <= 9; y++) {
            b.set(0, y, -6, y < 9 ? Blocks.IRON_BARS : Blocks.REDSTONE_LAMP);
        }
        b.set(1, 7, -6, Blocks.END_ROD);
        b.set(-1, 6, -6, Blocks.END_ROD);
        for (int k = 0; k < 5; k++) {
            int x = (int) (b.hash(k, 5) * 11), z = 8 + (int) (b.hash(k, 6) * 3);
            b.onGround(x, 1, z, k % 2 == 0 ? Blocks.LIGHTNING_ROD.weathering().unaffected() : Blocks.SCULK_SENSOR);
        }
        b.sign(-7, 2, 4, Building.S, DyeColor.ORANGE, "Volcano", "observatory", name, Landmarks.altitude(b.oy));
    }

    /** Fisherman's hut among the pines, nets drying and a boat pulled up. */
    static void cabanon(Building b, String name) {
        b.plot(-5, -4, 5, 8, 4, 9, Blocks.SAND);
        b.box(-4, 0, -3, 4, 0, 6, Blocks.OAK_PLANKS);
        b.walls(-4, 1, -3, 4, 3, 2, Blocks.STRIPPED_OAK_WOOD);
        b.clear(-3, 1, -2, 3, 3, 1);
        for (int x = -4; x <= 4; x += 2) {
            for (int y = 1; y <= 3; y++) {
                for (int z : new int[] {-3, 2}) {
                    b.set(x, y, z, Blocks.CONCRETE.lightBlue());
                }
            }
        }
        b.roof(-4, 4, -3, 2, 4, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.STRIPPED_OAK_WOOD);
        b.door(0, 1, 2, Building.S, Blocks.OAK_DOOR);
        b.set(-3, 2, 2, Blocks.GLASS_PANE);
        b.set(3, 2, 2, Blocks.GLASS_PANE);
        b.bed(-3, 1, -1, Building.N, Blocks.BED.cyan());
        b.chest(3, 1, -2, Building.S, "beach");
        b.set(3, 1, 0, Blocks.BARREL);
        b.facing(1, 1, -2, Blocks.SMOKER, Building.S);
        b.lamp(0, 4, 0);
        for (int x : new int[] {-4, 4}) {
            for (int y = 1; y <= 3; y++) {
                b.set(x, y, 6, Blocks.OAK_FENCE);
            }
        }
        for (int x = -4; x <= 4; x++) {
            b.set(x, 4, 6, Blocks.OAK_SLAB);
        }
        for (int x = -3; x <= -1; x++) {
            b.set(x, 1, 5, Blocks.CARPET.white());
        }
        for (int x = 1; x <= 3; x++) {
            for (int y = 1; y <= 2; y++) {
                b.set(x, y, 6, Blocks.COBWEB);
            }
        }
        // Boat on its cradle.
        for (int z = -1; z <= 4; z++) {
            b.onGround(8, 1, z, Blocks.STRIPPED_SPRUCE_LOG);
            b.onGround(7, 2, z, z == -1 || z == 4 ? Blocks.AIR : Blocks.SPRUCE_TRAPDOOR);
            b.onGround(9, 2, z, z == -1 || z == 4 ? Blocks.AIR : Blocks.SPRUCE_TRAPDOOR);
        }
        b.ride("raft", -8, 1, 3);
        b.sign(1, 2, 3, Building.S, DyeColor.CYAN, "Fisherman", name, "Rafts and", "paddles");
    }
}
