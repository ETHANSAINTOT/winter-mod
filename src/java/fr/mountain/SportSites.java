package fr.mountain;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.core.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

/** Bases and equipment of the sports around a village: courses, walls, canyons, rafts, trails. */
final class SportSites {
    private SportSites() {
    }

    static void helipad(Building b, boolean small) {
        int r = small ? 3 : 6;
        if (!small) {
            b.plot(-7, -7, 7, 7, 4, 8, Blocks.STONE);
        }
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double q = Math.hypot(x, z);
                if (q > r + .4) {
                    continue;
                }
                boolean h = Math.abs(x) == (small ? 1 : 2) && Math.abs(z) <= (small ? 1 : 2) || z == 0 && Math.abs(x) <= (small ? 1 : 2);
                if (small) {
                    b.onGround(x, 0, z, q > r - .7 ? Blocks.CONCRETE.yellow() : h ? Blocks.CONCRETE.white() : Blocks.CONCRETE.gray());
                } else {
                    b.set(x, 0, z, x == 0 && z == 0 ? Mountain.blocks.get("helipad")
                        : q > r - .7 ? Blocks.CONCRETE.yellow() : h ? Blocks.CONCRETE.white() : Blocks.CONCRETE.gray());
                }
            }
        }
        for (int k = 1; !small && k <= 3; k++) {
            b.set(7, k, -7, Blocks.IRON_BARS);
        }
        if (!small) {
            b.set(7, 4, -7, Mountain.blocks.get("windsock"));
        }
        if (!small) {
            // The machine itself, parked beside the pad centre.
            for (int z = -4; z <= -1; z++) {
                for (int x = -1; x <= 1; x++) {
                    b.set(x - 3, 2, z, Blocks.CONCRETE.red());
                    b.set(x - 3, 3, z, z == -1 ? Blocks.STAINED_GLASS.lightBlue() : Blocks.CONCRETE.red());
                }
            }
            for (int x : new int[] {-4, -2}) {
                for (int z = -4; z <= -1; z++) {
                    b.set(x, 1, z, Blocks.IRON_BARS);
                }
            }
            for (int z = -7; z <= -5; z++) {
                b.set(-3, 3, z, Blocks.CONCRETE.white());
            }
            b.set(-3, 4, -7, Blocks.CONCRETE.red());
            b.set(-3, 4, -3, Blocks.IRON_CHAIN);
            for (int q = -3; q <= 3; q++) {
                b.slab(-3 + q, 5, -3, Blocks.POLISHED_BLACKSTONE_SLAB, false);
                b.slab(-3, 5, -3 + q, Blocks.POLISHED_BLACKSTONE_SLAB, false);
            }
            b.board(3, 1, 6, Building.S, 5, "H", "Heliport", "Click the centre", 0);
        }
    }

    static void canyonBase(Building b, Resort d) {
        Houses.chalet(b, 6, 6, 1, true);
        // Drying racks of wetsuits and ropes.
        for (int x = -9; x <= -7; x++) {
            b.onGround(x, 2, 4, Blocks.SPRUCE_FENCE);
        }
        b.mannequin(-8, 1, 6, 0, "water_helmet", "wetsuit_jacket", "wetsuit_trousers", "wetsuit_boots");
        b.chest(8, 1, 3, Building.S, "water_shop");
        b.board(3, 1, 9, Building.S, 5, "i", "Canyon base", names(d, Resort.Type.CANYON), 0);
        b.sign(3, 2, 7, Building.S, DyeColor.CYAN, "Canyoning", "Wetsuit,", "harness, helmet", "required");
    }

    private static String names(Resort d, Resort.Type t) {
        int n = 0;
        for (var p : d.paths) {
            if (p.type == t) {
                n++;
            }
        }
        return T.pack(t == Resort.Type.CANYON ? "%s descents" : "%s rivers", n);
    }

    /** River base: boat shed, landing stage and a rack of rafts. */
    static void raftBase(Building b, Resort.Struct s) {
        b.plot(-8, -6, 8, 6, 3, 11, Blocks.DIRT);
        b.box(-6, 0, -5, 6, 0, 2, Blocks.SPRUCE_PLANKS);
        for (int x = -6; x <= 6; x += 4) {
            for (int z : new int[] {-5, 2}) {
                b.box(x, 1, z, x, 4, z, Blocks.SPRUCE_LOG);
            }
        }
        for (int x = -6; x <= 6; x++) {
            for (int y = 1; y <= 4; y++) {
                if (x % 4 != 2 && x % 4 != -2) {
                    b.set(x, y, -5, Blocks.SPRUCE_PLANKS);
                }
            }
        }
        for (int z = -4; z <= 1; z++) {
            for (int y = 1; y <= 3; y++) {
                b.set(-6, y, z, y == 2 && z == -1 ? Blocks.GLASS_PANE : Blocks.SPRUCE_PLANKS);
            }
        }
        b.roof(-6, 6, -5, 2, 5, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_PLANKS);
        // Rafts stacked on racks.
        for (int k = 0; k < 2; k++) {
            for (int x = 2; x <= 5; x++) {
                for (int z = -4; z <= -3; z++) {
                    b.slab(x, 1 + k, z, k == 0 ? Blocks.CUT_COPPER_SLAB.weathering().unaffected() : Blocks.CUT_RED_SANDSTONE_SLAB, false);
                }
            }
        }
        b.chest(-4, 1, -4, Building.S, "water_shop");
        b.set(-5, 1, -4, Blocks.BARREL);
        b.set(-5, 1, 0, Blocks.CRAFTING_TABLE);
        b.mannequin(-2, 1, -3, 0, "water_helmet", "life_jacket", "wetsuit_trousers", "wetsuit_boots");
        b.lamp(0, 4, 0);
        for (int y = 5; y <= 8; y++) {
            b.set(0, y, 0, Blocks.IRON_CHAIN);
        }
        if (s.arg() == -2) {
            b.board(3, 1, 5, Building.S, 5, "i", "Rafting base", "Start: see the altimeter", 0);
            b.animal(EntityTypes.VILLAGER, 0, 1, -2);
            return;
        }
        // Landing stage towards the water.
        int pier = 6;
        for (int wet = 0; pier < 28 && wet < 3; pier++) {
            BlockPos q = b.at(0, 0, pier);
            var a = Alps.sample(b.seed, q.getX(), q.getZ());
            if (a.water() > a.ground()) {
                wet++;
            }
        }
        for (int z = 3; z <= pier; z++) {
            for (int x = -1; x <= 1; x++) {
                b.set(x, 0, z, Blocks.SPRUCE_PLANKS);
                for (int y = 1; y <= 3; y++) {
                    b.set(x, y, z, Blocks.AIR);
                }
            }
        }
        for (int z = 4; z <= pier; z += 4) {
            for (int x : new int[] {-2, 2}) {
                for (int y = 0; y >= -4; y--) {
                    b.set(x, y, z, Blocks.SPRUCE_LOG);
                }
                b.set(x, 1, z, Blocks.LANTERN);
            }
        }
        b.board(3, 1, 5, Building.S, 5, s.arg() < 0 ? "■" : "▶", s.name(),
            s.arg() < 0 ? "Chairlift next door" : T.pack("Launch the raft, %s seats", 4), 0);
        b.animal(EntityTypes.VILLAGER, 0, 1, -2);
    }

    // ---- Courses --------------------------------------------------------------------
    static void startHut(Building b, Resort.Struct s) {
        b.plot(-3, -3, 3, 3, 3, 7, Blocks.SNOW_BLOCK);
        b.box(-2, 0, -2, 2, 0, 2, Blocks.SPRUCE_PLANKS);
        b.walls(-2, 1, -2, 2, 3, 2, Blocks.SPRUCE_PLANKS);
        b.corners(-2, 1, -2, 2, 3, 2, Blocks.SPRUCE_LOG);
        b.box(-3, 4, -3, 3, 4, 3, Blocks.SPRUCE_SLAB);
        for (int x = -1; x <= 1; x++) {
            b.set(x, 2, 2, Blocks.GLASS_PANE);
        }
        b.set(-2, 2, 0, Blocks.GLASS_PANE);
        b.set(2, 2, 0, Blocks.GLASS_PANE);
        b.door(0, 1, -2, Building.N, Blocks.SPRUCE_DOOR);
        b.lamp(0, 3, 0);
        b.set(-1, 1, 1, Blocks.BARREL);
        b.set(1, 1, 1, Blocks.CRAFTING_TABLE);
        b.sign(1, 2, -3, Building.N, DyeColor.RED, "Start", s.name(), "Timing", "automatic");
    }

    static void courses(WorldGenLevel level, int x0, int z0, long seed, Resort d) {
        for (var p : d.paths) {
            if (p.dir >= 0) {
                for (var g : d.courses.gates(p)) {
                    if (g.x() < x0 - 6 || g.x() > x0 + 21 || g.z() < z0 - 6 || g.z() > z0 + 21) {
                        continue;
                    }
                    Gate gate = Mountain.gates.get(g.type());
                    int y = Landmarks.ground(seed, g.x(), g.z()) + 1;
                    Direction dir = Landmarks.FACE[g.dir()];
                    Building b = new Building(level, x0, z0, g.x(), y, g.z(), 0, seed);
                    for (int i = 0; i < gate.layout().length; i++) {
                        b.raw(gate.position(new BlockPos(g.x(), y, g.z()), dir, i, 1), gate.piece(dir, i));
                    }
                }
                if (p.type == Resort.Type.PARK) {
                    Direction.Axis axis = Landmarks.FACE[p.dir].getAxis();
                    for (int i = 0; i < ResortCarver.RAILS.length; i++) {
                        if (ResortCarver.RAILS[i] + 16 > p.length() - 30) {
                            continue;
                        }
                        int y = (int) Math.floor(p.point(ResortCarver.RAILS[i] - 5)[1]) + 1;
                        for (int s = 0; s < ResortCarver.RAIL_LENGTH[i]; s++) {
                            for (int w = 0; w < (i == 2 ? 2 : 1); w++) {
                                double[] q = p.point(ResortCarver.RAILS[i] + s + .5);
                                double lat = (i % 2 == 0 ? -3 : 3) + w;
                                BlockPos r = BlockPos.containing(q[0] - q[4] * lat, y, q[2] + q[3] * lat);
                                Building b = new Building(level, x0, z0, 0, 0, 0, 0, seed);
                                b.raw(r, Mountain.rail.defaultBlockState().setValue(Rail.AXIS, axis));
                                if (s == 0 || s == ResortCarver.RAIL_LENGTH[i] - 1) {
                                    for (int h = y - 1; h > Landmarks.ground(seed, r.getX(), r.getZ()); h--) {
                                        b.raw(r.atY(h), Blocks.IRON_BARS.defaultBlockState());
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!p.type.snow() || p.type == Resort.Type.TOW || p.length() < 60) {
                continue;
            }
            // Direction boards at the head of the run and half-way down.
            for (double at : p.dir >= 0 ? new double[] {0} : new double[] {26, p.length() * .5}) {
                double[] q = p.point(at);
                double lat = p.half + (p.dir >= 0 ? 3 : 2.5);
                int x = (int) Math.floor(q[0] - q[4] * lat), z = (int) Math.floor(q[2] + q[3] * lat);
                if (x < x0 || x >= x0 + 16 || z < z0 || z >= z0 + 16) {
                    continue;
                }
                var a = Alps.sample(seed, x, z);
                if (a.water() > a.ground() || a.marker() != 0) {
                    continue;
                }
                Direction face = Landmarks.FACE[ResortDraft.facing(-q[3], -q[4])];
                Building b = new Building(level, x0, z0, x, a.ground() + 1, z, 0, seed);
                boolean run = p.type == Resort.Type.RUN;
                b.board(new BlockPos(x, a.ground() + 1, z), face, run ? p.color : p.type == Resort.Type.NORDIC_TRACK ? p.color : 5,
                    run || p.type == Resort.Type.NORDIC_TRACK ? "" + p.number : "★", p.name,
                    run ? Resort.COLOURS[p.color] : (int) p.length() + " m", 0);
            }
        }
    }

    // ---- Rock and water -----------------------------------------------------------------
    /** Bolted crag: a route per sector, chains at the top, abseil anchors, a rack of gear at the foot. */
    static void crag(Building b, Resort.Crag q, Resort d) {
        int level = q.height() < 20 ? 0 : q.height() < 35 ? 1 : 3, n = 0;
        for (int u = -q.half() + 4; u <= q.half() - 4; u += 8, n++) {
            int x = -u, top = ResortCarver.wall(q, u), color = (level + n) % 6;
            // The hard routes go through a roof.
            java.util.function.IntUnaryOperator out = y -> color >= 4 && y > top * .4 && y < top * .68 ? 2 : 1;
            if (color >= 4) {
                for (int y = (int) (top * .4) + 1; y < top * .68; y++) {
                    for (int dx = -3; dx <= 3; dx++) {
                        var q2 = b.at(x + dx, y, 0);
                        b.set(x + dx, y, 1,
                            Strata.rock(Alps.sample(b.seed, q2.getX(), q2.getZ()), q2.getY(), b.seed, q2.getX(), q2.getZ()));
                    }
                }
            }
            b.route(x - 1, 1, top, color, 2, out);
            b.set(x + 2, top + 1, -1, Mountain.blocks.get("abseil_anchor").defaultBlockState());
            b.set(x + 2, top + 1, -2, Blocks.AIR);
            b.board(x + 2, 1, 3, Building.S, color <= 0 ? 4 : color == 1 ? 0 : color == 2 ? 1 : color == 3 ? 2 : 3,
                ClimbingHold.GRADES[color], ClimbingHold.ROUTE_COLOURS[color], top + " m", 0);
        }
        // Zigzag ladder at the side for walking down.
        int x = q.half() - 1, top = ResortCarver.wall(q, -x);
        for (int y = 1; y <= top; y++) {
            b.facing(x, y, 1, Blocks.LADDER, Building.S);
        }
        for (int k : new int[] {-6, 6}) {
            b.stairs(k, 1, 7, Blocks.SPRUCE_STAIRS, Building.S);
            b.stairs(k + 1, 1, 7, Blocks.SPRUCE_STAIRS, Building.S);
        }
        b.chest(0, 1, 7, Building.N, "water_shop");
        b.board(3, 1, 8, Building.S, 5, "i", q.name(), T.pack("%s routes", n) + " • Abseil", 0);
    }

    /** Dry stance at the lip of a fall, with its anchor or its springboard. */
    static void ledge(Building b, Resort.Struct s) {
        boolean rope = s.kind().equals("abseil_anchor");
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 2; z++) {
                for (int y = 0; y >= -6; y--) {
                    BlockPos p = b.at(x, y, z);
                    if (y < 0 && p.getY() <= b.ground(x, z)) {
                        break;
                    }
                    b.set(x, y, z, y == 0 ? (b.hash(x, z) > .2 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE) : Blocks.STONE);
                }
                for (int y = 1; y <= 3; y++) {
                    b.set(x, y, z, Blocks.AIR);
                }
            }
        }
        if (rope || s.arg() >= 9) {
            b.set(0, 1, 0, Mountain.blocks.get("abseil_anchor").defaultBlockState());
        }
        if (!rope) {
            b.slab(0, 0, 3, Blocks.SPRUCE_SLAB, true);
            b.slab(0, 0, 4, Blocks.SPRUCE_SLAB, true);
        }
        b.board(-1, 1, -1, Building.N, 5, rope ? "R" : "S", rope ? "Abseil" : "Jump", s.arg() + " m", 0);
    }

    static void canyonGate(Building b, Resort d, Resort.Struct s) {
        var p = d.paths.get(s.arg());
        int ropes = 0, jumps = 0, slides = 0;
        byte last = -1;
        for (byte k : p.stage) {
            if (k != last) {
                if (k == Resort.ABSEIL_STAGE) {
                    ropes++;
                }
                if (k == Resort.JUMP_STAGE) {
                    jumps++;
                }
                if (k == Resort.SLIDE_STAGE) {
                    slides++;
                }
            }
            last = k;
        }
        for (int x : new int[] {-2, 2}) {
            for (int h = 1; h <= 4; h++) {
                b.onGround(x, h, 0, Blocks.SPRUCE_LOG);
            }
        }
        int y = Math.max(b.ground(-2, 0), b.ground(2, 0)) + 5 - b.oy;
        for (int x = -3; x <= 3; x++) {
            b.log(x, y, 0, Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X);
        }
        b.sign(0, y, 1, Building.S, DyeColor.CYAN, s.name(), T.pack("%s abseils", ropes), T.pack("%s jumps", jumps),
            T.pack("%s slides", slides));
        b.sign(0, y, -1, Building.N, DyeColor.CYAN, s.name(), T.pack("%s abseils", ropes), T.pack("%s jumps", jumps),
            T.pack("%s slides", slides));
        BlockPos q = b.at(3, 0, -1);
        b.board(q.atY(b.ground(3, -1) + 1), Building.N, 5, "▼", s.name(),
            T.pack("%s m drop", (int) (p.level[0] - p.level[p.level.length - 1])), 0);
    }

    // ---- Trails and summits --------------------------------------------------------------
    static void bench(Building b) {
        for (int x = 0; x <= 1; x++) {
            b.onGround(x, 1, 0, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        }
        b.onGround(2, 1, 0, Blocks.SPRUCE_FENCE);
        b.onGround(2, 2, 0, Blocks.LANTERN);
    }

    static void waymark(Building b, Resort d, Resort.Struct s) {
        Resort.Path t = null;
        for (var p : d.paths) {
            if (p.type == Resort.Type.TRAIL && p.name.equals(s.name())) {
                t = p;
            }
        }
        int up = t == null ? 0 : s.arg();
        BlockPos p = b.at(0, 0, 0);
        b.board(p.atY(b.ground(0, 0) + 1), Building.S, 4, "▲", s.name(), T.pack("summit %s", "+" + up + " m"), 0);
    }

    static void summitCross(Building b, String name) {
        b.box(-1, 0, -1, 1, 0, 1, Blocks.STONE_BRICKS);
        b.set(0, 1, 0, Blocks.CHISELED_STONE_BRICKS);
        for (int y = 2; y <= 8; y++) {
            b.set(0, y, 0, Blocks.STRIPPED_SPRUCE_LOG);
        }
        for (int x = -2; x <= 2; x++) {
            if (x != 0) {
                b.log(x, 6, 0, Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X);
            }
        }
        for (int[] o : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            b.set(o[0], 1, o[1], Blocks.LANTERN);
        }
        b.post(0, 1, 2, 0, DyeColor.YELLOW, "✝ " + name, Landmarks.altitude(b.oy), "Guest book", "of the summit");
    }

    static void table(Building b, Resort d) {
        b.box(-1, 0, -1, 1, 0, 1, Blocks.POLISHED_ANDESITE);
        b.set(0, 1, 0, Blocks.STONE_BRICK_WALL);
        b.set(0, 2, 0, Blocks.CARTOGRAPHY_TABLE);
        b.board(2, 1, 0, Building.S, 5, "▲", d.name, Landmarks.altitude(d.yp), 0);
        b.stairs(0, 1, -3, Blocks.SPRUCE_STAIRS, Building.N);
        b.stairs(1, 1, -3, Blocks.SPRUCE_STAIRS, Building.N);
    }

    static void lookout(Building b, Resort d, int face) {
        b.box(-3, 0, -2, 3, 0, 2, Blocks.SPRUCE_PLANKS);
        for (int x = -3; x <= 3; x++) {
            b.set(x, 1, 2, Blocks.SPRUCE_FENCE);
        }
        for (int x : new int[] {-3, 3}) {
            b.set(x, 1, 1, Blocks.SPRUCE_FENCE);
            b.set(x, 2, 2, Blocks.LANTERN);
        }
        String[] cap = {"South", "West", "North", "East"};
        b.board(0, 1, -2, Building.N, 5, "⌖", "Lookout", T.pack("View %s", cap[face]), 0);
    }

    /** High camp of the giants: tents behind a wall of snow, prayer flags, oxygen. */
    static void camp(Building b, Resort.Struct s) {
        b.plot(-9, -5, 9, 6, 3, 6, Blocks.STONE);
        VillageStreets.tent(b, s.arg());
        for (int x = -9; x <= 9; x++) {
            b.set(x, 1, -5, Blocks.SNOW_BLOCK);
            if (x % 2 == 0) {
                b.set(x, 2, -5, Blocks.SNOW_BLOCK);
            }
        }
        for (int x : new int[] {-9, 9}) {
            for (int h = 1; h <= 4; h++) {
                b.set(x, h, 5, Blocks.SPRUCE_FENCE);
            }
        }
        for (int x = -8; x <= 8; x++) {
            b.set(x, 4, 5, new Block[] {Blocks.STAINED_GLASS_PANE.blue(), Blocks.STAINED_GLASS_PANE.white(), Blocks.STAINED_GLASS_PANE.red(),
                Blocks.STAINED_GLASS_PANE.lime(), Blocks.STAINED_GLASS_PANE.yellow()}[Math.floorMod(x, 5)]);
        }
        b.chest(6, 1, 6, Building.N, "camp");
        b.board(3, 1, 6, Building.S, 5, "▲", T.pack("%s Camp", s.name()), Landmarks.altitude(b.oy), 0);
    }
}
