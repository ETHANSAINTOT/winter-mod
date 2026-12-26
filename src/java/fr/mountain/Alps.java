package fr.mountain;

import static java.lang.Math.*;
import java.util.*;

/** All coordinates are absolute. No chunk-local random state or edge stitching. */
public final class Alps {
    public enum Surface {
        NATURAL,
        RIVER,
        BED,
        RUN,
        PAD,
        INRUN,
        K_LINE,
        HS_LINE,
        TRAIL,
        SLIDE,
        CLUE,
        PLAZA,
        VILLAGE,
        GRAVEL_PAD,
        CRAG_WALL,
        BIKE_TRACK
    }

    /** deck is the height of a plank crossing the column, -999 when there is none. */
    public record Column(int ground, int water, int lip, Surface surface, int marker, boolean wild,
        Relief.Biome biome, int layers, int snow, boolean karst, int feature, double heat, int deck, int color, int number) {
        public int top() {
            return max(ground, lip);
        }

        Column withLip(int l) {
            return new Column(ground, water, l, surface, marker, wild, biome, layers, snow, karst, feature, heat, deck, color, number);
        }
    }

    static double hash(long s, int x, int z) {
        long n = s + x * 341873128712L + z * 132897987541L;
        n = (n ^ (n >>> 30)) * 0xbf58476d1ce4e5b9L;
        n = (n ^ (n >>> 27)) * 0x94d049bb133111ebL;
        return ((n ^ (n >>> 31)) >>> 11) * 0x1.0p-52 - 1;
    }

    static double clamp(double t) {
        return max(0, min(1, t));
    }

    static double smooth(double t) {
        t = clamp(t);
        return t * t * (3 - 2 * t);
    }

    static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    static double noise(long s, double x, double z, double scale) {
        x /= scale;
        z /= scale;
        int i = (int) floor(x), j = (int) floor(z);
        double a = smooth(x - i), b = smooth(z - j);
        return mix(mix(hash(s, i, j), hash(s, i + 1, j), a), mix(hash(s, i, j + 1), hash(s, i + 1, j + 1), a), b);
    }

    private static final double[] GX = new double[32], GZ = new double[32];
    static {
        for (int i = 0; i < 32; i++) {
            GX[i] = cos(i * PI / 16);
            GZ[i] = sin(i * PI / 16);
        }
    }

    private static double corner(long s, int i, int j, double dx, double dz) {
        int k = (int) ((hash(s, i, j) * .5 + .5) * 32) & 31;
        return GX[k] * dx + GZ[k] * dz;
    }

    /** Gradient noise, free of the lattice look of value noise; about -1 to 1. */
    static double grad(long s, double x, double z, double scale) {
        double qx = (x * .8 + z * .6) / scale, qz = (z * .8 - x * .6) / scale;
        int i = (int) floor(qx), j = (int) floor(qz);
        double a = qx - i, b = qz - j, u = a * a * a * (a * (a * 6 - 15) + 10), v = b * b * b * (b * (b * 6 - 15) + 10);
        return 1.55 * mix(mix(corner(s, i, j, a, b), corner(s, i + 1, j, a - 1, b), u),
            mix(corner(s, i, j + 1, a, b - 1), corner(s, i + 1, j + 1, a - 1, b - 1), u), v);
    }

    /** Eroded-looking crests: sharp ridges carrying finer ridges, 0 to about 1. */
    static double ridges(long s, double x, double z, double scale, int octaves) {
        double sum = 0, amp = .62, keep = 1;
        for (int o = 0; o < octaves; o++) {
            double n = 1 - min(1, abs(grad(s + o * 131, x, z, scale)));
            n *= n;
            sum += n * amp * keep;
            keep = min(1, n * 1.6);
            amp *= .5;
            scale *= .47;
        }
        return sum;
    }

    // ---- Column ------------------------------------------------------------
    /** Last columns asked for: buildings, trees and the four edges of every chunk ask again and again. */
    private record Seen(long seed, int x, int z, Column c) {
    }

    private static final int KEEP = 1 << 17;
    private static final Seen[] SEEN = new Seen[KEEP];

    public static Column sample(long seed, int x, int z) {
        int at = (x * 0x9E3779B1 ^ z * 0x85EBCA77);
        at = (at ^ at >>> 15) & KEEP - 1;
        Seen s = SEEN[at];
        if (s != null && s.x == x && s.z == z && s.seed == seed) {
            return s.c;
        }
        Column c = compute(seed, x, z);
        SEEN[at] = new Seen(seed, x, z, c);
        return c;
    }

