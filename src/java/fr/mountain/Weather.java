package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;

/**
 * Weather of the mountains: a function of the seed, of the zone and of the hour, the same on both sides, known in advance for
 * whoever reads the bulletin. Every quarter of a day has its sky; one melts into the next. Players change it zone by zone.
 */
final class Weather {
    /** Skies: share of rain or snow, thunder, wind on the ridges in km/h, fog, and how much warmer or colder than usual. */
    enum Sky {
        CLEAR("Clear sky", "☀", 0, 0, 14, 0, 0),
        CLOUDY("Cloudy", "☁", 0, 0, 26, .06, -1),
        CLOUD_SEA("Sea of clouds", "≋", 0, 0, 6, 0, 1),
        FOG("Patches of fog", "≡", 0, 0, 7, 1, -1),
        SNOWFALL("Snowfall", "❄", 1, 0, 26, .3, -3),
        BLIZZARD("Blizzard", "❄", 1, 0, 88, .6, -8),
        GALE("Gale on the ridges", "↯", 0, 0, 84, 0, -3),
        THUNDER("Mountain thunderstorm", "ϟ", 1, 1, 52, .25, -1),
        FROST("Hard frost", "✱", 0, 0, 9, 0, -12),
        FOEHN("Warm foehn wind", "☼", 0, 0, 46, 0, 9),
        FLURRIES("Light snow", "❄", .45, 0, 12, .12, -2),
        WHITEOUT("Whiteout", "❄", 1, 0, 40, .93, -6),
        RAIN("Rain", "☂", 1, 0, 22, .2, 0),
        SHOWERS("Showers", "☂", .45, 0, 24, .05, 1);
        final String label, sign;
        final double rain, thunder, wind, fog, warmth;
        /** Snow whatever the climate, when somebody orders this sky outside the mountains. */
        final boolean white;

        Sky(String label, String sign, double rain, double thunder, double wind, double fog, double warmth) {
            this.label = label;
            this.sign = sign;
            this.rain = rain;
            this.thunder = thunder;
            this.wind = wind;
            this.fog = fog;
            this.warmth = warmth;
            white = sign.equals("❄");
        }

        /** The sky in its usual strength, under the wind of the day. */
        State usual(double heading) {
            return new State(this, rain, thunder, wind, fog, warmth, this == CLOUD_SEA ? 1 : 0, heading, GUSTS);
        }
    }

    /** Usual strength of the gusts, as a share of the wind. */
    static final double GUSTS = .35;

    /**
     * The sky of the moment over a place. sea is how much of a sea of clouds there is, heading where the wind blows to in
     * radians (NaN in an order that leaves it alone), gusts how much the wind comes and goes.
     */
    record State(Sky sky, double rain, double thunder, double wind, double fog, double warmth, double sea, double heading, double gusts) {
        static final int FIGURES = 8;

        double[] figures() {
            return new double[] {rain, thunder, wind, fog, warmth, sea, heading, gusts};
        }

        static State of(int sky, double[] a) {
            Sky[] all = Sky.values();
            double[] c = a.clone();
            for (int i = 0; i < c.length; i++) {
                c[i] = i != 6 && !Double.isFinite(c[i]) ? 0 : i == 2 ? Math.max(0, Math.min(160, c[i])) : i == 4 ? Math.max(-30, Math.min(30, c[i]))
                    : i == 6 ? Double.isFinite(c[i]) ? c[i] : Double.NaN : Alps.clamp(c[i]);
            }
            return new State(all[Math.floorMod(sky, all.length)], c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7]);
        }

