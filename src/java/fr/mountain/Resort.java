package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;

/**
 * The big mountains: ski areas, white-water massifs and giants. Each one is laid out once from
 * the seed as a network of paths (runs, courses, trails, canyons, rivers), pads, lifts and
 * buildings; columns are then carved by looking up the nearest paths. Used on both sides.
 */
public final class Resort {
    public enum Kind {
        //         label                biome                      radius height, village between
        CLASSIC("ski_resort", "Ski resort", Relief.Biome.SKI_AREA, 1150, 520, 1450, 2450),
        FREESTYLE("freestyle_resort", "Freestyle resort", Relief.Biome.FREESTYLE, 1050, 400, 1700, 2600),
        GLACIER("glacier_resort", "Glacier resort", Relief.Biome.GLACIER_AREA, 1300, 1150, 2100, 2750),
        NORDIC("nordic_resort", "Nordic resort", Relief.Biome.NORDIC, 1000, 320, 1220, 2150),
        FAMILY("family_resort", "Family resort", Relief.Biome.FAMILY, 950, 280, 1220, 2150),
        FREERIDE("freeride_resort", "Freeride resort", Relief.Biome.FREERIDE, 1200, 860, 1700, 2700),
        BEGINNER("beginner_resort", "Beginners' resort", Relief.Biome.BEGINNERS, 800, 185, 1220, 2150),
        WHITE_WATER("white_water_massif", "White-water massif", Relief.Biome.SUMMER, 1150, 600, 1220, 2150),
        HIKING("summer_resort", "Summer resort", Relief.Biome.SUMMER, 1150, 640, 1300, 2300),
        BIKE_PARK("bike_park", "Bike park", Relief.Biome.SUMMER, 1000, 430, 1250, 2300),
        TITAN("giant", "Giant", Relief.Biome.ROOF, 4250, 4700, 0, 0);

        static final List<Kind> WINTER = List.of(CLASSIC, FREESTYLE, GLACIER, NORDIC, FAMILY, FREERIDE, BEGINNER),
            SUMMER = List.of(HIKING, BIKE_PARK, WHITE_WATER);

        public final String id, label;
        final Relief.Biome biome;
        final int radius, height, low, high;

        Kind(String id, String l, Relief.Biome b, int r, int h, int low, int high) {
            this.low = low;
            this.high = high;
            this.id = id;
            label = l;
            biome = b;
            radius = r;
            height = h;
        }
    }

    public enum Type {
        //       half reach  slope
        RUN(11, 26),
        SLALOM(12, 46),
        GIANT_SLALOM(15, 46),
        CROSS(6.5, 34),
        PARK(27, 46),
        PIPE(12, 40),
        AIR(9, 44),
        JUMP(16, 60),
        SPEED(12, 60),
        LUGE(3, 20),
        TOW(3.8, 16),
        NORDIC_TRACK(4.5, 18),
        TRAIL(1.4, 9),
        BIKE(2.2, 11),
        CANYON(3.4, 30),
        RAFT(6, 34);

        final double half, reach;

        Type(double h, double r) {
            half = h;
            reach = r;
        }

        public boolean snow() {
            return ordinal() <= NORDIC_TRACK.ordinal();
        }

        boolean straight() {
            return this != RUN && ordinal() < LUGE.ordinal();
        }

        public boolean water() {
            return this == CANYON || this == RAFT;
        }
    }

