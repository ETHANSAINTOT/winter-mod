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

/** Rafting: the current carries, the crew paddles. */
final class RaftMotion extends Motion {
    RaftMotion(Ride r) {
        super(r);
    }

    double scale() {
        return 72;
    }

    /** Direction and force of the current: the river's own course where it is known, the water's slope elsewhere. */
    Vec3 current() {
        if (ride.level().dimension() == Mountain.WORLD && Terrain.seed != 0) {
            Resort d = Lattice.at(Terrain.seed, ride.getBlockX(), ride.getBlockZ());
            if (d != null) {
                for (var n : d.near(ride.getX(), ride.getZ())) {
                    if (n.path.type == Resort.Type.RAFT && n.d < n.path.half + 20) {
                        double[] p = n.path.point(n.s + 2);
                        int st = n.path.stageAt(n.s);
                        double force = st == Resort.CALM ? .032 : st == Resort.RAPID ? .088 : st == Resort.DROP ? .12 : .07;
                        if (n.s > n.path.length() - 40) {
                            force = .006;
                        }
                        // The tongue of the rapid pulls towards midstream.
                        double in = -n.lat * .004;
                        return new Vec3(p[3] * force - p[4] * in, st == Resort.RAPID ? 1 : 0, p[4] * force + p[3] * in);
                    }
                }
            }
            if (d == null) {
                var f = Atlas.flow(Terrain.seed, ride.getX(), ride.getZ(), Atlas.macro(Terrain.seed, ride.getX(), ride.getZ()));
                if (f.reach != null && f.d < f.reach.half[f.k] + 3 && !(f.lake != null && f.shore < 0)) {
                    var r = f.reach;
                    int k = f.k, fall = r.level[max(0, k - 2)] - r.level[min(r.level.length - 1, k + 2)];
                    double force = fall > 2 ? .085 : fall > 0 ? .06 : .03;
                    return new Vec3(f.dirX * force, fall > 2 ? 1 : 0, f.dirZ * force);
                }
            }
        }
        Vec3 f = ride.level().getFluidState(ride.blockPosition()).getFlow(ride.level(), ride.blockPosition());
        return new Vec3(f.x * .05, 0, f.z * .05);
    }

    int drive(Entity pilot) {
        steer(pilot);
        return 0;
    }

    private void steer(Entity pilot) {
        Vec3 v = ride.getDeltaMovement();
        double depth = ride.getFluidHeight(FluidTags.WATER);
        int turn = (ride.right ? 1 : 0) - (ride.left ? 1 : 0);
        if (depth <= 0) {
            double vy = (v.y - .08) * .98;
            if (ride.onGround()) {
                speed = speed.scale(.72).add(Ride.heading(ride.getYRot(), 0).scale(ride.forward ? .03 : 0));
                air = 0;
                if (turn != 0) {
                    ride.steer(pilot, turn * 2);
                }
            } else {
                air++;
                impact = vy;
            }
            ride.setDeltaMovement(speed.x, vy, speed.z);
            return;
        }
        Vec3 flow = current();
        if (air > 5) {
            // Off a drop: straight and the raft digs through, sideways and it rolls over.
            Vec3 f = new Vec3(flow.x, 0, flow.z);
            double cos = f.length() < .01 ? 1 : abs(f.normalize().dot(Ride.heading(ride.getYRot(), 0)));
            if (impact < -.45 && cos < .55) {
                ride.share(Ride.CAPSIZE, 0, "");
                ride.trick("Capsized!  •  Take the drops straight on");
                speed = speed.scale(.3);
                air = 0;
                return;
            }
            if (impact < -.3) {
                ride.trick("Drop cleared!");
                ride.share(Ride.TRICK, (int) (-impact * 200), "Drop");
            }
            for (int i = 0; i < 24; i++) {
                ride.level().addParticle(ParticleTypes.SPLASH, ride.getX() + ride.random().nextGaussian(), ride.getY() + .4,
                    ride.getZ() + ride.random().nextGaussian(), 0, .3, 0);
            }
            ride.level().playLocalSound(ride.getX(), ride.getY(), ride.getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS,
                .8f, 1, false);
        }
        air = 0;
        boolean wild = flow.y > 0;
        int crew = ride.getPassengers().size();
        speed = speed.scale(.93).add(flow.x, 0, flow.z)
            .add(Ride.heading(ride.getYRot(), 0).scale(ride.forward ? .018 + .004 * crew : ride.back ? -.014 : 0));
        double s = speed.length(), max = wild ? 1.0 : .78;
        if (s > max) {
            speed = speed.scale(max / s);
        }
        if (turn != 0) {
            ride.steer(pilot, turn * (wild ? 3.4f : 2.8f));
        }
        if (wild) {
            ride.steer(pilot, (float) (sin(ride.tickCount * .11) * .9));
            ride.lean = (float) (9 * sin(ride.tickCount * .23) + 5 * sin(ride.tickCount * .41));
            ride.flip = (float) (8 * sin(ride.tickCount * .19));
        } else {
            ride.lean *= .9f;
            ride.flip *= .9f;
        }
        if (ride.horizontalCollision) {
            speed = speed.scale(.6);
        }
        double lift = max(-.2, min(.2, (depth - .22) * .4)) + (wild ? .05 * sin(ride.tickCount * .35) : 0);
        ride.setDeltaMovement(speed.x, lift, speed.z);
        if (++hud % 10 == 0) {
            ride.info((wild ? "≋ Rapids" : "Calm river") + "  •  Left / right: paddle  •  Forward: push!");
        }
    }
}
