package fr.mountain;

import net.minecraft.world.entity.EntityTypes;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import static fr.mountain.Relief.Biome.*;

/** Where one eats, sleeps or shelters outside the resorts: huts, bivouacs, chapels, barns. */
final class MountainHuts {
    private MountainHuts() {
    }

    // ---- Buildings -----------------------------------------------------------
    /** Guarded hut: common room with its stove and long tables, dormitory upstairs, terrace over the slope. */
    static void refuge(Building b, String name, int y) {
        b.plot(-7, -5, 7, 9, 6, 15, Blocks.STONE);
        b.box(-6, 0, -4, 6, 0, 4, Blocks.SPRUCE_PLANKS);
        b.walls(-6, 1, -4, 6, 4, 4, Blocks.STONE_BRICKS);
        b.box(-5, 4, -3, 5, 4, 3, Blocks.SPRUCE_PLANKS);
        b.walls(-6, 5, -4, 6, 6, 4, Blocks.SPRUCE_PLANKS);
        b.corners(-6, 1, -4, 6, 6, 4, Blocks.STRIPPED_SPRUCE_LOG);
        for (int z : new int[] {-2, 0, 2}) {
            for (int x : new int[] {-6, 6}) {
                b.set(x, 2, z, Blocks.GLASS_PANE);
            }
        }
        for (int x : new int[] {-4, -3, 3, 4}) {
            b.set(x, 2, 4, Blocks.GLASS_PANE);
            b.set(x, 2, -4, Blocks.GLASS_PANE);
        }
        for (int x : new int[] {-3, 0, 3}) {
            b.set(x, 5, 4, Blocks.GLASS_PANE);
        }
        b.door(0, 1, 4, Building.S, Blocks.SPRUCE_DOOR);
        b.roof(-6, 6, -4, 4, 7, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.SPRUCE_PLANKS);
        // Common room.
        b.hearth(-4, -3, Building.S, 13);
        for (int x : new int[] {2, 3}) {
            b.table(x, 1, 1);
            b.stairs(x, 1, 2, Blocks.SPRUCE_STAIRS, Building.S);
            b.stairs(x, 1, 0, Blocks.SPRUCE_STAIRS, Building.N);
        }
        b.facing(5, 1, -3, Blocks.SMOKER, Building.W);
        b.set(5, 1, -2, Blocks.BARREL);
        b.facing(4, 1, -3, Blocks.FURNACE, Building.S);
        b.set(3, 1, -3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.set(-5, 1, 3, Blocks.CRAFTING_TABLE);
        b.set(-5, 1, 2, Blocks.CARTOGRAPHY_TABLE);
        b.chest(5, 1, 3, Building.W, "mountain_hut");
        b.box(-2, 1, -1, 0, 1, 1, Blocks.CARPET.red());
        b.lamp(2, 3, 1);
        b.lamp(-2, 3, 0);
        // Dormitory under the roof, reached by a ladder.
        for (int h = 1; h <= 4; h++) {
            b.facing(1, h, -3, Blocks.LADDER, Building.S);
        }
        for (int x : new int[] {-5, -3, 3, 5}) {
            b.bed(x, 5, 1, Building.S, Blocks.BED.red());
        }
        for (int x : new int[] {4, -4}) {
            b.set(x, 5, 3, Blocks.LANTERN);
        }
        b.set(3, 5, -3, Blocks.BOOKSHELF);
        b.set(4, 5, -3, Blocks.BARREL);
        // Terrace, flag and water trough.
        b.box(-6, 0, 5, 6, 0, 8, Blocks.SPRUCE_PLANKS);
        for (int x : new int[] {-4, 4}) {
            b.table(x, 1, 7);
            b.stairs(x - 1, 1, 7, Blocks.SPRUCE_STAIRS, Building.W);
            b.stairs(x + 1, 1, 7, Blocks.SPRUCE_STAIRS, Building.E);
        }
        for (int h = 1; h <= 5; h++) {
            b.set(-7, h, 9, Blocks.SPRUCE_FENCE);
        }
        b.set(-6, 5, 9, Blocks.WOOL.red());
        b.set(-5, 5, 9, Blocks.WOOL.white());
        b.sign(2, 2, 5, Building.S, DyeColor.WHITE, "Mountain hut", name, Landmarks.altitude(y), "Staffed in summer");
    }

    /** Pen for the herd beside a chalet, with a trough and hay. */
    static void pen(Building b) {
        for (int x = 8; x <= 13; x++) {
            for (int z = -3; z <= 3; z++) {
                if (!(x == 8 || x == 13 || z == -3 || z == 3)) {
                    continue;
                }
                if (x == 8 && z == 0) {
                    b.onGround(x, 1, z, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST));
                } else {
                    b.onGround(x, 1, z, Blocks.SPRUCE_FENCE);
                }
            }
        }
        b.onGround(10, 1, 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.onGround(12, 1, -2, Blocks.HAY_BLOCK);
        b.onGround(12, 1, 2, Blocks.HAY_BLOCK);
    }

    static void bivouac(Building b, String name, int y) {
        b.plot(-2, -3, 2, 4, 4, 6, Blocks.STONE);
        // Orange shelter bolted to the rock: six bunks and a window on the void.
        b.box(-2, 0, -3, 2, 0, 2, Blocks.SMOOTH_STONE);
        b.walls(-2, 1, -3, 2, 3, 2, Blocks.CONCRETE.orange());
        b.clear(-1, 1, -2, 1, 3, 1);
        b.box(-2, 4, -3, 2, 4, 2, Blocks.SMOOTH_STONE_SLAB);
        b.corners(-2, 1, -3, 2, 3, 2, Blocks.IRON_BLOCK);
        for (int x : new int[] {-2, 2}) {
            b.set(x, 2, 0, Blocks.GLASS_PANE);
        }
        b.set(0, 2, -3, Blocks.GLASS_PANE);
        b.door(0, 1, 2, Building.S, Blocks.SPRUCE_DOOR);
        b.bed(-1, 1, -1, Building.N, Blocks.BED.orange());
        b.bed(1, 1, -1, Building.N, Blocks.BED.orange());
        b.lamp(0, 3, -1);
        b.chest(1, 1, 1, Building.W, "bivouac");
        b.set(-1, 1, 1, Blocks.CRAFTING_TABLE);
        b.sign(-1, 2, 3, Building.S, DyeColor.ORANGE, "Bivouac", name, Landmarks.altitude(y), T.pack("%s places", 6));
    }

    static void chapel(Building b, String name) {
        b.plot(-7, -6, 4, 7, 5, 15, Blocks.COBBLESTONE);
        b.box(-3, 0, -5, 3, 0, 5, Blocks.POLISHED_ANDESITE);
        b.walls(-3, 1, -5, 3, 4, 5, Blocks.COBBLESTONE);
        b.corners(-3, 1, -5, 3, 4, 5, Blocks.STONE_BRICKS);
        for (int x : new int[] {-3, 3}) {
            for (int z : new int[] {-2, 2}) {
                for (int y = 2; y <= 3; y++) {
                    b.set(x, y, z, Blocks.STAINED_GLASS_PANE.blue());
                }
            }
        }
        b.door(0, 1, 5, Building.S, Blocks.SPRUCE_DOOR);
        b.front(-3, 3, -5, 5, 5, 1, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.COBBLESTONE);
        b.set(0, 6, 5, Blocks.STAINED_GLASS.yellow());
        for (int z : new int[] {-1, 1, 3}) {
            for (int x : new int[] {-2, -1, 1, 2}) {
                b.stairs(x, 1, z, Blocks.SPRUCE_STAIRS, Building.S);
            }
        }
        for (int z = -3; z <= 4; z++) {
            b.set(0, 1, z, Blocks.CARPET.red());
        }
        b.box(-1, 1, -4, 1, 1, -4, Blocks.STONE_BRICKS);
        for (int x = -1; x <= 1; x++) {
            b.set(x, 2, -4,
                Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, x == 0 ? 3 : 1).setValue(CandleBlock.LIT, true));
        }
        b.lamp(0, 5, 0);
        b.set(0, 6, 0, Blocks.IRON_CHAIN);
        b.set(0, 7, 0, Blocks.IRON_CHAIN);
        // Bell tower beside the porch.
        b.walls(-6, 0, 3, -4, 8, 5, Blocks.STONE_BRICKS);
        for (int y = 6; y <= 7; y++) {
            b.set(-5, y, 3, Blocks.AIR);
            b.set(-5, y, 5, Blocks.AIR);
            b.set(-6, y, 4, Blocks.AIR);
        }
        b.box(-6, 9, 3, -4, 9, 5, Blocks.STONE_BRICK_SLAB);
        b.set(-5, 8, 4, Blocks.STONE_BRICKS);
        b.set(-5, 7, 4, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
        var rod = Blocks.LIGHTNING_ROD.weathering().unaffected().defaultBlockState();
        for (int y = 9; y <= 12; y++) {
            b.set(-5, y, 4, y == 9 ? Blocks.STONE_BRICKS.defaultBlockState() : rod);
        }
        b.set(-5, 11, 3, rod.setValue(RodBlock.FACING, Direction.NORTH));
        b.set(-5, 11, 5, rod.setValue(RodBlock.FACING, Direction.SOUTH));
        b.sign(2, 2, 6, Building.S, DyeColor.WHITE, "Chapel", name, "", "Feast on 15 August");
    }

    static void igloo(Building b) {
        b.plot(-4, -4, 4, 6, 3, 6, Blocks.SNOW_BLOCK);
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = 1; y <= 5; y++) {
                    double d = Math.sqrt(x * x + (y - 1) * (y - 1) * 1.25 + z * z);
                    if (d < 3.2) {
                        b.set(x, y, z, Blocks.AIR);
                    } else if (d < 4.35) {
                        b.set(x, y, z, Blocks.SNOW_BLOCK);
                    }
                }
            }
        }
        b.box(-3, 0, -3, 3, 0, 3, Blocks.PACKED_ICE);
        for (int z = 3; z <= 6; z++) {
            b.set(-1, 1, z, Blocks.SNOW_BLOCK);
            b.set(1, 1, z, Blocks.SNOW_BLOCK);
            b.set(-1, 2, z, Blocks.SNOW_BLOCK);
            b.set(1, 2, z, Blocks.SNOW_BLOCK);
            b.set(0, 3, z, Blocks.SNOW_BLOCK);
            b.set(0, 1, z, Blocks.AIR);
            b.set(0, 2, z, Blocks.AIR);
        }
        b.set(0, 1, 0, Blocks.CAMPFIRE);
        b.bed(-2, 1, 0, Building.N, Blocks.BED.white());
        b.bed(2, 1, 0, Building.N, Blocks.BED.white());
        b.chest(0, 1, -3, Building.S, "bivouac");
        b.set(-2, 1, 1, Blocks.CARPET.white());
        b.set(2, 1, 1, Blocks.CARPET.white());
        b.set(1, 1, -2, Blocks.LANTERN);
        b.set(0, 4, -1, Blocks.ICE);
    }

    static void orri(Building b) {
        b.plot(-3, -3, 3, 4, 4, 7, Blocks.COBBLESTONE);
        for (int y = 0; y <= 5; y++) {
            double r = 3.7 - Math.max(0, y - 1) * .72;
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    double d = Math.hypot(x, z);
                    if (y == 0) {
                        if (d < 3.7) {
                            b.set(x, 0, z, Blocks.COBBLESTONE);
                        }
                        continue;
                    }
                    if (d <= r && (d > r - 1.25 || y == 5)) {
                        b.set(x, y, z, Alps.hash(b.seed + 77, x + y, z) > 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
                    } else if (d <= r) {
                        b.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
        for (int z = 2; z <= 4; z++) {
            b.set(0, 1, z, Blocks.AIR);
            b.set(0, 2, z, Blocks.AIR);
        }
        b.set(-1, 1, -1, Blocks.HAY_BLOCK);
        b.set(1, 1, -1, Blocks.LANTERN);
        b.set(0, 1, -2, Blocks.BARREL);
        // Dry-stone fold for the flock.
        for (int a = 0; a < 72; a++) {
            double t = a * Math.PI * 2 / 72;
            int x = (int) Math.round(Math.cos(t) * 9), z = (int) Math.round(Math.sin(t) * 9) + 2;
            if (z > 8 && Math.abs(x) < 2) {
                continue;
            }
            b.onGround(x, 1, z, Blocks.MOSSY_COBBLESTONE_WALL);
        }
        b.onGround(-6, 1, 2, Blocks.HAY_BLOCK);
    }

    /** Cabin on stilts among the trees, with a rope ladder and a balcony. */
    static void treehouse(Building b, String name) {
        int h = 6;
        for (int x : new int[] {-3, 3}) {
            for (int z : new int[] {-3, 3}) {
                for (int y = h - 1; y >= -8; y--) {
                    if (b.oy + y <= b.ground(x, z)) {
                        break;
                    }
                    b.set(x, y, z, Blocks.SPRUCE_LOG);
                }
            }
        }
        b.clear(-4, h, -4, 4, h + 8, 6);
        b.box(-4, h, -4, 4, h, 6, Blocks.SPRUCE_PLANKS);
        b.walls(-3, h + 1, -3, 3, h + 3, 3, Blocks.STRIPPED_SPRUCE_WOOD);
        b.corners(-3, h + 1, -3, 3, h + 3, 3, Blocks.SPRUCE_LOG);
        for (int x : new int[] {-3, 3}) {
            b.set(x, h + 2, 0, Blocks.GLASS_PANE);
        }
        for (int x : new int[] {-2, 2}) {
            b.set(x, h + 2, 3, Blocks.GLASS_PANE);
        }
        b.door(0, h + 1, 3, Building.S, Blocks.SPRUCE_DOOR);
        b.front(-3, 3, -3, 3, h + 4, 2, Blocks.MANGROVE_STAIRS, Blocks.MANGROVE_SLAB, Blocks.STRIPPED_SPRUCE_WOOD);
        for (int x = -4; x <= 4; x++) {
            b.set(x, h + 1, 6, Blocks.SPRUCE_FENCE);
        }
        for (int z = 4; z <= 6; z++) {
            b.set(-4, h + 1, z, Blocks.SPRUCE_FENCE);
            b.set(4, h + 1, z, Blocks.SPRUCE_FENCE);
        }
        b.bed(-2, h + 1, -1, Building.N, Blocks.BED.green());
        b.chest(2, h + 1, -2, Building.W, "chalet");
        b.set(2, h + 1, 1, Blocks.CRAFTING_TABLE);
        b.set(-2, h + 1, 2, Blocks.BOOKSHELF);
        b.lamp(0, h + 4, 0);
        b.set(1, h + 1, -2, Blocks.FURNACE);
        // Ladder up through the balcony, on its own trunk.
        for (int y = h; y >= -8; y--) {
            if (b.oy + y <= b.ground(3, 5)) {
                break;
            }
            b.set(3, y, 5, Blocks.SPRUCE_LOG);
        }
        for (int y = h + 1; y >= -8; y--) {
            if (b.oy + y <= b.ground(2, 5)) {
                break;
            }
            if (y <= h) {
                b.facing(2, y, 5, Blocks.LADDER, Building.W);
            }
        }
        b.onGround(0, 1, 7, Blocks.CAMPFIRE);
        b.post(2, b.ground(2, 8) + 1 - b.oy, 8, 0, DyeColor.GREEN, "Tree house", name, "Open to all", "");
    }

    /** Wooden bath house over a steaming pool. */
    static void baths(Building b, String name) {
        b.plot(-7, -5, 7, 8, 5, 11, Blocks.CALCITE);
        b.box(-7, 0, -5, 7, 0, 7, Blocks.CALCITE);
        // Changing rooms on the left, pool under an open roof on the right.
        b.walls(-7, 1, -5, -2, 4, 3, Blocks.STRIPPED_CHERRY_WOOD);
        b.box(-6, 0, -4, -3, 0, 2, Blocks.CHERRY_PLANKS);
        b.clear(-6, 1, -4, -3, 4, 2);
        b.corners(-7, 1, -5, -2, 4, 3, Blocks.CHERRY_LOG);
        b.door(-4, 1, 3, Building.S, Blocks.CHERRY_DOOR);
        b.door(-2, 1, 0, Building.E, Blocks.CHERRY_DOOR);
        b.set(-7, 2, -2, Blocks.GLASS_PANE);
        b.set(-7, 2, 1, Blocks.GLASS_PANE);
        b.bed(-6, 1, -3, Building.N, Blocks.BED.pink());
        b.chest(-3, 1, -4, Building.S, "chalet");
        b.set(-6, 1, 1, Blocks.BARREL);
        b.lamp(-4, 4, -1);
        b.walls(-1, 0, -5, 7, 0, 6, Blocks.SMOOTH_QUARTZ);
        for (int x = 0; x <= 6; x++) {
            for (int z = -4; z <= 5; z++) {
                boolean deep = x > 1 && z < 4;
                b.set(x, -2, z, (x + z) % 5 == 0 && deep ? Blocks.MAGMA_BLOCK : Blocks.CALCITE);
                b.set(x, -1, z, deep ? Blocks.WATER : Blocks.CALCITE);
                b.set(x, 0, z, Blocks.WATER);
            }
        }
        for (int x : new int[] {-1, 7}) {
            for (int z : new int[] {-5, 1, 6}) {
                for (int y = 1; y <= 4; y++) {
                    b.set(x, y, z, Blocks.CHERRY_LOG);
                }
            }
        }
        b.roof(-7, 7, -5, 6, 5, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.CHERRY_PLANKS);
        for (int x : new int[] {2, 5}) {
            b.lamp(x, 8, 0);
            b.set(x, 9, 0, Blocks.IRON_CHAIN);
        }
        for (int x = -1; x <= 7; x += 2) {
            b.set(x, 1, -5, Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        }
        b.sign(-6, 2, 4, Building.S, DyeColor.PINK, "Bath house", name, T.pack("Water at %s", "38 °C"), "");
    }

    static void barn(Building b, String name) {
        b.plot(-6, -8, 6, 8, 5, 14, Blocks.COBBLESTONE);
        b.box(-5, 0, -7, 5, 0, 6, Blocks.COBBLESTONE);
        b.box(-4, 0, -6, 4, 0, 5, Blocks.COARSE_DIRT);
        b.walls(-5, 1, -7, 5, 2, 6, Blocks.COBBLESTONE);
        b.walls(-5, 3, -7, 5, 4, 6, Blocks.SPRUCE_PLANKS);
        for (int z : new int[] {-7, -2, 2, 6}) {
            for (int x : new int[] {-5, 5}) {
                b.box(x, 1, z, x, 4, z, Blocks.SPRUCE_LOG);
            }
        }
        b.clear(-1, 1, 6, 1, 3, 6);
        b.set(-1, 1, 6, Blocks.SPRUCE_FENCE_GATE);
        b.set(0, 1, 6, Blocks.SPRUCE_FENCE_GATE);
        b.set(1, 1, 6, Blocks.SPRUCE_FENCE_GATE);
        b.front(-5, 5, -7, 6, 5, 1, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_PLANKS);
        for (int z : new int[] {-5, -1, 3}) {
            for (int x : new int[] {-5, 5}) {
                b.set(x, 3, z, Blocks.GLASS_PANE);
            }
        }
        // Hay loft at the back, stalls along the sides.
        b.box(-4, 4, -6, 4, 4, -3, Blocks.SPRUCE_PLANKS);
        for (int x = -4; x <= 4; x++) {
            if (x != 0) {
                b.set(x, 5, -3, Blocks.SPRUCE_FENCE);
            }
            b.set(x, 5, -6, Blocks.HAY_BLOCK);
            if (x % 2 == 0) {
                b.set(x, 5, -5, Blocks.HAY_BLOCK);
            }
        }
        for (int y = 1; y <= 4; y++) {
            b.facing(0, y, -6, Blocks.LADDER, Building.S);
        }
        b.set(0, 5, -6, Blocks.AIR);
        b.set(0, 5, -5, Blocks.AIR);
        for (int z = -2; z <= 4; z += 3) {
            for (int x : new int[] {-4, -3, 3, 4}) {
                b.set(x, 1, z, Blocks.SPRUCE_FENCE);
            }
        }
        b.set(-4, 1, 0, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        b.set(4, 1, 0, Blocks.HAY_BLOCK);
        b.set(4, 1, 3, Blocks.COMPOSTER);
        b.chest(-4, 1, -6, Building.S, "chalet");
        b.set(4, 1, -6, Blocks.LOOM);
        b.lamp(0, 4, 0);
        b.set(0, 5, 0, Blocks.IRON_CHAIN);
        for (int y = 6; y <= 10; y++) {
            b.set(0, y, 0, Blocks.IRON_CHAIN);
        }
        b.animal(net.minecraft.world.entity.EntityTypes.GOAT, -2, 1, 0);
        b.animal(net.minecraft.world.entity.EntityTypes.SHEEP, 2, 1, 2);
        b.animal(net.minecraft.world.entity.EntityTypes.SHEEP, 1, 1, -1);
        b.animal(net.minecraft.world.entity.EntityTypes.COW, -2, 1, 3);
        b.sign(3, 2, 7, Building.S, DyeColor.BROWN, "Sheepfold", name, "Goat's", "cheese");
    }
}