    public static final int CELL = 4608, EDGE = 330;
    static final int[][] DIR = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
    public static final String[] COLOURS = {"Green run", "Blue run", "Red run", "Black run"},
        BIKE_COLOURS = {"Green bike run", "Blue bike run", "Red bike run", "Black bike run"};
    static final String[] RESORT_NAMES = {"White Valley", "High Passes", "Cold Stone", "Blue Eagle", "Mount Pride", "Larchwood",
        "Black Combe", "Hell Rock", "Golden Gap", "Fairpeak", "Roman Spring", "Isard Heights", "High Snow", "Lost Peak",
        "Great Vale", "Fairwater", "Bright Slopes", "Warm Ridge", "Cauldron Vale", "Winding Vale"};
    static final String[] GIANT_NAMES = {"The Roof of the World", "The Great Titan", "Heaven's Tooth", "The Colossus", "Sovereign Needle",
        "Mount Boundless"};
    static final String[] RUN_NAMES = {"Chamois Run", "The Combe", "The Wall", "Marmot Run", "The Eagle", "Forest Run", "The Chute",
        "The Slide",
        "The Bumps", "The Grand Tour", "White Lady", "Edelweiss Run", "The Serpent", "The Partridge", "The Grouse", "Vertigo",
        "The Firs", "Easy Street", "The Narrows", "The Face", "The Shoulder", "The Vale", "Alpenrose", "Blueberry", "The Lynx",
        "The Ermine"};
    static final String[] CANYON_NAMES = {"Devil's Gorge", "Trout Canyon", "Emerald Gorge", "Bear Gorge", "Furon Canyon", "Fairy Gorge",
        "Thunder Ravine", "Infernet Canyon"};
    static final String[] PLACE_NAMES = {"Chamois", "Black Lake", "Breach", "Eagle", "White Pass",
        "Red Needle", "Serac", "Cold Combe", "Ibex", "Great Gully",
        "Round Head", "Marmot", "Blue Glacier", "Ridge", "Isard", "Lost Vale",
        "Flat Stone", "Balcony", "Gentian", "Waterfall", "Larch", "Edelweiss"};
    static final String[] TRAIL_NAMES = {"Tour of the Crests", "Balcony Trail", "Ibex Trail", "Shepherds' Way", "Summit Way",
        "Giant's Trail"};
    static final String[] TOURING_NAMES = {"Snowshoe Loop", "Skin Track", "White Hare Trail", "Col Tour", "Moonlight Trail", "Ptarmigan Trail"},
        BIKE_NAMES = {"Roots", "Dust Devil", "Marmot Line", "Berm Street", "Rock Garden", "Golden Dirt", "Gravity", "Hay Ride", "Pump It", "Loose Ends",
            "Cowbell", "Black Widow"};

    /** A polyline with heights. Points are about six blocks apart; s is the distance from the top. */
    public static final class Path {
        public final Type type;
        public final String name;
        public final int number, color, index;
        public final double[] x, y, z, s;
        final double[] bend;
        /** Canyon and river profile: water level and bed kind per whole block of s. */
        float[] level;
        byte[] stage;
        final double half, reach;
        /** Straight courses run along a cardinal direction. */
        public int dir = -1;

        Path(int index, Type type, String name, int number, int color, double[] x, double[] y, double[] z) {
            this.index = index;
            this.type = type;
            this.name = name;
            this.number = number;
            this.color = color;
            this.x = x;
            this.y = y;
            this.z = z;
            half = type.half;
            reach = type.reach + type.half;
            int n = x.length;
            s = new double[n];
            bend = new double[n];
            for (int i = 1; i < n; i++) {
                s[i] = s[i - 1] + hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
            }
            for (int i = 1; i < n - 1; i++) {
                double ax = x[i] - x[i - 1], az = z[i] - z[i - 1], bx = x[i + 1] - x[i], bz = z[i + 1] - z[i];
                double la = hypot(ax, az), lb = hypot(bx, bz);
                if (la > .01 && lb > .01) {
                    bend[i] = (ax * bz - az * bx) / (la * lb) / ((la + lb) / 2);
                }
            }
        }

        public double length() {
            return s[s.length - 1];
        }

        /** Two lines side by side, one against the other. */
        boolean parallel() {
            return type == Type.SLALOM && name.startsWith("Parallel");
        }

        int seg(double at) {
            int lo = 0, hi = s.length - 1;
            while (hi - lo > 1) {
                int m = (lo + hi) >>> 1;
                if (s[m] <= at) {
                    lo = m;
                } else {
                    hi = m;
                }
            }
            return lo;
        }

