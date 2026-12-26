package fr.mountain;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Helicopter: jump climbs, sprint goes down, forward and back tilt it, the arrows turn it. */
final class HelicopterMotion extends Motion {
    private final Machine machine;
    private double rotor, lift;

    HelicopterMotion(Ride r, Machine m) {
        super(r);
        machine = m;
    }

    @Override
    double scale() {
        return 260;
    }

    @Override
    int drive(Entity pilot) {
        boolean dry = Settings.rules.fuel && ride.fuel() <= 0, ground = ride.onGround();
        int turn = (ride.right ? 1 : 0) - (ride.left ? 1 : 0);
        rotor += ((dry ? 0 : 1) - rotor) * .02;
        double y = ride.getY(), height = y - ride.level().getHeight(Heightmap.Types.MOTION_BLOCKING, ride.getBlockX(), ride.getBlockZ());
        // Thin air: hovering gets hard above 4500 m, and the ground effect helps near the snow.
        double thin = Math.max(0, (y - 3600) / 2400) - (height < 6 ? .12 : 0);
        double want = rotor < .8 ? -.5 * (1 - rotor) : ride.jump ? .42 * (1 - Math.max(0, thin)) : ride.sprint ? -.32 : -Math.max(0, thin) * .08;
        lift += (want - lift) * .09;
        if (ground && rotor < .8) {
            lift = -.05;
        }
        if (turn != 0 && !ground) {
            ride.steer(pilot, (float) (turn * machine.turn() * (speed.length() > 1 ? .55 : 1)));
        }
        Vec3 nose = Ride.heading(ride.getYRot(), 0);
        double pull = ground || rotor < .8 ? 0 : ride.forward ? machine.power() : ride.back ? -machine.power() * .5 : 0;
        speed = speed.add(nose.scale(pull)).scale(ground ? .8 : ride.forward ? .9885 : .97);
        double wind = Weather.wind(ride.level(), ride.position()), a = Weather.heading(ride.level(), ride.blockPosition());
        if (!ground && wind > 25) {
            double push = (wind - 25) * .00005, rough = Math.max(0, wind - 50) * .0006;
            speed = speed.add(Math.cos(a) * push, 0, Math.sin(a) * push);
            lift += (ride.random().nextDouble() - .5) * rough;
        }
        double v = speed.length();
        if (ride.horizontalCollision && v > .5) {
            ride.trick("Impact!");
            ride.share(Ride.CRASH, (int) Math.round(12 + v * 14), "Helicopter crash");
            speed = speed.scale(-.15);
        } else if (ground && impact < -.45) {
            ride.share(Ride.CRASH, (int) Math.round(-impact * 30), "Landed too hard");
        }
        impact = ground ? 0 : lift;
        ride.flip += (float) ((ride.forward ? 13 : ride.back ? -8 : 0) * (ground ? 0 : 1) - ride.flip) * .08f;
        ride.lean += (float) (turn * Math.min(22, 6 + v * 12) * (ground ? 0 : 1) - ride.lean) * .08f;
        ride.setDeltaMovement(speed.x, lift, speed.z);
        if (++hud % 10 == 0) {
            ride.info(dry ? "Out of fuel: use a jerrycan or coal on it" : T.pack("ground %s m", (int) Math.max(0, height)) + "  •  " + T.pack("Wind %s km/h", Math.round(wind)) + "  •  Jump: up • Sprint: down");
        }
        return Ride.ENGINE | Machine.LIGHTS;
    }
}
