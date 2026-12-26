package fr.mountain;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Under a cable: the slope pulls, the air holds back, the pulley brakes by itself before the end. */
final class ZipMotion extends Motion {
    private Zipline line;
    private double at = -1, pace = .05;

    ZipMotion(Ride r) {
        super(r);
    }

    @Override
    double scale() {
        return 140;
    }

    @Override
    String note() {
        return ride.back ? "Braking" : ride.sprint ? "Tucked in" : null;
    }

    @Override
    int drive(Entity pilot) {
        if (line == null) {
            line = Zipline.near(ride.level(), ride.getX(), ride.getZ());
            if (line == null) {
                ride.setDeltaMovement(Vec3.ZERO);
                return 0;
            }
            at = line.nearest(ride.getX(), ride.getZ());
        }
        double[] s = line.at(at);
        double along = 1 / Math.sqrt(1 + s[3] * s[3]), left = line.length() - at;
        pace += -s[3] * along * GRAVITY - .0006 - pace * pace * (ride.sprint ? .0042 : .0075) - (ride.back ? .02 : 0);
        // A pulley that stops half-way is pulled on by hand.
        pace = Math.max(.12, Math.min(pace, Math.max(.16, Math.sqrt(left * .05))));
        at = Math.min(line.length(), at + pace * along);
        double[] n = line.at(at);
        double swing = Math.sin(ride.tickCount * .11) * .05 * Math.min(1, pace);
        ride.setDeltaMovement(n[0] - ride.getX(), n[1] - Zipline.HANG - ride.getY(), n[2] - ride.getZ());
        speed = new Vec3(n[0] - s[0], 0, n[2] - s[2]);
        ride.lean += ((float) (swing * 180) - ride.lean) * .2f;
        if (ride.tickCount % 6 == 0) {
            ride.playSound(net.minecraft.sounds.SoundEvents.MINECART_RIDING, (float) Math.min(.7, pace * .4), 1.2f + (float) pace * .4f);
        }
        return 0;
    }
}
