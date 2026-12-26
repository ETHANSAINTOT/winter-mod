package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;

/**
 * Weather of the mountains: a function of the seed and of the hour, the same on both sides, known in advance for whoever
 * reads the bulletin. Every quarter of a day has its sky; one melts into the next.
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
        FOEHN("Warm foehn wind", "☼", 0, 0, 46, 0, 9);
        final String label, sign;
        final double rain, thunder, wind, fog, warmth;

        Sky(String label, String sign, double rain, double thunder, double wind, double fog, double warmth) {
            this.label = label;
            this.sign = sign;
            this.rain = rain;
            this.thunder = thunder;
            this.wind = wind;
            this.fog = fog;
            this.warmth = warmth;
        }
    }

    /** The sky of the moment, blended with the one before; sea is how much of a sea of clouds there is. */
    record State(Sky sky, double rain, double thunder, double wind, double fog, double warmth, double sea) {
    }

    /** Ticks of a spell of weather: a quarter of a day. */
    static final int SPELL = 6000;
    /** Set by an operator until the next order, or null. */
    static Sky forced;
    private static float rain, thunder;

    private Weather() {
    }

    // ---- Forecast ------------------------------------------------------------------------
    /** Sky of a quarter of a day, counted from the first morning. */
    static Sky spell(long seed, long quarter) {
        double pressure = Alps.noise(seed + 9101, quarter * .31, 4.7, 1), wet = Alps.noise(seed + 9103, quarter * .47, 1.3, 1);
        double blow = Alps.noise(seed + 9105, quarter * .39, 7.9, 1), warm = Alps.noise(seed + 9107, quarter * .13, 2.2, 1);
        int part = (int) Math.floorMod(quarter, 4L);
        if (pressure < -.3) {
            return blow > .22 ? Sky.BLIZZARD : part == 1 && warm > .1 ? Sky.THUNDER : Sky.SNOWFALL;
        }
        if (pressure < 0) {
            return part == 1 && wet > .2 && warm > 0 ? Sky.THUNDER : wet > .25 ? Sky.SNOWFALL : wet < -.35 ? Sky.FOG : Sky.CLOUDY;
        }
        if (blow > .38) {
            return warm > .15 ? Sky.FOEHN : Sky.GALE;
        }
        if (wet > .2 && (part == 0 || part == 3)) {
            return Sky.CLOUD_SEA;
        }
        return warm < -.35 ? Sky.FROST : wet < -.45 && part != 1 ? Sky.FOG : Sky.CLEAR;
    }

    private static long quarter(Level l) {
        return Math.floorDiv(l.getOverworldClockTime(), (long) SPELL);
    }

    static boolean ours(Level l) {
        return l.dimension() == Mountain.WORLD && Settings.rules.mountainWeather;
    }

    static State at(Level l) {
        if (!ours(l)) {
            // Elsewhere the sky is the game's own.
            Sky s = l.isThundering() ? Sky.THUNDER : l.isRaining() ? Sky.SNOWFALL : Sky.CLEAR;
            double calm = Math.pow(.5 + .5 * Alps.noise(Terrain.seed + 9001, l.getGameTime() / 1200.0, 3, 11), 1.6) * 40;
            return new State(s, s.rain, s.thunder, s.wind + calm, 0, 0, 0);
        }
        long q = quarter(l);
        if (forced != null) {
            return blend(forced, forced, 1);
        }
        return blend(spell(Terrain.seed, q - 1), spell(Terrain.seed, q), Alps.smooth(Alps.clamp(Math.floorMod(l.getOverworldClockTime(), (long) SPELL) / 900.0)));
    }

    private static State blend(Sky a, Sky b, double t) {
        return new State(t < .5 ? a : b, Alps.mix(a.rain, b.rain, t), Alps.mix(a.thunder, b.thunder, t), Alps.mix(a.wind, b.wind, t),
            Alps.mix(a.fog, b.fog, t), Alps.mix(a.warmth, b.warmth, t), Alps.mix(a == Sky.CLOUD_SEA ? 1 : 0, b == Sky.CLOUD_SEA ? 1 : 0, t));
    }

    /** Takes the place of the game's own weather in the mountains; false leaves it alone. */
    static boolean rule(ServerLevel l) {
        if (!ours(l)) {
            return false;
        }
        if (forced == null && !l.getGameRules().get(GameRules.ADVANCE_WEATHER)) {
            return true;
        }
        State s = at(l);
        float r = near(rain, s.rain), t = near(thunder, s.thunder);
        if (r != rain || t != thunder || l.getRainLevel(1) != r) {
            rain = r;
            thunder = t;
            l.setRainLevel(r);
            l.setThunderLevel(t);
            if (l.getGameTime() % 5 == 0 || r == s.rain) {
                var all = l.getServer().getPlayerList();
                all.broadcastAll(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, r), l.dimension());
                all.broadcastAll(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, t), l.dimension());
            }
        }
        return true;
    }

    private static float near(float now, double want) {
        return (float) (now < want ? Math.min(want, now + .01) : Math.max(want, now - .01));
    }

    // ---- Wind ----------------------------------------------------------------------------
    /** Mean wind in km/h at an altitude: calm in the valley, strong on the ridges. */
    static double wind(Level l, double y) {
        double breath = .75 + .5 * Math.abs(Alps.noise(Terrain.seed + 9001, l.getGameTime() / 1200.0, 6, 3));
        return at(l).wind * breath * (.3 + .7 * Alps.clamp((y - 200) / 2600));
    }

    /** Wind with its gusts, for what swings in it. */
    static double gust(Level l, double y, double tick) {
        double g = Alps.noise(Terrain.seed + 9007, tick / 23.0, 3, 1);
        return wind(l, y) * (1 + .35 * g);
    }

    /** Where the wind blows to, in radians; it turns slowly through the day. */
    static double heading(Level l) {
        return Math.PI * Alps.hash(77, (int) (l.getOverworldClockTime() / 24000), 0) + .5 * Alps.noise(Terrain.seed + 9011, l.getGameTime() / 1200.0, 5, 9);
    }

    // ---- Temperature, clouds and sight ---------------------------------------------------
    /** Hour of the day, 0 to 24. */
    static double hour(Level l) {
        return (Math.floorMod(l.getOverworldClockTime(), 24000L) / 1000.0 + 6) % 24;
    }

    /** Air in °C; warmth is that of the biome, 0 for snow and about .8 for a summer meadow. */
    static double temperature(Level l, double y, double warmth) {
        return temperature(y, warmth, hour(l), at(l));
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
        return temperature(l, p.getY(), warmth(l, p));
    }

    /** Top of the sea of clouds around here: a little above the nearest villages. */
    static double cloudTop(Level l, double x, double z) {
        Resort d = Terrain.seed == 0 ? null : Lattice.at(Terrain.seed, (int) x, (int) z);
        return (d == null || d.absent ? 640 : d.yb + 95) + 12 * Alps.noise(Terrain.seed + 9013, x, z, 700);
    }

    /** Thickness of the fog at a place, 0 to 1. */
    static double fog(Level l, double x, double y, double z) {
        if (!ours(l)) {
            return 0;
        }
        State s = at(l);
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
        if (s.wind > 60 && y > 1500) {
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
        return avalanche(SnowCover.of(l).fall.recent(), wind(l, p.getY() + 300), temperature(l, p.getY() + 300, 0));
    }

    // ---- Bulletin ------------------------------------------------------------------------
    static final String[] PARTS = {"This morning", "This afternoon", "This evening", "Tonight"};
    private static final String[] NEXT = {"Tomorrow morning", "Tomorrow afternoon", "Tomorrow evening", "Tomorrow night"};

    /** Lines of the bulletin, ready for T.of. */
    static List<String> bulletin(Level l, BlockPos p) {
        List<String> out = new ArrayList<>();
        State s = at(l);
        double fog = fog(l, p.getX(), p.getY(), p.getZ());
        int air = (int) Math.round(temperature(l, p)), high = (int) Math.round(temperature(l, p.getY() + 1000, 0));
        out.add(s.sky.sign + " " + s.sky.label + "  •  " + T.pack("%s °C here", air) + "  •  " + T.pack("%s °C a thousand metres up", high));
        out.add(T.pack("Wind %s km/h", Math.round(wind(l, p.getY()))) + "  •  " + T.pack("%s km/h on the ridges", Math.round(wind(l, 2800))) + "  •  " + T.pack("Visibility %s m", sight(fog)));
        SnowCover.Fall f = SnowCover.of(l).fall;
        out.add(T.pack("Fresh snow since last night: %s cm", Math.round(f.sinceDawn())) + "  •  " + T.pack("over two days: %s cm", Math.round(f.recent())));
        int risk = avalanche(l, p);
        out.add(T.pack("Avalanche danger: %s out of 5", risk) + "  •  " + DANGER[risk - 1]);
        if (ours(l) && forced == null) {
            long q = quarter(l);
            for (int k = 1; k <= 7; k++) {
                int part = (int) Math.floorMod(q + k, 4L);
                boolean today = Math.floorDiv(q + k, 4L) == Math.floorDiv(q, 4L);
                if (!today && Math.floorDiv(q + k, 4L) > Math.floorDiv(q, 4L) + 1) {
                    break;
                }
                Sky n = spell(Terrain.seed, q + k);
                out.add(T.pack("%s: %s", today ? PARTS[part] : NEXT[part], n.label));
            }
        }
        return out;
    }

    static final String[] DANGER = {"Low", "Moderate", "Considerable", "High", "Very high"};
}
