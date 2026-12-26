package fr.mountain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.world.level.levelgen.structure.*;

/** Everything that can be looked for by name, with /locate structure, /mountain locate or the altimeter. */
final class Places {
    private Places() {
    }

    interface Finder {
        int[] find(long seed, int x, int z);
    }

    record Place(String id, String label, Finder finder) {
    }

    static final Map<String, Place> ALL = new LinkedHashMap<>();

    private static void add(String id, String label, Finder f) {
        ALL.put(id, new Place(id, label, f));
    }

    private static final Map<Long, int[]> MEMO = Collections.synchronizedMap(new LinkedHashMap<>(64, .75f, true) {
        protected boolean removeEldestEntry(Map.Entry<Long, int[]> e) {
            return size() > 200;
        }
    });
    static {
        for (var k : Resort.Kind.values()) {
            add(k.id, k.label, (s, x, z) -> {
                Resort d = Lattice.nearest(s, x, z, k);
                return d == null ? null : k == Resort.Kind.TITAN ? new int[] {d.main()[0], d.yb + 1, d.main()[1]} : village(d, d.main());
            });
        }
        add("village", "Resort village", (s, x, z) -> spot(s, x, z, d -> {
            List<int[]> l = new ArrayList<>();
            for (int[] v : d.villages) {
                l.add(village(d, v));
            }
            return l;
        }));
        add("ski_lift", "Ski lift", (s, x, z) -> spot(s, x, z, d -> {
            List<int[]> l = new ArrayList<>();
            for (var k : d.ready().lifts) {
                l.add(new int[] {k.x1(), k.y1() + 1, k.z1()});
            }
            return l;
        }));
        for (var car : ResortLifts.LIFTS) {
            add(car == LiftKind.CHAIR ? "chairlift" : car == LiftKind.GONDOLA ? "gondola" : car.id(), car.label,
                (s, x, z) -> spot(s, x, z, d -> {
                    List<int[]> l = new ArrayList<>();
                    for (var k : d.ready().lifts) {
                        if (k.car() == car) {
                            l.add(new int[] {k.x1(), k.y1() + 1, k.z1()});
                        }
                    }
                    return l;
                }));
        }
        path("ski_run", "Ski run", Resort.Type.RUN);
        path("slalom", "Slalom", Resort.Type.SLALOM);
        path("giant_slalom", "Giant slalom", Resort.Type.GIANT_SLALOM);
        path("ski_cross", "Ski cross", Resort.Type.CROSS);
        path("snowpark", "Snowpark", Resort.Type.PARK);
        path("halfpipe", "Halfpipe", Resort.Type.PIPE);
        path("big_air", "Big air", Resort.Type.AIR);
        path("ski_jump", "Ski jump", Resort.Type.JUMP);
        path("speed_skiing", "Speed skiing", Resort.Type.SPEED);
        path("sled_run", "Sled run", Resort.Type.LUGE);
        path("bike_run", "Mountain bike run", Resort.Type.BIKE);
        path("nordic_track", "Nordic track", Resort.Type.NORDIC_TRACK);
        path("canyon", "Canyon", Resort.Type.CANYON);
        path("rafting", "Rafting", Resort.Type.RAFT);
        add("zipline", "Zip line", (s, x, z) -> spot(s, x, z, d -> {
            List<int[]> l = new ArrayList<>();
            for (var k : d.ready().zips) {
                l.add(new int[] {k.from[0], k.from[1] + 1, k.from[2] + 2});
            }
            return l;
        }));
        add("hiking_trail", "Hiking trail", (s, x, z) -> spot(s, x, z, d -> {
            List<int[]> l = new ArrayList<>();
            for (var t : d.ready().paths) {
                if (t.type == Resort.Type.TRAIL && t.number < 9) {
                    int k = t.x.length - 1;
                    l.add(new int[] {(int) t.x[k], (int) t.y[k] + 1, (int) t.z[k]});
                }
            }
            return l;
        }));
        add("climbing_wall", "Climbing wall", (s, x, z) -> spot(s, x, z, d -> {
            List<int[]> l = new ArrayList<>();
            for (var c : d.ready().crags) {
                l.add(new int[] {c.x() + Resort.DIR[c.dir()][0] * 4, c.y() + 1, c.z() + Resort.DIR[c.dir()][1] * 4});
            }
            return l;
        }));
        for (var k : Landmarks.Kind.values()) {
            add(k.id, k.label, (s, x, z) -> {
                var t = Landmarks.nearest(s, k, x, z, 90);
                return t == null ? null : new int[] {t.x(), t.y() + 1, t.z()};
            });
        }
    }

    private static int[] village(Resort d, int[] v) {
        return new int[] {v[0] - Resort.DIR[v[2]][0] * 12, d.yb + 1, v[1] - Resort.DIR[v[2]][1] * 12};
    }

    private static void path(String id, String label, Resort.Type type) {
        add(id, label, (s, x, z) -> spot(s, x, z, d -> {
            List<int[]> l = new ArrayList<>();
            for (var t : d.ready().paths) {
                if (t.type == type) {
                    l.add(new int[] {(int) t.x[0], (int) t.y[0] + 1, (int) t.z[0]});
                }
            }
            return l;
        }));
    }

    /** Nearest of the spots of the nearest mountain that has any. */
    private static int[] spot(long seed, int x, int z, java.util.function.Function<Resort, List<int[]>> of) {
        for (Resort d : CourseFinder.around(seed, x, z)) {
            int[] best = null;
            double bd = 1e18;
            for (int[] q : of.apply(d)) {
                double e = Math.hypot(q[0] - x, q[2] - z);
                if (e < bd) {
                    bd = e;
                    best = q;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /** Block to stand on near a place, or null when there is none within reach. */
    static int[] find(String id, long seed, int x, int z) {
        Place p = ALL.get(id);
        if (p == null) {
            return null;
        }
        long key = (((long) id.hashCode()) << 32 ^ (x >> 5) * 73856093L ^ (z >> 5) * 19349663L) ^ seed;
        int[] m = MEMO.get(key);
        if (m == null) {
            m = p.finder.find(seed, x, z);
            if (m == null) {
                m = new int[0];
            }
            MEMO.put(key, m);
        }
        return m.length == 0 ? null : m;
    }

    /** Named so that /locate structure completes and finds the places of this world; it never generates by itself. */
    static final class Site extends Structure {
        static final com.mojang.serialization.MapCodec<Site> CODEC = RecordCodecBuilder
            .mapCodec(i -> i.group(settingsCodec(i), Codec.STRING.fieldOf("place").forGetter(s -> s.place)).apply(i, Site::new));
        static StructureType<Site> TYPE;
        final String place;

        Site(StructureSettings s, String place) {
            super(s);
            this.place = place;
        }

        protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
            return Optional.empty();
        }

        public StructureType<?> type() {
            return TYPE;
        }

        static void register() {
            TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Mountain.id("place"), () -> CODEC);
        }
    }
}
