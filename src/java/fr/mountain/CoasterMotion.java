package fr.mountain;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Sled held by its rails: the rider only chooses how much to brake. */
final class CoasterMotion extends Motion {
    /** Speed of the chain, of a sled left to itself, and the one its own brakes never let it pass. */
    private static final double CHAIN = .25, WALK = .34, MOST = .62;
    private Coaster track;
    private double at = -1, pace;

    CoasterMotion(Ride r) {
        super(r);
    }

    @Override
    double scale() {
        return 48;
    }

    @Override
    String note() {
        return track != null && at < track.top ? "On the chain" : ride.back ? "Braking" : ride.forward ? "Brake released" : "Half brake";
    }

    @Override
    int drive(Entity pilot) {
        if (track == null) {
            track = Coaster.near(ride.level(), ride.getX(), ride.getZ());
            if (track == null) {
                ride.setDeltaMovement(Vec3.ZERO);
                return 0;
            }
            at = track.nearest(ride.getX(), ride.getY(), ride.getZ());
        }
        double left = track.length() - at;
        Coaster.Spot s = track.at(at);
        if (at < track.top) {
            pace += (CHAIN - pace) * .08;
        } else {
            pace += -s.slope() / Math.sqrt(1 + s.slope() * s.slope()) * GRAVITY - .0009 - pace * pace * .004;
            double most = left < 40 ? Math.max(.06, left * .012) : ride.back ? .1 : ride.forward ? MOST : WALK;
            pace = pace > most ? Math.max(most, pace - .016) : Math.max(.05, pace);
        }
        gap(s);
        at = Math.min(track.length(), at + pace / Math.sqrt(1 + s.slope() * s.slope()));
        Coaster.Spot n = track.at(at);
        ride.setDeltaMovement(n.x() - ride.getX(), n.y() - ride.getY(), n.z() - ride.getZ());
        speed = new Vec3(n.x() - s.x(), 0, n.z() - s.z());
        float turn = (float) net.minecraft.util.Mth.wrapDegrees(n.yaw() - ride.getYRot());
        ride.steer(pilot, turn);
        // Leaning into the bends, as much as the speed asks for.
        ride.lean += ((float) Math.max(-24, Math.min(24, n.bend() * pace * pace * 2600)) - ride.lean) * .2f;
        if (ride.tickCount % (at < track.top ? 8 : 5) == 0) {
            ride.playSound(at < track.top ? Noise.of("block.chain.step") : net.minecraft.sounds.SoundEvents.MINECART_RIDING, at < track.top ? .5f : (float) pace * .5f, .8f + (float) pace);
        }
        return 0;
    }

    /** Never into the sled in front. */
    private void gap(Coaster.Spot s) {
        for (Ride o : ride.level().getEntitiesOfClass(Ride.class, new AABB(s.x(), s.y(), s.z(), s.x(), s.y(), s.z()).inflate(9), r -> r != ride && r.gear().equals(Coaster.SLED))) {
            double ahead = track.nearest(o.getX(), o.getY(), o.getZ()) - at;
            if (ahead > 0 && ahead < 9) {
                pace = Math.min(pace, Math.max(0, (ahead - 3) * .05));
            }
        }
    }
}
