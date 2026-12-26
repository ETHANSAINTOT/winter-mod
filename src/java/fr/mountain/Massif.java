package fr.mountain;

import com.mojang.serialization.MapCodec;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.core.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import static fr.mountain.Relief.Biome.*;

public final class Massif extends ChunkGenerator {
    static final MapCodec<Massif> CODEC = BiomeSource.CODEC.fieldOf("biome_source")
        .xmap(Massif::new, Massif::getBiomeSource);

    Massif(BiomeSource source) {
        super(source);
    }

    protected MapCodec<Massif> codec() {
        return CODEC;
    }

    public int getSeaLevel() {
        return 1;
    }

    public int getMinY() {
        return LOW;
    }

    public int getGenDepth() {
        return 5888;
    }

    static final int LOW = -128;

    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    public void addDebugScreenInfo(java.util.function.BiConsumer<String, String> out, RandomState r, BlockPos pos,
        net.minecraft.world.level.levelgen.densityfunction.SamplerContext context) {
        var a = Alps.sample(reliefSeed(r), pos.getX(), pos.getZ());
        out.accept("Mountain", a.biome().key + " • snow " + a.snow() + " • ground " + a.ground());
    }

    /** /locate structure: the places of this world by name; anything else is not here. */
    public com.mojang.datafixers.util.Pair<BlockPos, Holder<net.minecraft.world.level.levelgen.structure.Structure>> findNearestMapStructure(
        net.minecraft.server.level.ServerLevel l,
        HolderSet<net.minecraft.world.level.levelgen.structure.Structure> wanted, BlockPos from, int radius, boolean fresh) {
        com.mojang.datafixers.util.Pair<BlockPos, Holder<net.minecraft.world.level.levelgen.structure.Structure>> best = null;
        double bd = 1e18;
        for (var h : wanted) {
            if (h.value() instanceof Places.Site s) {
                int[] q = Places.find(s.place, Terrain.seed, from.getX(), from.getZ());
                if (q == null) {
                    continue;
                }
                double d = Math.hypot(q[0] - from.getX(), q[2] - from.getZ());
                if (d < bd) {
                    bd = d;
                    best = com.mojang.datafixers.util.Pair.of(new BlockPos(q[0], q[1], q[2]), h);
                }
            }
        }
        return best;
    }

    /** Only what this mod builds stands here: the structures of the overworld and of other mods never start. */
    public CompletableFuture<ChunkAccess> createStructures(HolderGetter.Provider access, ChunkGeneratorStructureState state, StructureManager sm,
        ChunkAccess chunk, net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager templates,
        net.minecraft.resources.ResourceKey<Level> level) {
        return CompletableFuture.completedFuture(chunk);
    }

    public void createReferences(WorldGenLevel level, StructureManager sm, ChunkAccess chunk) {
    }

    static long reliefSeed(RandomState r) {
        return r.getOrCreateRandomFactory(Mountain.id("relief")).at(0, 0, 0).nextLong();
    }

    // ---- Biomes ------------------------------------------------------------
    /** Each column gets its biome with its ground, in fill: the coarse ones of the game are not needed. */
    public CompletableFuture<ChunkAccess> createNoiseBiomes(RandomState r, Blender blender, ProtoChunk chunk, PalettedContainerFactory factory) {
        Terrain.seed = reliefSeed(r);
        return CompletableFuture.completedFuture(chunk);
    }

    public CompletableFuture<ChunkAccess> createBiomes(NoiseBiomeResolver coarse, RandomState r, ChunkAccess chunk) {
        Terrain.seed = reliefSeed(r);
        return CompletableFuture.completedFuture(chunk);
    }