        /** x, y, z and unit direction at distance at. */
        public double[] point(double at) {
            at = max(0, min(length() - 1e-6, at));
            int i = seg(at);
            double l = s[i + 1] - s[i], t = l < 1e-9 ? 0 : (at - s[i]) / l;
            return new double[] {mix(x[i], x[i + 1], t), mix(y[i], y[i + 1], t), mix(z[i], z[i + 1], t), (x[i + 1] - x[i]) / max(l, 1e-9),
                (z[i + 1] - z[i]) / max(l, 1e-9)};
        }

        volatile int[] rungs;
        volatile boolean sought;

        public int stageAt(double at) {
            return stage == null ? 0 : stage[(int) max(0, min(stage.length - 1, at))];
        }

        public float levelAt(double at) {
            return level[(int) max(0, min(level.length - 1, at))];
        }

        public String title() {
            return switch (type) {
                case RUN -> T.pack("%s %s", COLOURS[color], number) + " • " + name;
                case BIKE -> T.pack("%s %s", BIKE_COLOURS[color], number) + " • " + name;
                default -> name;
            };
        }
    }

    /** Nearest point of a path to a column. */
    public static final class Near {
        public Path path;
        public double d = 1e9, lat, s, y, bend;
    }

    record Pad(double x, double z, double r, int y, double fade, int skin) {
    }

    public record Lift(String name, LiftKind car, int seats, int color, int x1, int y1, int z1, int x2, int y2, int z2) {
        double length() {
            return hypot(x2 - x1, z2 - z1);
        }

        /** Is a column this close to the line on the map? */
        boolean near(int x, int z, double margin) {
            double bx = x2 - x1, bz = z2 - z1, t = max(0, min(1, ((x - x1) * bx + (z - z1) * bz) / (bx * bx + bz * bz)));
            return hypot(x - x1 - bx * t, z - z1 - bz * t) <= margin;
        }
    }

    /** Something to build: y is -999 when it follows the finished ground. */
    record Struct(String kind, int x, int y, int z, int dir, int arg, String name, int reach) {
    }

    /** Climbing wall: base centre, ground level, facing, half width, top height. */
    public record Crag(int x, int y, int z, int dir, int half, int height, String name) {
    }

    public record Spot(int x, int y, int z, int dir, String type, int side) {
    }

    public final Kind kind;
    /** Height of the highest summit of the world. */
    public static final int SUMMIT = 5550;
    public final int i, j, cx, cz, dir, radius, yb, yp;
    /** No resort in this cell: the sea, wild country, or a region between two seasons. */
    public final boolean absent;
    public final long seed;
    public final String name;
    public final List<Path> paths = new ArrayList<>();
    final List<Pad> pads = new ArrayList<>();
    public final List<Lift> lifts = new ArrayList<>();
    final List<Struct> structs = new ArrayList<>();
    public final List<Crag> crags = new ArrayList<>();
    final List<Zipline> zips = new ArrayList<>();
    /** Main village, hamlet, summer camp: x, z, dir; y is yb. */
    public final int[][] villages;
    private final Map<Long, int[]> grid = new HashMap<>();
    private final Map<Long, List<Struct>> plan = new HashMap<>();
    private volatile boolean built;

