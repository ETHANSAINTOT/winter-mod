package fr.mountain;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.*;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import static fr.mountain.Relief.Biome.*;

/**
 * Mountain buildings and fittings. Each site is a pure function of the seed and
 * its grid cell, so every chunk builds exactly its own share of it.
 */
final class Landmarks {
    enum Kind {
        HUT("hut", "Mountain hut"),
        CHALET("chalet", "Pasture chalet"),
        BIVOUAC("bivouac", "Bivouac shelter"),
        CROSS_SITE("summit_cross", "Summit cross"),
        TAKEOFF_SITE("paragliding_takeoff", "Paragliding take-off"),
        TARGET_SITE("landing_target", "Landing target"),
        EXIT("base_jump", "Base jump exit"),
        CHAPEL("chapel", "Chapel"),
        IGLOO("igloo", "Igloo"),
        SHELTER("shepherd_shelter", "Shepherd's shelter"),
        BARRIERS("avalanche_barriers", "Avalanche barriers"),
        OBSERVATORY("observatory", "Observatory"),
        CAIRN("cairn", "Cairn"),
        RUIN("ruined_tower", "Ruined tower"),
        TREEHOUSE("treehouse", "Tree house"),
        BATHS("bath_house", "Bath house"),
        SHEEPFOLD("sheepfold", "Sheepfold"),
        LIGHTHOUSE("lighthouse", "Lighthouse", 30, 5),
        BEACH("beach_huts", "Beach huts", 32, 0),
        MONASTERY("monastery", "Monastery", 24, 0),
        WINERY("winery", "Winery", 24, 8),
        CHESTNUT_HOUSE("chestnut_house", "Chestnut house"),
        VOLCANOLOGY("volcano_observatory", "Volcano observatory", 24, 8),
        SALT_HOTEL("salt_hotel", "Salt hotel", 26, 8),
        STUPA("stupa", "Stupa", 24, 6),
        CANOPY_WALK("canopy_walk", "Canopy walk", 28, 0),
        SAUNA("sauna", "Sauna"),
        EXPEDITION("base_camp", "Base camp", 24, 11),
        MINE("crystal_mine", "Crystal mine", 44, 4),
        BEEKEEPER("beekeeper", "Bee-keeper's hut"),
        FISHERMAN("fisherman", "Fisherman's hut"),
        CASTLE("castle", "Castle", 32, 13);

        final String id, label;
        /** Furthest block from the origin, and half-width that has to be fairly level (0: any ground will do). */
        final int reach, flat;

        Kind(String id, String label) {
            this(id, label, -1, -1);
        }

        Kind(String id, String label, int reach, int flat) {
            this.id = id;
            this.label = label;
            this.reach = reach > 0 ? reach : id.equals("avalanche_barriers") ? 40 : 24;
            this.flat = flat >= 0 ? flat : switch (id) {
                case "summit_cross", "base_jump", "paragliding_takeoff", "cairn", "avalanche_barriers", "observatory", "treehouse",
                    "ruined_tower" -> 0;
                default -> 6;
            };
        }
    }

    record Site(Kind kind, int x, int y, int z, int dir, int drop, List<int[]> ladders, long id) {
    }

