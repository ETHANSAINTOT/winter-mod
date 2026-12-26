package fr.mountain;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** How one kind of mount moves; it lives on the computer of the player who rides it. Lengths in blocks, times in ticks. */
abstract class Motion {
    /** Fall of a body in one tick, squared: 9.81 m/s² at twenty ticks a second. */
    static final double GRAVITY = Units.GRAVITY;
    /** What the game itself adds to a falling body every tick, and the share of the speed it keeps. */
    static final double FALL = .08, FALL_KEPT = .98;

    final Ride ride;
    /** Horizontal speed. */
    Vec3 speed = Vec3.ZERO;
    int air, hud;
    double impact;

    Motion(Ride ride) {
        this.ride = ride;
    }

    static Motion of(Ride r, String gear) {
        return switch (gear) {
            case "raft" -> new RaftMotion(r);
            case "paraglider" -> new GliderMotion(r);
            case "wingsuit" -> new WingsuitMotion(r);
            case Coaster.SLED -> new CoasterMotion(r);
            case Zipline.HARNESS -> new ZipMotion(r);
            default -> Machine.ALL.containsKey(gear) ? Machine.of(gear).motion(r) : new SkiMotion(r, gear);
        };
    }

    /** One tick under the orders of the pilot; returns the flags everybody sees. */
    abstract int drive(Entity pilot);

    /** Something soft was brushed against. */
    void brush(double keep) {
        speed = speed.scale(keep);
    }

    /** What the dashboard writes beside the speed, or null. */
    String note() {
        return null;
    }

    /** Balance and strength of the rider, 0 to 1, or -1 when they mean nothing here. */
    double balance() {
        return -1;
    }

    double legs() {
        return -1;
    }

    /** Full scale of the speedometer in km/h. */
    double scale() {
        return 90;
    }

    static double angle(Vec3 v) {
        return Math.toDegrees(Math.atan2(-v.x, v.z));
    }
}