    Resort(long seed, int i, int j, boolean giant) {
        this.seed = seed;
        this.i = i;
        this.j = j;
        double r = hash(seed + 500, i, j) * .5 + .5;
        int x, z;
        if (giant) {
            kind = Kind.TITAN;
            x = i * CELL + CELL / 2;
            z = j * CELL + CELL / 2;
            boolean first = Lattice.tallest(seed, i, j);
            radius = (int) (kind.radius * (first ? 1 : .7 + .3 * r));
            int play = CELL - EDGE - radius - 20;
            x += (int) (play * hash(seed + 502, i, j));
            z += (int) (play * hash(seed + 503, i, j));
            double ground = around(seed, x, z, radius);
            absent = !first && ground < 60;
            yb = (int) max(140, ground);
            yp = first ? SUMMIT : (int) max(yb + 2300, 3300 + 2150 * pow(r, .8));
            name = first ? GIANT_NAMES[0] : GIANT_NAMES[1 + (int) (r * 1e6) % (GIANT_NAMES.length - 1)];
        } else {
            // The best of a few sites: level ground, high above the sea.
            int bx = 0, bz = 0;
            double best = -1e9;
            for (int n = 0; n < 7; n++) {
                int qx = i * CELL + (int) (640 * hash(seed + 502 + n * 17, i, j)),
                    qz = j * CELL + (int) (640 * hash(seed + 503 + n * 17, i, j));
                double g = around(seed, qx, qz, 1250), slope = abs(Atlas.raw(seed, qx + 900, qz) - Atlas.raw(seed, qx - 900, qz))
                    + abs(Atlas.raw(seed, qx, qz + 900) - Atlas.raw(seed, qx, qz - 900));
                double score = min(g, 1700) * .5 - .4 * slope + (n == 0 ? 40 : 0);
                if (score > best) {
                    best = score;
                    bx = qx;
                    bz = qz;
                }
            }
            x = bx;
            z = bz;
            double ground = around(seed, x, z, 1250);
            Kind k = Lattice.dealt(seed, i, j);
            boolean near = k != null, home = i == 0 && j == 0;
            double season = Climates.season(seed, i * CELL, j * CELL);
            if (k == null) {
                List<Kind> l = season > .5 ? Kind.WINTER : Kind.SUMMER;
                k = l.get((int) (r * .99999 * l.size()));
            }
            // A village in two stands near 2150 m, the others anywhere between the valley and the glaciers.
            double q = hash(seed + 504, i, j), at = hash(seed + 510, i, j) > .04 ? 2150 + 38 * q : mix(k.low, k.high, q * .5 + .5);
            at = max(VALLEY, max(ground - 420, min(ground + 900, home ? 1500 + 12 * q : at)));
            // Wild country a good quarter of the time, always between two seasons, by the sea and on the highest chains.
            absent = !near && (hash(seed + 509, i, j) < (season > .5 ? -.3 : -.85) || season > .2 && season < .8 || ground < 480 || at > 2800
                || season < .5 && winterAround(seed, i, j));
            kind = k;
            radius = (int) (k.radius * (1 + .08 * hash(seed + 501, i, j)));
            yb = (int) min(at, TOP - 160 - k.height * .55);
            yp = (int) min(TOP - 5 + 5 * q, yb + k.height * (1 + .16 * hash(seed + 505, i, j)));
            name = RESORT_NAMES[floorMod(i + j * 8 + (int) (hash(seed + 506, 0, 0) * 50), RESORT_NAMES.length)];
        }
        cx = x;
        cz = z;
        dir = (int) ((hash(seed + 507, i, j) * .5 + .4999) * 4) & 3;
        int side = hash(seed + 508, i, j) > 0 ? 1 : 3;
        int[] turns = {0, side, 2};
        villages = new int[3][];
        for (int v = 0; v < 3; v++) {
            int d = (dir + turns[v]) & 3, at = radius + 20;
            villages[v] = new int[] {cx + DIR[d][0] * at, cz + DIR[d][1] * at, d};
        }
    }

    /** Villages stand above the first of these altitudes, no lift climbs over the second. */
    static final int VALLEY = 1205, TOP = 3800;

    private static boolean winterAround(long seed, int i, int j) {
        for (int[] d : DIR) {
            if (Climates.season(seed, (i + d[0]) * CELL, (j + d[1]) * CELL) >= .8) {
                return true;
            }
        }
        return false;
    }

    /** How much the country around follows this mountain, in altitude and in season: 1 at its foot, 0 far away. */
    double influence(double x, double z) {
        double out = hypot(x - cx, z - cz) - radius - EDGE, far = kind == Kind.TITAN ? 900 : 2150;
        return smooth((far - out) / far);
    }

