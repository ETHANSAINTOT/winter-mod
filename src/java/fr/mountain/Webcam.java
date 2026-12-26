package fr.mountain;

import java.util.Arrays;
import java.util.List;

/** Pictures of the resort taken from its summits and stations, computed from the relief: no chunk has to be there. */
final class Webcam {
    static final int WIDTH = 240, HEIGHT = 120;
    private static final int GRID = 512;
    private static final double STEP = 4.5;

    record View(String name, double x, double y, double z, double yaw) {
    }

    private Webcam() {
    }

    /** Every place with a camera: the summit, then the top of each lift, looking down its line. */
    static List<View> views(Resort d) {
        List<View> out = new java.util.ArrayList<>();
        int[] v = d.villages.length > 0 ? d.villages[0] : new int[]{d.cx, d.cz + 400};
        out.add(new View("Summit", d.cx, d.yp + 45, d.cz, Math.atan2(v[0] - d.cx, v[1] - d.cz)));
        out.add(new View("Village", v[0], d.yb + 16, v[1], Math.atan2(d.cx - v[0], d.cz - v[1])));
        for (var l : d.ready().lifts) {
            if (l.length() > 250 && out.size() < 10) {
                out.add(new View(l.name(), l.x2(), l.y2() + 24, l.z2(), Math.atan2(l.x1() - l.x2(), l.z1() - l.z2())));
            }
        }
        return out;
    }

    /** Colours in 0xAARRGGBB; hour 0 to 24, fog 0 to 1. */
    static int[] shoot(long seed, Resort d, List<Ropeway> built, View v, double hour, double fog) {
        double dx = Math.sin(v.yaw), dz = Math.cos(v.yaw), reach = GRID * STEP;
        // The land in front of the lens: the camera stands near one edge of the square.
        double cx = v.x + dx * reach * .4, cz = v.z + dz * reach * .4, x0 = cx - reach / 2, z0 = cz - reach / 2;
        int[] paint = Plan.paint(seed, d, built, x0, z0, GRID, STEP);
        float[] high = new float[GRID * GRID];
        java.util.stream.IntStream.range(0, GRID).parallel().forEach(j -> {
            for (int i = 0; i < GRID; i++) {
                var c = Alps.sample(seed, (int) (x0 + i * STEP), (int) (z0 + j * STEP));
                high[j * GRID + i] = Math.max(c.ground(), c.water());
            }
        });
        double sun = Math.max(.12, Math.min(1, 1.15 - Math.abs(hour - 12.5) / 7));
        int sky = mix(0xff101a30, 0xff8ab8f0, sun), haze = mix(0xff1a2030, 0xffdfe8f2, sun);
        int[] out = new int[WIDTH * HEIGHT];
        double view = 1.05, clear = 2200 * Math.pow(1 - fog, 3) + 60;
        for (int px = 0; px < WIDTH; px++) {
            double a = v.yaw - (px / (double) WIDTH - .5) * view, sx = Math.sin(a), sz = Math.cos(a), straight = Math.cos(a - v.yaw);
            int[] column = new int[HEIGHT];
            int filled = HEIGHT;
            for (double t = 3; t < reach && filled > 0; t += .8 + t * .008) {
                double gx = (v.x + sx * t - x0) / STEP, gz = (v.z + sz * t - z0) / STEP;
                int i = (int) gx, j = (int) gz;
                if (i < 0 || j < 0 || i >= GRID - 1 || j >= GRID - 1) {
                    break;
                }
                double fx = gx - i, fz = gz - j;
                double h = (high[j * GRID + i] * (1 - fx) + high[j * GRID + i + 1] * fx) * (1 - fz) + (high[(j + 1) * GRID + i] * (1 - fx) + high[(j + 1) * GRID + i + 1] * fx) * fz;
                int row = (int) (HEIGHT * .36 + (v.y - h) / (t * straight) * HEIGHT * .95);
                if (row < filled) {
                    int ink = mix(haze, scale(paint[j * GRID + i], .25 + .75 * sun), Math.exp(-t / clear));
                    for (int y = Math.max(0, row); y < filled; y++) {
                        column[y] = ink;
                    }
                    filled = Math.max(0, row);
                }
            }
            for (int y = 0; y < HEIGHT; y++) {
                out[y * WIDTH + px] = column[y] != 0 ? column[y] : mix(mix(sky, haze, y / (HEIGHT * .5)), haze, fog);
            }
        }
        return out;
    }

    private static int scale(int c, double k) {
        return mix(0xff000000, c, k);
    }

    static int mix(int a, int b, double k) {
        k = Math.max(0, Math.min(1, k));
        int out = 0xff000000;
        for (int s : new int[]{0, 8, 16}) {
            out |= (int) ((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s;
        }
        return out;
    }

    static boolean blank(int[] picture) {
        return Arrays.stream(picture).distinct().count() < 8;
    }
}
