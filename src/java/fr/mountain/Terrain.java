package fr.mountain;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.stream.Stream;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.biome.*;

/**
 * Biome source of the Alps. Chunks get their biomes straight from the terrain
 * sampler in Massif.createBiomes; this lookup serves /locate and the spawn search.
 */
public final class Terrain extends BiomeSource {
    static final MapCodec<Terrain> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        RegistryOps.retrieveGetter(Registries.BIOME)).apply(i, i.stable(Terrain::new)));
    static volatile long seed;
    private final Holder<Biome>[] holders;

    @SuppressWarnings("unchecked")
    Terrain(HolderGetter<Biome> biomes) {
        holders = new Holder[Relief.Biome.values().length];
        for (var b : Relief.Biome.values()) {
            holders[b.ordinal()] = biomes.getOrThrow(ResourceKey.create(Registries.BIOME, Mountain.id(b.key)));
        }
    }

    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Arrays.stream(holders);
    }

    Holder<Biome> holder(Relief.Biome b) {
        return holders[b.ordinal()];
    }

    /**
     * /locate from any altitude. The stock search walks a list of heights around the player and finds
     * nothing at all once they stand above the build limit it was given; here the ground alone decides.
     */
    public com.mojang.datafixers.util.Pair<BlockPos, Holder<Biome>> findClosestBiome3d(BlockPos from, int radius, int step, int rise,
        java.util.function.Predicate<Holder<Biome>> wanted, net.minecraft.world.level.levelgen.RandomState state, net.minecraft.world.level.LevelReader level) {
        var set = java.util.EnumSet.noneOf(Relief.Biome.class);
        for (var b : Relief.Biome.values()) {
            if (wanted.test(holders[b.ordinal()])) {
                set.add(b);
            }
        }
        int[] p = set.isEmpty() ? null : search(seed, from.getX(), from.getZ(), radius, step, set);
        if (p == null) {
            return null;
        }
        var c = Alps.sample(seed, p[0], p[1]);
        return com.mojang.datafixers.util.Pair.of(new BlockPos(p[0], c.top() + 1, p[1]), holders[c.biome().ordinal()]);
    }

    /** Nearest column of a set of biomes: a spiral on the ground, and a direct look at the big mountains. */
    static int[] search(long seed, int x, int z, int radius, int step, java.util.Set<Relief.Biome> set) {
        int[] best = null;
        double bd = 1e18;
        if (set.stream().anyMatch(b -> b.ordinal() >= Relief.Biome.WHITE_WATER.ordinal())) {
            int ci = Math.floorDiv(x + Resort.CELL / 2, Resort.CELL), cj = Math.floorDiv(z + Resort.CELL / 2, Resort.CELL);
            var seen = new java.util.HashSet<Resort>();
            for (int i = ci - 4; i <= ci + 4; i++) {
                for (int j = cj - 4; j <= cj + 4; j++) {
                    Resort d = Lattice.cell(seed, i, j);
                    if (d.absent || !seen.add(d) || Math.hypot(d.cx - x, d.cz - z) - d.radius > bd) {
                        continue;
                    }
                    for (int a = 0; a < 24; a++) {
                        for (int k = 1; k < 30; k++) {
                            double t = a * Math.PI / 12, r = d.radius * k / 29.0;
                            int qx = (int) (d.cx + r * Math.cos(t)), qz = (int) (d.cz + r * Math.sin(t));
                            double q = Math.hypot(qx - x, qz - z);
                            if (q < bd && set.contains(Alps.sample(seed, qx, qz).biome())) {
                                bd = q;
                                best = new int[] {qx, qz};
                            }
                        }
                    }
                }
            }
        }
        if (set.contains(Alps.sample(seed, x, z).biome())) {
            return new int[] {x, z};
        }
        for (int r = step; r <= radius && r < bd; r += r < 1600 ? step : step * 2) {
            int n = Math.max(8, (int) (r * 2 * Math.PI / (r < 1600 ? step : step * 2)));
            for (int a = 0; a < n; a++) {
                int qx = x + (int) Math.round(r * Math.cos(a * 2 * Math.PI / n)),
                    qz = z + (int) Math.round(r * Math.sin(a * 2 * Math.PI / n));
                if (set.contains(Alps.sample(seed, qx, qz).biome())) {
                    return new int[] {qx, qz};
                }
            }
        }
        return best;
    }

    public NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
        return this::at;
    }

    Holder<Biome> at(int x, int y, int z) {
        return holders[Alps.sample(seed, (x << 2) + 2, (z << 2) + 2).biome().ordinal()];
    }
}
