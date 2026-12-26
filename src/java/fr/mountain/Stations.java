package fr.mountain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * Stations and pylons of the resort lifts. In the frame of a station the line leaves towards +z: vehicles go out
 * on the right-hand track (x below zero), where one boards, and come in on the other one, where one gets off.
 */
final class Stations {
    private static final Block STEEL = Blocks.CONCRETE.lightGray(), DARK = Blocks.CONCRETE.gray(), PANE = Blocks.STAINED_GLASS_PANE.lightBlue();

    private Stations() {
    }

    static void build(Building b, Resort d, Resort.Struct s) {
        Resort.Lift lift = d.lifts.get(s.arg() / 2);
        Ropeway line = Ropeway.of(d, lift);
        boolean low = (s.arg() & 1) == 0;
        Block paint = BuiltInRegistries.BLOCK.getValue(Identifier.parse(DyeColor.byId(lift.color()) + "_concrete"));
        switch (line.kind.family) {
            case CHAIR -> {
                if (LiftPlanner.axis(lift) == null) {
                    open(b, line, low, paint);
                } else {
                    chairs(b, line, low, paint);
                }
            }
            case CABIN -> hall(b, line, low, paint);
            case TOW -> tow(b, line, low, paint);
            case BELT -> belt(b, line, low, paint);
            case RAIL -> rail(b, line, low, paint);
        }
    }

    // ---- Chairlifts: snow from the queue to the slope -------------------------------------------------
    private static void chairs(Building b, Ropeway line, boolean low, Block paint) {
        double g = line.gauge, h = line.width() / 2;
        int out = (int) Math.ceil(g + h), wide = out + 7, shell = (int) Math.ceil(g) + 1, end = (int) Math.round(line.kind.usualZone());
        b.plot(-wide, -12, wide, 14, 4, 11, Blocks.SNOW_BLOCK);
        b.box(-wide, -1, -12, wide, -1, 14, Blocks.SNOW_BLOCK);
        // Skis stay on: the whole floor is groomed snow.
        b.box(-wide, 0, -12, wide, 0, 14, Mountain.piste);
        if (line.kind.motion == LiftKind.Motion.FIXED) {
            portal(b, paint);
        } else {
            shell(b, shell, end, paint);
        }
        if (low) {
            int near = (int) Math.floor(-g - h + .8), far = (int) Math.ceil(-g + h - .8) - 1;
            for (int z = 2; z <= 5; z++) {
                b.box(Math.min(near, far), 0, z, Math.max(near, far), 0, z, Mountain.mat);
            }
            lanes(b, -out - 1, 6, 2, 5);
            b.board(-out - 3, 1, 7, Building.S, 5, "▲", line.name, "Keep your skis on", 0);
        } else {
            ramp(b, (int) Math.floor(g), out);
            b.board(out + 2, 1, 6, Building.S, 5, "▼", line.name, "Lift the bar and glide away", 0);
        }
        hut(b, low ? out + 2 : -out - 6, 0, paint);
    }

    /** Station of a line that lies across the grid: a wheel on a single mast, and mats that follow the cable whatever its direction. */
    private static void open(Building b, Ropeway line, boolean low, Block paint) {
        double g = line.gauge, h = line.width() / 2;
        int out = (int) Math.ceil(g + h), wide = out + 8;
        b.plot(-wide, -13, wide, 15, 4, 11, Blocks.SNOW_BLOCK);
        b.box(-wide, -1, -13, wide, -1, 15, Blocks.SNOW_BLOCK);
        b.box(-wide, 0, -13, wide, 0, 15, Mountain.piste);
        b.box(0, 1, 0, 0, 5, 0, STEEL);
        b.box(-1, 6, -1, 1, 6, 1, paint);
        b.box(0, 6, -2, 0, 6, 2, DARK);
        b.box(-2, 6, 0, 2, 6, 0, DARK);
        if (low) {
            int floor = b.at(0, 0, 0).getY();
            for (double s = 1.5; s <= 5.5; s += .4) {
                LiftTrack.Spot p = line.track.at(s);
                double yaw = Math.toRadians(p.yaw()), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
                for (double k = -h + .4; k <= h - .4; k += .4) {
                    b.raw(BlockPos.containing(p.x() + rx * k, floor, p.z() + rz * k), Mountain.mat.defaultBlockState());
                }
            }
            LiftTrack.Spot p = line.track.at(3.5);
            double yaw = Math.toRadians(p.yaw()), away = h + 1.6;
            Direction face = Direction.fromYRot(p.yaw() + 90);
            b.raw(BlockPos.containing(p.x() - Math.cos(yaw) * away, floor + 1, p.z() - Math.sin(yaw) * away), Mountain.blocks.get("lift_gate").defaultBlockState().setValue(LiftGate.FACE, face));
            b.board(-out - 3, 1, -5, Building.N, 5, "▲", line.name, "Keep your skis on", 0);
        } else {
            ramp(b, (int) Math.floor(g), out);
            b.board(out + 3, 1, -4, Building.S, 5, "▼", line.name, "Lift the bar and glide away", 0);
        }
        hut(b, -out - 7, -12, paint);
    }