    private static Column compute(long seed, int x, int z) {
        double macro = Atlas.macro(seed, x, z);
        var f = Atlas.flow(seed, x, z, macro);
        Resort big = Lattice.at(seed, x, z);
        Relief.Land land = Relief.sample(seed, x, z, f.base, f.near, macro, big == null);
        double h = land.h();
        Relief.Biome biome = land.biome();
        int snow = land.snow(), feature = land.feature(), pool = land.water();
        boolean sandy = false;
        if (pool == Atlas.DRY && h < 130 && macro < 150) {
            // The shore: sand where it is flat, cliffs elsewhere, then the sea.
            double k = Atlas.sheer(seed, x, z);
            if (h < 0) {
                biome = macro < -58 ? Relief.Biome.DEEP_SEA : Relief.Biome.COASTAL_WATERS;
            } else if (h < 4.5 + 2 * noise(seed + 280, x, z, 40) && k < .55) {
                biome = Relief.Biome.BEACH;
                sandy = true;
            } else if (k > .6) {
                biome = Relief.Biome.SEA_CLIFFS;
            }
        }
        if (big != null) {
            ResortCarver.Cut c = big.carver.carve(x, z, h, biome, snow, land.heat());
            int g = (int) floor(c.h + 1e-6), lay = max(0, (int) ((c.h - g) * 8));
            if (c.water == Atlas.DRY && g < 0) {
                c.water = c.lip = 0;
                c.wild = false;
                lay = 0;
                if (c.biome != Relief.Biome.DEEP_SEA) {
                    c.biome = Relief.Biome.COASTAL_WATERS;
                }
            }
            return new Column(g, c.water, c.lip, c.skin, c.marker, c.wild, c.biome, lay, c.snow,
                land.karst() || c.skin == Surface.CRAG_WALL, c.feature, c.heat, c.deck, c.color, c.number);
        }
        if (f.lake != null) {
            int level = f.lake.level;
            if (f.shore < 0) {
                double bed = level - 1 - min(f.lake.r * .22, -f.shore * .34);
                return new Column((int) floor(bed), level, level, Surface.NATURAL, 0, false, Relief.Biome.ALPINE_LAKE, 0, snow,
                    land.karst(), 0, land.heat(), -999, 0, 0);
            }
            if (f.shore < 14) {
                h = max(level + 1.2, mix(level + 1.3, h, smooth(f.shore / 14)));
                pool = Atlas.DRY;
                feature = 0;
            }
        }
        if (f.reach != null) {
            var r = f.reach;
            int k = f.k, water = r.level[k];
            double half = r.half[k], bank = f.d - half, canyon = r.gorge[k];
            if (bank <= 0 && (water > 0 || h >= 0 || macro > -6)) {
                int depth = 1 + (int) ((1 - sq(f.d / (half + 1))) * min(8, half * .5 + .6));
                int fall = r.level[max(0, k - 2)] - r.level[min(r.level.length - 1, k + 2)];
                boolean rapid = fall > 1 && half > 2.2 && hash(seed + 70, x, z) > .88;
                int lip = k > 0 && f.s - r.s[k] < 1.5 ? r.level[k - 1] : water;
                return new Column(water - (rapid ? 1 : depth), water, max(water, lip), Surface.RIVER, 0, false,
                    Relief.Biome.TORRENT, 0, snow, land.karst(), rapid ? Relief.BOULDER : 0, land.heat(), -999, 0, 0);
            }
            if (bank > 0 && bank < 116 && (water > 0 || macro > 4)) {
                // Only the channel drops abruptly: the shoulders round off uphill.
                double bench = mix(water, r.mean[k], smooth(bank / 30));
                double wall = smooth(bank / 4) * canyon * (39 + 20 * noise(seed + 18, x, z, 46));
                double edge = mix(water, bench, smooth(bank / 12)) + bank * .33 + wall +
                    smooth(bank / 28) * (noise(seed + 25, x, z, 34) * 13 + noise(seed + 26, x, z, 10) * 3);
                h = mix(edge, h, smooth(bank / 116));
                if (bank < 6) {
                    h = max(water, h);
                }
                if (canyon > .35 && bank <= 23) {
                    feature = Relief.CANYON;
                }
                if (bank < 9 + 2 * half && !sandy) {
                    biome = Relief.Biome.TORRENT;
                }
                pool = Atlas.DRY;
                if (feature == Relief.BOULDER || feature == Relief.RIM) {
                    feature = 0;
                }
            }
        }
        int ground = (int) floor(h + 1e-6);
        if (pool == Atlas.DRY && ground < 0) {
            pool = 0;
        }
        int layers = max(0, (int) ((h - ground) * 8));
        boolean wet = pool > ground;
        return new Column(max(Atlas.SEABED, ground), wet ? pool : Atlas.DRY, wet ? pool : Atlas.DRY, Surface.NATURAL, 0, !wet, biome,
            wet || sandy ? 0 : layers, snow, land.karst(), feature, land.heat(), -999, 0, 0);
    }

    private static double sq(double v) {
        return v * v;
    }
}
