package fr.mountain;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

/** Buildings that only exist in this world: one or two for each of its more unusual landscapes. */
final class Sites {
    private Sites() {
    }

    static final Block[] BRIGHT = {Blocks.CONCRETE.red(), Blocks.CONCRETE.yellow(), Blocks.CONCRETE.lightBlue(), Blocks.CONCRETE.lime(),
        Blocks.CONCRETE.orange(), Blocks.CONCRETE.pink()};

    /** Wine grower's house: press, vaulted cellar and a pergola. */
    static void winery(Building b, String name) {
        b.plot(-8, -6, 8, 10, 5, 14, Blocks.STONE_BRICKS);
        b.box(-7, 0, -5, 7, 0, 4, Blocks.TERRACOTTA);
        b.walls(-7, 1, -5, 7, 5, 4, Blocks.CUT_SANDSTONE);
        b.corners(-7, 1, -5, 7, 5, 4, Blocks.STONE_BRICKS);
        b.box(0, 1, -5, 0, 5, 4, Blocks.CUT_SANDSTONE);
        b.clear(-6, 1, -4, -1, 5, 3);
        b.clear(1, 1, -4, 6, 5, 3);
        b.roof(-7, 7, -5, 4, 6, Blocks.BRICK_STAIRS, Blocks.BRICK_SLAB, Blocks.CUT_SANDSTONE);
        for (int x : new int[] {-5, -2, 2, 5}) {
            b.set(x, 2, 4, Blocks.GLASS_PANE);
            b.set(x, 2, -5, Blocks.GLASS_PANE);
            b.shutter(x - 1, 2, 5, Building.S, Blocks.WARPED_TRAPDOOR);
            b.shutter(x + 1, 2, 5, Building.S, Blocks.WARPED_TRAPDOOR);
        }
        b.door(-4, 1, 4, Building.S, Blocks.OAK_DOOR);
        b.doors(3, 1, 4, Blocks.OAK_DOOR);
        b.door(0, 1, 0, Building.E, Blocks.OAK_DOOR);
        // Press room.
        for (int x = 2; x <= 5; x++) {
            for (int y = 1; y <= 2; y++) {
                b.set(x, y, -4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.SOUTH));
            }
        }
        b.box(2, 1, -1, 4, 1, 1, Blocks.STRIPPED_OAK_WOOD);
        b.set(3, 1, 0, Blocks.WOOL.red());
        for (int y = 2; y <= 4; y++) {
            b.set(3, y, 0, y == 2 ? Blocks.OAK_PRESSURE_PLATE : Blocks.IRON_CHAIN);
        }
        b.set(3, 5, 0, Blocks.STRIPPED_OAK_WOOD);
        b.set(6, 1, 2, Blocks.COMPOSTER);
        b.lamp(5, 5, 1);
        // Living room.
        b.hearth(-5, -4, Building.S, 12);
        b.table(-3, 1, 1);
        b.stairs(-3, 1, 2, Blocks.OAK_STAIRS, Building.S);
        b.stairs(-3, 1, 0, Blocks.OAK_STAIRS, Building.N);
        b.bed(-1, 1, -3, Building.N, Blocks.BED.purple());
        b.chest(-6, 1, 3, Building.E, "winery");
        b.set(-6, 1, 1, Blocks.BOOKSHELF);
        b.lamp(-3, 5, 0);
        // Cellar under the press.
        b.walls(0, -5, -5, 7, -1, 4, Blocks.STONE_BRICKS);
        b.box(0, -5, -5, 7, -5, 4, Blocks.PACKED_MUD);
        b.clear(1, -4, -4, 6, -1, 3);
        for (int z = -3; z <= 2; z++) {
            for (int y = -4; y <= -3; y++) {
                b.set(6, y, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.WEST));
                if (z < 1) {
                    b.set(1, y, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.EAST));
                }
            }
        }
        for (int y = -4; y <= 0; y++) {
            b.facing(1, y, 3, Blocks.LADDER, Building.E);
        }
        b.lamp(3, -1, -1);
        b.chest(3, -4, -4, Building.S, "winery");
        // Pergola with hanging vines.
        for (int x : new int[] {-7, -2, 2, 7}) {
            for (int y = 1; y <= 3; y++) {
                b.set(x, y, 9, Blocks.OAK_FENCE);
            }
        }
        for (int x = -7; x <= 7; x++) {
            for (int z = 5; z <= 9; z += 2) {
                b.log(x, 4, z, Blocks.STRIPPED_OAK_LOG, Direction.Axis.X);
            }
        }
        for (int x = -7; x <= 7; x++) {
            for (int z = 5; z <= 9; z++) {
                if (b.hash(x, z) > -.1) {
                    b.set(x, 5, z, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                }
            }
        }
        for (int x : new int[] {-5, 5}) {
            b.table(x, 1, 7);
            b.stairs(x - 1, 1, 7, Blocks.OAK_STAIRS, Building.W);
            b.stairs(x + 1, 1, 7, Blocks.OAK_STAIRS, Building.E);
        }
        b.sign(0, 2, 5, Building.S, DyeColor.PURPLE, "Winery", name, "Tasting and", "sales");
    }

    /** Two-storey drying house: a slow fire below, chestnuts on the slatted floor above. */
    static void chestnuts(Building b, String name) {
        b.plot(-4, -4, 4, 6, 5, 12, Blocks.COBBLESTONE);
        b.box(-4, 0, -4, 4, 0, 4, Blocks.COBBLESTONE);
        b.walls(-4, 1, -4, 4, 6, 4, Blocks.COBBLESTONE);
        b.corners(-4, 1, -4, 4, 6, 4, Blocks.STONE_BRICKS);
        b.clear(-3, 1, -3, 3, 6, 3);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                b.set(x, 4, z, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));
                if ((x + z) % 2 == 0 && z < 2) {
                    b.set(x, 5, z, Blocks.CARPET.brown());
                }
            }
        }
        b.set(0, 1, 0, Blocks.CAMPFIRE);
        b.box(-1, 1, -3, 1, 1, -3, Blocks.OAK_LOG);
        b.front(-4, 4, -4, 4, 7, 1, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.COBBLESTONE);
        b.door(2, 1, 4, Building.S, Blocks.OAK_DOOR);
        b.door(0, 5, -4, Building.N, Blocks.OAK_DOOR);
        for (int y = 1; y <= 4; y++) {
            b.facing(-3, y, 3, Blocks.LADDER, Building.N);
        }
        b.set(-3, 5, 3, Blocks.AIR);
        b.chest(3, 1, -3, Building.S, "chalet");
        b.set(-3, 1, -3, Blocks.BARREL);
        b.set(-3, 1, 0, Blocks.CRAFTING_TABLE);
        b.bed(3, 1, 1, Building.N, Blocks.BED.brown());
        b.set(3, 3, -2, Blocks.LANTERN);
        for (int k = -1; k <= 1; k++) {
            b.onGround(k, 1, -5, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        }
        b.animal(EntityTypes.PIG, -6, 1, 2);
        b.animal(EntityTypes.PIG, 6, 1, 3);
        b.sign(0, 2, 5, Building.S, DyeColor.BROWN, "Chestnut house", name, "", "");
    }

    /** Log sauna beside a plunge hole cut in the ice. */
    static void sauna(Building b, String name) {
        b.plot(-4, -4, 9, 6, 4, 9, Blocks.SNOW_BLOCK);
        b.box(-3, 0, -3, 3, 0, 3, Blocks.SPRUCE_PLANKS);
        b.walls(-3, 1, -3, 3, 3, 3, Blocks.STRIPPED_SPRUCE_LOG);
        b.corners(-3, 1, -3, 3, 3, 3, Blocks.SPRUCE_LOG);
        b.clear(-2, 1, -2, 2, 3, 2);
        b.front(-3, 3, -3, 3, 4, 2, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.STRIPPED_SPRUCE_LOG);
        b.door(0, 1, 3, Building.S, Blocks.SPRUCE_DOOR);
        b.set(3, 2, 0, Blocks.GLASS_PANE);
        for (int x = -2; x <= 2; x++) {
            b.stairs(x, 1, -1, Blocks.SPRUCE_STAIRS, Building.N);
            b.set(x, 1, -2, Blocks.SPRUCE_PLANKS);
            b.stairs(x, 2, -2, Blocks.SPRUCE_STAIRS, Building.N);
        }
        b.set(2, 1, 1, Blocks.CAMPFIRE);
        b.set(2, 0, 1, Blocks.HAY_BLOCK);
        b.set(-2, 1, 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.chest(-2, 1, 2, Building.E, "chalet");
        b.lamp(0, 4, 0);
        for (int x = 4; x <= 9; x++) {
            for (int z = -3; z <= 3; z++) {
                double d = Math.hypot(x - 6.5, z);
                if (d > 3.3) {
                    continue;
                }
                b.set(x, -3, z, Blocks.PACKED_ICE);
                for (int y = -2; y <= 0; y++) {
                    b.set(x, y, z, d < 1.9 ? Blocks.WATER : Blocks.PACKED_ICE);
                }
            }
        }
        b.facing(8, 0, 0, Blocks.LADDER, Building.W);
        for (int x : new int[] {-3, 3}) {
            b.set(x, 1, 5, Blocks.SPRUCE_FENCE);
            b.set(x, 2, 5, Blocks.LANTERN);
        }
        b.sign(1, 2, 4, Building.S, DyeColor.LIGHT_BLUE, "Sauna", name, "90 °C", "then ice");
    }

    /** Old crystal mine: a timbered gallery into the slope that ends in a geode. */
    static void mine(Building b, String name) {
        b.plot(-4, 0, 5, 8, 5, 8, Blocks.GRAVEL);
        for (int z = 2; z >= -26; z--) {
            boolean frame = Math.floorMod(z, 4) == 0;
            for (int x = -2; x <= 2; x++) {
                for (int y = 0; y <= 4; y++) {
                    boolean in = Math.abs(x) < 2 && y > 0 && y < 4;
                    if (in) {
                        b.set(x, y, z, frame && y == 3 ? Blocks.DARK_OAK_PLANKS : Blocks.AIR);
                    } else if (z <= 0) {
                        b.set(x, y, z, y == 0 ? Blocks.GRAVEL : b.hash(x * 7 + y, z) > .55 ? Blocks.COBBLED_DEEPSLATE : Blocks.STONE);
                    }
                }
            }
            if (frame) {
                for (int x : new int[] {-1, 1}) {
                    for (int y = 1; y <= 2; y++) {
                        b.set(x, y, z, Blocks.DARK_OAK_FENCE);
                    }
                }
            }
            b.set(0, 1, z, Blocks.RAIL.defaultBlockState());
            if (Math.floorMod(z, 8) == 2) {
                b.lamp(0, 3, z);
            }
            if (b.hash(z, 9) > .5 && !frame && z < -3) {
                b.set(2, 2, z, Blocks.IRON_ORE);
            }
        }
        for (int x = -6; x <= 6; x++) {
            for (int y = -4; y <= 7; y++) {
                for (int z = -37; z <= -25; z++) {
                    double s = Math.sqrt(x * x + (y - 1.5) * (y - 1.5) * 1.2 + (z + 31) * (z + 31));
                    if (s > 6.2) {
                        continue;
                    }
                    if (s > 5.2) {
                        b.set(x, y, z, Blocks.CALCITE);
                    } else if (s > 4.2) {
                        b.set(x, y, z, Blocks.AMETHYST_BLOCK);
                    } else {
                        b.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
        for (int z = -27; z <= -25; z++) {
            for (int x = -1; x <= 1; x++) {
                for (int y = 1; y <= 2; y++) {
                    b.set(x, y, z, Blocks.AIR);
                }
            }
        }
        for (int k = 0; k < 9; k++) {
            int x = (int) (b.hash(k, 11) * 3), z = -31 + (int) (b.hash(k, 12) * 3);
            b.set(x, -2, z, Blocks.AMETHYST_BLOCK);
            b.set(x, -1, z, k % 2 == 0 ? Blocks.AMETHYST_CLUSTER : Blocks.LARGE_AMETHYST_BUD);
        }
        b.box(-1, 0, -28, 1, 0, -26, Blocks.DARK_OAK_PLANKS);
        for (int y = -2; y <= 0; y++) {
            b.facing(1, y, -29, Blocks.LADDER, Building.N);
        }
        b.chest(-1, 1, -26, Building.E, "mine");
        b.box(3, 1, 3, 5, 1, 5, Blocks.COBBLESTONE);
        b.set(4, 1, 4, Blocks.BARREL);
        b.set(3, 2, 3, Blocks.LANTERN);
        b.set(-3, 1, 4, Blocks.CAULDRON);
        b.set(-3, 1, 5, Blocks.STONECUTTER);
        b.sign(2, 2, 3, Building.S, DyeColor.PURPLE, "Crystal mine", name, "", "");
    }

    /** Dry-stone hut among beehives and rosemary. */
    static void borie(Building b, String name) {
        b.plot(-4, -4, 4, 5, 5, 9, Blocks.SANDSTONE);
        for (int y = 0; y <= 7; y++) {
            double r = 4.6 - Math.pow(Math.max(0, y - 1), 1.35) * .32;
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = Math.max(Math.abs(x), Math.abs(z)) * .5 + Math.hypot(x, z) * .5;
                    if (d > r) {
                        continue;
                    }
                    b.set(x, y, z,
                        y == 0 || d > r - 1.3 || y == 7 ? (b.hash(x * 5 + y, z) > 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.CUT_SANDSTONE)
                            : Blocks.AIR);
                }
            }
        }
        for (int z = 3; z <= 5; z++) {
            for (int y = 1; y <= 2; y++) {
                b.set(0, y, z, Blocks.AIR);
            }
        }
        b.bed(-2, 1, 0, Building.N, Blocks.BED.yellow());
        b.chest(2, 1, -1, Building.W, "chalet");
        b.set(2, 1, 1, Blocks.CRAFTING_TABLE);
        b.set(0, 1, -2, Blocks.LANTERN);
        for (int k = 0; k < 6; k++) {
            int x = -9 + (k % 3) * 2, z = -3 + (k / 3) * 4;
            b.onGround(x, 1, z, Blocks.OAK_FENCE);
            b.onGround(x, 2, z, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5 - k % 2));
            b.onGround(x + 1, 1, z + 1, k % 2 == 0 ? Blocks.BLUE_ORCHID : Blocks.OXEYE_DAISY);
        }
        b.animal(EntityTypes.BEE, -7, 3, 0);
        b.animal(EntityTypes.BEE, -8, 3, 1);
        b.animal(EntityTypes.BEE, -6, 4, -1);
        b.sign(1, 2, 6, Building.S, DyeColor.YELLOW, "Bee-keeper", name, "Honey", "");
    }

    /** Hill fortress: curtain walls, four towers, a keep, a yard and a dungeon. */
    static void castle(Building b, String name) {
        b.plot(-15, -15, 15, 16, 8, 26, Blocks.STONE_BRICKS);
        b.box(-14, 0, -14, 14, 0, 14, Blocks.COBBLESTONE);
        for (int s : new int[] {-14, 14}) {
            b.box(s, 1, -14, s, 7, 14, Blocks.STONE_BRICKS);
            b.box(-14, 1, s, 14, 7, s, Blocks.STONE_BRICKS);
        }
        b.walls(-13, 6, -13, 13, 6, 13, Blocks.SPRUCE_PLANKS);
        b.walls(-12, 6, -12, 12, 6, 12, Blocks.SPRUCE_SLAB);
        for (int k = -14; k <= 14; k += 2) {
            b.set(k, 8, -14, Blocks.STONE_BRICKS);
            b.set(k, 8, 14, Blocks.STONE_BRICKS);
            b.set(-14, 8, k, Blocks.STONE_BRICKS);
            b.set(14, 8, k, Blocks.STONE_BRICKS);
        }
        for (int tx : new int[] {-13, 13}) {
            for (int tz : new int[] {-13, 13}) {
                for (int y = 0; y <= 14; y++) {
                    for (int x = -3; x <= 3; x++) {
                        for (int z = -3; z <= 3; z++) {
                            double d = Math.hypot(x, z);
                            if (d > 3.4) {
                                continue;
                            }
                            boolean shell = d > 2.3;
                            if (y > 10) {
                                double r = 3.6 - (y - 11);
                                if (d <= r) {
                                    b.set(tx + x, y, tz + z, Blocks.DARK_OAK_PLANKS);
                                }
                                continue;
                            }
                            b.set(tx + x, y, tz + z,
                                shell ? (b.hash(x * 11 + y, z + tx) > .5 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS)
                                    : y == 0 || y == 6 || y == 10 ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                        }
                    }
                }
            }
        }
        for (int tx : new int[] {-13, 13}) {
            for (int tz : new int[] {-13, 13}) {
                int ix = tx < 0 ? 1 : -1, iz = tz < 0 ? 1 : -1;
                for (int y = 1; y <= 2; y++) {
                    b.set(tx + 2 * ix, y, tz + 2 * iz, Blocks.AIR);
                    b.set(tx + 3 * ix, y, tz + iz, Blocks.AIR);
                    b.set(tx + 3 * ix, y + 6, tz, Blocks.AIR);
                    b.set(tx, y + 6, tz + 3 * iz, Blocks.AIR);
                }
                for (int y = 1; y <= 6; y++) {
                    b.facing(tx - 2 * ix, y, tz, Blocks.LADDER, ix > 0 ? Building.E : Building.W);
                }
                b.set(tx, 7, tz, Blocks.LANTERN);
            }
        }
        // Gate with its portcullis.
        b.box(-4, 1, 13, 4, 10, 15, Blocks.STONE_BRICKS);
        b.clear(-1, 1, 13, 1, 3, 15);
        b.set(0, 4, 14, Blocks.AIR);
        for (int x = -1; x <= 1; x++) {
            b.set(x, 4, 14, Blocks.IRON_BARS);
        }
        for (int x = -4; x <= 4; x += 2) {
            b.set(x, 11, 15, Blocks.STONE_BRICKS);
        }
        for (int x : new int[] {-3, 3}) {
            b.set(x, 5, 16, Blocks.WOOL.red());
            b.set(x, 6, 16, Blocks.WOOL.yellow());
            b.set(x, 7, 16, Blocks.WOOL.red());
        }
        // Keep.
        b.walls(-6, 1, -12, 6, 16, -3, Blocks.STONE_BRICKS);
        b.corners(-6, 1, -12, 6, 17, -3, Blocks.POLISHED_ANDESITE);
        b.clear(-5, 1, -11, 5, 16, -4);
        for (int f : new int[] {5, 10, 16}) {
            b.box(-5, f, -11, 5, f, -4, Blocks.SPRUCE_PLANKS);
        }
        for (int k = -6; k <= 6; k += 2) {
            b.set(k, 18, -12, Blocks.STONE_BRICKS);
            b.set(k, 18, -3, Blocks.STONE_BRICKS);
        }
        b.walls(-6, 17, -12, 6, 17, -3, Blocks.STONE_BRICKS);
        for (int k = -11; k <= -4; k += 2) {
            b.set(-6, 18, k, Blocks.STONE_BRICKS);
            b.set(6, 18, k, Blocks.STONE_BRICKS);
        }
        for (int f : new int[] {2, 7, 12}) {
            for (int x : new int[] {-3, 3}) {
                for (int y = f; y <= f + 1; y++) {
                    b.set(x, y, -3, Blocks.GLASS_PANE);
                    b.set(x, y, -12, Blocks.GLASS_PANE);
                }
            }
        }
        for (int y = 1; y <= 16; y++) {
            b.facing(5, y, -11, Blocks.LADDER, Building.S);
        }
        b.doors(0, 1, -3, Blocks.DARK_OAK_DOOR);
        b.hearth(-4, -11, Building.S, 19);
        for (int x = -2; x <= 2; x++) {
            b.table(x, 1, -7);
            b.stairs(x, 1, -6, Blocks.SPRUCE_STAIRS, Building.S);
            b.stairs(x, 1, -8, Blocks.SPRUCE_STAIRS, Building.N);
        }
        b.lamp(0, 4, -7);
        b.lamp(0, 9, -7);
        b.lamp(0, 15, -7);
        b.bed(-4, 6, -10, Building.N, Blocks.BED.red());
        b.bed(-2, 6, -10, Building.N, Blocks.BED.red());
        b.bed(0, 6, -10, Building.N, Blocks.BED.red());
        b.chest(4, 6, -5, Building.N, "castle");
        b.box(-4, 6, -6, 1, 6, -6, Blocks.CARPET.red());
        for (int x = -5; x <= 3; x++) {
            for (int y = 11; y <= 13; y++) {
                b.set(x, y, -11, Blocks.BOOKSHELF);
            }
        }
        b.set(0, 11, -7, Blocks.ENCHANTING_TABLE);
        b.set(-3, 11, -5, Blocks.LECTERN);
        // Dungeon.
        b.walls(-6, -6, -12, 6, -1, -3, Blocks.DEEPSLATE_BRICKS);
        b.box(-6, -6, -12, 6, -6, -3, Blocks.DEEPSLATE_BRICKS);
        b.clear(-5, -5, -11, 5, -1, -4);
        for (int y = -5; y <= 0; y++) {
            b.facing(5, y, -11, Blocks.LADDER, Building.S);
        }
        for (int x = -5; x <= 3; x++) {
            for (int y = -5; y <= -3; y++) {
                b.set(x, y, -7, x % 4 == -1 ? Blocks.AIR : Blocks.IRON_BARS);
            }
        }
        for (int x : new int[] {-3, 1}) {
            b.box(x, -5, -11, x, -3, -8, Blocks.DEEPSLATE_BRICKS);
        }
        b.chest(-4, -5, -11, Building.S, "castle");
        b.set(-1, -5, -10, Blocks.BONE_BLOCK);
        b.set(3, -5, -10, Blocks.COBWEB);
        b.lamp(0, -1, -5);
        b.lamp(-4, -1, -9);
        // Yard: well, stable, smithy.
        b.walls(-8, 1, 3, -6, 1, 5, Blocks.STONE_BRICKS);
        b.set(-7, 0, 4, Blocks.WATER);
        b.set(-7, 1, 4, Blocks.AIR);
        for (int x : new int[] {-8, -6}) {
            for (int y = 2; y <= 3; y++) {
                b.set(x, y, 4, Blocks.SPRUCE_FENCE);
            }
        }
        b.box(-8, 4, 3, -6, 4, 5, Blocks.SPRUCE_SLAB);
        b.set(-7, 3, 4, Blocks.IRON_CHAIN);
        for (int x : new int[] {7, 12}) {
            for (int z : new int[] {-2, 7}) {
                for (int y = 1; y <= 3; y++) {
                    b.set(x, y, z, Blocks.SPRUCE_LOG);
                }
            }
        }
        b.box(7, 4, -2, 13, 4, 7, Blocks.SPRUCE_SLAB);
        b.set(12, 1, -1, Blocks.ANVIL);
        b.facing(12, 1, 0, Blocks.BLAST_FURNACE, Building.W);
        b.set(12, 1, 1, Blocks.SMITHING_TABLE);
        b.chest(12, 1, 2, Building.W, "castle");
        for (int z = 4; z <= 6; z++) {
            b.set(12, 1, z, Blocks.HAY_BLOCK);
        }
        b.animal(EntityTypes.HORSE, 10, 1, 5);
        b.animal(EntityTypes.HORSE, 10, 1, 3);
        b.sign(2, 3, 16, Building.S, DyeColor.YELLOW, "Castle", name, "", "");
    }
}