    /** Casing of a detachable chairlift: it covers the wheel and the launching rail, on two legs. */
    private static void shell(Building b, int half, int end, Block paint) {
        for (int z = -half; z <= end; z++) {
            int cut = z < -half + 2 ? half - 1 - (z + half) : z > end - 1 ? 1 : 0;
            for (int x = -half; x <= half; x++) {
                if (Math.abs(x) > half - cut) {
                    continue;
                }
                boolean edge = Math.abs(x) == half - cut || z == -half || z == end;
                b.set(x, 5, z, edge ? paint : DARK);
                b.set(x, 6, z, edge ? Blocks.CONCRETE.white() : Blocks.AIR);
                if (!edge) {
                    b.set(x, 7, z, Blocks.SMOOTH_QUARTZ_SLAB);
                }
            }
        }
        for (int z = 0; z <= end - 2; z += 3) {
            b.set(-half, 6, z, Blocks.STAINED_GLASS.lightBlue());
            b.set(half, 6, z, Blocks.STAINED_GLASS.lightBlue());
        }
        b.box(0, 6, -1, 0, 6, 1, Blocks.IRON_BLOCK);
        for (int z : new int[]{3, end - 2}) {
            b.box(0, 1, z, 0, 4, z, STEEL);
            b.box(0, 6, z, 0, 6, z, STEEL);
        }
    }

    /** Fixed-grip chairlift: the wheel hangs from a plain steel frame. */
    private static void portal(Building b, Block paint) {
        b.box(0, 1, 2, 0, 5, 2, STEEL);
        b.box(0, 5, -2, 0, 5, 3, DARK);
        b.box(0, 6, -1, 0, 6, 1, paint);
        b.set(0, 1, 3, Blocks.IRON_BLOCK);
    }

    /** Lanes of a queue, side by side, each ending at a gate on the edge of the boarding line. */
    private static void lanes(Building b, int x, int deep, int z1, int z2) {
        Block rope = Mountain.blocks.get("queue_barrier");
        for (int k = 0; k < deep; k++) {
            b.set(x - k, 1, z1 - 1, rope);
            b.set(x - k, 1, z2 + 1, rope);
            if (k > 0 && k < deep - 1) {
                b.set(x - k, 1, (z1 + z2) / 2, rope);
            }
        }
        BlockState gate = Mountain.blocks.get("lift_gate").defaultBlockState().setValue(LiftGate.FACE, Direction.WEST);
        b.set(x, 1, z1, gate);
        b.set(x, 1, z2, gate);
    }

    /** Way off at the top: the snow falls away gently behind the wheel, wide enough for a full chair. */
    private static void ramp(Building b, int from, int out) {
        for (int k = 0; k < 13; k++) {
            int z = -5 - k, eighths = Math.max(0, 16 - 2 * (k + 1));
            for (int x = -out; x <= out + 4; x++) {
                for (int y = 0; y >= -2; y--) {
                    int left = eighths - 8 * (2 + y) + 8;
                    if (left >= 8) {
                        b.set(x, y, z, Mountain.piste);
                    } else if (left > 0) {
                        b.set(x, y, z, Mountain.groomed.defaultBlockState().setValue(SnowLayerBlock.LAYERS, left));
                    } else {
                        b.set(x, y, z, Blocks.AIR);
                    }
                }
                if (k >= 8) {
                    // Past the platform the ramp meets the natural snow, two blocks lower.
                    b.box(x, 1, z, x, 2, z, Blocks.AIR);
                }
            }
        }
        for (int z = -4; z <= 8; z++) {
            b.set(out + 5, 1, z, Mountain.blocks.get("safety_net"));
        }
    }

