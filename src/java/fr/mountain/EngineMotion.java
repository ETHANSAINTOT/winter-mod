package fr.mountain;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Tracks and wheels: throttle, brakes, steering, and tools worked with the jump and sprint keys. */
final class EngineMotion extends Motion {
    private final Machine machine;
    private double pace;
    private int tools;
    private boolean wasSprint;

    EngineMotion(Ride r, Machine m) {
        super(r);
        machine = m;
        tools = Machine.LIGHTS;
    }

    @Override
    double scale() {
        return Units.kmh(machine.top()) * 1.1;
    }

    @Override
    String note() {
        if (machine.grooms()) {
            return (tools & Machine.WORK) != 0 ? (tools & Machine.BLADE) != 0 ? "Blade and tiller down" : "Tiller down" : (tools & Machine.BLADE) != 0 ? "Blade down" : "Tools up";
        }
        return machine.id().equals("snowplough") ? (tools & Machine.WORK) != 0 ? "Plough down" : "Plough up" : null;
    }

    /** Snow for tracks, tarmac for wheels: what each surface gives of the pull. */
    private double hold() {
        return switch (ride.surface()) {
            case GROOMED, INRUN -> machine.kind() == Machine.Kind.TRACKS ? 1 : (1 + machine.snow()) / 2;
            case FRESH -> machine.snow();
            default -> machine.road();
        };
    }

    @Override
    int drive(Entity pilot) {
        double fall = (ride.getDeltaMovement().y - FALL) * FALL_KEPT;
        int turn = (ride.right ? 1 : 0) - (ride.left ? 1 : 0);
        boolean heavy = machine.width() > 2;
        tools(heavy);
        if (ride.isInWater()) {
            speed = speed.scale(.8);
            pace *= .8;
            ride.setDeltaMovement(speed.x, Math.max(-.1, fall), speed.z);
            return flags();
        }
        if (!ride.onGround()) {
            air++;
            impact = fall;
            ride.setDeltaMovement(speed.x, fall, speed.z);
            return flags();
        }
        if (air > 4 && impact < -1.1) {
            ride.trick("Impact!");
            ride.share(Ride.CRASH, (int) (-impact * 12), "Landed too hard");
            pace *= .4;
        }
        air = 0;
        double hold = hold(), v = Math.abs(pace);
        double[] s = Snow.gradient(ride.level(), ride.getX(), ride.getY(), ride.getZ());
        // Tracks turn on the spot, wheels need to roll; everything turns wider at speed.
        double rate = machine.turn() * (machine.kind() == Machine.Kind.TRACKS ? .35 + .65 * Math.min(1, v * 5) : Math.min(1, v * 6)) * (1 - .4 * Math.min(1, v)) * (.5 + .5 * hold);
        if (turn != 0 && (v > .01 || heavy && machine.kind() == Machine.Kind.TRACKS)) {
            ride.steer(pilot, (float) (turn * rate * (pace < -.01 ? -1 : 1)));
        }
        Vec3 nose = Ride.heading(ride.getYRot(), 0);
        double climb = s[0] * nose.x + s[1] * nose.z, cos = 1 / Math.sqrt(1 + climb * climb);
        boolean dry = machine.fuel() > 0 && Settings.rules.fuel && ride.fuel() <= 0;
        double power = dry ? 0 : machine.power() * hold, top = machine.top() * (.45 + .55 * hold) * ((tools & Machine.WORK) != 0 ? .75 : 1);
        if (ride.forward && !ride.back) {
            pace += pace < 0 ? .03 : power * Math.max(0, 1 - pace / top);
        } else if (ride.back) {
            pace += pace > .02 ? -.035 * hold : -power * .6 * Math.max(0, 1 + pace / (top * .35));
        } else {
            pace *= .975;
            if (Math.abs(pace) < .01 && Math.abs(climb) < .7 * hold) {
                pace = 0;
                climb = 0;
            }
        }
        // The weight; a winch holds the machine on slopes where its tracks would slip.
        boolean winch = machine.id().equals("winch_groomer") && Math.abs(climb) > .45;
        double grip = winch ? 1.6 : machine.kind() == Machine.Kind.TRACKS ? 1.05 * hold : .62 * hold;
        double weight = GRAVITY * climb * cos;
        if (climb > grip && pace > 0) {
            pace -= weight + .01;
        } else {
            pace -= weight * (winch ? .1 : .5);
        }
        pace *= .995;
        if (ride.horizontalCollision && v > .2) {
            pace *= .4;
        }
        tools = winch ? tools | Machine.WINCH : tools & ~Machine.WINCH;
        speed = speed.lerp(nose.scale(pace), heavy ? .6 : .12 + .3 * hold);
        ride.lean += (float) ((heavy ? 0 : turn * 9 * Math.min(1, v * 2)) - ride.lean) * .25f;
        if (machine.id().endsWith("snowmobile") || machine.id().equals("quad")) {
            if (ride.jump && !ride.wasJump) {
                fall = .34;
            }
        }
        ride.setDeltaMovement(speed.x, fall, speed.z);
        if (++hud % 20 == 0 && dry) {
            ride.info("Out of fuel: use a jerrycan or coal on it");
        }
        return flags();
    }

    private void tools(boolean heavy) {
        if (heavy && ride.jump && !ride.wasJump) {
            tools ^= Machine.WORK;
        }
        if (machine.grooms() && ride.sprint && !wasSprint) {
            tools ^= Machine.BLADE;
        }
        wasSprint = ride.sprint;
    }

    private int flags() {
        return tools | Ride.ENGINE;
    }
}
