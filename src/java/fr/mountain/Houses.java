package fr.mountain;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.core.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

/** Houses of the villages, from the family chalet to the grand hotel. */
final class Houses {
    private Houses() {
    }

    // ---- Houses ----------------------------------------------------------------
    static final Block[] WALL = {Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.DYED_TERRACOTTA.white(), Blocks.POLISHED_ANDESITE},
        WOOD = {Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_DARK_OAK_WOOD},
        LOG = {Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_LOG, Blocks.DARK_OAK_LOG, Blocks.SPRUCE_LOG},
        STAIR = {Blocks.DARK_OAK_STAIRS, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.SPRUCE_STAIRS, Blocks.COBBLED_DEEPSLATE_STAIRS},
        SLAB = {Blocks.DARK_OAK_SLAB, Blocks.DEEPSLATE_TILE_SLAB, Blocks.SPRUCE_SLAB, Blocks.COBBLED_DEEPSLATE_SLAB},
        RUG = {Blocks.CARPET.red(), Blocks.CARPET.green(), Blocks.CARPET.blue(), Blocks.CARPET.orange()},
        BED = {Blocks.BED.red(), Blocks.BED.green(), Blocks.BED.blue(), Blocks.BED.orange()},
        BLIND = {Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.MANGROVE_TRAPDOOR, Blocks.WARPED_TRAPDOOR};

    /** Two-storey alpine house: stone below, timber above, deep eaves over a balcony. */
    static void shell(Building b, int hw, int d, int k, int eaves) {
        b.plot(-hw - 1, -d - 1, hw + 1, d + 3, 5, hw + 13, Blocks.STONE);
        b.box(-hw, 0, -d, hw, 0, d, Blocks.SPRUCE_PLANKS);
        b.walls(-hw, 1, -d, hw, 4, d, WALL[k]);
        b.box(-hw + 1, 5, -d + 1, hw - 1, 5, d - 1, Blocks.SPRUCE_PLANKS);
        b.walls(-hw, 5, -d, hw, 8, d, WOOD[k]);
        b.corners(-hw, 1, -d, hw, 8, d, LOG[k]);
        for (int x = -hw; x <= hw; x++) {
            b.log(x, 5, d, LOG[k], Direction.Axis.X);
            b.log(x, 5, -d, LOG[k], Direction.Axis.X);
        }
        for (int z = -d; z <= d; z++) {
            b.log(-hw, 5, z, LOG[k], Direction.Axis.Z);
            b.log(hw, 5, z, LOG[k], Direction.Axis.Z);
        }
        b.front(-hw, hw, -d, d, 9, eaves, STAIR[k], SLAB[k], WOOD[k]);
    }

    static void window(Building b, int x, int y, int z, boolean front, int k) {
        b.set(x, y, z, Blocks.GLASS_PANE);
        b.set(x, y + 1, z, Blocks.GLASS_PANE);
        if (front) {
            for (int h = 0; h < 2; h++) {
                if (k % 2 == 0) {
                    b.set(x, y + h, z + 1, Outbuildings.on(Outbuildings.facing("wooden_shutters", Direction.SOUTH)));
                } else {
                    for (int s : new int[] {-1, 1}) {
                        b.shutter(x + s, y + h, z + 1, Building.S, BLIND[k]);
                    }
                }
            }
        }
    }

    /** Straight flight along the left wall, from the front to the floor above. */
    static void flight(Building b, int x, int z, int base) {
        for (int h = 1; h <= 4; h++) {
            b.set(x, base + 5, z - h, Blocks.AIR);
        }
        for (int h = 0; h < 5; h++) {
            b.stairs(x, base + 1 + h, z - h, Blocks.SPRUCE_STAIRS, Building.N);
            if (h > 0) {
                b.set(x, base + h, z - h, Blocks.SPRUCE_PLANKS);
            }
        }
        for (int h = 0; h < 4; h++) {
            b.set(x + 1, base + 6, z - h, Blocks.SPRUCE_FENCE);
        }
    }