    /** Mean elevation of the country a mountain will stand on. */
    static double around(long seed, int x, int z, int r) {
        double sum = max(-60, Atlas.raw(seed, x, z));
        for (int k = 0; k < 8; k++) {
            sum += max(-60, Atlas.raw(seed, x + r * cos(k * PI / 4), z + r * sin(k * PI / 4)));
        }
        return sum / 9;
    }

    /** The same mountain, even when two threads have each made their own copy of it. */
    boolean same(Resort o) {
        return o.i == i && o.j == j;
    }

    public int[] main() {
        return villages[0];
    }

    boolean summerKind() {
        return kind == Kind.WHITE_WATER || kind == Kind.HIKING || kind == Kind.BIKE_PARK;
    }

    // ---- Layout ------------------------------------------------------------
    /** Lays the whole mountain out once, on first use of its details. */
    boolean isReady() {
        return built;
    }

    Resort ready() {
        if (!built) {
            synchronized (this) {
                if (!built) {
                    layout();
                    index();
                    built = true;
                }
            }
        }
        return this;
    }

    private void layout() {
        draft.random = new Random(seed * 31 + i * 7919L + j * 104729L);
        if (kind == Kind.TITAN) {
            titan();
            return;
        }
        // Top station and villages.
        pads.add(new Pad(cx + .5, cz + .5, 62, yp, 40, 0));
        for (int v = 0; v < 3; v++) {
            villagePlans.village(v);
        }
        int m = villages[0][2], h = villages[1][2], w = villages[2][2];
        if (!summerKind()) {
            double stadium = runPlans.stadium(villages[0], runPlans.mainStadium()),
                annexe = runPlans.stadium(villages[1], runPlans.smallStadium());
            liftPlans.stadium(villages[0], stadium, "Stadium Chairlift", runPlans.lanes.get(0));
            Lift upper = liftPlans.stadium(villages[1], annexe, "Training Chairlift", runPlans.lanes.get(1));
            int n = 1;
            int[] main = switch (kind) {
                case FAMILY -> new int[] {0, 0, 1, 1, 1, 2};
                case FREERIDE -> new int[] {3, 3, 3, 2, 2, 1};
                case GLACIER -> new int[] {3, 3, 2, 2, 2, 1, 1};
                case NORDIC -> new int[] {0, 1, 1, 2};
                case BEGINNER -> new int[] {0, 0, 0, 1};
                case FREESTYLE -> new int[] {1, 1, 2, 2, 3};
                default -> new int[] {0, 1, 1, 2, 2, 2, 3, 3};
            };
            int[] ham = switch (kind) {
                case FAMILY -> new int[] {0, 1, 2};
                case FREERIDE, GLACIER -> new int[] {3, 3, 3};
                case NORDIC -> new int[] {0, 1};
                case BEGINNER -> new int[] {0, 0};
                default -> new int[] {1, 1, 2, 3};
            };
            double[] slope = {.15, .25, .37, draft.steep() > .5 ? .85 : .58};
            for (int k = 0; k < main.length; k++) {
                runPlans.piste(m, (k % 2 == 0 ? 1 : -1) * (.4 + (k / 2) * .62 / max(1, (main.length - 1) / 2)),
                    slope[main[k]] * draft.rnd(.92, 1.08),
                    main[k], n++, villages[0], stadium);
            }
            for (int k = 0; k < ham.length; k++) {
                runPlans.piste(h, (k - (ham.length - 1) / 2.0) * 1.3 / ham.length + ((h - m & 3) == 1 ? -.1 : .1),
                    slope[ham[k]] * draft.rnd(.92, 1.08),
                    ham[k], n++, villages[1], annexe);
            }
            // The third face: quieter runs, down to a hamlet of its own.
            int[] back = switch (kind) {
                case FAMILY, BEGINNER -> new int[] {0, 1};
                case NORDIC -> new int[] {1};
                case FREERIDE, GLACIER -> new int[] {2, 3};
                default -> new int[] {1, 2};
            };
            for (int k = 0; k < back.length; k++) {
                runPlans.piste(w, (k == 0 ? -1 : 1) * .42, slope[back[k]] * draft.rnd(.92, 1.08), back[k], n++, villages[2], 0);
            }
            // Steep itineraries over the wild shoulder.
            for (int k = 0; k < (kind == Kind.FREERIDE ? 3 : kind == Kind.BEGINNER ? 0 : 1); k++) {
                runPlans.piste(m, (((h - m) & 3) == 1 ? -1 : 1) * (1.05 + k * .16), .62, 3, n++, villages[0], stadium);
            }
            if (kind == Kind.FAMILY || kind == Kind.CLASSIC || kind == Kind.BEGINNER) {
                runPlans.luge(villages[1], n++, annexe, upper);
            }
            if (kind == Kind.NORDIC) {
                for (int k = 0; k < 3; k++) {
                    runPlans.loop(villages[0], 150 + k * 85, k);
                }
            }
            liftPlans.layLifts(m, h, w, stadium, annexe);
        }
        if (kind == Kind.WHITE_WATER || kind == Kind.HIKING) {
            liftPlans.railway(T.pack("%s Rack Railway", name), LiftKind.RACK_RAILWAY, 80, villages[0]);
        }
        if (summerKind()) {
            for (int v = 0; v < 3; v++) {
                villagePlans.summit(villages[v], v);
            }
        } else {
            villagePlans.touring(villages[2]);
        }
        // Mountain huts and restaurants beside the runs.
        int[] huts = {};
        List<Path> runs = new ArrayList<>(paths);
        int c = 0;
        for (Path p : runs) {
            if (p.type == Type.RUN) {
                for (double t : new double[] {.36, .68}) {
                    if (draft.random.nextDouble() < .45) {
                        continue;
                    }
                    double[] q = p.point(p.length() * t);
                    double sgn = draft.random.nextBoolean() ? 1 : -1, off = p.half + 15;
                    double px = q[0] - q[4] * off * sgn, pz = q[2] + q[3] * off * sgn;
                    if (draft.crowded(px, pz, p, 17)) {
                        continue;
                    }
                    String what = c++ % 3 == 0 ? "restaurant" : "ski_chalet";
                    pads.add(new Pad(px, pz, what.equals("restaurant") ? 12 : 9, (int) floor(q[1]), 18, 1));
                    int face = ResortDraft.facing(-(-q[4] * sgn), -(q[3] * sgn));
                    structs.add(new Struct(what, (int) floor(px), (int) floor(q[1]), (int) floor(pz), face, c,
                        RESORT_NAMES[floorMod(c + i, RESORT_NAMES.length)], 14));
                }
            }
        }
        liftPlans.findCoaster();
        Zipline.plan(this);
        villagePlans.top();
        ways.finish();
    }

