package fr.mountain;

import java.util.*;
import java.util.concurrent.*;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import static fr.mountain.Relief.Biome.*;

/** What the ground is made of: rock, soil, snow, and the plants on top of it. */
final class Strata {
    private Strata() {
    }

    // ---- Materials -----------------------------------------------------------
    static final BlockState AIR = Blocks.AIR.defaultBlockState(), WATER = Blocks.WATER.defaultBlockState(),
        LAVA = Blocks.LAVA.defaultBlockState(), FALL = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);

    static boolean pale(Relief.Biome b) {
        return b == CIRQUE || b == LIMESTONE_GORGES || b == KARST || b == CLUE;
    }

    static Block rock(Alps.Column a, int y, long seed, int x, int z) {
        double n = Alps.hash(seed + 300, x, z);
        var b = a.biome();
        switch (b) {
            case OCHRE: {
                int band = Math.floorMod(y + (int) (n * 1.4) + (int) (3 * Alps.noise(seed + 303, x, z, 40)), 17);
                return band < 3 ? Blocks.DYED_TERRACOTTA.orange()
                    : band < 5 ? Blocks.DYED_TERRACOTTA.yellow()
                        : band < 9 ? Blocks.TERRACOTTA
                            : band < 11 ? Blocks.RED_SANDSTONE
                                : band < 12 ? Blocks.DYED_TERRACOTTA.white() : band < 15 ? Blocks.DYED_TERRACOTTA.orange() : Blocks.SMOOTH_RED_SANDSTONE;
            }
            case BASALT_ORGANS:
                return n > .93 ? Blocks.BLACKSTONE : Blocks.BASALT;
            case ICE_GULLIES: {
                // Ribbons of ice run down the granite.
                double g = Math.abs(Alps.noise(seed + 311, x, z, 21));
                return g < .13 ? (n > 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE) : n > .5 ? Blocks.DIORITE : n < -.5 ? Blocks.STONE : Blocks.GRANITE;
            }
            case BOULDERS:
                return n > .5 ? Blocks.DIORITE : n < -.6 ? Blocks.ANDESITE : Blocks.GRANITE;
            case DOLOMITES: {
                int band = Math.floorMod(y + (int) (n * 1.8), 23);
                return band < 9 ? Blocks.CALCITE
                    : band < 11 ? Blocks.DYED_TERRACOTTA.white()
                        : band < 17 ? Blocks.DIORITE : band < 19 ? Blocks.DYED_TERRACOTTA.pink() : Blocks.CALCITE;
            }
            case ICE_TOWERS:
                return n > .4 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE;
            case RAINBOW: {
                // Mineral layers tilted by the folding of the range.
                int band = Math.floorMod((int) Math.floor(y * .8 + (x * .35 + z * .22) + 5 * Alps.noise(seed + 306, x, z, 55) + n), 38);
                return band < 6 ? Blocks.DYED_TERRACOTTA.red()
                    : band < 10 ? Blocks.DYED_TERRACOTTA.orange()
                        : band < 14 ? Blocks.DYED_TERRACOTTA.yellow()
                            : band < 17 ? Blocks.DYED_TERRACOTTA.white()
                                : band < 21 ? Blocks.DYED_TERRACOTTA.pink()
                                    : band < 25 ? Blocks.DYED_TERRACOTTA.lightGray()
                                        : band < 29 ? Blocks.DYED_TERRACOTTA.cyan()
                                            : band < 32 ? Blocks.DYED_TERRACOTTA.lime() : band < 35 ? Blocks.TERRACOTTA : Blocks.DYED_TERRACOTTA.purple();
            }
            case STONE_PILLARS: {
                int band = Math.floorMod(y + (int) (n * 1.5), 19);
                return band < 6 ? Blocks.SMOOTH_SANDSTONE
                    : band < 8 ? Blocks.TUFF
                        : band < 13 ? Blocks.SANDSTONE
                            : band < 15 ? Blocks.STONE : band < 18 ? Blocks.CUT_SANDSTONE : Blocks.MOSSY_COBBLESTONE;
            }
            case VOLCANO:
                return n > .75 ? Blocks.BLACKSTONE : n < -.8 ? Blocks.MAGMA_BLOCK : n < -.3 ? Blocks.SMOOTH_BASALT : Blocks.BASALT;
            case SALT_FLATS:
                return n > 0 ? Blocks.CALCITE : Blocks.DIORITE;
            case PENITENTS:
                return n > .2 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK;
            case MAQUIS, COASTAL_PINES, SEA_CLIFFS:
                return n > .6 ? Blocks.CALCITE
                    : n < -.6 ? Blocks.DIORITE : Math.floorMod(y + (int) (n * 2), 9) < 3 ? Blocks.STONE : Blocks.CALCITE;
            case HOT_SPRINGS:
                return n > .5 ? Blocks.DYED_TERRACOTTA.white() : n < -.6 ? Blocks.DRIPSTONE_BLOCK : Blocks.CALCITE;
            case ROOF:
                return n > .55 ? Blocks.COBBLED_DEEPSLATE : n < -.7 ? Blocks.TUFF : Blocks.DEEPSLATE;
            default:
        }
        if (a.karst() || pale(b)) {
            int band = Math.floorMod(y + (int) (n * 1.6), 11);
            return band < 4 ? Blocks.CALCITE : band < 6 ? Blocks.DIORITE : band < 9 ? Blocks.STONE : Blocks.CALCITE;
        }
        double m = Alps.hash(seed + 302 + y, x, z);
        if (b == NEEDLES || b == ETERNAL_SNOW && Math.floorMod(y, 90) > 40) {
            return m > .45 ? Blocks.GRANITE : m < -.5 ? Blocks.DIORITE : Blocks.STONE;
        }
        return m > .7 ? Blocks.ANDESITE : m < -.8 ? Blocks.TUFF : Blocks.STONE;
    }

    private static Block skin(Alps.Column a, int y, int depth, int slope, long seed, int x, int z) {
        double n = Alps.hash(seed + 301, x, z);
        boolean top = depth == 0;
        switch (a.surface()) {
            case RUN:
                return top ? Mountain.piste : depth < 3 ? Blocks.SNOW_BLOCK : Blocks.STONE;
            case INRUN:
                return top ? Mountain.inrun : depth < 3 ? Blocks.PACKED_ICE : Blocks.STONE;
            case K_LINE:
                return top ? Blocks.CONCRETE.red() : Blocks.SNOW_BLOCK;
            case HS_LINE:
                return top ? Blocks.CONCRETE.blue() : Blocks.SNOW_BLOCK;
            case PAD:
                return top ? Blocks.SMOOTH_STONE : Blocks.STONE;
            case PLAZA:
                return top ? Mountain.piste : depth < 3 ? Blocks.SNOW_BLOCK : Blocks.STONE;
            case VILLAGE:
                return top ? (n > .55 ? Blocks.COARSE_DIRT : n > .35 ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK)
                    : depth < 3 ? Blocks.DIRT : Blocks.STONE;
            case GRAVEL_PAD:
                return top ? (n > .4 ? Blocks.COARSE_DIRT : Blocks.GRAVEL) : Blocks.STONE;
            case BIKE_TRACK:
                return top ? (n > -.45 ? Blocks.PACKED_MUD : Blocks.DIRT_PATH) : depth < 3 ? Blocks.DIRT : Blocks.STONE;
            case TRAIL:
                if (a.ground() >= a.snow()) {
                    // Trodden snow: the track of those who came before.
                    return top ? (n > .82 ? Blocks.GRAVEL : Blocks.SNOW_BLOCK) : Blocks.STONE;
                }
                return top ? (n > .6 ? Blocks.COARSE_DIRT : n < -.7 ? Blocks.GRAVEL : Blocks.DIRT_PATH)
                    : depth < 3 ? Blocks.DIRT : Blocks.STONE;
            case SLIDE:
                return top ? Mountain.slide : depth < 3 ? Blocks.PRISMARINE : Blocks.STONE;
            case CLUE:
                return a.feature() == Relief.BOULDER ? Blocks.MOSSY_COBBLESTONE
                    : top ? (n > .6 ? Blocks.GRAVEL : n < -.5 ? Blocks.SMOOTH_STONE : Blocks.CALCITE) : rock(a, y, seed, x, z);
            case CRAG_WALL:
                if (a.biome().domain()) {
                    // A frozen fall between two pillars of rock.
                    double g = Alps.noise(seed + 312, x, z, 7) + .3 * n;
                    return g > .25 ? Blocks.BLUE_ICE : g > -.35 ? Blocks.PACKED_ICE : rock(a, y, seed, x, z);
                }
                return rock(a, y, seed, x, z);
            case BED, RIVER:
                return a.feature() == Relief.BOULDER ? Blocks.MOSSY_COBBLESTONE
                    : top ? (n > .75 ? Blocks.CLAY : n < -.7 ? Blocks.MOSSY_COBBLESTONE : Blocks.GRAVEL) : Blocks.ANDESITE;
            default:
                break;
        }
        var b = a.biome();
        boolean cliff = slope >= 4, steep = slope >= 2;
        if (b == BEACH && depth < 4) {
            if (slope > 2) {
                return Blocks.STONE;
            }
            // Fine sand, with shingle here and there.
            double k = Alps.noise(seed + 307, x, z, 60);
            return k > .45 ? (n > 0 ? Blocks.GRAVEL : Blocks.SAND) : depth > 2 ? Blocks.SANDSTONE : Blocks.SAND;
        }
        if (b == DEEP_SEA || b == COASTAL_WATERS) {
            if (slope >= 4) {
                return rock(a, y, seed, x, z);
            }
            double k = Alps.noise(seed + 308, x, z, 24);
            if (!top) {
                return depth < 3 ? Blocks.SANDSTONE : Blocks.STONE;
            }
            return b == COASTAL_WATERS ? (k > .5 ? Blocks.GRAVEL : n > .95 ? Blocks.STONE : Blocks.SAND)
                : k > .35 ? Blocks.SAND : k < -.45 ? Blocks.CLAY : Blocks.GRAVEL;
        }
        if (b == VOLCANO) {
            if (a.feature() == Relief.LAVA) {
                return Blocks.MAGMA_BLOCK;
            }
            double k = Alps.noise(seed + 309, x, z, 28);
            return cliff || k > .1 ? rock(a, y, seed, x, z)
                : top ? (k < -.45 ? Blocks.GRASS_BLOCK : n > .3 ? Blocks.GRAVEL : n < -.4 ? Blocks.COARSE_DIRT : Blocks.BLACKSTONE)
                    : Blocks.BASALT;
        }
        if (b == SALT_FLATS) {
            return top ? (n > .85 ? Blocks.CALCITE : n < -.8 ? Blocks.CONCRETE_POWDER.white() : Blocks.SMOOTH_QUARTZ)
                : depth < 3 ? Blocks.CALCITE : Blocks.STONE;
        }
        if (b == RAINBOW && (steep || n > -.6)) {
            return rock(a, y, seed, x, z);
        }
        if (b == PENITENTS) {
            return depth < 9 ? (top || n > -.3 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE) : Blocks.STONE;
        }
        if (b == STONE_PILLARS && (slope >= 3 || !top)) {
            return rock(a, y, seed, x, z);
        }
        boolean snowy = a.ground() >= a.snow() && slope < 3 || b == GLACIER && slope < 4;
        if (a.water() > a.ground()) {
            if (b == LIMESTONE_GORGES) {
                return top ? (n > .3 ? Blocks.MOSS_BLOCK : n < -.4 ? Blocks.MOSSY_COBBLESTONE : Blocks.GRAVEL) : rock(a, y, seed, x, z);
            }
            if (b == HOT_SPRINGS) {
                return top && n > .86 ? Blocks.MAGMA_BLOCK : Blocks.CALCITE;
            }
            if (b == PEAT_BOG) {
                return top ? Blocks.MUD : Blocks.PACKED_MUD;
            }
            return top ? (n > .55 ? Blocks.SAND : n < -.6 ? Blocks.CLAY : Blocks.GRAVEL) : depth < 3 ? Blocks.GRAVEL : Blocks.STONE;
        }
        if (b == GLACIER || b == ICE_TOWERS) {
            if (a.feature() == Relief.CREVASSE) {
                return Blocks.BLUE_ICE;
            }
            if (snowy && depth < 2) {
                return Blocks.SNOW_BLOCK;
            }
            return depth < Math.max(5, slope + 1) ? (slope >= 3 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE) : Blocks.STONE;
        }
        if (b == HOT_SPRINGS && a.feature() == Relief.RIM) {
            return n > .2 ? Blocks.CALCITE : Blocks.DYED_TERRACOTTA.white();
        }
        if (cliff) {
            return rock(a, y, seed, x, z);
        }
        if (snowy) {
            // Woods keep earth under a dusting of snow.
            if (a.feature() == Relief.GROVE && a.wild()) {
                return top ? (n > .7 ? Blocks.PODZOL : Blocks.GRASS_BLOCK) : depth < 3 ? Blocks.DIRT : Blocks.STONE;
            }
            return depth < 3 ? Blocks.SNOW_BLOCK : rock(a, y, seed, x, z);
        }
        if (a.feature() == Relief.CANYON && steep) {
            return rock(a, y, seed, x, z);
        }
        boolean soft = b == LARCHES || b == PASTURE || b == SNOW_FOREST || b == LAKE_DISTRICT || b == FLOWERS || b == CHERRIES
            || b == GOLDEN_WOOD || b == BEECHES || b == PINES || b == SUMMER || b == FOOTHILLS || b == GRASSLAND || b == RHODODENDRONS
            || b == CLOUD_FOREST || b == CHESTNUTS || b == VINEYARDS || b == COASTAL_PINES || b == HOARFROST
            || b == STONE_PINES || b == SPRING_THAW || b == LAVENDER || b == BLUEBERRIES;
        if (steep && !soft) {
            return rock(a, y, seed, x, z);
        }
        Block t, under = Blocks.DIRT;
        double patch = Alps.noise(seed + 304, x, z, 13);
        switch (b) {
            case RIDGES -> {
                t = n > .35 ? Blocks.GRAVEL : n < -.35 ? Blocks.ANDESITE : n > .2 ? Blocks.COBBLESTONE : Blocks.GRASS_BLOCK;
                under = Blocks.GRAVEL;
            }
            case NEEDLES, POWDER_BOWLS, ETERNAL_SNOW, ROOF, ICE_GULLIES, CORNICES -> {
                t = n > .2 ? Blocks.GRAVEL : rock(a, y, seed, x, z);
                under = Blocks.STONE;
            }
            case SCREE -> {
                t = patch > .35 ? Blocks.GRASS_BLOCK
                    : n > .3 ? Blocks.GRAVEL : n < -.3 ? Blocks.ANDESITE : n > 0 ? Blocks.COBBLESTONE : Blocks.STONE;
                under = Blocks.STONE;
            }
            case KARST -> {
                t = n > .25 || a.feature() != 0 && a.feature() != Relief.GROVE ? rock(a, y, seed, x, z) : Blocks.GRASS_BLOCK;
                under = Blocks.STONE;
            }
            case LIMESTONE_GORGES, CIRQUE, CLUE -> t = n > .8 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
            case DOLOMITES -> t = n > .75 ? Blocks.GRAVEL : Blocks.GRASS_BLOCK;
            case TORRENT, ALPINE_LAKE, WHITE_WATER -> t = n > .4 ? Blocks.GRAVEL : n < -.8 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
            case SNOW_FOREST -> t = n > .86 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
            case PINES -> t = patch > .05 ? Blocks.PODZOL : n > .7 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
            case GOLDEN_WOOD -> t = patch > .4 ? Blocks.PODZOL : n > .9 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
            case BEECHES -> t = patch > .45 ? Blocks.ROOTED_DIRT : Blocks.GRASS_BLOCK;
            case TUNDRA -> {
                t = patch > .4 ? Blocks.MOSS_BLOCK : n > .4 ? Blocks.COARSE_DIRT : n < -.6 ? Blocks.GRAVEL : Blocks.PODZOL;
                under = Blocks.COARSE_DIRT;
            }
            case OCHRE -> {
                t = patch > .3 ? Blocks.GRASS_BLOCK : n > .2 ? Blocks.RED_SAND : Blocks.COARSE_DIRT;
                under = rock(a, y, seed, x, z);
            }
            case BASALT_ORGANS -> {
                t = patch > .1 ? Blocks.GRASS_BLOCK : n > .5 ? Blocks.SMOOTH_BASALT : Blocks.BASALT;
                under = Blocks.BASALT;
            }
            case PEAT_BOG -> {
                t = patch > .2 ? Blocks.MOSS_BLOCK : n > .5 ? Blocks.MUD : n < -.6 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
                under = Blocks.MUD;
            }
            case HOT_SPRINGS -> {
                t = n > .4 ? Blocks.CALCITE : n < -.5 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
                under = Blocks.CALCITE;
            }
            case MORAINES -> {
                t = patch > .25 ? Blocks.GRASS_BLOCK
                    : n > .45 ? Blocks.GRAVEL : n < -.5 ? Blocks.COBBLESTONE : n < -.2 ? Blocks.ANDESITE : Blocks.COARSE_DIRT;
                under = Blocks.GRAVEL;
            }
            case CLOUD_FOREST -> t = patch > .2 ? Blocks.MOSS_BLOCK : n > .8 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
            case STONE_PILLARS -> t = patch > .35 ? Blocks.MOSS_BLOCK : n > .8 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
            case HOARFROST -> t = n > .86 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
            case RAINBOW -> {
                t = Blocks.COARSE_DIRT;
                under = rock(a, y, seed, x, z);
            }
            case COASTAL_PINES ->
                t = patch > .3 ? Blocks.PODZOL : n > .75 ? Blocks.COARSE_DIRT : n < -.88 ? Blocks.SAND : Blocks.GRASS_BLOCK;
            case MAQUIS -> t = n > .55 ? Blocks.COARSE_DIRT : n < -.8 ? Blocks.CALCITE : Blocks.GRASS_BLOCK;
            case CHESTNUTS -> t = patch > .35 ? Blocks.PODZOL : n > .9 ? Blocks.ROOTED_DIRT : Blocks.GRASS_BLOCK;
            case VINEYARDS -> {
                t = steep ? Blocks.COBBLESTONE : Math.floorMod(x + z, 4) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
            }
            case SPRING_THAW -> t = patch > .5 ? Blocks.MUD : n > .8 ? Blocks.COARSE_DIRT : n < -.9 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
            case LAVENDER -> t = Math.floorMod(z + (int) (5 * Alps.noise(seed + 313, x, z, 110)), 3) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
            case BLUEBERRIES -> t = patch > .3 ? Blocks.PODZOL : n > .85 ? Blocks.ROOTED_DIRT : Blocks.GRASS_BLOCK;
            case BOULDERS -> {
                t = n > .7 ? Blocks.COARSE_DIRT : patch > .4 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
                under = Blocks.GRANITE;
            }
            case LAKE_DISTRICT -> t = n > .88 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
            default -> t = Blocks.GRASS_BLOCK;
        }
        if (steep && top && n < -.2) {
            return rock(a, y, seed, x, z);
        }
        return top ? t : depth < 3 ? under : rock(a, y, seed, x, z);
    }

    static final BlockState STONE = Blocks.STONE.defaultBlockState(), DEEP = Blocks.DEEPSLATE.defaultBlockState();

    static BlockState material(Alps.Column a, int y, int slope, long seed, int x, int z) {
        int depth = a.ground() - y;
        if (depth < 0) {
            if (a.feature() == Relief.LAVA) {
                return y <= a.water() ? LAVA : AIR;
            }
            if (y > a.lip()) {
                return AIR;
            }
            if (y > a.water()) {
                return FALL;
            }
            return WATER;
        }
        if (y == Massif.LOW) {
            return Blocks.BEDROCK.defaultBlockState();
        }
        // Walls show as much rock as the neighbouring column leaves bare.
        if (depth > Math.max(6, slope + 1)) {
            return y < 0 ? DEEP : STONE;
        }
        if (y < 0 && depth > 1) {
            return DEEP;
        }
        var s = skin(a, y, depth, slope, seed, x, z).defaultBlockState();
        // Track and slide are layered blocks: as ground they come in full height.
        return s.hasProperty(SnowLayerBlock.LAYERS) ? s.setValue(SnowLayerBlock.LAYERS, 8) : s;
    }

    /** Thin top layer: groomed corduroy, the jump track, or fresh snow on gentle slopes. */
    static BlockState layer(Alps.Column a, BlockState top, int slope) {
        if (a.layers() <= 0 || a.water() > a.ground()) {
            return null;
        }
        Block b = switch (a.surface()) {
            case RUN -> Mountain.groomed;
            case INRUN -> Mountain.inrun;
            case SLIDE -> Mountain.slide;
            case NATURAL -> top.is(Blocks.SNOW_BLOCK) && slope <= 1 ? Blocks.SNOW : null;
            default -> null;
        };
        return b == null ? null : b.defaultBlockState().setValue(SnowLayerBlock.LAYERS, a.layers());
    }

    /** Density and choice of the small plants of each biome. */
    static Block plant(Alps.Column a, BlockState top, double chance, double pick, double drift) {
        var b = a.biome();
        if (b == PEAT_BOG && !top.is(Blocks.GRAVEL)) {
            return chance > .72
                ? (pick > .6 ? Blocks.DEAD_BUSH : pick > .1 ? Blocks.FERN : pick > -.2 ? Blocks.BROWN_MUSHROOM : Blocks.MOSS_CARPET)
                : null;
        }
        if (b == TUNDRA) {
            return chance > .8 && !top.is(Blocks.GRAVEL) && a.ground() < a.snow() ? (pick > .2 ? Blocks.DEAD_BUSH : Blocks.FERN) : null;
        }
        if (b == OCHRE && top.is(Blocks.RED_SAND)) {
            return chance > .93 ? Blocks.DEAD_BUSH : null;
        }
        if (b == VINEYARDS && top.is(Blocks.COARSE_DIRT) && chance > -.55) {
            return Blocks.SWEET_BERRY_BUSH;
        }
        if ((b == CLOUD_FOREST || b == STONE_PILLARS) && top.is(Blocks.MOSS_BLOCK)) {
            return chance > .45 ? (pick > .5 ? Blocks.AZALEA : pick > .1 ? Blocks.FERN : Blocks.MOSS_CARPET) : null;
        }
        if (b == SALT_FLATS || b == BEACH) {
            return null;
        }
        if (!top.is(Blocks.GRASS_BLOCK) || a.ground() >= a.snow()) {
            return null;
        }
        double dense = switch (b) {
            case FLOWERS -> -.35;
            case PASTURE, SUMMER, GRASSLAND, SEA_CLIFFS -> .55;
            case MAQUIS -> .35;
            case CLOUD_FOREST, BLUEBERRIES -> .3;
            case LAVENDER -> -.75;
            case SPRING_THAW -> .4;
            case CHERRIES, BEECHES -> .5;
            default -> .78;
        };
        if (chance <= dense) {
            return null;
        }
        if (b == FLOWERS) {
            return drift > .15 ? Blocks.ALLIUM
                : drift > -.15 ? (pick > .3 ? Blocks.CORNFLOWER : Blocks.SHORT_GRASS)
                    : drift > -.4 ? (pick > 0 ? Blocks.OXEYE_DAISY : Blocks.SHORT_GRASS) : pick > .1 ? Blocks.POPPY : Blocks.SHORT_GRASS;
        }
        return flower(b, pick);
    }

    static Block flower(Relief.Biome b, double pick) {
        return switch (b) {
            case LAVENDER -> pick > -.8 ? Blocks.ALLIUM : Blocks.SHORT_GRASS;
            case SPRING_THAW -> pick > .5 ? Blocks.ALLIUM : pick > .15 ? Blocks.WHITE_TULIP : pick > -.1 ? Blocks.BLUE_ORCHID : Blocks.SHORT_GRASS;
            case BLUEBERRIES -> pick > .75 ? Blocks.SWEET_BERRY_BUSH : pick > .2 ? Blocks.FERN : pick > 0 ? Blocks.DEAD_BUSH : Blocks.SHORT_GRASS;
            case PASTURE, SUMMER, GRASSLAND -> pick > .7 ? Blocks.CORNFLOWER
                : pick > .45 ? Blocks.OXEYE_DAISY : pick > .3 ? Blocks.ALLIUM : pick > .2 ? Blocks.DANDELION : Blocks.SHORT_GRASS;
            case CIRQUE, RIDGES, DOLOMITES, SCREE -> pick > .75 ? Blocks.AZURE_BLUET : pick > .6 ? Blocks.CORNFLOWER : Blocks.SHORT_GRASS;
            case LARCHES, LAKE_DISTRICT, FOOTHILLS ->
                pick > .85 ? Blocks.POPPY : pick > .7 ? Blocks.OXEYE_DAISY : pick > .4 ? Blocks.SHORT_GRASS : Blocks.FERN;
            case SEA_CLIFFS ->
                pick > .7 ? Blocks.PINK_TULIP : pick > .5 ? Blocks.OXEYE_DAISY : pick > .35 ? Blocks.ALLIUM : Blocks.SHORT_GRASS;
            case MAQUIS -> pick > .75 ? Blocks.ALLIUM : pick > .6 ? Blocks.DANDELION : pick > .3 ? Blocks.DEAD_BUSH : Blocks.SHORT_GRASS;
            case RHODODENDRONS -> pick > .55 ? Blocks.PINK_TULIP : pick > .3 ? Blocks.ALLIUM : Blocks.SHORT_GRASS;
            case CHESTNUTS, COASTAL_PINES ->
                pick > .8 ? Blocks.POPPY : pick > .65 ? Blocks.OXEYE_DAISY : pick > .3 ? Blocks.FERN : Blocks.SHORT_GRASS;
            case CHERRIES -> pick > -.1 ? Blocks.PINK_PETALS : Blocks.SHORT_GRASS;
            case GOLDEN_WOOD ->
                pick > .7 ? Blocks.RED_TULIP : pick > .4 ? Blocks.ORANGE_TULIP : pick > 0 ? Blocks.FERN : Blocks.SHORT_GRASS;
            case BEECHES -> pick > .6 ? Blocks.LILY_OF_THE_VALLEY : pick > .3 ? Blocks.WHITE_TULIP : Blocks.SHORT_GRASS;
            case PINES -> pick > .7 ? Blocks.BROWN_MUSHROOM : Blocks.FERN;
            case LIMESTONE_GORGES, CLUE, WHITE_WATER -> pick > .8 ? Blocks.LILY_OF_THE_VALLEY : Blocks.FERN;
            default -> pick > .6 ? Blocks.FERN : Blocks.SHORT_GRASS;
        };
    }
}
