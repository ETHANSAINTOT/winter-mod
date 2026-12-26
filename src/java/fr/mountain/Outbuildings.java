package fr.mountain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Working buildings of a resort: the first-aid post, the garage of the lifts and the shooting range. */
final class Outbuildings {
    private Outbuildings() {
    }

    static BlockState facing(String block, Direction face) {
        return Mountain.blocks.get(block).defaultBlockState().setValue(Fittings.FACE, face);
    }

    static BlockState on(BlockState s) {
        return s.setValue(Fittings.ON, true);
    }

    /** White walls and red crosses: beds, stretcher, a patroller on duty and the snowmobile ready to leave. */
    static void firstAid(Building b) {
        b.plot(-8, -6, 8, 8, 5, 12, Blocks.STONE);
        b.box(-7, 0, -5, 7, 0, 4, Blocks.POLISHED_ANDESITE);
        b.walls(-7, 1, -5, 7, 4, 4, Blocks.CONCRETE.white());
        b.corners(-7, 1, -5, 7, 4, 4, Blocks.STRIPPED_SPRUCE_LOG);
        b.clear(-6, 1, -4, 6, 4, 3);
        b.roof(-7, 7, -5, 4, 5, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.CONCRETE.white());
        for (int x : new int[]{-5, -4, 4, 5}) {
            b.box(x, 2, 4, x, 3, 4, Blocks.GLASS_PANE);
        }
        for (int z : new int[]{-2, 1}) {
            for (int x : new int[]{-7, 7}) {
                b.box(x, 2, z, x, 3, z, Blocks.GLASS_PANE);
            }
        }
        b.doors(0, 1, 4, Blocks.SPRUCE_DOOR);
        // The cross over the door.
        for (int k = -1; k <= 1; k++) {
            b.set(k, 7, 5, Blocks.CONCRETE.red());
            b.set(0, 7 + k, 5, Blocks.CONCRETE.red());
        }
        for (int k = 0; k < 3; k++) {
            b.bed(-5 + k * 2, 1, -3, Building.N, Blocks.BED.white());
            b.set(-4 + k * 2, 1, -4, Blocks.BARREL);
        }
        b.set(4, 1, -4, Mountain.blocks.get("rescue"));
        b.set(3, 1, -4, Mountain.blocks.get("rescue"));
        b.chest(6, 1, -3, Building.W, "first_aid");
        b.set(6, 1, 0, Blocks.BREWING_STAND);
        b.set(-6, 1, 2, facing("ski_locker", Direction.EAST));
        b.set(-6, 1, 1, facing("ski_locker", Direction.EAST));
        b.set(5, 1, 2, Blocks.CARTOGRAPHY_TABLE);
        b.lamp(-3, 4, 0);
        b.lamp(3, 4, 0);
        for (int x : new int[]{-3, 3}) {
            for (int y = 5; y <= 9; y++) {
                b.set(x, y, 0, Blocks.IRON_CHAIN);
            }
        }
        b.set(8, 1, 6, Mountain.blocks.get("windsock"));
        b.set(-4, 1, 5, Mountain.blocks.get("warning_sign").defaultBlockState().setValue(Fittings.FACE, Direction.SOUTH).setValue(RunFittings.WARNING, 7));
        b.ride("rescue_snowmobile", -5, 1, 7);
        b.ride("evacuation_sled", 5, 1, 7);
        b.mob(Rescue.PATROLLER, 1, 1, 0);
        b.mob(Rescue.PATROLLER, 2, 1, 7);
        b.sign(3, 3, 5, Building.S, net.minecraft.world.item.DyeColor.RED, "First aid", "Ski patrol", "Avalanche", "bulletin inside");
    }