    volatile Map<Long, List<Slopeside.Piece>> slopeside;

    /** Equipment of the runs by chunk, laid out the first time somebody comes near. */
    Map<Long, List<Slopeside.Piece>> slopeside() {
        var known = slopeside;
        if (known == null) {
            synchronized (paths) {
                if (slopeside == null) {
                    slopeside = Slopeside.plan(this);
                }
                known = slopeside;
            }
        }
        return known;
    }

    static final byte WALK_STAGE = 0, POOL_STAGE = 1, SLIDE_STAGE = 2, JUMP_STAGE = 3, ABSEIL_STAGE = 4, CALM = 5, RAPID = 6, DROP = 7,
        GORGE = 8;

    private void titan() {
        pads.add(new Pad(cx + .5, cz + .5, 9, yp, 14, 3));
        int m = villages[0][2];
        for (int v = 0; v < 3; v += 2) {
            villagePlans.village(v == 0 ? 0 : 2);
        }
        for (int v = 0; v < 3; v += 2) {
            int f = villages[v][2];
            double a = atan2(DIR[f][1], DIR[f][0]);
            int w = v;
            double[][] p = draft.pick(16, 40,
                () -> ResortDraft.relax(
                    draft.join(draft.march(cx + 30 * cos(a), cz + 30 * sin(a), .52 + .06 * w, w == 0 ? 190 : 120, f, .12, .96, 0, .2, 0),
                        villages[w][0] - DIR[f][0] * 40, villages[w][1] - DIR[f][1] * 40),
                    1),
                z -> draft.heights(z, 2, 1, -.7, yb));
            Path trail = draft.add(Type.TRAIL, v == 0 ? "Giant's Trail" : "Summit Way", v + 1, v == 0 ? 2 : 3, p,
                draft.heights(p, 2, 1, -.7, yb));
            runPlans.dress(trail, 240);
            // High huts every five hundred metres of climb.
            double next = yp - 380;
            int c = 0;
            for (double s = 20; s < trail.length(); s += 6) {
                double[] q = trail.point(s);
                if (q[1] > next || q[1] < yb + 200) {
                    continue;
                }
                next -= 520;
                double px = q[0] - q[4] * 17, pz = q[2] + q[3] * 17;
                pads.add(new Pad(px, pz, 10, (int) floor(q[1]), 20, 3));
                structs.add(new Struct(c++ % 2 == 0 ? "refuge" : "camp", (int) floor(px), (int) floor(q[1]), (int) floor(pz),
                    ResortDraft.facing(q[4], -q[3]), c, PLACE_NAMES[floorMod(c * 3 + v, PLACE_NAMES.length)], 14));
            }
        }
        for (int k = 0; k < 4; k++) {
            int f = k & 3;
            double a = atan2(DIR[f][1], DIR[f][0]) + .5;
            double[][] p = draft.pick(16, 40,
                () -> ResortDraft.relax(draft.march(cx + 34 * cos(a), cz + 34 * sin(a), 1.15, 420, f, .2, .94, 0, .12, .5), 4),
                z -> draft.heights(z, 5, 1.25, -.45, yb));
            Path gully = draft.add(Type.RUN, T.pack("%s Couloir", PLACE_NAMES[floorMod(k * 5 + i, PLACE_NAMES.length)]), k + 1, 3, p,
                draft.heights(p, 5, 1.25, -.45, yb));
            // The way home follows the foot of the giant to the nearest camp.
            double[] e = gully.point(gully.length());
            int[] home = hypot(villages[0][0] - e[0], villages[0][1] - e[2]) < hypot(villages[2][0] - e[0], villages[2][1] - e[2])
                ? villages[0]
                : villages[2];
            runPlans.link(new double[][] {{e[0], e[2]}, {e[0] + e[3] * 6, e[2] + e[4] * 6}}, e[1], home, gully);
        }
        structs.add(new Struct("cross", cx, yp, cz, m, 0, name, 3));
        structs.add(new Struct("heli_drop", cx + DIR[m][0] * 6, yp, cz + DIR[m][1] * 6, m, 0, name, 4));
    }