    private static BlockState machine(Direction face) {
        return Mountain.blocks.get("ticket_machine").defaultBlockState().setValue(TicketMachine.FACE, face);
    }

    /** Cabin of the attendant, four by four, with a view of the boarding line. */
    private static void hut(Building b, int x, int z, Block paint) {
        b.box(x, 0, z, x + 4, 0, z + 4, Blocks.SPRUCE_PLANKS);
        b.walls(x, 1, z, x + 4, 3, z + 4, Blocks.STRIPPED_SPRUCE_LOG);
        b.clear(x + 1, 1, z + 1, x + 3, 3, z + 3);
        for (int k = 1; k <= 3; k++) {
            b.set(x, 2, z + k, PANE);
            b.set(x + 4, 2, z + k, PANE);
            b.set(x + k, 2, z + 4, PANE);
        }
        b.box(x - 1, 4, z - 1, x + 5, 4, z + 5, paint);
        b.box(x, 5, z, x + 4, 5, z + 4, Blocks.SNOW);
        b.set(x + 4, 5, z + 4, Mountain.blocks.get("pylon_tube"));
        b.set(x + 4, 6, z + 4, Mountain.blocks.get("anemometer"));
        b.set(x + 1, 1, z + 2, Outbuildings.facing("electric_cabinet", Direction.EAST));
        b.door(x + 2, 1, z, Building.N, Blocks.SPRUCE_DOOR);
        b.set(x + 2, 1, z + 3, Mountain.blocks.get("control_desk"));
        b.set(x + 3, 1, z + 3, Blocks.BARREL);
        b.set(x + 4, 1, z - 1, machine(Direction.NORTH));
        b.set(x + 1, 1, z + 3, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        b.lamp(x + 2, 3, z + 2);
    }

    // ---- Gondolas and cable cars: a hall on the level ------------------------------------------------
    private static void hall(Building b, Ropeway line, boolean low, Block paint) {
        double g = line.gauge, h = line.width() / 2;
        boolean jig = line.kind.motion == LiftKind.Motion.JIG_BACK;
        int out = (int) Math.ceil(g + h), wide = out + 4, back = -(int) Math.ceil(jig ? line.depth() / 2 + 3 : g + h + 3);
        int front = (int) Math.round(line.kind.usualZone()) + 1, roof = (int) Math.ceil(line.hang() + 1.15 + rise(line, low, front + 2)) + 2;
        b.plot(-wide - 1, back - 1, wide + 1, front + 1, 4, roof + 5, Blocks.STONE);
        b.box(-wide, 0, back, wide, 0, front, Blocks.POLISHED_ANDESITE);
        for (int z = back; z <= front; z++) {
            boolean post = (z - back) % 5 == 0 || z == front;
            for (int x : new int[]{-wide, wide}) {
                b.box(x, 1, z, x, roof - 1, z, post ? Blocks.STRIPPED_SPRUCE_LOG : PANE);
                if (!post) {
                    b.set(x, 1, z, Blocks.STONE_BRICKS);
                }
            }
        }
        for (int x = -wide + 1; x < wide; x++) {
            b.box(x, 1, back, x, roof - 1, back, PANE);
            b.set(x, 1, back, Blocks.STONE_BRICKS);
            if (Math.abs(x) > out) {
                b.box(x, 1, front, x, roof - 1, front, PANE);
            }
        }
        // Ways in on the boarding side, ways out on the other, three blocks wide.
        for (int side : new int[]{-1, 1}) {
            b.clear(side * wide, 1, 1, side * wide, 3, 3);
        }
        b.box(-wide - 1, roof, back - 1, wide + 1, roof, front + 1, Blocks.DARK_OAK_PLANKS);
        b.box(-wide, roof + 1, back, wide, roof + 1, front, Blocks.SNOW_BLOCK);
        for (int x = -wide - 1; x <= wide + 1; x++) {
            b.set(x, roof, front + 1, paint);
            b.set(x, roof, back - 1, paint);
        }
        b.box(-1, roof - 1, -1, 1, roof - 1, 1, Blocks.IRON_BLOCK);
        int edge = out + 1;
        for (int z = jig ? -1 : 1; z <= (jig ? 1 : 5); z++) {
            b.set(-edge, 0, z, Mountain.mat);
            if (jig) {
                b.set(edge, 0, z, Mountain.mat);
            }
        }
        BlockState gate = Mountain.blocks.get("lift_gate").defaultBlockState().setValue(LiftGate.FACE, Direction.WEST);
        b.set(-edge - 1, 1, jig ? -2 : 0, gate);
        if (jig) {
            b.set(edge + 1, 1, -2, gate.setValue(LiftGate.FACE, Direction.EAST));
        }
        for (int x : new int[]{-wide + 1, wide - 1}) {
            for (int z = back + 2; z < front; z += 5) {
                b.lamp(x, roof - 1, z);
            }
        }
        b.set(-wide + 1, 1, back + 1, Mountain.blocks.get("control_desk"));
        b.set(-wide + 2, 1, back + 1, Blocks.BARREL);
        b.set(wide - 1, 1, back + 1, Outbuildings.facing("electric_cabinet", Direction.SOUTH));
        b.set(wide - 2, 1, back + 1, Outbuildings.facing(low ? "drive_unit" : "tension_unit", Direction.SOUTH));
        b.set(wide, roof + 2, back, Mountain.blocks.get("anemometer"));
        if (low) {
            b.set(-wide + 1, 1, 5, machine(Direction.EAST));
            b.set(-wide + 3, 1, back + 1, Mountain.blocks.get("control_room").defaultBlockState().setValue(ControlDesk.FACE, Direction.SOUTH));
        }
        b.board(-wide - 1, 1, 5, Building.W, 5, low ? "▲" : "▼", line.name, low ? "Step on the mats" : "Ride down too", 0);
        b.board(wide + 1, 1, 5, Building.E, 5, "i", line.name, "Way out", 0);
    }

    /** How much higher the cable is a few metres out of a station, when it climbs from there. */
    private static double rise(Ropeway line, boolean low, double away) {
        double at = low ? away : line.track.top - away;
        return Math.max(0, line.track.at(at).y() - line.heads[low ? 0 : line.heads.length - 1].y());
    }

    // ---- Drag lifts and carpets ----------------------------------------------------------------------
    private static void tow(Building b, Ropeway line, boolean low, Block paint) {
        b.plot(-8, -8, 8, 8, 3, 9, Blocks.SNOW_BLOCK);
        b.box(-8, 0, -8, 8, 0, 8, Mountain.piste);
        b.box(0, 1, 0, 0, 6, 0, STEEL);
        b.box(0, 6, -1, 0, 6, 1, DARK);
        b.set(0, 7, 0, paint);
        if (low) {
            for (int z = 1; z <= 3; z++) {
                b.set(-2, 0, z, Mountain.mat);
            }
            lanes(b, -4, 4, 1, 3);
            b.board(-6, 1, 6, Building.S, 5, "▲", line.name, "Stay upright and let it pull", 0);
        } else {
            b.board(6, 1, -5, Building.N, 5, "▼", line.name, "Let go here", 0);
        }
        hut(b, 4, low ? -4 : 2, paint);
    }

    private static void belt(Building b, Ropeway line, boolean low, Block paint) {
        b.plot(-6, -7, 6, 4, 3, 7, Blocks.SNOW_BLOCK);
        b.box(-6, 0, -7, 6, 0, 4, Mountain.piste);
        if (low) {
            b.box(-1, 0, -2, 1, 0, 0, Mountain.mat);
            b.board(-3, 1, -4, Building.N, 5, "▲", line.name, "Stand still on the belt", 0);
        } else {
            b.board(3, 1, -4, Building.S, 5, "■", line.name, "Way off", 0);
        }
        b.box(low ? 3 : -5, 1, -3, low ? 5 : -3, 1, -1, paint);
        b.set(low ? 4 : -4, 2, -2, Mountain.blocks.get("control_desk"));
    }

    // ---- Funiculars and rack railways ----------------------------------------------------------------
    private static void rail(Building b, Ropeway line, boolean low, Block paint) {
        int half = (int) Math.ceil(line.depth() / 2) + 2, zone = (int) Math.round(line.kind.usualZone()), out = (int) Math.ceil(line.width() / 2);
        int lane = line.cover ? (int) Math.ceil(line.gauge + line.width() / 2) : out, wide = lane + 5;
        b.plot(-wide - 1, -half, wide + 1, zone, 4, 10, Blocks.STONE);
        b.box(-wide, 0, -half, wide, 0, zone, Blocks.SMOOTH_STONE);
        // The track lies in a trench between the platforms.
        b.clear(-lane, 0, -half + 1, lane, 0, zone);
        b.box(-lane, -1, -half + 1, lane, -1, zone, Blocks.GRAVEL);
        for (int z = -half; z <= zone; z += 4) {
            for (int x : new int[]{-wide, wide}) {
                b.box(x, 1, z, x, 5, z, Blocks.STRIPPED_SPRUCE_LOG);
            }
        }
        b.box(-wide - 1, 6, -half, wide + 1, 6, zone, paint);
        b.box(-wide, 7, -half, wide, 7, zone, Blocks.SNOW_BLOCK);
        for (int z = -half + 2; z < zone; z += 4) {
            b.lamp(-wide + 1, 5, z);
            b.lamp(wide - 1, 5, z);
        }
        for (int z = -2; z <= 2; z++) {
            b.set(-lane - 1, 0, z, Mountain.mat);
            b.set(lane + 1, 0, z, Mountain.mat);
        }
        BlockState gate = Mountain.blocks.get("lift_gate").defaultBlockState().setValue(LiftGate.FACE, Direction.WEST);
        b.set(-lane - 2, 1, -3, gate);
        b.set(lane + 2, 1, -3, gate.setValue(LiftGate.FACE, Direction.EAST));
        b.set(-wide + 1, 1, -half + 1, Mountain.blocks.get("control_desk"));
        b.set(-wide + 1, 1, -half + 3, machine(Direction.EAST));
        b.board(-wide + 1, 1, 5, Building.S, 5, low ? "▲" : "▼", line.name, "Board from either platform", 0);
    }

    // ---- Along the line ------------------------------------------------------------------------------
    static void pylons(WorldGenLevel level, int x0, int z0, long seed, Resort d) {
        for (Resort.Lift l : d.lifts) {
            if (!l.near(x0 + 8, z0 + 8, 22)) {
                continue;
            }
            Ropeway line = Ropeway.of(d, l);
            if (l.car().ground()) {
                cutting(level, x0, z0, seed, l, line);
            }
            if (l.car().family == LiftKind.Family.BELT) {
                continue;
            }
            for (LiftTrack.Head h : line.heads) {
                int x = (int) Math.floor(h.x()), z = (int) Math.floor(h.z());
                if (!h.station() && Math.abs(x - x0 - 8) <= 14 && Math.abs(z - z0 - 8) <= 14) {
                    Building b = new Building(level, x0, z0, x, 0, z, 0, seed);
                    int ground = Landmarks.ground(seed, x, z);
                    pylon(b, line, x, z, h.y(), ground);
                    if (!l.car().ground() && Slopeside.padded(d, x, z)) {
                        Outbuildings.padding(b, new BlockPos(x, ground + 1, z), l.car().family == LiftKind.Family.TOW ? 0 : h.y() - ground > 24 ? 2 : 1, 2);
                    }
                    b.finish();
                }
            }
        }
    }

    /** Belts and rails need their bed: snow or rock standing in the way is dug out, with banks on both sides. */
    private static void cutting(WorldGenLevel level, int x0, int z0, long seed, Resort.Lift l, Ropeway line) {
        boolean belt = line.kind.family == LiftKind.Family.BELT;
        double half = belt ? 1.3 : line.gauge + line.width() / 2 + .8, length = l.length();
        double dx = (l.x2() - l.x1()) / length, dz = (l.z2() - l.z1()) / length, zone = line.kind.usualZone() + 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                double s = (x - l.x1()) * dx + (z - l.z1()) * dz, off = Math.abs((x - l.x1()) * dz - (z - l.z1()) * dx);
                if (s < zone || s > length - zone || off > half + 12) {
                    continue;
                }
                double rail = height(line, s);
                int bed = (int) Math.floor(rail - (belt ? .05 : .5) + 1.4 * Math.max(0, off - half)), ground = Landmarks.ground(seed, x, z);
                if (belt && off <= half ? ground + 1 < bed : ground < bed) {
                    continue;
                }
                BlockState skin = level.getBlockState(p.set(x, ground, z));
                for (int y = bed; y <= ground + 1; y++) {
                    level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
                if (off <= half) {
                    level.setBlock(p.set(x, bed - 1, z), (belt ? Mountain.piste : Blocks.GRAVEL).defaultBlockState(), 2);
                } else if (!skin.isAir()) {
                    level.setBlock(p.set(x, bed - 1, z), skin, 2);
                }
            }
        }
    }

