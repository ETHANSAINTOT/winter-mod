package fr.mountain;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import fr.mountain.LiftTrack.Spot;

/** How chairs and cabins swing under their cable. A function of the clock alone: the riders move with what is drawn. */
final class LiftSwing {
    /** Fall of a block in one tick, in blocks per tick squared: it sets how a cabin swings. */
    private static final double GRAVITY = Units.GRAVITY;

    private LiftSwing() {
    }

    /** What hangs freely, and so swings at all. */
    static boolean free(Ropeway f) {
        return f.kind.family == LiftKind.Family.CHAIR || f.kind.family == LiftKind.Family.CABIN;
    }

    /** Swing along the line, in degrees: launches and brakings, then every pylon passed. */
    static double pitch(Ropeway f, double q, double now) {
        LiftClock c = f.clock;
        double since = c.sinceChange(now), push = c.jolt() * f.kind.speed / GRAVITY, w = Math.sqrt(GRAVITY / Math.max(2, f.hang()));
        double angle = 0;
        if (since >= 0 && since < 900 && push != 0 && f.track.clear(q) > 2) {
            double after = since - c.ramp(), fade = Math.exp(-since / 130);
            angle = after < 0 ? push * (1 - Math.cos(w * since) * fade) : push * fade * (Math.cos(w * after) - Math.cos(w * since));
        }
        double v0 = 1 / Math.max(1e-6, f.track.time(q) - f.track.time(q - .8)), v1 = 1 / Math.max(1e-6, f.track.time(q + .8) - f.track.time(q));
        double rate = c.rate(now);
        angle += Math.clamp((v1 - v0) * (v1 + v0) * .4 * rate * rate / GRAVITY, -.1, .1);
        double bump = 0;
        for (double p : f.track.pylons) {
            double u = q - p;
            if (u > 0 && u < 50) {
                bump = Math.max(-1, Math.min(1, Math.sin(u * .5) * Math.exp(-u / 13)));
            }
        }
        return Math.clamp(Math.toDegrees(angle) + bump * 4 * Math.min(1, rate * f.kind.speed / .5), -22, 22);
    }

    /** Lean to the side under the wind; two or three cables hold a cabin much better than one. */
    static double roll(Level l, Ropeway f, int i, Spot s, double now) {
        double cover = f.track.clear(s.distance()) < f.zone ? .15 : 1;
        double hold = switch (f.kind.rope) {
            case DOUBLE -> .12;
            case THREE -> .2;
            case TWO -> .5;
            default -> 1;
        };
        double across = Math.sin(Weather.heading(l, s.x(), s.z()) - Math.toRadians(s.yaw()));
        double gust = Weather.gust(l, s.x(), s.y(), s.z(), now + i * 37);
        return cover * hold * (gust * .13 * across + Math.sin(now * .085 + i * 1.7) * Math.min(2.5, gust * .05));
    }
}