    /** Cabins and chairs hung up for the night, spare wheels, a drive unit under repair, the machines outside. */
    static void garage(Building b) {
        b.plot(-9, -7, 9, 8, 5, 12, Blocks.STONE);
        b.box(-8, 0, -6, 8, 0, 3, Blocks.SMOOTH_STONE);
        b.walls(-8, 1, -6, 8, 6, 3, Mountain.blocks.get("chalet_cladding"));
        b.corners(-8, 1, -6, 8, 6, 3, Blocks.SPRUCE_LOG);
        b.clear(-7, 1, -5, 7, 6, 2);
        b.roof(-8, 8, -6, 3, 7, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Mountain.blocks.get("chalet_cladding"));
        // Two wide doors, and the light through the clerestory between them.
        for (int x : new int[]{-6, 2}) {
            b.clear(x, 1, 3, x + 4, 5, 3);
        }
        for (int z = -4; z <= 1; z += 3) {
            b.set(-8, 4, z, Blocks.GLASS_PANE);
            b.set(8, 4, z, Blocks.GLASS_PANE);
        }
        for (int x = -7; x <= 7; x++) {
            boolean cabin = x == -5 || x == -1 || x == 4;
            BlockState rail = facing("garage_rail", Direction.EAST);
            b.set(x, 6, -3, cabin ? on(rail) : rail);
        }
        b.set(-7, 1, -5, facing("drive_unit", Direction.SOUTH));
        b.set(-6, 1, -5, facing("tension_unit", Direction.SOUTH));
        b.set(7, 1, -5, facing("electric_cabinet", Direction.SOUTH));
        b.set(6, 1, -5, facing("electric_cabinet", Direction.SOUTH));
        b.set(7, 1, 1, Blocks.ANVIL);
        b.set(7, 1, 0, Blocks.SMITHING_TABLE);
        b.set(-7, 1, 1, facing("roller_assembly", Direction.EAST));
        b.set(-7, 1, 0, Mountain.blocks.get("bullwheel"));
        b.chest(-7, 1, -2, Building.E, "garage");
        b.set(0, 1, 2, Blocks.BARREL);
        b.set(0, 2, 2, Blocks.BARREL);
        b.set(0, 5, 0, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        for (int y = 6; y <= 11; y++) {
            b.set(0, y, 0, Blocks.IRON_CHAIN);
        }
        b.ride("groomer", -4, 1, 6);
        b.ride("maintenance_truck", 4, 1, 6);
        b.set(0, 1, 5, facing("warning_sign", Direction.SOUTH).setValue(RunFittings.WARNING, 1));
        b.sign(0, 4, 4, Building.S, net.minecraft.world.item.DyeColor.YELLOW, "Lift garage", "Staff only", "", "");
    }

    /** Five lanes, the targets at one end and the mats at the other. */
    static void range(Building b) {
        b.plot(-9, -3, 9, 19, 5, 8, Blocks.SNOW_BLOCK);
        b.box(-9, 0, -3, 9, 0, 19, Mountain.piste);
        b.box(-9, 1, -3, 9, 4, -2, Blocks.SNOW_BLOCK);
        for (int k = -2; k <= 2; k++) {
            int x = k * 4;
            b.set(x, 1, 0, Blocks.STRIPPED_SPRUCE_LOG);
            b.set(x, 2, 0, facing("biathlon_target", Direction.SOUTH));
            b.box(x - 1, 1, 17, x + 1, 1, 18, Blocks.CARPET.green());
            b.set(x + 2, 1, 17, Mountain.blocks.get("queue_barrier"));
            b.board(x + 2, 1, -1, Building.S, 5, "" + (k + 3), T.pack("Lane %s", k + 3), "", 0);
        }
        b.set(-9, 1, 18, Mountain.blocks.get("windsock"));
        b.chest(9, 1, 18, Building.W, "biathlon");
        b.board(9, 1, 16, Building.W, 5, "◎", "Biathlon range", "Five targets, 20 s each", 0);
    }

    /** Pads round something hard beside a run. */
    static void padding(Building b, BlockPos foot, int spread, int color) {
        Block pad = Mountain.blocks.get("protection_mattress");
        for (Direction f : Direction.Plane.HORIZONTAL) {
            for (int side = -spread; side <= spread; side++) {
                for (int h = 0; h < 2; h++) {
                    BlockPos p = foot.relative(f, spread + 1).relative(f.getClockWise(), side).above(h);
                    BlockState there = b.in(p) ? b.level.getBlockState(p) : Blocks.STONE.defaultBlockState();
                    if (there.canBeReplaced()) {
                        b.raw(p, pad.defaultBlockState().setValue(Fittings.FACE, f).setValue(RunFittings.PADDING, color));
                    }
                }
            }
        }
    }
}