    /** Height of the track at a distance from the lower station. */
    private static double height(Ropeway line, double s) {
        LiftTrack.Head a = line.heads[0];
        double before = 0;
        for (int k = 1; k < line.heads.length; k++) {
            LiftTrack.Head b = line.heads[k];
            double at = Math.hypot(b.x() - line.heads[0].x(), b.z() - line.heads[0].z());
            if (s <= at || k == line.heads.length - 1) {
                return a.y() + (b.y() - a.y()) * Math.max(0, Math.min(1, (s - before) / (at - before)));
            }
            before = at;
            a = b;
        }
        return a.y();
    }

    /** A mast on its footing: thick below the vehicles, a single tube between the two tracks. */
    private static void pylon(Building b, Ropeway line, int x, int z, double cable, int ground) {
        int top = (int) Math.floor(cable);
        if (line.kind.ground()) {
            for (int y = ground + 1; y < top; y++) {
                b.raw(new BlockPos(x, y, z), STEEL.defaultBlockState());
            }
            return;
        }
        int thick = (int) Math.floor(cable - line.hang() - 2.5);
        boolean tall = top - ground > 24;
        for (int y = ground - 3; y <= top; y++) {
            boolean footing = y <= ground + 1;
            BlockState m = (footing ? Blocks.STONE_BRICKS : tall && y > top - 9 && y / 3 % 2 == 0 ? Blocks.CONCRETE.red() : STEEL).defaultBlockState();
            b.raw(new BlockPos(x, y, z), m);
            int spread = line.kind.family == LiftKind.Family.TOW ? 0 : footing ? tall ? 2 : 1 : y < thick && top - ground > 16 ? 1 : 0;
            for (int i = -spread; i <= spread; i++) {
                for (int j = -spread; j <= spread; j++) {
                    boolean corner = Math.abs(i) == spread && Math.abs(j) == spread;
                    if ((i != 0 || j != 0) && (footing || !corner || tall && y < ground + (thick - ground) * .6)) {
                        b.raw(new BlockPos(x + i, y, z + j), m);
                    }
                }
            }
            if (!footing && line.kind.family != LiftKind.Family.TOW && y < top) {
                b.raw(new BlockPos(x, y, z + (y < thick && top - ground > 16 ? 2 : 1)), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            }
        }
        b.raw(new BlockPos(x, top + 1, z), STEEL.defaultBlockState());
        if (tall) {
            b.raw(new BlockPos(x, top + 2, z), Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
    }

    /** The woods are cut along the line, as wide as the vehicles, once the trees have grown. */
    static void clearing(WorldGenLevel level, int x0, int z0, long seed, Resort d) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (Resort.Lift l : d.lifts) {
            if (!l.near(x0 + 8, z0 + 8, 36)) {
                continue;
            }
            Ropeway line = Ropeway.of(d, l);
            double half = line.gauge + line.width() / 2 + 1.6;
            for (int x = x0 - 8; x < x0 + 24; x++) {
                for (int z = z0 - 8; z < z0 + 24; z++) {
                    if (!l.near(x, z, half)) {
                        continue;
                    }
                    int g = Landmarks.ground(seed, x, z);
                    for (int y = g - 16; y < g + 34 && y < level.getMaxY() + 1; y++) {
                        BlockState s = level.getBlockState(p.set(x, y, z));
                        if (s.is(BlockTags.LEAVES) || s.is(BlockTags.OVERWORLD_NATURAL_LOGS)) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
    }
}