    static final int CELL = 112;
    static final int[][] STEP = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
    static final Direction[] FACE = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
    static final Rotation[] ROT = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};

    /** The sites known of one seed; the next world gets a memory of its own. */
    private record Memory(long seed, ConcurrentHashMap<Long, Optional<Site>> sites) {
    }

    private static volatile Memory memory = new Memory(0, new ConcurrentHashMap<>());
    static final String[] PLACES = {"Chamois", "Black Lake", "Breach", "Eagle", "White Pass",
        "Red Needle", "Serac", "Cold Combe", "Ibex", "Great Gully",
        "Round Head", "Marmot", "Blue Glacier", "Ridge", "Isard", "Lost Vale",
        "Flat Stone", "Balcony", "Gentian", "Waterfall", "Larch", "Edelweiss"};

    static String place(long id) {
        return PLACES[(int) Math.floorMod(id, PLACES.length)];
    }

    static int ground(long seed, int x, int z) {
        return Alps.sample(seed, x, z).ground();
    }

    static Optional<Site> site(long seed, int i, int j) {
        Memory m = memory;
        if (m.seed != seed) {
            memory = m = new Memory(seed, new ConcurrentHashMap<>());
        }
        long key = ((long) i << 32) | (j & 0xffffffffL);
        var s = m.sites.get(key);
        if (s != null) {
            return s;
        }
        if (m.sites.size() > 40000) {
            m.sites.clear();
        }
        s = Optional.ofNullable(compute(seed, i, j));
        m.sites.put(key, s);
        return s;
    }

    static Site compute(long seed, int i, int j) {
        double r = Alps.hash(seed + 400, i, j) * .5 + .5;
        int x = i * CELL + 20 + (int) ((Alps.hash(seed + 401, i, j) * .5 + .5) * (CELL - 40));
        int z = j * CELL + 20 + (int) ((Alps.hash(seed + 402, i, j) * .5 + .5) * (CELL - 40));
        if (Lattice.at(seed, x, z) != null) {
            return null;
        }
        var c = Alps.sample(seed, x, z);
        if (c.water() > c.ground() || c.surface() != Alps.Surface.NATURAL) {
            return null;
        }
        Kind k;
        boolean peak = false;
        switch (c.biome()) {
            case NEEDLES -> {
                k = r < .45 ? Kind.EXIT : r < .75 ? Kind.CROSS_SITE : r < .88 ? Kind.BIVOUAC : null;
                peak = true;
            }
            case RIDGES -> {
                k = r < .28 ? Kind.CROSS_SITE : r < .38 ? Kind.OBSERVATORY : r < .52 ? Kind.HUT : r < .72 ? Kind.CAIRN : null;
                peak = k != Kind.HUT;
            }
            case GLACIER -> {
                k = r < .28 ? Kind.HUT : r < .5 ? Kind.BIVOUAC : r < .62 ? Kind.CROSS_SITE : null;
                peak = k == Kind.CROSS_SITE;
            }
            case POWDER_BOWLS -> k = r < .4 ? Kind.BARRIERS : r < .5 ? Kind.BIVOUAC : r < .62 ? Kind.HUT : null;
            case CIRQUE -> {
                k = r < .25 ? Kind.EXIT : r < .45 ? Kind.CHALET : r < .55 ? Kind.HUT : null;
                peak = k == Kind.EXIT;
            }
            case LIMESTONE_GORGES -> k = r < .15 ? Kind.CHAPEL : r < .4 ? Kind.SHELTER : null;
            case KARST -> k = r < .35 ? Kind.SHELTER : r < .55 ? Kind.CAIRN : null;
            case PASTURE -> {
                k = r < .5 ? Kind.TAKEOFF_SITE : r < .78 ? Kind.CHALET : null;
                peak = k == Kind.TAKEOFF_SITE;
            }
            case LARCHES -> k = r < .12 ? Kind.CHAPEL : r < .34 ? Kind.CHALET : r < .58 ? Kind.TARGET_SITE : null;
            case SNOW_FOREST -> k = r < .22 ? Kind.IGLOO : r < .34 ? Kind.CHALET : null;
            case NORDIC_PLATEAU -> k = r < .3 ? Kind.IGLOO : r < .45 ? Kind.HUT : null;
            case LAKE_DISTRICT -> k = r < .25 ? Kind.CHALET : r < .4 ? Kind.CAIRN : r < .5 ? Kind.SHEEPFOLD : null;
            case FLOWERS -> k = r < .25 ? Kind.SHEEPFOLD : r < .4 ? Kind.CHAPEL : r < .6 ? Kind.TARGET_SITE : null;
            case CHERRIES -> k = r < .3 ? Kind.CHALET : r < .45 ? Kind.CHAPEL : r < .6 ? Kind.BATHS : null;
            case GOLDEN_WOOD, BEECHES -> k = r < .28 ? Kind.TREEHOUSE : r < .42 ? Kind.CHALET : r < .52 ? Kind.RUIN : null;
            case PINES -> k = r < .35 ? Kind.TREEHOUSE : r < .5 ? Kind.RUIN : r < .6 ? Kind.SHELTER : null;
            case TUNDRA -> k = r < .3 ? Kind.IGLOO : r < .5 ? Kind.SHELTER : r < .6 ? Kind.BIVOUAC : null;
            case DOLOMITES -> {
                k = r < .5 ? Kind.EXIT : r < .7 ? Kind.CROSS_SITE : r < .85 ? Kind.HUT : null;
                peak = k != Kind.HUT;
            }
            case ICE_TOWERS -> {
                k = r < .3 ? Kind.BIVOUAC : r < .45 ? Kind.CROSS_SITE : null;
                peak = k == Kind.CROSS_SITE;
            }
            case OCHRE -> {
                k = r < .3 ? Kind.EXIT : r < .55 ? Kind.RUIN : null;
                peak = k == Kind.EXIT;
            }
            case BASALT_ORGANS -> {
                k = r < .35 ? Kind.RUIN : r < .6 ? Kind.TAKEOFF_SITE : r < .72 ? Kind.CAIRN : null;
                peak = k == Kind.TAKEOFF_SITE;
            }
            case PEAT_BOG -> k = r < .2 ? Kind.TREEHOUSE : r < .35 ? Kind.OBSERVATORY : null;
            case HOT_SPRINGS -> k = r < .6 ? Kind.BATHS : r < .7 ? Kind.CHALET : null;
            case RHODODENDRONS -> k = r < .3 ? Kind.CHALET : r < .45 ? Kind.SHEEPFOLD : r < .6 ? Kind.STUPA : null;
            case CLOUD_FOREST -> k = r < .45 ? Kind.CANOPY_WALK : r < .55 ? Kind.TREEHOUSE : null;
            case HOARFROST -> k = r < .35 ? Kind.SAUNA : r < .5 ? Kind.TREEHOUSE : r < .58 ? Kind.IGLOO : null;
            case SALT_FLATS -> k = r < .35 ? Kind.SALT_HOTEL : r < .5 ? Kind.STUPA : null;
            case PENITENTS -> k = r < .4 ? Kind.EXPEDITION : r < .5 ? Kind.BIVOUAC : null;
            case MORAINES -> k = r < .4 ? Kind.MINE : r < .55 ? Kind.BIVOUAC : r < .7 ? Kind.CAIRN : null;
            case STONE_PILLARS -> {
                k = r < .6 ? Kind.MONASTERY : r < .8 ? Kind.EXIT : null;
                peak = true;
            }
            case RAINBOW -> {
                k = r < .4 ? Kind.STUPA : r < .55 ? Kind.TAKEOFF_SITE : r < .7 ? Kind.EXPEDITION : null;
                peak = k == Kind.TAKEOFF_SITE;
            }
            case SPRING_THAW -> k = r < .22 ? Kind.CHALET : r < .36 ? Kind.SHELTER : r < .46 ? Kind.CAIRN : null;
            case FROZEN_LAKES -> k = r < .3 ? Kind.FISHERMAN : r < .48 ? Kind.SAUNA : r < .6 ? Kind.IGLOO : null;
            case STONE_PINES -> k = r < .2 ? Kind.HUT : r < .36 ? Kind.CHALET : r < .44 ? Kind.TREEHOUSE : null;
            case CORNICES -> {
                k = r < .35 ? Kind.BARRIERS : r < .55 ? Kind.CROSS_SITE : r < .65 ? Kind.HUT : null;
                peak = k == Kind.CROSS_SITE;
            }
            case ICE_GULLIES -> {
                k = r < .3 ? Kind.BIVOUAC : r < .6 ? Kind.CROSS_SITE : r < .75 ? Kind.EXIT : null;
                peak = k != Kind.BIVOUAC;
            }
            case LAVENDER -> k = r < .4 ? Kind.BEEKEEPER : r < .52 ? Kind.CHAPEL : r < .64 ? Kind.CHALET : null;
            case BLUEBERRIES -> {
                k = r < .25 ? Kind.SHELTER : r < .45 ? Kind.TAKEOFF_SITE : r < .55 ? Kind.CAIRN : null;
                peak = k == Kind.TAKEOFF_SITE;
            }
            case BOULDERS -> k = r < .3 ? Kind.SHELTER : r < .5 ? Kind.RUIN : r < .6 ? Kind.CAIRN : null;
            case COASTAL_PINES -> k = r < .35 ? Kind.FISHERMAN : r < .45 ? Kind.CHAPEL : null;
            case MAQUIS -> k = r < .35 ? Kind.BEEKEEPER : r < .45 ? Kind.RUIN : null;
            case VINEYARDS -> k = r < .5 ? Kind.WINERY : r < .6 ? Kind.BEEKEEPER : r < .68 ? Kind.CHAPEL : null;
            case CHESTNUTS -> k = r < .35 ? Kind.CHESTNUT_HOUSE : r < .5 ? Kind.CHALET : null;
            case VOLCANO -> k = r < .4 ? Kind.VOLCANOLOGY : null;
            case BEACH -> k = r < .75 ? Kind.BEACH : null;
            case SEA_CLIFFS -> {
                k = r < .55 ? Kind.LIGHTHOUSE : r < .75 ? Kind.TAKEOFF_SITE : null;
                peak = true;
            }
            default -> k = null;
        }
        // Once in a while, a fortress above the woods.
        if (Alps.hash(seed + 404, i, j) > .82) {
            switch (c.biome()) {
                case CHESTNUTS, BEECHES, GOLDEN_WOOD, RHODODENDRONS, FLOWERS, PINES, PASTURE, LARCHES, MAQUIS, VINEYARDS, RIDGES -> {
                    k = Kind.CASTLE;
                    peak = false;
                }
                default -> {
                }
            }
        }
        if (k == null) {
            return null;
        }
        int y = c.ground();
        if (peak) {
            // Climb to the summit, coarse then fine.
            for (int stride : new int[] {4, 1}) {
                for (int it = 0; it < 50; it++) {
                    int bx = x, bz = z, by = y;
                    for (int dx = -stride; dx <= stride; dx += stride) {
                        for (int dz = -stride; dz <= stride; dz += stride) {
                            if (dx == 0 && dz == 0) {
                                continue;
                            }
                            int g = ground(seed, x + dx, z + dz);
                            if (g > by) {
                                by = g;
                                bx = x + dx;
                                bz = z + dz;
                            }
                        }
                    }
                    if (by == y) {
                        break;
                    }
                    x = bx;
                    z = bz;
                    y = by;
                }
            }
            // The cell holding the summit owns it; this avoids twin crosses.
            if (Math.floorDiv(x, CELL) != i || Math.floorDiv(z, CELL) != j || Lattice.at(seed, x, z) != null) {
                return null;
            }
            var top = Alps.sample(seed, x, z);
            if (top.water() > top.ground()) {
                return null;
            }
        }
        int[] drops = new int[4];
        int near = k == Kind.TAKEOFF_SITE ? 16 : 6, far = k == Kind.TAKEOFF_SITE ? 28 : 12;
        for (int d = 0; d < 4; d++) {
            int lo = 999;
            for (int s = near; s <= far; s += 2) {
                lo = Math.min(lo, ground(seed, x + STEP[d][0] * s, z + STEP[d][1] * s));
            }
            drops[d] = y - lo;
        }
        int dir = 0;
        for (int d = 1; d < 4; d++) {
            if (drops[d] > drops[dir]) {
                dir = d;
            }
        }
        if (k == Kind.EXIT && drops[dir] < 28) {
            k = Kind.CROSS_SITE;
        }
        if (k == Kind.TAKEOFF_SITE && drops[dir] < 7) {
            k = Kind.CAIRN;
        }
        if (k == Kind.MONASTERY && (drops[dir] < 30 || Math.min(Math.min(drops[0], drops[1]), Math.min(drops[2], drops[3])) < 14)) {
            return null;
        }
        if (k == Kind.BEACH) {
            // Turned to the sea.
            int low = 999;
            for (int d = 0; d < 4; d++) {
                int g = ground(seed, x + STEP[d][0] * 20, z + STEP[d][1] * 20);
                if (g < low) {
                    low = g;
                    dir = d;
                }
            }
            if (low > 0) {
                return null;
            }
        }
        if (k == Kind.LIGHTHOUSE) {
            // It has to look over the sea.
            boolean sea = false;
            for (int d = 0; d < 4; d++) {
                for (int o = 24; o <= 72 && !sea; o += 24) {
                    if (ground(seed, x + STEP[d][0] * o, z + STEP[d][1] * o) < -2) {
                        sea = true;
                        dir = d;
                    }
                }
            }
            if (!sea) {
                return null;
            }
            // One light to a stretch of coast: the first of the neighbours keeps it.
            for (int a = i - 2; a <= i; a++) {
                for (int b = j - 2; b <= j + 2; b++) {
                    if ((a < i || b < j) && site(seed, a, b).filter(o -> o.kind() == Kind.LIGHTHOUSE).isPresent()) {
                        return null;
                    }
                }
            }
        }
        if (k.flat > 0) {
            int lo = y, hi = y, f = k.flat;
            for (int dx = -f; dx <= f; dx += f) {
                for (int dz = -f; dz <= f; dz += f) {
                    var g = Alps.sample(seed, x + dx, z + dz);
                    if (g.water() > g.ground()) {
                        return null;
                    }
                    lo = Math.min(lo, g.ground());
                    hi = Math.max(hi, g.ground());
                }
            }
            if (hi - lo > (k == Kind.MINE ? 14 : k == Kind.CASTLE ? 15 : 8)) {
                return null;
            }
            y = (lo + hi + 1) / 2;
            // The gallery goes into the hill, its mouth looks down.
            if (k == Kind.MINE && ground(seed, x - STEP[dir][0] * 20, z - STEP[dir][1] * 20) < y + 5) {
                return null;
            }
        }
        List<int[]> ladders = new ArrayList<>();
        if (k == Kind.EXIT) {
            // Via ferrata up the second steepest face: rungs at every step of the wall.
            int side = -1;
            for (int d = 0; d < 4; d++) {
                if (d != dir && (side < 0 || drops[d] > drops[side])) {
                    side = d;
                }
            }
            int prev = y, total = 0;
            for (int s = 1; s < 110; s++) {
                int gx = x + STEP[side][0] * s, gz = z + STEP[side][1] * s, g = ground(seed, gx, gz);
                if (prev - g >= 2) {
                    ladders.add(new int[] {gx, gz, g + 1, prev, side});
                    total += prev - g;
                }
                if (g > prev + 2 || y - g > 170) {
                    break;
                }
                prev = g;
            }
            if (total < 20) {
                ladders.clear();
            }
        }
        return new Site(k, x, y, z, dir, drops[dir], ladders, Alps.hash(seed + 403, i, j) > 0 ? i * 7919L + j : j * 104729L + i);
    }

    /** Closest site of a kind, searched over a few kilometres. */
    static Site nearest(long seed, Kind kind, int x, int z, int radius) {
        int ci = Math.floorDiv(x, CELL), cj = Math.floorDiv(z, CELL);
        Site best = null;
        double bd = 1e18;
        // Ring after ring, until nothing further out can be closer.
        for (int r = 0; r <= radius && (r - 1) * CELL < bd; r++) {
            for (int i = ci - r; i <= ci + r; i++) {
                for (int j = cj - r; j <= cj + r; j += i == ci - r || i == ci + r ? 1 : Math.max(1, 2 * r)) {
                    var s = site(seed, i, j);
                    if (s.isEmpty() || s.get().kind() != kind) {
                        continue;
                    }
                    double d = Math.hypot(s.get().x() - x, s.get().z() - z);
                    if (d < bd) {
                        bd = d;
                        best = s.get();
                    }
                }
            }
        }
        return best;
    }

    // ---- Placement ---------------------------------------------------------
    static void build(WorldGenLevel level, ChunkAccess chunk, long seed) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int i = Math.floorDiv(x0 - 112, CELL); i <= Math.floorDiv(x0 + 128, CELL); i++) {
            for (int j = Math.floorDiv(z0 - 112, CELL); j <= Math.floorDiv(z0 + 128, CELL); j++) {
                var s = site(seed, i, j);
                if (s.isEmpty()) {
                    continue;
                }
                Site site = s.get();
                int reach = site.kind().reach;
                if (Math.abs(site.x() - x0 - 8) < 8 + reach && Math.abs(site.z() - z0 - 8) < 8 + reach) {
                    place(level, x0, z0, seed, site);
                }
                for (int[] l : site.ladders()) {
                    ladder(level, x0, z0, l);
                }
            }
        }
        Village.build(level, x0, z0, seed);
        Crossings.bridges(level, x0, z0, seed);
        Crossings.cascades(level, x0, z0, seed);
        Crossings.piers(level, x0, z0, seed);
        Crossings.shafts(level, x0, z0, seed);
    }

    static void place(WorldGenLevel level, int x0, int z0, long seed, Site s) {
        Building b = new Building(level, x0, z0, s.x(), s.y(), s.z(), s.dir(), seed);
        raise(b, s.kind(), s.id(), s.y(), s.drop());
        b.finish();
    }

    /** Puts one building up; the id chooses its name and its looks. */
    static void raise(Building b, Kind kind, long id, int y, int drop) {
        String name = place(id);
        switch (kind) {
            case HUT -> MountainHuts.refuge(b, name, y);
            case CHALET -> {
                b.plot(-6, -7, 11, 8, 6, 16, Blocks.DIRT);
                Houses.chalet(b, 5, 5, (int) (id & 3), false);
                MountainHuts.pen(b);
            }
            case BIVOUAC -> MountainHuts.bivouac(b, name, y);
            case CROSS_SITE -> SummitSites.cross(b, T.pack("%s Point", name), y);
            case TAKEOFF_SITE -> SummitSites.takeoff(b, name);
            case TARGET_SITE -> SummitSites.target(b);
            case EXIT -> SummitSites.exit(b, drop, name);
            case CHAPEL -> MountainHuts.chapel(b, name);
            case IGLOO -> MountainHuts.igloo(b);
            case SHELTER -> MountainHuts.orri(b);
            case BARRIERS -> SummitSites.barriers(b);
            case OBSERVATORY -> SummitSites.observatory(b, y);
            case CAIRN -> SummitSites.cairn(b);
            case RUIN -> SummitSites.ruin(b, name);
            case TREEHOUSE -> MountainHuts.treehouse(b, name);
            case BATHS -> MountainHuts.baths(b, name);
            case SHEEPFOLD -> MountainHuts.barn(b, name);
            case LIGHTHOUSE -> SeaSites.lighthouse(b, name);
            case BEACH -> SeaSites.beach(b, name);
            case MONASTERY -> HighSites.monastery(b, name);
            case WINERY -> Sites.winery(b, name);
            case CHESTNUT_HOUSE -> Sites.chestnuts(b, name);
            case VOLCANOLOGY -> SeaSites.volcanology(b, name);
            case SALT_HOTEL -> HighSites.saltHotel(b, name);
            case STUPA -> HighSites.stupa(b, name);
            case CANOPY_WALK -> HighSites.canopy(b, name);
            case SAUNA -> Sites.sauna(b, name);
            case EXPEDITION -> HighSites.expedition(b, name);
            case MINE -> Sites.mine(b, name);
            case BEEKEEPER -> Sites.borie(b, name);
            case FISHERMAN -> SeaSites.cabanon(b, name);
            case CASTLE -> Sites.castle(b, name);
        }
    }

    static void ladder(WorldGenLevel level, int x0, int z0, int[] l) {
        if (l[0] < x0 || l[0] >= x0 + 16 || l[1] < z0 || l[1] >= z0 + 16) {
            return;
        }
        var state = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, FACE[l[4]]);
        for (int y = l[2]; y <= l[3]; y++) {
            level.setBlock(new BlockPos(l[0], y, l[1]), state, 2);
        }
    }

    static String altitude(int y) {
        return Mountain.altitude(y);
    }

}
