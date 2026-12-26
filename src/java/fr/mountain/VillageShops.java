package fr.mountain;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.core.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

/** Shops, restaurants, the ski school and the climbing gym. */
final class VillageShops {
    private VillageShops() {
    }

    /** Rental and shop: shelves, tuning bench, dressed mannequins and stocked chests. */
    static void shop(Building b, Resort d, boolean snow) {
        b.plot(-8, -6, 8, 7, 5, 12, Blocks.STONE);
        b.box(-7, 0, -5, 7, 0, 5, Blocks.POLISHED_ANDESITE);
        b.walls(-7, 1, -5, 7, 5, 5, Blocks.SPRUCE_PLANKS);
        b.corners(-7, 1, -5, 7, 5, 5, Blocks.SPRUCE_LOG);
        for (int x = -6; x <= 6; x++) {
            if (x < -1 || x > 1) {
                for (int y = 1; y <= 3; y++) {
                    b.set(x, y, 5, y == 1 ? Blocks.STONE_BRICKS : Blocks.GLASS_PANE);
                }
            }
        }
        b.doors(0, 1, 5, Blocks.SPRUCE_DOOR);
        b.roof(-7, 7, -5, 5, 6, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_PLANKS);
        for (int x = -6; x <= 6; x++) {
            b.set(x, 4, 6,
                snow ? (x % 2 == 0 ? Blocks.WOOL.red() : Blocks.WOOL.white()) : (x % 2 == 0 ? Blocks.WOOL.lightBlue() : Blocks.WOOL.white()));
        }
        b.set(-1, 1, 5, Blocks.STONE_BRICKS);
        b.set(-1, 2, 5, Blocks.GLASS_PANE);
        b.set(-1, 3, 5, Blocks.GLASS_PANE);
        // Shelves along the back and side walls.
        for (int x = -6; x <= 6; x++) {
            b.set(x, 1, -4, x % 3 == 0 ? Blocks.BARREL : Blocks.CHISELED_BOOKSHELF);
            b.slab(x, 3, -4, Blocks.SPRUCE_SLAB, false);
        }
        for (int z = 1; z <= 3; z++) {
            b.set(-6, 1, z, Outbuildings.facing("ski_locker", Direction.EAST));
        }
        b.shopSign(-1, 4, 7, Direction.SOUTH, snow ? "Ski Shop" : "Water Shop");
        if (snow) {
            for (int x : new int[] {-5, -3}) {
                b.rack(x, 1, 6, Building.S, "slalom_skis", "powder_board");
            }
        }
        for (int x = -5; x <= -2; x++) {
            b.set(x, 1, -1, Blocks.SPRUCE_PLANKS);
        }
        b.set(-5, 2, -1, Blocks.LANTERN);
        b.set(-5, 1, -2, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Building.E));
        b.chest(4, 1, -3, Building.S, snow ? "ski_shop" : "water_shop");
        b.chest(2, 1, -3, Building.S, snow ? "ski_shop" : "water_shop");
        b.set(6, 1, 0, Blocks.SMITHING_TABLE);
        b.set(6, 1, 1, Blocks.GRINDSTONE.defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR));
        b.set(6, 1, -1, Blocks.ANVIL);
        if (snow) {
            b.mannequin(-5, 1, 3, 0, "ski_helmet", "ski_jacket", "ski_trousers", "ski_boots");
            b.mannequin(-3, 1, 3, 0, "bobble_hat", "hoodie", "baggy_trousers", "snowboard_boots");
            b.mannequin(5, 1, 3, 0, "climbing_helmet", "down_jacket", "mountaineering_bib", "crampon_boots");
        } else {
            b.mannequin(-5, 1, 3, 0, "water_helmet", "wetsuit_jacket", "wetsuit_trousers", "wetsuit_boots");
            b.mannequin(-3, 1, 3, 0, "water_helmet", "life_jacket", "hiking_boots");
            b.mannequin(5, 1, 3, 0, "climbing_helmet", "climbing_shoes");
        }
        for (int x : new int[] {-4, 0, 4}) {
            b.lamp(x, 5, 0);
            for (int y = 6; y <= 11; y++) {
                b.set(x, y, 0, Blocks.IRON_CHAIN);
            }
        }
        b.box(-1, 1, 0, 2, 1, 3, snow ? Blocks.CARPET.lightBlue() : Blocks.CARPET.cyan());
        b.sign(3, 4, 7, Building.S, DyeColor.WHITE, snow ? "Skis • Boards" : "White water", snow ? "Rental" : "Climbing", "Clothing",
            "Self-service");
        b.animal(EntityTypes.VILLAGER, -3, 1, -2);
    }

    /** Mountain restaurant with a sunny terrace. */
    static void restaurant(Building b, String name) {
        b.plot(-9, -6, 9, 9, 5, 14, Blocks.STONE);
        b.box(-8, 0, -5, 8, 0, 3, Blocks.SPRUCE_PLANKS);
        b.walls(-8, 1, -5, 8, 4, 3, Blocks.SPRUCE_PLANKS);
        for (int x = -8; x <= 8; x += 4) {
            for (int z : new int[] {-5, 3}) {
                b.box(x, 1, z, x, 4, z, Blocks.STRIPPED_SPRUCE_LOG);
            }
        }
        for (int x = -7; x <= 7; x++) {
            if (x % 4 != 0 && x != 0) {
                for (int y = 2; y <= 3; y++) {
                    b.set(x, y, 3, Blocks.GLASS_PANE);
                }
            }
        }
        b.door(0, 1, 3, Building.S, Blocks.SPRUCE_DOOR);
        b.roof(-8, 8, -5, 3, 5, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_PLANKS);
        for (int x = -2; x <= 6; x += 4) {
            b.table(x, 1, 0);
            b.stairs(x - 1, 1, 0, Blocks.SPRUCE_STAIRS, Building.W);
            b.stairs(x + 1, 1, 0, Blocks.SPRUCE_STAIRS, Building.E);
            b.set(x, 2, 0, Blocks.CARPET.red());
        }
        // Bar and kitchen on the left, hearth at the back.
        for (int z = -3; z <= 1; z++) {
            b.set(-5, 1, z, z == 1 ? Blocks.SPRUCE_FENCE_GATE : Blocks.DARK_OAK_PLANKS);
        }
        b.set(-5, 2, -3, Blocks.LANTERN);
        b.set(-5, 2, -1, Blocks.CAKE);
        b.facing(-7, 1, -4, Blocks.SMOKER, Building.E);
        b.facing(-7, 1, -3, Blocks.FURNACE, Building.E);
        b.set(-7, 1, -2, Blocks.BARREL);
        b.set(-7, 2, -2, Blocks.BARREL);
        b.set(-7, 1, -1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.chest(-7, 1, 1, Building.E, "restaurant");
        b.hearth(3, -4, Building.S, 12);
        for (int x : new int[] {-2, 2, 6}) {
            b.lamp(x, 4, -1);
            for (int y = 5; y <= 8; y++) {
                b.set(x, y, -1, Blocks.IRON_CHAIN);
            }
        }
        // Terrace with parasols and deck chairs.
        b.box(-8, 0, 4, 8, 0, 8, Blocks.SPRUCE_PLANKS);
        for (int x = -6; x <= 6; x += 4) {
            b.set(x, 1, 6, Mountain.blocks.get("terrace_table"));
            b.set(x, 1, 7, Mountain.blocks.get("parasol"));
            b.set(x - 1, 1, 6, Outbuildings.facing("bench", Direction.EAST));
            b.set(x + 1, 1, 6, Outbuildings.facing("bench", Direction.WEST));
        }
        for (int x : new int[] {-8, -4, 4, 8}) {
            b.set(x, 1, 8, Outbuildings.facing("deck_chair", Direction.SOUTH));
        }
        b.set(0, 1, 8, Mountain.blocks.get("brazier"));
        for (int x : new int[] {-7, -5}) {
            b.rack(x, 1, 4, Building.S, x == -7 ? "piste_skis" : "park_board", x == -7 ? "powder_skis" : "");
        }
        b.shopSign(-1, 3, 4, Direction.SOUTH, name);
        b.set(7, 1, 4, Mountain.blocks.get("waste_bin"));
        b.sign(2, 3, 4, Building.S, DyeColor.WHITE, "Restaurant", name, Landmarks.altitude(b.oy), "Tartiflette ★");
        b.animal(EntityTypes.VILLAGER, -6, 1, 0);
    }

    static void school(Building b) {
        Houses.chalet(b, 5, 5, 2, false);
        // Magic garden: moguls, little arches and mascots.
        for (int k = 0; k < 3; k++) {
            int z = 9 + k * 2;
            for (int x : new int[] {-7 + k * 5, -4 + k * 5}) {
                for (int h = 1; h <= 2; h++) {
                    b.onGround(x, h, z, k == 0 ? Blocks.CONCRETE.yellow() : k == 1 ? Blocks.CONCRETE.lime() : Blocks.CONCRETE.pink());
                }
            }
            for (int x = -7 + k * 5; x <= -4 + k * 5; x++) {
                b.onGround(x, 3, z, k == 0 ? Blocks.CONCRETE.yellow() : k == 1 ? Blocks.CONCRETE.lime() : Blocks.CONCRETE.pink());
            }
        }
        b.sign(2, 3, 6, Building.S, DyeColor.RED, "School", "of skiing", "First steps", "→ Golden Chamois");
        b.animal(EntityTypes.VILLAGER, 2, 1, 1);
    }

    /** Artificial wall: six colour-graded routes, a crash mat, a roof over the hard ones. */
    static void climbingGym(Building b) {
        b.plot(-14, -6, 14, 6, 4, 22, Blocks.STONE);
        b.box(-13, 0, -5, 13, 0, 5, Blocks.CONCRETE.lightGray());
        Block[] panel = {Blocks.DYED_TERRACOTTA.yellow(), Blocks.DYED_TERRACOTTA.lime(), Blocks.DYED_TERRACOTTA.lightBlue(), Blocks.DYED_TERRACOTTA.red(),
            Blocks.CONCRETE.gray(), Blocks.DYED_TERRACOTTA.pink()};
        int[] height = {9, 11, 13, 15, 17, 19};
        for (int k = 0; k < 6; k++) {
            int x = -11 + k * 4 + (k > 2 ? 2 : 0), h = height[k], col = k;
            java.util.function.IntUnaryOperator out = y -> col >= 3 && y > h * .45 && y < h * .8 ? 1 : 0;
            for (int dx = -2; dx <= 2; dx++) {
                for (int y = 1; y <= h; y++) {
                    Block m = (dx + y) % 5 == 0 ? Blocks.CONCRETE.white() : panel[k];
                    b.set(x + dx, y, -1, m);
                    if (out.applyAsInt(y) > 0) {
                        b.set(x + dx, y, 0, m);
                    }
                    b.set(x + dx, y, -2, Blocks.SPRUCE_PLANKS);
                }
            }
            b.box(x - 2, h, -4, x + 2, h, -2, Blocks.SPRUCE_PLANKS);
            for (int dx = -2; dx <= 2; dx += 4) {
                for (int y = 1; y < h; y++) {
                    b.set(x + dx, y, -4, Blocks.IRON_BARS);
                }
            }
            for (int dx = -2; dx <= 2; dx++) {
                b.set(x + dx, h + 1, -4, Blocks.IRON_BARS);
            }
            b.route(x - 1, 1, h, k, 1, out);
            b.set(x + 2, h + 1, -3, Mountain.blocks.get("abseil_anchor").defaultBlockState());
        }
        for (int x = -13; x <= 13; x++) {
            for (int z = 1; z <= 3; z++) {
                b.set(x, 0, z, (x + z) % 2 == 0 ? Blocks.WOOL.blue() : Blocks.WOOL.lightBlue());
            }
        }
        // Ladder at the back, benches, rental chest.
        for (int y = 1; y <= 9; y++) {
            b.facing(-11, y, -3, Blocks.LADDER, Building.N);
        }
        for (int x : new int[] {-9, -3, 3, 9}) {
            b.stairs(x, 1, 5, Blocks.SPRUCE_STAIRS, Building.S);
        }
        b.chest(12, 1, 4, Building.W, "water_shop");
        for (int x : new int[] {-13, 13}) {
            for (int y = 1; y <= 4; y++) {
                b.set(x, y, 5, Blocks.IRON_BARS);
            }
            b.set(x, 5, 5, Blocks.SEA_LANTERN);
        }
        b.board(0, 1, 5, Building.S, 5, "4a", "Climbing wall", "up to 8a", 0);
    }

    /** Mulled wine and pancakes on the square. */
    static void stall(Building b) {
        b.box(-2, 0, -2, 2, 0, 2, Blocks.SPRUCE_PLANKS);
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 1}) {
                b.box(x, 1, z, x, 3, z, Blocks.SPRUCE_FENCE);
            }
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, 1, 1, x == 2 ? Blocks.SPRUCE_FENCE_GATE : Blocks.BARREL);
            b.set(x, 1, -2, Blocks.SPRUCE_PLANKS);
            b.set(x, 2, -2, Blocks.SPRUCE_PLANKS);
            b.set(x, 3, -2, Blocks.SPRUCE_PLANKS);
        }
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 2; z++) {
                b.set(x, 4, z, Math.floorMod(x, 2) == 0 ? Blocks.WOOL.red() : Blocks.WOOL.white());
            }
        }
        b.set(-1, 1, -1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.facing(0, 1, -1, Blocks.SMOKER, Building.S);
        b.set(-1, 2, 1, Blocks.CAKE);
        b.lamp(0, 3, 0);
        b.chest(1, 1, -1, Building.S, "restaurant");
        b.sign(0, 3, -3, Building.N, DyeColor.RED, "Mulled wine", "Pancakes", "Waffles", "♥");
        b.animal(EntityTypes.VILLAGER, 1, 1, 0);
    }

    /** Snowmobiles ready to be ridden away, their garage and a fuel pump. */
    static void rental(Building b, Resort d) {
        shed(b, new String[] {"snowmobile", "snowmobile", "snowmobile"}, "ski_shop");
        b.sign(2, 3, 1, Building.S, DyeColor.YELLOW, "Snowmobiles", "Click: get on", "Sneak: get off", "Two seats");
    }

    /** Mountain bikes to ride away on, at the foot of the runs. */
    static void bikes(Building b) {
        shed(b, new String[] {"downhill_bike", "downhill_bike", "electric_bike"}, "water_shop");
        b.sign(2, 3, 1, Building.S, DyeColor.LIME, "Mountain bikes", "Click: get on", "Sneak: get off", "Runs at the top");
    }

    private static void shed(Building b, String[] rides, String chest) {
        b.plot(-9, -6, 9, 7, 5, 10, Blocks.STONE);
        b.box(-8, 0, -5, 8, 0, 0, Blocks.POLISHED_ANDESITE);
        for (int x = -8; x <= 8; x += 4) {
            for (int z : new int[] {-5, 0}) {
                b.box(x, 1, z, x, 4, z, Blocks.STRIPPED_SPRUCE_LOG);
            }
        }
        for (int x = -8; x <= 8; x++) {
            for (int y = 1; y <= 4; y++) {
                if (Math.floorMod(x, 4) != 0) {
                    b.set(x, y, -5, Blocks.SPRUCE_PLANKS);
                }
            }
        }
        for (int z = -4; z < 0; z++) {
            for (int y = 1; y <= 4; y++) {
                b.set(-8, y, z, Blocks.SPRUCE_PLANKS);
                b.set(8, y, z, y == 2 || y == 3 ? Blocks.GLASS_PANE : Blocks.SPRUCE_PLANKS);
            }
        }
        b.roof(-8, 8, -5, 0, 5, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_PLANKS);
        b.set(-7, 1, -4, Blocks.SMITHING_TABLE);
        b.set(-6, 1, -4, Blocks.ANVIL);
        b.set(7, 1, -4, Blocks.BARREL);
        b.set(7, 2, -4, Blocks.BARREL);
        b.chest(6, 1, -4, Building.S, chest);
        b.lamp(-2, 4, -2);
        b.lamp(2, 4, -2);
        for (int x : new int[] {-2, 2}) {
            for (int y = 5; y <= 7; y++) {
                b.set(x, y, -2, Blocks.IRON_CHAIN);
            }
        }
        b.set(8, 1, 4, Blocks.CONCRETE.red());
        b.set(8, 2, 4, Blocks.CONCRETE.white());
        b.facing(8, 2, 5, Blocks.LEVER, Building.S);
        for (int k = 0; k < 3; k++) {
            b.ride(rides[k], k * 5 - 5, 1, 3);
        }
        b.animal(EntityTypes.VILLAGER, 4, 1, -2);
    }
}
