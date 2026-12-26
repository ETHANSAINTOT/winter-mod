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

/** Paragliding: thermals, ridge lift, and the wind of the day. */
final class GliderMotion extends Motion {
    private boolean canopy;
    private double fly;

    GliderMotion(Ride r) {
        super(r);
    }

    double scale() {
        return 130;
    }

    int drive(Entity pilot) {
        glide(pilot);
        return canopy ? Ride.CANOPY : 0;
    }

    private void glide(Entity pilot) {
        Vec3 v = ride.getDeltaMovement();
        int turn = (ride.right ? 1 : 0) - (ride.left ? 1 : 0);
        if (ride.onGround() || ride.isInWater()) {
            if (canopy && air > 20) {
                ride.info("Soft landing • Sneak to get off");
                ride.share(Ride.LANDED, air, "Paragliding flight");
            }
            canopy = false;
            air = 0;
            ride.lean *= .7f;
            // Run down the launch: a few strides fill the wing.
            if (turn != 0) {
                ride.steer(pilot, turn * 4);
            }
            Vec3 h = Ride.heading(pilot.getYRot(), 0);
            ride.setYRot(pilot.getYRot());
            speed = speed.lerp(h.scale(ride.forward ? .3 : 0), .2);
            double vy = ride.jump ? .42 : -.1;
            ride.setDeltaMovement(speed.x, vy, speed.z);
            if (++hud % 20 == 0) {
                ride.info("Run down the slope, jump, and the wing opens");
            }
            return;
        }
        air++;
        double vy = (v.y - .08) * .98;
        if (!canopy) {
            if (air > 5 && vy < -.2 || air > 2 && ride.jump && !ride.wasJump || ride.tickCount - ride.mounted < 3) {
                canopy = true;
                speed = new Vec3(v.x, 0, v.z);
                fly = max(-.3, v.y);
                ride.level().playLocalSound(ride.getX(), ride.getY(), ride.getZ(), SoundEvents.ARMOR_EQUIP_ELYTRA.value(), SoundSource.PLAYERS, 1,
                    .8f, false);
                ride.info("Wing open • Forward: speed bar • Back: brakes • Sprint: spiral");
            } else {
                ride.setDeltaMovement(speed.x, vy, speed.z);
                return;
            }
        }
        if (turn != 0) {
            ride.steer(pilot, turn * (ride.back ? 4.2f : 3.1f));
        }
        ride.lean += (turn * (ride.sprint ? 48 : 26) - ride.lean) * .12f;
        double pace = ride.forward ? .62 : ride.back ? .3 : .45, sink = ride.forward ? -.095 : ride.back ? -.05 : -.065;
        if (ride.sprint) {
            pace = .55;
            sink = turn != 0 ? -.5 : -.28;
        }
        double lift = lift();
        speed = speed.lerp(Ride.heading(ride.getYRot(), 0).scale(pace).add(drift()), .08);
        fly += (sink + lift - fly) * .12;
        // Rough air under a thunderstorm or in a gale throws the wing about.
        double rough = max(0, Weather.wind(ride.level(), ride.position()) - 38) / 60;
        if (rough > 0) {
            fly += (ride.random().nextDouble() - .5) * .09 * rough;
            ride.lean += (float) ((ride.random().nextDouble() - .5) * 26 * rough);
            if (hud % 40 == 0) {
                ride.info("Too much wind for flying: land!");
            }
        }
        // Flare: brakes just above the ground.
        int ground = ride.level().getHeight(Heightmap.Types.MOTION_BLOCKING, ride.getBlockX(), ride.getBlockZ());
        if (ride.back && ride.getY() - ground < 4) {
            fly = max(fly, -.03);
        }
        ride.setDeltaMovement(speed.x, fly, speed.z);
        if (++hud % 5 == 0) {
            ride.info(String.format("%+.1f m/s  •  ", fly * 20) + Mountain.altitude(ride.getBlockY()) + "  •  "
                + T.pack("ground %s m", (int) (ride.getY() - ground)) + "  •  " + round(Units.kmh(speed.length())) + " km/h"
                + (lift > .06 ? "  •  ▲ Rising air" : ""));
        }
        if (hud % 3 == 0) {
            clouds();
        }
    }