    /** The biome of the middle column high above and deep below; column by column where the ground is. */
    private static void biomes(ChunkAccess chunk, Terrain terrain, Alps.Column[] grid, int low, int high) {
        var sections = chunk.getSections();
        var middle = terrain.holder(grid[9 * 18 + 9].biome());
        PalettedContainer<Holder<Biome>> fine = null;
        boolean plain = true;
        for (int j = 1; j < 17 && plain; j++) {
            for (int i = 1; i < 17 && plain; i++) {
                plain = grid[j * 18 + i].biome() == grid[9 * 18 + 9].biome();
            }
        }
        if (!plain) {
            fine = sections[0].getBiomes().recreate();
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    var b = terrain.holder(grid[(z + 1) * 18 + x + 1].biome());
                    for (int y = 0; y < 16; y++) {
                        fine.set(x, y, z, b);
                    }
                }
            }
        }
        int from = (low - 24 - LOW) >> 4, to = (high + 48 - LOW) >> 4;
        for (int i = 0; i < sections.length; i++) {
            var b = fine != null && i >= from && i <= to ? fine.copy() : sections[i].getBiomes().recreate();
            if (fine == null || i < from || i > to) {
                b = ((PalettedContainer<Holder<Biome>>) b).recreate(middle, 0);
            }
            sections[i] = new LevelChunkSection(sections[i].getStates(), b);
        }
    }

    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager sm) {
        // Buildings first: trees then grow around them and the frost covers the roofs.
        long start = System.nanoTime();
        Landmarks.build(level, chunk, reliefSeed(level.getLevel().getChunkSource().randomState()));
        Timings.Stage.BUILDINGS.since(start);
        start = System.nanoTime();
        super.applyBiomeDecoration(level, chunk, sm);
        Timings.Stage.FEATURES.since(start);
        // Then the woods open where a lift goes through.
        long seed = reliefSeed(level.getLevel().getChunkSource().randomState());
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        Resort d = Lattice.at(seed, x0 + 8, z0 + 8);
        if (d != null) {
            Stations.clearing(level, x0, z0, seed, d.ready());
            if (d.liftPlans.coaster() != null) {
                d.liftPlans.coaster().clear(level, x0, z0);
            }
            for (Zipline k : d.zips) {
                Coaster.prune(level, x0, z0, k.x, k.y, k.z);
            }
        }
    }

    public int getFirstFreeHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor h, RandomState r) {
        Alps.Column a = Alps.sample(reliefSeed(r), x, z);
        return (a.water() > a.ground() && type.isOpaque().test(Blocks.WATER.defaultBlockState()) ? a.top() : a.ground()) + 1;
    }

    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor h, RandomState r) {
        long seed = reliefSeed(r);
        Alps.Column a = Alps.sample(seed, x, z);
        NoiseColumn out = new NoiseColumn(h.getMinY(), h.getHeight());
        for (int y = h.getMinY(); y <= Math.min(a.top(), h.getMaxY()); y++) {
            BlockState s = Strata.material(a, y, 0, seed, x, z);
            if (!s.getFluidState().isEmpty()) {
                out.setFluid(y, s);
            } else if (!s.isAir()) {
                out.setSolid(y);
            }
        }
        return out;
    }

    /** The relief is a pure function of the seed: chunks are raised in parallel, off the generation queue. */
    public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState r, StructureManager sm,
        WorldGenRegion around, Set<Holder<Biome>> biomes) {
        long seed = reliefSeed(r);
        return CompletableFuture.supplyAsync(() -> {
            long start = System.nanoTime();
            fill(chunk, seed, biomeSource instanceof Terrain t ? t : null);
            Timings.Stage.RELIEF.since(start);
            return chunk;
        }, net.minecraft.util.Util.backgroundExecutor());
    }

    static void fill(ChunkAccess c, long seed, Terrain terrain) {
        int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
        // One ring of neighbours gives slopes, waterfall lips and spills.
        Alps.Column[] grid = new Alps.Column[18 * 18];
        int low = 9999, high = LOW;
        for (int j = 0; j < 18; j++) {
            for (int i = 0; i < 18; i++) {
                var a = grid[j * 18 + i] = Alps.sample(seed, x0 + i - 1, z0 + j - 1);
                low = Math.min(low, a.ground());
                if (i > 0 && j > 0 && i < 17 && j < 17) {
                    high = Math.max(high, a.top());
                }
            }
        }
        if (terrain != null) {
            long start = System.nanoTime();
            biomes(c, terrain, grid, low, high);
            Timings.Stage.BIOMES.since(start);
        }
        // Everything well below the surface is one plain container per section.
        var sections = c.getSections();
        int solid = Math.max(1, (low - 10 - LOW) >> 4);
        for (int i = 1; i < solid; i++) {
            sections[i] = new LevelChunkSection(sections[i].getStates().recreate(i < 8 ? Strata.DEEP : Strata.STONE, 0), sections[i].getBiomes());
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        var floor = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        var surface = c.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int z = z0; z < z0 + 16; z++) {
            for (int x = x0; x < x0 + 16; x++) {
                int gi = (z - z0 + 1) * 18 + x - x0 + 1;
                Alps.Column a = grid[gi];
                int slope = 0, rise = -999, up = 0;
                boolean wet = a.water() > a.ground(), spill = false;
                int lip = a.lip();
                for (int k = 0; k < 4; k++) {
                    int[] o = around[k];
                    Alps.Column n = grid[gi + o[0] + o[1] * 18];
                    int step = n.ground() - a.ground();
                    slope = Math.max(slope, Math.abs(step));
                    if (step * 8 + n.layers() > rise) {
                        rise = step * 8 + n.layers();
                        up = k;
                    }
                    if (!wet) {
                        continue;
                    }
                    boolean nWet = n.water() > n.ground();
                    if (a.surface() != Alps.Surface.BED && a.surface() != Alps.Surface.CLUE && nWet && n.water() > a.water()) {
                        lip = Math.max(lip, n.water());
                    }
                    if (!nWet && n.ground() < a.water() || nWet && n.top() < a.water()) {
                        spill = true;
                    }
                }
                if (lip != a.lip()) {
                    a = a.withLip(lip);
                }
                int y = a.ground();
                for (int h = LOW; h <= a.top(); h++) {
                    if (h == LOW + 16) {
                        h = (solid << 4) + LOW;
                    }
                    BlockState m = Strata.material(a, h, slope, seed, x, z);
                    if (!m.isAir()) {
                        sections[(h - LOW) >> 4].setBlockState(x & 15, h & 15, z & 15, m, false);
                    }
                }
                BlockState top = Strata.material(a, y, slope, seed, x, z);
                if (spill) {
                    c.markPosForPostProcessing(pos.set(x, a.water(), z));
                }
                floor.update(x & 15, y, z & 15, top);
                surface.update(x & 15, a.top(), z & 15, Strata.material(a, a.top(), slope, seed, x, z));
                BlockState thin = Strata.layer(a, top, slope);
                if (thin != null) {
                    c.setBlockState(pos.set(x, y + 1, z), thin, 0);
                    surface.update(x & 15, y + 1, z & 15, thin);
                }
                if (a.deck() > -900) {
                    // Footbridge or snow bridge over a canyon.
                    BlockState deck = (a.marker() == 9 ? Mountain.piste : Blocks.SPRUCE_PLANKS).defaultBlockState();
                    if (a.marker() == 9) {
                        c.setBlockState(pos.set(x, a.deck() - 1, z), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 0);
                    }
                    c.setBlockState(pos.set(x, a.deck(), z), deck, 0);
                    surface.update(x & 15, a.deck(), z & 15, deck);
                    floor.update(x & 15, a.deck(), z & 15, deck);
                } else if (a.marker() == 3) {
                    BlockState net = Mountain.blocks.get("safety_net").defaultBlockState();
                    c.setBlockState(pos.set(x, y + 1, z), net, 0);
                    surface.update(x & 15, y + 1, z & 15, net);
                } else if (a.marker() == 1 || a.marker() == 2) {
                    Direction face = up == 0 ? Direction.EAST : up == 1 ? Direction.WEST : up == 2 ? Direction.SOUTH : Direction.NORTH;
                    BlockState b = Mountain.blocks.get("piste_marker").defaultBlockState().setValue(TallSign.FACE, face)
                        .setValue(PisteMarker.COLOR, a.color())
                        .setValue(PisteMarker.NUMBER, Math.max(1, Math.min(12, a.number()))).setValue(PisteMarker.RIGHT, a.marker() == 1);
                    c.setBlockState(pos.set(x, y + 1, z), b, 0);
                    BlockState head = b.setValue(TallSign.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
                    c.setBlockState(pos.set(x, y + 2, z), head, 0);
                    surface.update(x & 15, y + 2, z & 15, head);
                } else if (a.wild() && !wet && thin == null) {
                    Block b = Strata.plant(a, top, Alps.hash(seed + 42, x, z), Alps.hash(seed + 44, x, z), Alps.noise(seed + 45, x, z, 17));
                    if (b != null) {
                        c.setBlockState(pos.set(x, y + 1, z), b.defaultBlockState(), 0);
                        surface.update(x & 15, y + 1, z & 15, b.defaultBlockState());
                    }
                }
            }
        }
    }

}