    // ---- Index ---------------------------------------------------------------
    private static final int G = 32;

    static long key(int a, int b) {
        return ((long) a << 32) | (b & 0xffffffffL);
    }

    private void index() {
        Map<Long, List<Integer>> tmp = new HashMap<>();
        for (Path p : paths) {
            for (int k = 0; k < p.x.length - 1; k++) {
                double r = p.reach + 2;
                for (int a = floorDiv((int) floor(min(p.x[k], p.x[k + 1]) - r), G); a <= floorDiv((int) ceil(max(p.x[k], p.x[k + 1]) + r),
                    G); a++) {
                    for (int b = floorDiv((int) floor(min(p.z[k], p.z[k + 1]) - r), G); b <= floorDiv(
                        (int) ceil(max(p.z[k], p.z[k + 1]) + r), G); b++) {
                        tmp.computeIfAbsent(key(a, b), q -> new ArrayList<>()).add(p.index << 16 | k);
                    }
                }
            }
        }
        tmp.forEach((k, l) -> grid.put(k, l.stream().mapToInt(Integer::intValue).toArray()));
        for (Struct s : structs) {
            for (int a = (s.x - s.reach) >> 4; a <= (s.x + s.reach) >> 4; a++) {
                for (int b = (s.z - s.reach) >> 4; b <= (s.z + s.reach) >> 4; b++) {
                    plan.computeIfAbsent(key(a, b), q -> new ArrayList<>()).add(s);
                }
            }
        }
    }

