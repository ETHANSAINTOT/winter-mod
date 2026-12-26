package fr.mountain;

import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

/** In the far high country: monasteries, stupas, base camps. */
final class HighSites {
    private HighSites() {
    }

    private static final Block[] FLAGS = {Blocks.WOOL.blue(), Blocks.WOOL.white(), Blocks.WOOL.red(), Blocks.WOOL.green(), Blocks.WOOL.yellow()};

    /** Monastery perched on a rock column; a winch and a long ladder are the only ways up. */
    static void monastery(Building b, String name) {
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                double d = Math.hypot(x, z);
                if (d > 9.4) {
                    continue;
                }
                for (int y = 1; y <= 16; y++) {
                    b.set(x, y, z, Blocks.AIR);
                }
                b.set(x, 0, z, d > 8.4 ? Blocks.STONE_BRICKS : (x + z) % 3 == 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.CUT_SANDSTONE);
                // Corbelled underside where the terrace overhangs the rock.
                for (int y = -1; y >= -5; y--) {
                    if (d <= 9.4 + y * .9 && b.oy + y > b.ground(x, z)) {
                        b.set(x, y, z, Blocks.STONE_BRICKS);
                    }
                }
                if (d > 8.4) {
                    b.set(x, 1, z, Blocks.STONE_BRICK_WALL);
                }
            }
        }
        // Church with its dome.
        b.walls(-3, 1, -7, 3, 5, 0, Blocks.BRICKS);
        b.corners(-3, 1, -7, 3, 5, 0, Blocks.CHISELED_SANDSTONE);
        b.box(-2, 0, -6, 2, 0, -1, Blocks.POLISHED_GRANITE);
        b.box(-3, 6, -7, 3, 6, 0, Blocks.BRICK_SLAB);
        for (int x = -3; x <= 3; x++) {
            for (int z = -7; z <= 0; z++) {
                for (int y = 6; y <= 10; y++) {
                    double s = Math.sqrt(x * x + (z + 3.5) * (z + 3.5) + (y - 6) * (y - 6) * 1.1);
                    if (s < 3.4) {
                        b.set(x, y, z, s > 2.4 ? Blocks.CUT_COPPER.waxed().unaffected() : Blocks.AIR);
                    }
                }
            }
        }
        b.set(0, 10, -3, Blocks.GOLD_BLOCK);
        b.set(0, 11, -3, Blocks.LIGHTNING_ROD.weathering().unaffected());
        for (int z : new int[] {-5, -2}) {
            for (int x : new int[] {-3, 3}) {
                for (int y = 2; y <= 4; y++) {
                    b.set(x, y, z, Blocks.STAINED_GLASS_PANE.orange());
                }
            }
        }
        b.door(0, 1, 0, Building.S, Blocks.DARK_OAK_DOOR);
        b.box(-1, 1, -6, 1, 1, -6, Blocks.GOLD_BLOCK);
        for (int x = -1; x <= 1; x++) {
            b.set(x, 2, -6, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        }
        for (int z = -5; z <= -1; z++) {
            b.set(0, 1, z, Blocks.CARPET.red());
        }
        b.lamp(0, 8, -3);
        // Cells along the edge, and the refectory.
        b.box(-8, 0, -3, -5, 0, 4, Blocks.SPRUCE_PLANKS);
        b.walls(-8, 1, -3, -5, 3, 4, Blocks.STRIPPED_OAK_WOOD);
        b.corners(-8, 1, -3, -5, 3, 4, Blocks.STONE_BRICKS);
        b.box(-9, 4, -4, -4, 4, 5, Blocks.BRICK_SLAB);
        b.walls(-8, 1, 0, -5, 3, 1, Blocks.STRIPPED_OAK_WOOD);
        b.door(-5, 1, -2, Building.E, Blocks.OAK_DOOR);
        b.door(-5, 1, 3, Building.E, Blocks.OAK_DOOR);
        b.bed(-7, 1, -1, Building.N, Blocks.BED.brown());
        b.chest(-7, 1, 3, Building.E, "monastery");
        b.set(-7, 1, 2, Blocks.LECTERN);
        b.set(-8, 2, -1, Blocks.GLASS_PANE);
        b.set(-8, 2, 3, Blocks.GLASS_PANE);
        // Garden, bell and well.
        b.box(5, 1, -4, 7, 1, 0, Blocks.ROOTED_DIRT);
        for (int z = -4; z <= 0; z++) {
            b.set(5, 2, z, z % 2 == 0 ? Blocks.ALLIUM : Blocks.AZURE_BLUET);
            b.set(7, 2, z, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
        }
        b.set(4, 1, 3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        for (int x : new int[] {-2, 0}) {
            for (int y = 1; y <= 3; y++) {
                b.set(x, y, 4, Blocks.STONE_BRICK_WALL);
            }
        }
        b.box(-2, 4, 4, 0, 4, 4, Blocks.STONE_BRICKS);
        b.set(-1, 3, 4, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
        // Winch tower over the void and the ladder below it.
        b.clear(-1, 1, 8, 1, 1, 9);
        b.box(-1, 0, 8, 1, 0, 10, Blocks.SPRUCE_PLANKS);
        for (int x : new int[] {-2, 2}) {
            for (int y = 1; y <= 4; y++) {
                b.set(x, y, 9, Blocks.SPRUCE_LOG);
            }
        }
        b.box(-2, 5, 8, 2, 5, 10, Blocks.SPRUCE_SLAB);
        b.log(0, 4, 9, Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X);
        b.set(0, 0, 10, Blocks.AIR);
        int foot = b.ground(0, 10) - b.oy;
        for (int y = -1; y > foot; y--) {
            b.set(0, y, 9, Blocks.STONE_BRICKS);
            b.facing(0, y, 10, Blocks.LADDER, Building.S);
            if (y % 14 == 0 && y - foot > 6) {
                b.slab(-1, y, 10, Blocks.SPRUCE_SLAB, true);
                b.slab(1, y, 10, Blocks.SPRUCE_SLAB, true);
                b.set(1, y + 1, 10, Blocks.LANTERN);
            }
        }
        b.facing(0, 0, 10, Blocks.LADDER, Building.S);
        b.sign(1, 2, 1, Building.S, DyeColor.YELLOW, "Monastery", name, Landmarks.altitude(b.oy), "Silence");
        b.post(2, foot + 1, 11, 0, DyeColor.YELLOW, "Monastery", name, "Ladder", "↑");
    }

    /** Hotel built of salt blocks on the white plain. */
    static void saltHotel(Building b, String name) {
        b.plot(-9, -6, 9, 8, 3, 10, Blocks.CALCITE);
        b.box(-9, 0, -6, 9, 0, 5, Blocks.SMOOTH_QUARTZ);
        b.walls(-9, 1, -6, 9, 4, 5, Blocks.QUARTZ_BRICKS);
        b.corners(-9, 1, -6, 9, 5, 5, Blocks.QUARTZ_PILLAR);
        b.clear(-8, 1, -5, 8, 4, 4);
        b.box(-9, 5, -6, 9, 5, 5, Blocks.CALCITE);
        b.walls(-9, 6, -6, 9, 6, 5, Blocks.DIORITE_WALL);
        // Two wings of rooms around a lounge.
        for (int s : new int[] {-1, 1}) {
            b.box(4 * s, 1, -5, 4 * s, 4, 4, Blocks.CALCITE);
            b.box(Math.min(5 * s, 8 * s), 1, -1, Math.max(5 * s, 8 * s), 4, -1, Blocks.CALCITE);
            b.door(4 * s, 1, -3, s > 0 ? Building.W : Building.E, Blocks.BIRCH_DOOR);
            b.door(4 * s, 1, 2, s > 0 ? Building.W : Building.E, Blocks.BIRCH_DOOR);
            b.bed(7 * s, 1, -4, s > 0 ? Building.E : Building.W, Blocks.BED.lightBlue());
            b.bed(7 * s, 1, 1, s > 0 ? Building.E : Building.W, Blocks.BED.magenta());
            for (int z : new int[] {-3, 2}) {
                b.set(9 * s, 2, z, Blocks.GLASS_PANE);
            }
            b.lamp(6 * s, 4, -3);
            b.lamp(6 * s, 4, 2);
            b.chest(5 * s, 1, 4, Building.N, s > 0 ? "hotel" : "bivouac");
        }
        b.doors(0, 1, 5, Blocks.BIRCH_DOOR);
        for (int x : new int[] {-2, 3}) {
            for (int y = 2; y <= 3; y++) {
                b.set(x, y, 5, Blocks.GLASS_PANE);
            }
        }
        b.box(-2, 1, -4, 2, 1, -4, Blocks.SMOOTH_QUARTZ);
        b.set(0, 2, -4, Blocks.BELL);
        b.set(-3, 1, -5, Blocks.BOOKSHELF);
        b.set(-3, 2, -5, Blocks.BOOKSHELF);
        for (int x : new int[] {-2, 2}) {
            b.table(x, 1, 0);
            b.stairs(x, 1, 1, Blocks.QUARTZ_STAIRS, Building.S);
            b.stairs(x, 1, -1, Blocks.QUARTZ_STAIRS, Building.N);
        }
        b.box(-1, 1, 2, 1, 1, 3, Blocks.CARPET.lightBlue());
        b.lamp(0, 4, 0);
        // Hand, flags and a cone of raked salt.
        for (int k = 0; k < 4; k++) {
            int x = -12 + k * 8;
            for (int d = 0; d < 3; d++) {
                for (int dx = -2 + d; dx <= 2 - d; dx++) {
                    for (int dz = -2 + d; dz <= 2 - d; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= 2 - d + (d == 0 ? 1 : 0)) {
                            b.set(x + dx, 1 + d, 12 + dz, Blocks.CALCITE);
                        }
                    }
                }
            }
        }
        for (int k = 0; k < 7; k++) {
            for (int h = 1; h <= 4; h++) {
                b.set(-9 + k * 3, h, 16, Blocks.BIRCH_FENCE);
            }
            b.set(-9 + k * 3, 5, 16, Sites.BRIGHT[k % 6]);
        }
        b.sign(-1, 2, 6, Building.S, DyeColor.LIGHT_BLUE, "Salt hotel", name, Landmarks.altitude(b.oy), "");
    }

    /** White stupa on a high pass with strings of prayer flags, and a tea house. */
    static void stupa(Building b, String name) {
        b.plot(-6, -6, 6, 6, 5, 14, Blocks.STONE);
        b.box(-4, 0, -4, 4, 0, 4, Blocks.STONE_BRICKS);
        b.box(-4, 1, -4, 4, 1, 4, Blocks.CONCRETE.white());
        b.box(-3, 2, -3, 3, 2, 3, Blocks.CONCRETE.white());
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 3; y <= 6; y++) {
                    if (Math.sqrt(x * x + z * z + (y - 3) * (y - 3) * .8) < 3.2) {
                        b.set(x, y, z, Blocks.CONCRETE.white());
                    }
                }
            }
        }
        b.box(-1, 6, -1, 1, 7, 1, Blocks.GOLD_BLOCK);
        for (int y = 8; y <= 11; y++) {
            b.set(0, y, 0, y < 11 ? Blocks.CUT_COPPER.weathering().unaffected() : Blocks.GOLD_BLOCK);
        }
        b.set(0, 12, 0, Blocks.LIGHTNING_ROD.weathering().unaffected());
        for (int x = -3; x <= 3; x += 2) {
            b.set(x, 2, 4, Blocks.BELL);
            b.set(x, 2, -4, Blocks.BELL);
        }
        // Strings of flags down to four poles.
        int[][] far = {{11, 11}, {-11, 11}, {11, -11}, {-11, -11}};
        for (int[] p : far) {
            for (int h = 1; h <= 4; h++) {
                b.onGround(p[0], h, p[1], Blocks.SPRUCE_FENCE);
            }
            int low = b.ground(p[0], p[1]) - b.oy + 4;
            for (int k = 1; k < 11; k++) {
                double t = k / 11.0;
                int y = (int) Math.round(10 + (low - 10) * t - 3 * Math.sin(Math.PI * t));
                b.set(p[0] * k / 11, y, p[1] * k / 11, FLAGS[k % 5]);
            }
        }
        for (int k = 0; k < 12; k++) {
            int x = -8 + k % 4, z = 7 + k / 4 * 2;
            b.onGround(x, 1, z, k % 3 == 0 ? Blocks.COBBLESTONE_WALL : Blocks.COBBLESTONE_SLAB);
        }
        b.chest(0, 1, 5, Building.S, "monastery");
        b.post(3, 1, 6, 0, DyeColor.WHITE, "Pass", name, Landmarks.altitude(b.oy), "");
    }

    /** Walkway from one canopy platform to the next, high in the cloud forest. */
    static void canopy(Building b, String name) {
        int[][] at = {{0, 0}, {0, 17}, {15, 17}};
        int top = b.oy;
        for (int[] p : at) {
            top = Math.max(top, b.ground(p[0], p[1]));
        }
        int y = top - b.oy + 11;
        for (int k = 0; k < 3; k++) {
            int px = at[k][0], pz = at[k][1], g = b.ground(px, pz) - b.oy;
            b.box(px, g + 1, pz, px, y + 4, pz, Blocks.JUNGLE_LOG);
            b.clear(px - 2, y + 1, pz - 2, px + 2, y + 3, pz + 2);
            b.box(px, y + 1, pz, px, y + 3, pz, Blocks.JUNGLE_LOG);
            b.box(px - 2, y, pz - 2, px + 2, y, pz + 2, Blocks.JUNGLE_PLANKS);
            b.walls(px - 2, y + 1, pz - 2, px + 2, y + 1, pz + 2, Blocks.JUNGLE_FENCE);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) < 6) {
                        b.set(px + dx, y + 4, pz + dz, Blocks.JUNGLE_SLAB);
                    }
                }
            }
            b.lamp(px + 1, y + 3, pz + 1);
            if (k != 1) {
                for (int h = g + 1; h <= y + 1; h++) {
                    if (h <= y) {
                        b.set(px, h, pz, Blocks.JUNGLE_LOG);
                    }
                    b.facing(px + 1, h, pz, Blocks.LADDER, Building.E);
                }
            }
        }
        // Plank bridges hung from chains.
        for (int k = 3; k <= 14; k++) {
            int d = k > 5 && k < 12 ? 1 : 0;
            for (int x = -1; x <= 1; x++) {
                b.slab(x, y - d, k, Blocks.JUNGLE_SLAB, true);
                if (x != 0) {
                    b.set(x, y - d + 1, k, Blocks.JUNGLE_FENCE);
                }
                b.set(x, y - d + 2, k, Blocks.AIR);
            }
            b.set(0, y - d + 1, k, Blocks.AIR);
        }
        for (int k = 3; k <= 12; k++) {
            int d = k > 5 && k < 10 ? 1 : 0;
            for (int z = 16; z <= 18; z++) {
                b.slab(k, y - d, z, Blocks.JUNGLE_SLAB, true);
                if (z != 17) {
                    b.set(k, y - d + 1, z, Blocks.JUNGLE_FENCE);
                }
                b.set(k, y - d + 2, z, Blocks.AIR);
            }
            b.set(k, y - d + 1, 17, Blocks.AIR);
        }
        b.set(0, y + 1, 2, Blocks.AIR);
        b.set(0, y + 1, 15, Blocks.AIR);
        b.set(2, y + 1, 17, Blocks.AIR);
        b.set(13, y + 1, 17, Blocks.AIR);
        b.chest(-1, y + 1, 18, Building.S, "chalet");
        b.set(1, y + 1, 18, Blocks.BARREL);
        b.set(-1, y + 1, 16, Blocks.CRAFTING_TABLE);
        b.post(2, b.ground(2, -2) - b.oy + 1, -2, 8, DyeColor.GREEN, "Canopy walk", name, "", "↑");
    }

    /** Expedition camp: a dozen tents, a mess dome and a line of flags. */
    static void expedition(Building b, String name) {
        Block[] c = {Blocks.WOOL.yellow(), Blocks.WOOL.orange(), Blocks.WOOL.red(), Blocks.WOOL.lime()};
        for (int k = 0; k < 6; k++) {
            int x = -10 + (k % 3) * 10, z = k < 3 ? -9 : 9, g = b.ground(x, z) - b.oy;
            Block w = c[(k + Math.abs(b.ox)) % 4];
            for (int dz = -2; dz <= 2; dz++) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int y = 1; y <= 3; y++) {
                        b.set(x + dx, g + y, z + dz, Blocks.AIR);
                    }
                }
                for (int dx = -2; dx <= 2; dx++) {
                    b.set(x + dx, g, z + dz, Blocks.SNOW_BLOCK);
                }
                b.set(x - 2, g + 1, z + dz, w);
                b.set(x + 2, g + 1, z + dz, w);
                b.set(x - 1, g + 2, z + dz, w);
                b.set(x + 1, g + 2, z + dz, w);
                b.set(x, g + 3, z + dz, w);
            }
            int back = z < 0 ? -2 : 2;
            for (int dx = -1; dx <= 1; dx++) {
                b.set(x + dx, g + 1, z + back, w);
            }
            b.set(x, g + 2, z + back, w);
            b.bed(x - 1, g + 1, z, z < 0 ? Building.N : Building.S, Blocks.BED.gray());
            if (k % 2 == 0) {
                b.set(x + 1, g + 1, z, Blocks.LANTERN);
            } else {
                b.chest(x + 1, g + 1, z, z < 0 ? Building.S : Building.N, "bivouac");
            }
        }
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = 0; y <= 4; y++) {
                    double s = Math.sqrt(x * x + z * z + y * y * 1.1);
                    if (s > 4.4) {
                        continue;
                    }
                    b.set(x, y, z, y == 0 ? Blocks.SPRUCE_PLANKS
                        : s > 3.4 ? (Math.abs(x) == Math.abs(z) ? Blocks.WOOL.white() : Blocks.WOOL.orange()) : Blocks.AIR);
                }
            }
        }
        for (int z = 3; z <= 4; z++) {
            b.set(0, 1, z, Blocks.AIR);
            b.set(0, 2, z, Blocks.AIR);
        }
        b.table(-1, 1, 0);
        b.table(1, 1, 0);
        b.facing(-2, 1, -2, Blocks.SMOKER, Building.S);
        b.chest(2, 1, -2, Building.S, "camp");
        b.set(0, 1, -3, Blocks.CARTOGRAPHY_TABLE);
        b.lamp(0, 3, 0);
        for (int k = 0; k < 9; k++) {
            for (int h = 1; h <= 3; h++) {
                b.onGround(-12 + k * 3, h, 0 + (k % 2), k == 4 ? Blocks.AIR : h < 3 ? Blocks.SPRUCE_FENCE : FLAGS[k % 5]);
            }
        }
        b.post(2, b.ground(2, 6) - b.oy + 1, 6, 0, DyeColor.ORANGE, "Base camp", name, Landmarks.altitude(b.oy), "");
    }
}
