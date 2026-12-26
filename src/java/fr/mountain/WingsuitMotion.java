package fr.mountain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** Wingsuit, then parachute. */
final class WingsuitMotion extends Motion {
    private boolean canopy, chute;
    private Vec3 suit = Vec3.ZERO;
    private int close;

    WingsuitMotion(Ride r) {
        super(r);
    }

    double scale() {
        return 230;
    }

    int drive(Entity pilot) {
        fly(pilot);
        return (canopy ? Ride.SUIT : 0) | (chute ? Ride.CANOPY : 0);
    }

    private void fly(Entity pilot) {
        Vec3 v = ride.getDeltaMovement();
        if (ride.onGround() || ride.isInWater()) {
            if ((canopy || chute) && air > 20) {
                ride.info(chute ? "Landed under canopy • Sneak to get off" : "Contact!");
                if (chute) {
                    ride.share(Ride.LANDED, air, "Base ride.jump");
                } else if (!ride.isInWater()) {
                    ride.share(Ride.CRASH, (int) round(min(30, suit.length() * 16)), "Landed without a parachute");
                }
            }
            canopy = chute = false;
            air = 0;
            suit = Vec3.ZERO;
            ride.flip = 0;
            ride.lean = 0;
            Vec3 h = Ride.heading(pilot.getYRot(), 0);
            ride.setYRot(pilot.getYRot());
            speed = speed.lerp(h.scale(ride.forward ? .27 : 0), .3);
            ride.setDeltaMovement(speed.x, ride.jump ? .45 : -.1, speed.z);
            return;
        }
        air++;
        double vy = (v.y - .08) * .98;
        if (!canopy && !chute) {
            if (air > 5 && vy < -.25 || ride.tickCount - ride.mounted < 3) {
                canopy = true;
                suit = v;
                ride.info("Wingsuit • Dive to speed up • Pull up to glide • Jump: parachute");
            } else {
                ride.setDeltaMovement(speed.x, vy, speed.z);
                return;
            }
        }
        if (canopy && ride.jump && !ride.wasJump && air > 8) {
            canopy = false;
            chute = true;
            ride.info("Parachute open");
            ride.level().playLocalSound(ride.getX(), ride.getY(), ride.getZ(), SoundEvents.ARMOR_EQUIP_ELYTRA.value(), SoundSource.PLAYERS, 1, .8f,
                false);
        }
        int turn = (ride.right ? 1 : 0) - (ride.left ? 1 : 0);
        if (turn != 0 && Ride.display != null) {
            Ride.display.turn(turn * 2.4f);
        }
        if (chute) {
            Vec3 h = Ride.heading(pilot.getYRot(), 0).scale(ride.forward ? .34 : .2);
            suit = new Vec3(suit.x + (h.x - suit.x) * .12, suit.y + (-.12 - suit.y) * .25, suit.z + (h.z - suit.z) * .12);
            ride.flip = 0;
            ride.lean *= .8f;
        } else {
            // Elytra-style flight with far more drag and much less lift.
            Vec3 look = pilot.getLookAngle();
            double pitch = toRadians(pilot.getXRot()), lh = sqrt(look.x * look.x + look.z * look.z), hs = suit.horizontalDistance();
            double c = cos(pitch);
            c = c * c * min(1, look.length() / .4);
            Vec3 s = suit.add(0, .08 * (-1 + c * .62), 0);
            if (s.y < 0 && lh > 0) {
                double d = s.y * -.1 * c;
                s = s.add(look.x * d / lh, d, look.z * d / lh);
            }
            if (pitch < 0 && lh > 0) {
                double d = hs * -sin(pitch) * .03;
                s = s.add(-look.x * d / lh, d * 2.2, -look.z * d / lh);
            }
            if (lh > 0) {
                s = s.add((look.x / lh * hs - s.x) * .1, 0, (look.z / lh * hs - s.z) * .1);
            }
            suit = s.multiply(.985, .98, .985);
            float dyaw = Mth.wrapDegrees(pilot.getYRot() - ride.lastLook);
            ride.lean += (max(-60, min(60, dyaw * 7)) - ride.lean) * .15f;
            ride.flip = pilot.getXRot();
            if (ride.horizontalCollision && hs > .6) {
                ride.share(Ride.CRASH, (int) round(hs * 14), "Wingsuit crash");
                ride.trick("Impact!");
                suit = suit.scale(-.2);
            }
            // Proximity flying pays.
            int ground = ride.level().getHeight(Heightmap.Types.MOTION_BLOCKING, ride.getBlockX(), ride.getBlockZ());
            if (ride.getY() - ground < 7 && hs > .8 && air % 10 == 0) {
                close += 25;
                ride.trick("Proximity  •  +" + close);
            } else if (ride.getY() - ground > 16 && close > 0) {
                ride.share(Ride.TRICK, close, "Proximity flying");
                close = 0;
            }
        }
        ride.setYRot(pilot.getYRot());
        ride.setDeltaMovement(suit);
        if (++hud % 5 == 0) {
            int ground = ride.level().getHeight(Heightmap.Types.MOTION_BLOCKING, ride.getBlockX(), ride.getBlockZ());
            ride.info((chute ? "Parachute" : "Wingsuit") + "  •  " + round(Units.kmh(suit.horizontalDistance())) + " km/h  •  "
                + T.pack("falling %s m/s", (int) round(-suit.y * 20)) + "  •  " + T.pack("ground %s m", (int) (ride.getY() - ground))
                + (!chute && ride.getY() - ground < 45 ? "  •  OPEN! (jump)" : ""));
        }
    }
}