    List<Struct> planned(int chunkX, int chunkZ) {
        return ready().plan.getOrDefault(key(chunkX, chunkZ), List.of());
    }

    /** Nearest point of every path within reach of a column. */
    public List<Near> near(double x, double z) {
        ready();
        int[] segs = grid.get(key(floorDiv((int) floor(x), G), floorDiv((int) floor(z), G)));
        if (segs == null) {
            return List.of();
        }
        List<Near> out = new ArrayList<>(4);
        Near cur = null;
        for (int e : segs) {
            Path p = paths.get(e >>> 16);
            int k = e & 0xffff;
            double ax = p.x[k], az = p.z[k], bx = p.x[k + 1] - ax, bz = p.z[k + 1] - az, l2 = bx * bx + bz * bz;
            double t = l2 < 1e-9 ? 0 : max(0, min(1, ((x - ax) * bx + (z - az) * bz) / l2));
            double qx = x - ax - bx * t, qz = z - az - bz * t, d = sqrt(qx * qx + qz * qz);
            if (d > p.reach) {
                continue;
            }
            if (cur == null || cur.path != p) {
                cur = null;
                for (Near o : out) {
                    if (o.path == p) {
                        cur = o;
                    }
                }
                if (cur == null) {
                    cur = new Near();
                    cur.path = p;
                    out.add(cur);
                }
            }
            if (d < cur.d) {
                cur.d = d;
                cur.s = mix(p.s[k], p.s[k + 1], t);
                cur.y = mix(p.y[k], p.y[k + 1], t);
                cur.lat = (bx * qz - bz * qx) > 0 ? d : -d;
                cur.bend = mix(p.bend[k], p.bend[k + 1], t);
            }
        }
        return out;
    }

    /** Ridge of the building standing at a point, or far below the ground. */
    double roof(double x, double z) {
        double top = -1e9;
        for (Struct s : structs) {
            // The reach of a building includes its garden: its roof covers rather less.
            double half = s.reach * .62 + 1;
            if (s.kind.equals("lift_station") || s.reach < 8 || abs(s.x - x) > half || abs(s.z - z) > half) {
                continue;
            }
            top = max(top,
                (s.y == -999 ? Landmarks.ground(seed, s.x, s.z) : s.y) + (s.kind.equals("hotel") || s.kind.equals("town_hall") ? 26 : 16));
        }
        return top;
    }

    // ---- Parts ----
    /** Natural shape of a big mountain, before anything is built on it. */
    final ResortShape shape = new ResortShape(this);
    /** Tools shared by the planners of a resort: lines that find their way down a slope, their heights, and what is free around them. */
    final ResortDraft draft = new ResortDraft(this);
    /** Draws the runs of a resort, the courses of its stadiums and the ways between them. */
    final ResortRuns runPlans = new ResortRuns(this);
    /** Places the lifts of a resort, and finds room for its sled on rails. */
    final ResortLifts liftPlans = new ResortLifts(this);
    /** Joins every start, station and deck to the rest of the mountain. */
    final ResortWays ways = new ResortWays(this);
    /** Lays out the villages of a resort and what stands on its summits. */
    final ResortVillages villagePlans = new ResortVillages(this);
    /** Canyons and rivers of a resort, their ways in and out. */
    final ResortWaters waterPlans = new ResortWaters(this);
    /** Cuts the runs, waters, pads and walls of a resort into the ground, column by column. */
    final ResortCarver carver = new ResortCarver(this);
    /** Gates of the slaloms, from the start to the finish. */
    final ResortCourses courses = new ResortCourses(this);
}
