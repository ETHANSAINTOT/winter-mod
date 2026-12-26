package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;

/** Natural shape of a big mountain, before anything is built on it. */
final class ResortShape {
    private final Resort resort;

    ResortShape(Resort resort) {
        this.resort = resort;
    }

    // ---- Mountain ----------------------------------------------------------
    static double prof(double t, double flat, double p) {
        t = (t - flat) / (1 - flat);
        return t <= 0 ? 1 : t >= 1 ? 0 : pow(1 - t, p);
    }

    /** Flanks bulge and recede, except in front of the villages where the runs come down. */
    private double lobe(double dx, double dz, double r) {
        if (r < 1) {
            return 1;
        }
        double ux = dx / r, uz = dz / r, face = -1;
        for (int[] v : resort.villages) {
            face = max(face, ux * Resort.DIR[v[2]][0] + uz * Resort.DIR[v[2]][1]);
        }
        double open = smooth((.93 - face) / .2);
        return 1 - open * (.17 + .19 * grad(resort.seed + 516, ux * 100 + resort.i * 977, uz * 100 + resort.j * 977, 62));
    }

    /** Smooth body of the mountain, used to lay out the paths. */
    double broad(double x, double z) {
        double dx = x - resort.cx, dz = z - resort.cz, r = hypot(dx, dz), t = r / (resort.radius * lobe(dx, dz, r));
        if (resort.kind == Resort.Kind.TITAN) {
            double w = 1 + .12 * grad(resort.seed + 510, x, z, 1500) * smooth(r / 500)
                + .05 * grad(resort.seed + 511, x, z, 420) * smooth(r / 300);
            return resort.yb + (resort.yp - resort.yb) * prof(t * w, .006, 1.32);
        }
        double w = 1 + .1 * grad(resort.seed + 510, x, z, 460) * smooth(r / 220) * smooth((resort.radius - r) / 160);
        // The higher a resort, the more its foot spreads out: room for stadiums below, steep faces above.
        return resort.yb + (resort.yp - resort.yb)
            * prof(t * w, 70.0 / resort.radius, 1.24 + 1.5 * max(0, (resort.yp - resort.yb) / (double) resort.radius - .36));
    }

    /** What a line of descent follows: the body of the mountain and its main ribs, without the small relief. */
    double field(double x, double z) {
        double r = hypot(x - resort.cx, z - resort.cz), h = broad(x, z);
        double qx = x + 34 * grad(resort.seed + 517, x, z, 190), qz = z + 34 * grad(resort.seed + 518, x, z, 190);
        if (resort.kind == Resort.Kind.TITAN) {
            return h + smooth((r - 40) / 420) * smooth((h - resort.yb - 30) / 420) * 560 * (ridges(resort.seed + 512, qx, qz, 900, 2) - .3);
        }
        double steep = (resort.yp - resort.yb) / (double) resort.radius;
        return h + smooth((r - 70) / 120) * smooth((h - resort.yb - 4) / 60) * calm(x, z) * (34 + 130 * steep)
            * (ridges(resort.seed + 512, qx, qz, 330, 2) - .28);
    }

    /** The slopes above the two villages are smoothed out for the courses. */
    private double calm(double x, double z) {
        if (resort.summerKind()) {
            return 1;
        }
        double k = 1;
        for (int v = 0; v < 2; v++) {
            int d = resort.villages[v][2];
            double dx = x - resort.cx, dz = z - resort.cz, w = dx * Resort.DIR[d][0] + dz * Resort.DIR[d][1],
                u = abs(-dx * Resort.DIR[d][1] + dz * Resort.DIR[d][0]);
            if (w > 0) {
                k = min(k, 1 - .8 * smooth(w / (resort.radius * .3)) * smooth(((v == 0 ? 250 : 140) - u) / 90));
            }
        }
        return k;
    }

    double mount(double x, double z) {
        double r = hypot(x - resort.cx, z - resort.cz), h = broad(x, z);
        double qx = x + 34 * grad(resort.seed + 517, x, z, 190), qz = z + 34 * grad(resort.seed + 518, x, z, 190);
        if (resort.kind == Resort.Kind.TITAN) {
            double k = smooth((r - 40) / 420) * smooth((h - resort.yb - 30) / 420);
            h += k * (560 * (ridges(resort.seed + 512, qx, qz, 900, 5) - .4) + 18 * grad(resort.seed + 514, x, z, 46));
            // Bands of cliff every ninety blocks.
            double v = (h + 22 * grad(resort.seed + 519, x, z, 240)) / 90, f = v - floor(v);
            return h + 90 * k * .34 * ((f < .62 ? .42 * f / .62 : .42 + .58 * smooth((f - .62) / .38)) - f);
        }
        double k = smooth((r - 70) / 120) * smooth((h - resort.yb - 4) / 60), steep = (resort.yp - resort.yb) / (double) resort.radius;
        return h + k * calm(x, z)
            * ((34 + 130 * steep) * (ridges(resort.seed + 512, qx, qz, 330, 4) - .38) + 4 * grad(resort.seed + 514, x, z, 28));
    }

    /** Share of the ground that belongs to the mountain rather than to the country around it, 0 to 1. */
    double inside(double x, double z, double r) {
        double skirt = min(resort.radius + Resort.EDGE - r,
            (1.1 - r / (resort.radius * lobe(x - resort.cx, z - resort.cz, r))) * resort.radius + 120);
        return smooth((skirt - 60 * (1 + grad(resort.seed + 522, floor(x), floor(z), 210))) / 210);
    }

    /** The ground before anything is built on it, with the country around where the mountain runs out. */
    double bare(double x, double z) {
        double in = inside(x, z, hypot(x - resort.cx, z - resort.cz));
        if (in > .995) {
            return mount(x, z);
        }
        int qx = (int) floor(x), qz = (int) floor(z);
        double macro = Atlas.macro(resort.seed, qx, qz);
        var f = Atlas.flow(resort.seed, qx, qz, macro);
        return mix(Relief.sample(resort.seed, qx, qz, f.base, f.near, macro, false).h(), mount(x, z), in);
    }

    static double sq(double v) {
        return v * v;
    }

    /** Quarter-turn index of a bearing, relative to the main face: 0 main, 2 opposite. */
    double bearing(double x, double z, int d) {
        double a = atan2(z - resort.cz, x - resort.cx) - atan2(Resort.DIR[d][1], Resort.DIR[d][0]);
        return atan2(sin(a), cos(a));
    }

    /** Green slopes: the mountains of the summer regions. A ski resort is white on every side. */
    public boolean summer(double x, double z) {
        return resort.kind == Resort.Kind.TITAN || resort.summerKind();
    }
}
