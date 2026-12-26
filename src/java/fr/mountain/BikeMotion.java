package fr.mountain;

import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Mountain bikes: gravity, pedals, leaning turns, and a suspension that forgives. */
final class BikeMotion extends Motion {
    private final Machine machine;
    private final boolean electric;
    private int crash, grab;
    private double rise;

    BikeMotion(Ride r, Machine m) {
        super(r);
        machine = m;
        electric = m.engine();
    }

    private double rolling() {
        var b = ride.level().getBlockState(ride.getOnPos());
        if (b.is(Blocks.DIRT_PATH) || b.is(Blocks.GRAVEL) || b.is(Blocks.COARSE_DIRT) || b.is(BlockTags.PLANKS) || b.is(Blocks.PACKED_MUD)) {
            return .018;
        }
        return switch (ride.surface()) {
            case GROOMED -> .07;
            case FRESH, INRUN -> .16;
            default -> b.is(Blocks.SAND) ? .1 : .032;
        };
    }

    @Override
    int drive(Entity pilot) {
        double fall = (ride.getDeltaMovement().y - FALL) * FALL_KEPT, v = speed.length(), dy = ride.getY() - ride.yo;
        int turn = (ride.right ? 1 : 0) - (ride.left ? 1 : 0);
        if (ride.isInWater()) {
            speed = speed.scale(.8);
            ride.setDeltaMovement(speed.x, Math.max(-.08, fall), speed.z);
            return 0;
        }
        if (crash > 0) {
            crash--;
            speed = speed.scale(.85);
            ride.lean = crash > 0 ? -75 : 0;
            ride.flip *= .8f;
            ride.spin = 0;
            ride.setDeltaMovement(speed.x, fall, speed.z);
            return Ride.DOWN;
        }
        if (!ride.onGround()) {
            if (air == 0 && rise > .1 && v > .3) {
                fall = Math.max(fall, Math.min(.9, rise * 1.1));
            }
            air++;
            impact = fall;
            if (air > 3 && ride.forward != ride.back) {
                ride.flip += ride.forward ? 11 : -11;
            }
            if (ride.jump) {
                grab++;
            }
            ride.setDeltaMovement(speed.x, fall, speed.z);
            return ride.jump ? Ride.GRAB : 0;
        }
        double[] s = Snow.gradient(ride.level(), ride.getX(), ride.getY(), ride.getZ());
        if (air > 0 && land(s)) {
            return Ride.DOWN;
        }
        double aim = pilot.getYRot() + turn * 40, course = v < .03 ? ride.getYRot() : ride.getYRot();
        double left = Mth.wrapDegrees(aim - course), rate = Math.min(machine.turn() * 1.6, 2.2 + 3.2 / Math.max(.25, v));
        double turned = Math.max(-rate, Math.min(rate, left));
        ride.setYRot((float) (course + turned));
        Vec3 nose = Ride.heading(ride.getYRot(), 0);
        double climb = s[0] * nose.x + s[1] * nose.z, cos = 1 / Math.sqrt(1 + climb * climb), roll = rolling();
        double pace = v - GRAVITY * climb * cos - GRAVITY * roll - .0040 * v * v * (ride.sprint ? .7 : 1);
        if (ride.back) {
            pace -= .030;
        } else if (ride.forward) {
            // The motor helps up to 25 km/h, then the legs are alone.
            double help = machine.power() * Math.max(0, 1 - v / .5);
            if (electric) {
                help = v < .36 ? Math.max(help, .02 + GRAVITY * Math.max(0, climb) * cos) : help * .5;
            }
            pace += help;
            if (v < .1) {
                pace = Math.max(pace, .1);
            }
        }
        if (ride.horizontalCollision) {
            if (v > .55) {
                fallOver("Over the handlebars", v);
                return Ride.DOWN;
            }
            pace *= .5;
        }
        speed = nose.scale(Math.max(0, Math.min(1.45, pace)));
        double g = v * Math.toRadians(turned) / GRAVITY;
        ride.lean += (float) (Math.max(-38, Math.min(38, Math.toDegrees(Math.atan(g)))) - ride.lean) * .25f;
        if (Math.abs(g) > 1.55 - roll * 3 && v > .5) {
            fallOver("The wheels slipped", v);
            return Ride.DOWN;
        }
        if (ride.jump && !ride.wasJump) {
            fall = .44;
        }
        ride.flip *= .6f;
        rise = dy;
        ride.setDeltaMovement(speed.x, fall, speed.z);
        return electric && ride.forward ? Ride.ENGINE : 0;
    }

    private boolean land(double[] s) {
        int time = air;
        air = 0;
        double hit = Math.max(0, (speed.x * s[0] + speed.z * s[1] - Math.min(0, impact)) / Math.sqrt(1 + s[0] * s[0] + s[1] * s[1]));
        float fl = Mth.wrapDegrees(ride.flip);
        int rolls = Math.round(Math.abs(ride.flip) / 360);
        if (time > 5 && (Math.abs(fl) > 65 || hit > (electric ? 1.1 : 1.45))) {
            fallOver(hit > 1.1 ? "Landed too hard" : "Unfinished flip", Math.max(hit, speed.length()));
            return true;
        }
        if (time > 10) {
            int points = time * 5 + rolls * 600 + (grab > 5 ? grab * 7 : 0);
            String t = (rolls > 0 ? ride.flip > 0 ? "Frontflip" : "Backflip" : grab > 5 ? "No hands" : "Air") + "  •  " + String.format("%.1f s", time / 20.0);
            ride.trick(t + "  •  " + points + " pts");
            ride.share(Ride.TRICK, points, t);
        }
        grab = 0;
        ride.flip = fl * .5f;
        return false;
    }

    private void fallOver(String why, double violence) {
        crash = 24;
        speed = speed.scale(.4);
        ride.trick("Fall!  •  " + why);
        ride.share(Ride.CRASH, (int) Math.round(violence * 13), why);
    }
}