    /** The air mass itself moves. */
    private Vec3 drift() {
        double a = Weather.heading(ride.level(), ride.blockPosition()), w = Units.pace(min(60, Weather.wind(ride.level(), ride.position())));
        return new Vec3(cos(a) * w * .55, 0, sin(a) * w * .55);
    }

    static double cell(int i, int j, int salt) {
        return Alps.hash(9001 + salt, i, j) * .5 + .5;
    }

    /** Thermal cores sit on a fixed grid, stronger over the summer valleys and by day. */
    private double lift() {
        Level l = ride.level();
        int x = ride.getBlockX(), z = ride.getBlockZ(), ground = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        double above = ride.getY() - ground, lift = 0;
        if (l.isBrightOutside() && !Weather.raining(l, x, z)) {
            boolean warm = l.getBiome(ride.blockPosition()).value().getBaseTemperature() > .3;
            int ci = Math.floorDiv(x, Ride.THERMAL), cj = Math.floorDiv(z, Ride.THERMAL);
            for (int i = ci - 1; i <= ci + 1; i++) {
                for (int j = cj - 1; j <= cj + 1; j++) {
                    if (cell(i, j, 0) > (warm ? .6 : .3)) {
                        continue;
                    }
                    double cx = (i + .2 + .6 * cell(i, j, 1)) * Ride.THERMAL, cz = (j + .2 + .6 * cell(i, j, 2)) * Ride.THERMAL,
                        r = 9 + 7 * cell(i, j, 3), d = hypot(x - cx, z - cz);
                    if (d >= r) {
                        continue;
                    }
                    double strength = (.1 + .09 * cell(i, j, 4)) * (warm ? 1.2 : .6) * (above < 220 ? 1 : max(0, 1 - (above - 220) / 60));
                    lift = max(lift, strength * (1 - d * d / (r * r)));
                }
            }
        }
        // Ridge lift on the slopes facing the wind of the day.
        double wind = Weather.heading(l, x, z);
        int up = l.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) round(x - cos(wind) * 12), (int) round(z - sin(wind) * 12));
        double slope = ground - up;
        if (slope > 3 && above < 40) {
            lift += .075 * min(1, slope / 14) * (1 - above / 40);
        }
        return lift;
    }

    /** Cumulus over each thermal core, drawn only for the pilot. */
    private void clouds() {
        Level l = ride.level();
        if (!l.isBrightOutside() || l.isRaining()) {
            return;
        }
        int ci = Math.floorDiv(ride.getBlockX(), Ride.THERMAL), cj = Math.floorDiv(ride.getBlockZ(), Ride.THERMAL);
        for (int i = ci - 2; i <= ci + 2; i++) {
            for (int j = cj - 2; j <= cj + 2; j++) {
                double cx = (i + .2 + .6 * cell(i, j, 1)) * Ride.THERMAL, cz = (j + .2 + .6 * cell(i, j, 2)) * Ride.THERMAL;
                boolean warm = l.getBiome(BlockPos.containing(cx, ride.getY(), cz)).value().getBaseTemperature() > .3;
                if (cell(i, j, 0) > (warm ? .6 : .3)) {
                    continue;
                }
                int base = l.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) cx, (int) cz) + 110;
                for (int n = 0; n < 3; n++) {
                    l.addParticle(ParticleTypes.CLOUD, cx + ride.random().nextGaussian() * 4, base + ride.random().nextGaussian() * 2,
                        cz + ride.random().nextGaussian() * 4, 0, .02, 0);
                }
            }
        }
    }
}