        State turned(double heading) {
            return new State(sky, rain, thunder, wind, fog, warmth, sea, heading, gusts);
        }
    }

    /** Ticks of a spell of weather: a quarter of a day. */
    static final int SPELL = 6000;
    /** Set by an operator over all the mountains until the next order, or null. */
    static Sky forced;
    /** Quarter at which the forecast stands still, when the rules of the game stop the weather; the lowest number otherwise. */
    static long still = Long.MIN_VALUE;

    private Weather() {
    }

    // ---- Forecast ------------------------------------------------------------------------
    /** Sky of a quarter of a day over a zone, counted from the first morning. Fronts come from the west and cross the zones one by one. */
    static Sky spell(long seed, long zone, long quarter) {
        double x = (int) (zone >> 32) / (double) Resort.CELL, z = (int) zone / (double) Resort.CELL;
        double pressure = Alps.noise(seed + 9101, quarter * .31 - x * .45, 4.7 + z * .3, 1), wet = Alps.noise(seed + 9103, quarter * .47 - x * .4, 1.3 + z * .37, 1);
        double blow = Alps.noise(seed + 9105, quarter * .39 - x * .3, 7.9 + z * .41, 1), warm = Alps.noise(seed + 9107, quarter * .13 - x * .1, 2.2 + z * .17, 1);
        int part = (int) Math.floorMod(quarter, 4L);
        if (pressure < -.3) {
            return blow > .22 ? Sky.BLIZZARD : part == 1 && warm > .1 ? Sky.THUNDER : wet > .55 ? Sky.WHITEOUT : Sky.SNOWFALL;
        }
        if (pressure < 0) {
            return part == 1 && wet > .2 && warm > 0 ? Sky.THUNDER : wet > .25 ? Sky.SNOWFALL : wet > .05 ? Sky.FLURRIES : wet < -.35 ? Sky.FOG : Sky.CLOUDY;
        }
        if (blow > .38) {
            return warm > .15 ? Sky.FOEHN : Sky.GALE;
        }
        if (wet > .2 && (part == 0 || part == 3)) {
            return Sky.CLOUD_SEA;
        }
        return warm < -.35 ? Sky.FROST : wet < -.45 && part != 1 ? Sky.FOG : Sky.CLEAR;
    }

    static long quarter(Level l) {
        return still != Long.MIN_VALUE ? still : Math.floorDiv(l.getOverworldClockTime(), (long) SPELL);
    }

    static boolean ours(Level l) {
        return l.dimension() == Mountain.WORLD && Settings.rules.mountainWeather;
    }

    /** What the sky of a zone does when nobody changes it. */
    private static State natural(Level l, Zones.Zone z) {
        double heading = breeze(l, z);
        if (!ours(l)) {
            // Elsewhere the sky is the game's own.
            Sky s = l.thunderLevel * l.rainLevel > .9 ? Sky.THUNDER : l.rainLevel > .2 ? Sky.RAIN : Sky.CLEAR;
            double calm = Math.pow(.5 + .5 * Alps.noise(Terrain.seed + 9001, l.getGameTime() / 1200.0, 3, 11), 1.6) * 40;
            return new State(s, l.rainLevel, l.thunderLevel, s.wind + calm, 0, 0, 0, heading, GUSTS);
        }
        if (forced != null) {
            return forced.usual(heading);
        }
        long q = quarter(l);
        double t = still != Long.MIN_VALUE ? 1 : Alps.smooth(Alps.clamp(Math.floorMod(l.getOverworldClockTime(), (long) SPELL) / 900.0));
        return mix(spell(Terrain.seed, z.key(), q - 1).usual(heading), spell(Terrain.seed, z.key(), q).usual(heading), t);
    }

    /** The sky of a whole zone, orders included. */
    static State over(Level l, Zones.Zone z) {
        State s = natural(l, z);
        var o = Zones.of(l).orders.get(z.key());
        return o == null || o.over(l.getGameTime()) ? s : o.over(s, l.getGameTime());
    }

    /** The skies already worked out in this tick, by squares of sixteen metres. */
    private static final class Seen {
        Level level;
        long tick;
        int version;
        final java.util.Map<Long, State> all = new java.util.HashMap<>();
    }

    private static final ThreadLocal<Seen> SEEN = ThreadLocal.withInitial(Seen::new);

    /** The sky over a place: that of its zone, blended with the next one near the border. */
    static State at(Level l, double x, double z) {
        Seen s = SEEN.get();
        long now = l.getGameTime();
        if (s.level != l || s.tick != now || s.version != Zones.version) {
            s.level = l;
            s.tick = now;
            s.version = Zones.version;
            s.all.clear();
        }
        int i = (int) Math.floor(x) >> 4, j = (int) Math.floor(z) >> 4;
        State known = s.all.get(Zones.key(i, j));
        if (known != null) {
            return known;
        }
        State out = null;
        double sum = 0;
        for (Zones.Zone q : Zones.around(l, i * 16 + 8, j * 16 + 8)) {
            State one = over(l, q);
            sum += q.share();
            out = out == null ? one : mix(out, one, q.share() / sum);
        }
        s.all.put(Zones.key(i, j), out);
        return out;
    }

    static State mix(State a, State b, double t) {
        if (t <= 0 || t >= 1) {
            return t <= 0 ? a : b;
        }
        double east = Alps.mix(Math.cos(a.heading), Math.cos(b.heading), t), south = Alps.mix(Math.sin(a.heading), Math.sin(b.heading), t);
        return new State(t < .5 ? a.sky : b.sky, Alps.mix(a.rain, b.rain, t), Alps.mix(a.thunder, b.thunder, t), Alps.mix(a.wind, b.wind, t),
            Alps.mix(a.fog, b.fog, t), Alps.mix(a.warmth, b.warmth, t), Alps.mix(a.sea, b.sea, t), Math.atan2(south, east), Alps.mix(a.gusts, b.gusts, t));
    }

    // ---- Rain and snow -------------------------------------------------------------------
    /** Name of a sky at a place: the same clouds bring rain below the snow line and snow above it. */
    static String label(Level l, Sky s, BlockPos p) {
        if (white(l, p)) {
            return s == Sky.RAIN ? Sky.SNOWFALL.label : s == Sky.SHOWERS ? Sky.FLURRIES.label : s.label;
        }
        return switch (s) {
            case SNOWFALL -> l.dimension() == Mountain.WORLD ? Sky.RAIN.label : s.label;
            case FLURRIES -> l.dimension() == Mountain.WORLD ? Sky.SHOWERS.label : s.label;
            case BLIZZARD -> l.dimension() == Mountain.WORLD ? "Storm" : s.label;
            case WHITEOUT -> l.dimension() == Mountain.WORLD ? "Rain and thick fog" : s.label;
            default -> s.label;
        };
    }

    static boolean white(Level l, BlockPos p) {
        return l.getBiome(p).value().getPrecipitationAt(p, l.getSeaLevel()) == net.minecraft.world.level.biome.Biome.Precipitation.SNOW;
    }

    static boolean raining(Level l, double x, double z) {
        return at(l, x, z).rain > .2;
    }

    static boolean thundering(Level l, double x, double z) {
        State s = at(l, x, z);
        return s.rain > .2 && s.thunder > .5;
    }

    /** Takes the place of the game's own weather in the mountains; false leaves it alone. */
    static boolean rule(ServerLevel l) {
        if (!ours(l)) {
            return false;
        }
        boolean goes = l.getGameRules().get(GameRules.ADVANCE_WEATHER);
        if (goes != (still == Long.MIN_VALUE)) {
            still = goes ? Long.MIN_VALUE : quarter(l);
            Zones.version++;
            l.getServer().getPlayerList().getPlayers().forEach(Mountain::rules);
        }
        // The game knows one weather for a whole world: the worst one a player is under. Everything else asks about a place.
        double r = 0, t = 0;
        for (var p : l.players()) {
            State s = at(l, p.getX(), p.getZ());
            r = Math.max(r, s.rain);
            t = Math.max(t, s.thunder);
        }
        l.setRainLevel((float) r);
        l.setThunderLevel((float) t);
        return true;
    }

    // ---- What a player sees --------------------------------------------------------------
    private static float rain, thunder, rainO, thunderO;
    private static double lastX, lastZ;
    private static boolean shows;

    /** On the computer of a player: the rain that falls where they stand. */
    static void look(Level l, double x, double z) {
        boolean now = Zones.zoned(l);
        if (!now) {
            shows = false;
            return;
        }
        State s = at(l, x, z);
        rainO = rain;
        thunderO = thunder;
        rain = near(rain, s.rain);
        thunder = near(thunder, s.thunder);
        if (!shows || Math.hypot(x - lastX, z - lastZ) > 300) {
            rain = rainO = (float) s.rain;
            thunder = thunderO = (float) s.thunder;
        }
        lastX = x;
        lastZ = z;
        shows = true;
    }

    /** Rain as shown to the player, or -1 to leave it to the game. */
    static float shown(boolean storm, float part) {
        return !shows ? -1 : storm ? (thunderO + (thunder - thunderO) * part) * (rainO + (rain - rainO) * part) : rainO + (rain - rainO) * part;
    }

    static void hide() {
        shows = false;
    }

    private static float near(float now, double want) {
        return (float) (now < want ? Math.min(want, now + .01) : Math.max(want, now - .01));
    }

    // ---- Wind ----------------------------------------------------------------------------
    /** Mean wind in km/h at a place: calm in the valley, strong on the ridges. */
    static double wind(Level l, double x, double y, double z) {
        double breath = .75 + .5 * Math.abs(Alps.noise(Terrain.seed + 9001, l.getGameTime() / 1200.0, 6, 3));
        return at(l, x, z).wind * breath * (l.dimension() == Mountain.WORLD ? .3 + .7 * Alps.clamp((y - 200) / 2600) : .6 + .4 * Alps.clamp((y - 60) / 200));
    }

    static double wind(Level l, BlockPos p) {
        return wind(l, p.getX(), p.getY(), p.getZ());
    }

    static double wind(Level l, net.minecraft.world.phys.Vec3 p) {
        return wind(l, p.x, p.y, p.z);
    }

    /** Wind with its gusts, for what swings in it. */
    static double gust(Level l, double x, double y, double z, double tick) {
        double g = Alps.noise(Terrain.seed + 9007, tick / 23.0, 3, 1);
        return wind(l, x, y, z) * (1 + at(l, x, z).gusts * g);
    }

    static double gust(Level l, BlockPos p, double tick) {
        return gust(l, p.getX(), p.getY(), p.getZ(), tick);
    }

    /** Where the wind of a zone blows to, in radians; it turns slowly through the day. */
    private static double breeze(Level l, Zones.Zone z) {
        return Math.PI * Alps.hash(77, (int) (l.getOverworldClockTime() / 24000), 0) + .5 * Alps.noise(Terrain.seed + 9011, l.getGameTime() / 1200.0, 5, 9)
            + .7 * Alps.hash(78, z.x(), z.z());
    }

    /** Where the wind blows to at a place. */
    static double heading(Level l, double x, double z) {
        return at(l, x, z).heading;
    }

    static double heading(Level l, BlockPos p) {
        return heading(l, p.getX(), p.getZ());
    }

    // ---- Temperature, clouds and sight ---------------------------------------------------
    /** Hour of the day, 0 to 24. */
    static double hour(Level l) {
        return (Math.floorMod(l.getOverworldClockTime(), 24000L) / 1000.0 + 6) % 24;
    }

    /** Air in °C; warmth is that of the biome, 0 for snow and about .8 for a summer meadow. */
    static double temperature(Level l, double x, double y, double z, double warmth) {
        return temperature(y, warmth, hour(l), at(l, x, z));
    }

    static double temperature(double y, double warmth, double hour, State s) {
        double day = 4.5 * Math.cos((hour - 14) / 24 * 2 * Math.PI);
        // Under a sea of clouds the cold stays in the valley and the sun is above.
        double turned = s.sea * (y > 1500 ? 6 : -4);
        return 4 + 16 * Math.max(0, warmth) - y * .0065 + day + s.warmth + turned;
    }

    /** Warmth of a region: such that it freezes from the snow line up, in summer as in winter. */
    static double warmth(Level l, BlockPos p) {
        return ours(l) && Terrain.seed != 0 ? (.0065 * Climates.line(Terrain.seed, p.getX(), p.getZ()) - 3) / 16
            : Math.max(0, l.getBiome(p).value().getBaseTemperature());
    }

    static double temperature(Level l, BlockPos p) {
        return temperature(l, p.getX(), p.getY(), p.getZ(), warmth(l, p));
    }

    /** Top of the sea of clouds around here: a little above the nearest villages. */
    static double cloudTop(Level l, double x, double z) {
        if (l.dimension() != Mountain.WORLD) {
            return l.getSeaLevel() + 42 + 6 * Alps.noise(9013, x, z, 300);
        }
        Resort d = Terrain.seed == 0 ? null : Lattice.at(Terrain.seed, (int) x, (int) z);
        return (d == null || d.absent ? 640 : d.yb + 95) + 12 * Alps.noise(Terrain.seed + 9013, x, z, 700);
    }

    /** Thickness of the fog at a place, 0 to 1. */
    static double fog(Level l, double x, double y, double z) {
        if (!Zones.zoned(l)) {
            return 0;
        }
        State s = at(l, x, z);
        double f = s.fog;
        if (s.sky == Sky.FOG) {
            // Banks that drift with the wind.
            double drift = l.getGameTime() * .04;
            f *= Alps.smooth(Alps.clamp(.62 + 1.3 * Alps.noise(Terrain.seed + 9017, x + drift, z, 240)));
        }
        if (s.sea > 0) {
            double top = cloudTop(l, x, z);
            f = Math.max(f, s.sea * (y > top ? 0 : y > top - 70 ? Alps.clamp((top - y) / 6) : .22));
        }
        // Snow lifted by the wind on open ridges.
        if (s.wind > 60 && y > 1500 && ours(l)) {
            f = Math.max(f, (s.wind - 60) / 90);
        }
        return Alps.clamp(f);
    }

    /** How far one sees, in metres. */
    static int sight(double fog) {
        return (int) (14 + 1500 * Math.pow(1 - fog, 3));
    }

    /** Danger of avalanches on the usual scale, 1 to 5. */
    static int avalanche(double fresh, double wind, double air) {
        double r = 1 + fresh / 17 + Alps.clamp((wind - 35) / 50) * 1.3 + (air > 2 ? .9 : 0);
        return (int) Math.max(1, Math.min(5, Math.floor(r)));
    }

    static int avalanche(Level l, BlockPos p) {
        return avalanche(SnowCover.of(l).fall(l, p.getX(), p.getZ()).recent(), wind(l, p.above(300)), temperature(l, p.getX(), p.getY() + 300, p.getZ(), 0));
    }

    // ---- Bulletin ------------------------------------------------------------------------
    static final String[] PARTS = {"This morning", "This afternoon", "This evening", "Tonight"};
    private static final String[] NEXT = {"Tomorrow morning", "Tomorrow afternoon", "Tomorrow evening", "Tomorrow night"};

    /** Lines of the bulletin, ready for T.of. */
    static List<String> bulletin(Level l, BlockPos p) {
        List<String> out = new ArrayList<>();
        State s = at(l, p.getX(), p.getZ());
        double fog = fog(l, p.getX(), p.getY(), p.getZ());
        int air = (int) Math.round(temperature(l, p)), high = (int) Math.round(temperature(l, p.getX(), p.getY() + 1000, p.getZ(), 0));
        out.add(s.sky.sign + " " + label(l, s.sky, p) + "  •  " + T.pack("%s °C here", air) + "  •  " + T.pack("%s °C a thousand metres up", high));
        out.add(T.pack("Wind %s km/h", Math.round(wind(l, p))) + "  •  " + T.pack("%s km/h on the ridges", Math.round(wind(l, p.atY(2800)))) + "  •  " + T.pack("Visibility %s m", sight(fog)));
        SnowCover.Fall f = SnowCover.of(l).fall(l, p.getX(), p.getZ());
        out.add(T.pack("Fresh snow since last night: %s cm", Math.round(f.sinceDawn())) + "  •  " + T.pack("over two days: %s cm", Math.round(f.recent())));
        int risk = avalanche(l, p);
        out.add(T.pack("Avalanche danger: %s out of 5", risk) + "  •  " + DANGER[risk - 1]);
        Zones.Zone zone = Zones.at(l, p.getX(), p.getZ());
        var order = Zones.of(l).orders.get(zone.key());
        if (order != null && !order.over(l.getGameTime())) {
            String who = T.raw(order.who());
            out.add(who.isEmpty() ? "The weather is going back to its forecast" : order.until() <= 0 ? T.pack("Weather ordered by %s", who)
                : T.pack("Weather ordered by %s for %s min more", who, Math.max(1, (order.until() - l.getGameTime()) / 1200)));
        } else if (ours(l) && forced == null) {
            long q = quarter(l);
            for (int k = 1; k <= 7; k++) {
                int part = (int) Math.floorMod(q + k, 4L);
                boolean today = Math.floorDiv(q + k, 4L) == Math.floorDiv(q, 4L);
                if (!today && Math.floorDiv(q + k, 4L) > Math.floorDiv(q, 4L) + 1) {
                    break;
                }
                Sky n = spell(Terrain.seed, zone.key(), q + k);
                out.add(T.pack("%s: %s", today ? PARTS[part] : NEXT[part], label(l, n, p)));
            }
        }
        return out;
    }

    static final String[] DANGER = {"Low", "Moderate", "Considerable", "High", "Very high"};
}