    static void chalet(Building b, int hw, int d, int style, boolean balcony) {
        int k = style & 3;
        shell(b, hw, d, k, balcony ? 3 : 1);
        b.door(0, 1, d, Building.S, Blocks.SPRUCE_DOOR);
        for (int x : new int[] {-hw + 2, hw - 2}) {
            window(b, x, 2, d, true, k);
            window(b, x, 6, d, true, k);
        }
        for (int z : new int[] {-2, 2}) {
            for (int x : new int[] {-hw, hw}) {
                window(b, x, 6, z, false, k);
                if (x > 0) {
                    window(b, x, 2, z, false, k);
                }
            }
        }
        window(b, 0, 10, d, false, k);
        // Living room: hearth, sofa, dining corner, kitchen.
        b.hearth(1, -d + 1, Building.S, hw + 11);
        b.box(0, 1, -d + 3, 2, 1, -d + 4, RUG[k]);
        for (int x = 0; x <= 2; x++) {
            b.stairs(x, 1, -d + 5, Blocks.DARK_OAK_STAIRS, Building.S);
        }
        b.facing(hw - 1, 1, -d + 1, Blocks.FURNACE, Building.W);
        b.set(hw - 1, 1, -d + 2, Blocks.BARREL);
        b.set(hw - 1, 1, -d + 3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.facing(hw - 1, 1, -d + 4, Blocks.SMOKER, Building.W);
        b.table(hw - 2, 1, d - 2);
        b.stairs(hw - 1, 1, d - 2, Blocks.SPRUCE_STAIRS, Building.E);
        b.stairs(hw - 3, 1, d - 2, Blocks.SPRUCE_STAIRS, Building.W);
        b.set(-hw + 1, 1, -d + 1, Blocks.BOOKSHELF);
        b.set(-hw + 1, 2, -d + 1, Blocks.BOOKSHELF);
        b.set(-hw + 2, 1, -d + 1, Blocks.CRAFTING_TABLE);
        b.lamp(1, 4, 0);
        b.lamp(hw - 2, 4, d - 2);
        flight(b, -hw + 1, d - 1, 0);
        // Two bedrooms and a landing upstairs.
        for (int x = 0; x < hw; x++) {
            for (int y = 6; y <= 8; y++) {
                b.set(x, y, 0, WOOD[k]);
            }
        }
        for (int z = -d + 1; z < d; z++) {
            for (int y = 6; y <= 8; y++) {
                if (Math.abs(z) != 2) {
                    b.set(0, y, z, WOOD[k]);
                } else if (y == 8) {
                    b.set(0, y, z, WOOD[k]);
                }
            }
        }
        b.door(0, 6, 2, Building.W, Blocks.SPRUCE_DOOR);
        b.door(0, 6, -2, Building.W, Blocks.SPRUCE_DOOR);
        b.bed(hw - 2, 6, 2, Building.E, BED[k]);
        b.bed(hw - 2, 6, 3, Building.E, BED[k]);
        b.bed(hw - 2, 6, -2, Building.E, BED[k]);
        b.set(hw - 1, 6, -d + 1, Blocks.BOOKSHELF);
        b.chest(1, 6, -d + 1, Building.S, "chalet");
        b.set(hw - 1, 6, 1, Blocks.LANTERN);
        b.set(hw - 1, 6, -1, Blocks.LANTERN);
        b.set(-1, 6, -d + 1, Blocks.BARREL);
        b.lamp(-1, 8, -2);
        b.set(-1, 9, -2, Blocks.IRON_CHAIN);
        for (int y = 10; y < hw + 9; y++) {
            b.set(-1, y, -2, Blocks.IRON_CHAIN);
        }
        if (balcony) {
            b.box(-hw, 5, d + 1, hw, 5, d + 2, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            for (int x = -hw; x <= hw; x++) {
                if (k % 2 == 0) {
                    b.set(x, 6, d + 2, Outbuildings.facing("savoyard_balcony", Direction.SOUTH));
                } else {
                    b.set(x, 6, d + 2, Mountain.blocks.get("ornate_railing"));
                }
            }
            for (int x : new int[] {-hw, hw}) {
                b.set(x, 6, d + 1, Blocks.SPRUCE_FENCE);
                b.box(x, 1, d + 2, x, 4, d + 2, LOG[k]);
            }
            b.door(-1, 6, d, Building.S, Blocks.SPRUCE_DOOR);
            for (int x = -hw + 2; x <= hw - 2; x += 3) {
                if (k % 2 != 0) {
                    b.set(x, 7, d + 2, Blocks.POTTED_RED_TULIP);
                }
            }
        }
        b.lamp(2, 4, d + 1);
        if (!balcony) {
            b.set(2, 5, d + 1, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        b.stairs(-2, 1, d + 1, Blocks.SPRUCE_STAIRS, Building.N);
        // Mountain's firewood against the side wall.
        for (int z = -d + 1; z <= -d + 4; z++) {
            for (int y = 1; y <= 2; y++) {
                b.log(-hw - 1, y, z, Blocks.SPRUCE_LOG, Direction.Axis.X);
            }
        }
    }

    static void garden(Building b, boolean snow) {
        for (int x : new int[] {-9, 9}) {
            for (int z = -4; z <= 8; z++) {
                b.onGround(x, 1, z, Blocks.SPRUCE_FENCE);
            }
        }
        for (int k = 0; k < 3; k++) {
            int x = k == 1 ? -8 : 8, z = -3 + k * 4;
            if (snow) {
                b.onGround(x, 1, z, Blocks.SNOW_BLOCK);
                b.onGround(x, 2, z, k == 0 ? Blocks.CARVED_PUMPKIN : Blocks.SNOW_BLOCK);
            } else {
                b.onGround(x, 1, z, Blocks.POTTED_CORNFLOWER);
                b.onGround(x, 1, z + 1, Blocks.SWEET_BERRY_BUSH);
            }
        }
    }

    static void townhall(Building b, Resort d) {
        b.plot(-8, -7, 8, 9, 5, 20, Blocks.STONE);
        b.box(-7, 0, -6, 7, 0, 6, Blocks.POLISHED_ANDESITE);
        b.walls(-7, 1, -6, 7, 9, 6, Blocks.DYED_TERRACOTTA.white());
        b.corners(-7, 1, -6, 7, 9, 6, Blocks.STONE_BRICKS);
        b.box(-6, 5, -5, 6, 5, 5, Blocks.SPRUCE_PLANKS);
        for (int x = -5; x <= 5; x += 2) {
            if (x != -1 && x != 1) {
                window(b, x, 2, 6, false, 0);
                window(b, x, 7, 6, false, 0);
                window(b, x, 2, -6, false, 0);
                window(b, x, 7, -6, false, 0);
            }
        }
        for (int z = -4; z <= 4; z += 4) {
            for (int x : new int[] {-7, 7}) {
                window(b, x, 2, z, false, 0);
                window(b, x, 7, z, false, 0);
            }
        }
        b.doors(-1, 1, 6, Blocks.DARK_OAK_DOOR);
        b.set(1, 1, 6, Blocks.DYED_TERRACOTTA.white());
        b.roof(-7, 7, -6, 6, 10, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.DYED_TERRACOTTA.white());
        // Clock turret.
        b.box(-1, 10, 5, 1, 16, 7, Blocks.DYED_TERRACOTTA.white());
        b.set(0, 14, 7, Blocks.REDSTONE_LAMP);
        b.set(0, 13, 8,
            Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Building.S));
        for (int t = 0; t < 2; t++) {
            for (int x = -1 + t; x <= 1 - t; x++) {
                for (int z = 5 + t; z <= 7 - t; z++) {
                    b.set(x, 17 + t, z, Blocks.DEEPSLATE_TILES);
                }
            }
        }
        b.set(0, 19, 6, Blocks.LIGHTNING_ROD.weathering().unaffected());
        // Lift pass office, map room, council chamber.
        for (int x = -5; x <= -1; x++) {
            b.set(x, 1, 0, x == -3 ? Blocks.SPRUCE_FENCE_GATE : Blocks.SPRUCE_PLANKS);
        }
        b.set(-5, 2, 0, Blocks.LANTERN);
        b.set(-5, 1, -4, Blocks.LECTERN);
        b.set(-4, 1, -4, Blocks.BOOKSHELF);
        b.set(-3, 1, -4, Blocks.BOOKSHELF);
        b.set(-4, 2, -4, Blocks.BOOKSHELF);
        b.chest(-2, 1, -4, Building.S, "restaurant");
        b.set(3, 1, -4, Blocks.CARTOGRAPHY_TABLE);
        b.box(2, 1, -2, 4, 1, 1, Blocks.CARPET.blue());
        for (int x : new int[] {2, 4}) {
            b.stairs(x, 1, 3, Blocks.DARK_OAK_STAIRS, Building.S);
        }
        b.lamp(-3, 4, 2);
        b.lamp(3, 4, 0);
        b.lamp(0, 4, -3);
        flight(b, 6, 4, 0);
        b.set(7 - 1, 1, -5, Blocks.BARREL);
        for (int x = -3; x <= 2; x++) {
            b.set(x, 6, 0, Blocks.DARK_OAK_PLANKS);
            b.stairs(x, 6, -1, Blocks.DARK_OAK_STAIRS, Building.N);
            b.stairs(x, 6, 1, Blocks.DARK_OAK_STAIRS, Building.S);
        }
        b.set(-5, 6, -4, Blocks.BELL);
        b.set(-5, 6, 4, Blocks.BOOKSHELF);
        b.set(-5, 7, 4, Blocks.BOOKSHELF);
        b.lamp(0, 9, 0);
        b.lamp(-4, 9, 0);
        for (int y = 10; y <= 16; y++) {
            b.set(-4, y, 0, Blocks.IRON_CHAIN);
            if (y < 17) {
                b.set(3, y, 0, Blocks.IRON_CHAIN);
            }
        }
        b.sign(3, 3, 7, Building.S, DyeColor.YELLOW, "Town hall", d.name, Landmarks.altitude(d.yb), "Lift passes");
        b.animal(EntityTypes.VILLAGER, -3, 1, -2);
        b.animal(EntityTypes.VILLAGER, 2, 1, -3);
    }

    static void hotel(Building b, Resort d) {
        int hw = 9, dz = 6;
        b.plot(-hw - 1, -dz - 1, hw + 1, dz + 3, 5, 28, Blocks.STONE);
        b.box(-hw, 0, -dz, hw, 0, dz, Blocks.DARK_OAK_PLANKS);
        for (int f = 0; f < 3; f++) {
            int y = f * 5;
            b.walls(-hw, y + 1, -dz, hw, y + 5, dz, f == 0 ? Blocks.STONE_BRICKS : Blocks.SPRUCE_PLANKS);
            b.corners(-hw, y + 1, -dz, hw, y + 5, dz, Blocks.STRIPPED_SPRUCE_LOG);
            b.clear(-hw + 1, y + 1, -dz + 1, hw - 1, y + 4, dz - 1);
            b.box(-hw + 1, y + 5, -dz + 1, hw - 1, y + 5, dz - 1, Blocks.SPRUCE_PLANKS);
            for (int x = -7; x <= 7; x += 2) {
                if (f > 0 || Math.abs(x) > 1) {
                    window(b, x, y + 2, dz, false, 0);
                    window(b, x, y + 2, -dz, false, 0);
                }
            }
            for (int z = -3; z <= 3; z += 3) {
                for (int x : new int[] {-hw, hw}) {
                    window(b, x, y + 2, z, false, 0);
                }
            }
            if (f > 0) {
                b.box(-hw, y, dz + 1, hw, y, dz + 1, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                for (int x = -hw; x <= hw; x++) {
                    b.set(x, y + 1, dz + 1, Blocks.SPRUCE_FENCE);
                }
                // Four rooms either side of a corridor.
                for (int x = -hw + 3; x < hw; x++) {
                    for (int y2 = 1; y2 <= 4; y2++) {
                        for (int z : new int[] {-1, 2}) {
                            b.set(x, y + y2, z, Blocks.STRIPPED_SPRUCE_WOOD);
                        }
                    }
                }
                for (int x = -hw + 3; x <= hw; x += 5) {
                    for (int z = -dz + 1; z < dz; z++) {
                        if (z < -1 || z > 2) {
                            for (int y2 = 1; y2 <= 4; y2++) {
                                b.set(x, y + y2, z, Blocks.STRIPPED_SPRUCE_WOOD);
                            }
                        }
                    }
                }
                for (int r = 0; r < 3; r++) {
                    int x = -hw + 4 + r * 5;
                    b.door(x, y + 1, -1, Building.S, Blocks.SPRUCE_DOOR);
                    b.door(x, y + 1, 2, Building.N, Blocks.SPRUCE_DOOR);
                    b.bed(x + 2, y + 1, -3, Building.N, BED[r]);
                    b.bed(x + 2, y + 1, 4, Building.S, BED[r + f & 3]);
                    b.set(x + 3, y + 1, -4, Blocks.LANTERN);
                    b.set(x + 3, y + 1, 5, Blocks.LANTERN);
                    b.set(x + 2, y + 1, -2, RUG[r]);
                    b.set(x + 2, y + 1, 3, RUG[r]);
                    b.chest(x, y + 1, -5, Building.S, "hotel");
                    b.set(x, y + 1, 5, Blocks.BARREL);
                }
                for (int x = -hw + 3; x < hw; x++) {
                    for (int z = 0; z <= 1; z++) {
                        b.set(x, y + 1, z, Blocks.CARPET.red());
                    }
                }
                b.lamp(-2, y + 4, 0);
                b.lamp(4, y + 4, 0);
            }
        }
        b.roof(-hw, hw, -dz, dz, 16, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.SPRUCE_PLANKS);
        b.doors(0, 1, dz, Blocks.DARK_OAK_DOOR);
        flight(b, -hw + 1, 3, 0);
        flight(b, -hw + 1, 3, 5);
        // Lobby.
        for (int x = 3; x <= 6; x++) {
            b.set(x, 1, -2, Blocks.DARK_OAK_PLANKS);
        }
        b.set(3, 2, -2, Blocks.BELL);
        b.set(6, 2, -2, Blocks.LANTERN);
        for (int x = 3; x <= 6; x++) {
            b.set(x, 1, -5, Blocks.BARREL);
            b.set(x, 2, -5, Blocks.CHISELED_BOOKSHELF);
        }
        b.box(-3, 1, -2, 2, 1, 3, Blocks.CARPET.red());
        for (int z = -1; z <= 1; z++) {
            b.stairs(-4, 1, z, Blocks.DARK_OAK_STAIRS, Building.W);
        }
        b.table(-2, 1, 0);
        b.set(-1, 1, -5, Blocks.JUKEBOX);
        b.set(-2, 1, -5, Blocks.BOOKSHELF);
        b.set(-3, 1, -5, Blocks.BOOKSHELF);
        for (int x : new int[] {5, 7}) {
            b.table(x, 1, 3);
            b.stairs(x, 1, 4, Blocks.SPRUCE_STAIRS, Building.S);
            b.stairs(x, 1, 2, Blocks.SPRUCE_STAIRS, Building.N);
        }
        b.lamp(0, 4, 1);
        b.lamp(5, 4, 0);
        b.lamp(-5, 4, -3);
        b.sign(3, 3, dz + 1, Building.S, DyeColor.YELLOW, "★★★★", "Hotel", d.name, "Vacancies");
        b.animal(EntityTypes.VILLAGER, 4, 1, -4);
    }
}
