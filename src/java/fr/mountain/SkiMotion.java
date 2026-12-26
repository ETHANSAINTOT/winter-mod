package fr.mountain;

import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Skis, boards and sleds. The weight pulls down the slope along the skis; their edges, tilted by the turn, bend the path as
 * tightly as the side cut and the snow allow. Asked for more, they skid and the speed goes. Everything is in blocks and ticks.
 */
final class SkiMotion extends Motion {
    /** Side pull the edges of a perfect ski hold on perfect snow, and what they rub away when they skid. */
    private static final double BITE = 2.2 * GRAVITY, SCRAPE = .42;
    /** Angle in degrees between the skis and the path from which a turn is skidded rather than carved. */
    private static final double CARVE = 34;
    /** Speed up to which poles and skating steps still help. */
    private static final double SKATE = .36;
    /** Landing speeds, square to the snow: what the legs swallow, and what nobody stands. */
    private static final double SOFT = .42, BRUTAL = 1.15;

    private final Plank plank;
    private final boolean board, sled, park, jumper, racer, touring, nordic;
    /** Strength of the legs stays with the rider when they change skis. */
    private static double legs = 1;
    private double poise = 1, cap, rise, prevRise, carving;
    private Snow.Quality snow = Snow.Quality.GROOMED;
    private boolean freeTurn, freeFlip, launched, wasGround, switched;
    private int boost, grab, rail, crash, charge, carved, side = 1;
    private String grabName = "";
    private double[] slope = {0, 0};

    SkiMotion(Ride r, String gear) {
        super(r);
        this.plank = Plank.of(gear);
        board = Ride.board(gear);
        sled = gear.equals("sled");
        park = gear.startsWith("park");
        jumper = gear.equals("jump_skis");
        racer = gear.equals("speed_skis");
        touring = gear.equals("touring_skis");
        nordic = gear.equals("nordic_skis");
    }

    @Override
    String note() {
        return snow.label;
    }

    @Override
    double balance() {
        return poise;
    }

    @Override
    double legs() {
        return legs;
    }

    @Override
    double scale() {
        return racer ? 200 : jumper ? 130 : 110;
    }

    /** On a lift or on foot the legs recover. */
    static void rest() {
        legs = Math.min(1, legs + .0016);
    }

    private boolean tricks() {
        return !sled && !racer && !nordic;
    }

    @Override
    int drive(Entity pilot) {
        move(pilot);
        return (grab > 0 && air > 0 ? Ride.GRAB : 0) | (ride.sprint && !sled && crash == 0 ? Ride.TUCK : 0) | (crash > 0 ? Ride.DOWN : 0);
    }

    private void go(double up) {
        ride.setDeltaMovement(speed.x, up, speed.z);
    }

    private void move(Entity pilot) {
        double fall = (ride.getDeltaMovement().y - FALL) * FALL_KEPT, dy = ride.getY() - ride.yo;
        if (ride.isInWater()) {
            speed = speed.scale(.86);
            go(Math.max(-.08, fall * .8));
            air = 0;
            return;
        }
        boolean ground = ride.onGround();
        if (crash > 0) {
            crash--;
            speed = speed.scale(.9);
            ride.flip *= .8f;
            ride.spin *= .8f;
            ride.lean = crash > 0 ? -70 : 0;
            go(fall);
            wasGround = ground;
            return;
        }
        if (!ground) {
            fly(pilot, fall);
            return;
        }
        Ride.Ground g = ride.surface();
        slope = Snow.gradient(ride.level(), ride.getX(), ride.getY(), ride.getZ());
        if (air > 0 && land(g)) {
            return;
        }
        if (g == Ride.Ground.RAIL && slide(dy)) {
            return;
        }
        endSlide();
        glide(pilot, g, fall, dy);
    }

    // ---- On the snow ---------------------------------------------------------------------
    private void glide(Entity pilot, Ride.Ground g, double fall, double dy) {
        double v = speed.length(), steep = Math.hypot(slope[0], slope[1]), cos = 1 / Math.sqrt(1 + steep * steep);
        if (ride.tickCount % 4 == 0) {
            snow = switch (g) {
                case GROOMED -> under(pilot, true);
                case FRESH -> under(pilot, false);
                default -> Snow.Quality.HARD;
            };
        }
        double friction = switch (g) {
            case INRUN -> .010;
            case ROUGH -> .30;
            default -> plank.friction(snow);
        };
        double hold = BITE * (g == Ride.Ground.INRUN ? 1 : g == Ride.Ground.ROUGH ? .8 : plank.hold(snow)) * (.6 + .4 * legs) * (switched ? .82 : 1);
        int turn = (ride.right ? 1 : 0) - (ride.left ? 1 : 0);
        double heading = ride.getYRot(), course = v < .04 ? heading : angle(speed);

        // Where the rider wants to go: the look, and the arrows for more.
        double aim = sled ? heading + turn * 30 : pilot.getYRot() + turn * 42;
        boolean brake = ride.back && v > .03;
        if (brake) {
            side = turn != 0 ? turn : Mth.wrapDegrees(aim - course) < 0 ? -1 : 1;
            aim = course + side * 82;
        }
        double want = Mth.wrapDegrees(aim - course);
        boolean carve = !brake && v > .16 && Math.abs(want) < CARVE;
        double turning = pivot(heading, aim, v, carve);
        heading += turning;
        if (sled && turn != 0) {
            ride.steer(pilot, (float) turning);
        } else {
            ride.setYRot((float) heading);
        }

        // Weight: along the skis it speeds them up, across them the edges hold it as long as they can.
        Vec3 skis = Ride.heading((float) heading, 0), pull = new Vec3(-slope[0], 0, -slope[1]).scale(GRAVITY * cos * cos);
        double along = pull.dot(skis), across = pull.x * skis.z - pull.z * skis.x;
        double forward = speed.dot(skis), slip = speed.x * skis.z - speed.z * skis.x;
        double load = Math.abs(slip);
        if (load <= hold) {
            // Clean edges: the path bends, the speed stays.
            double kept = Math.signum(forward == 0 ? 1 : forward) * Math.sqrt(forward * forward + slip * slip);
            forward = v < .1 ? forward : kept * (1 - .012 * Math.min(1, load / hold) * (1 - .5 * plank.stiffness()));
            slip = 0;
            carving = carving * .8 + load * .2;
            carved = carve && load > .012 ? carved + 1 : 0;
        } else {
            double scrape = hold * SCRAPE * (snow.depth > .5 ? 1.25 : 1);
            slip -= Math.signum(slip) * Math.min(load, scrape + (load > hold * 6 ? 0 : hold * .25));
            carving *= .85;
            carved = 0;
        }
        double loose = Math.max(0, Math.abs(across) - hold * .8);
        slip += Math.signum(across) * loose;
        forward += along;

        // Friction of the snow and of the air.
        boolean tuck = ride.sprint && !sled && !brake;
        double pace = Math.hypot(forward, slip), drag = GRAVITY * friction * cos + plank.drag() * (tuck ? .62 : 1) * pace * pace;
        double keep = pace < 1e-4 ? 0 : Math.max(0, pace - drag) / pace;
        forward *= keep;
        slip *= keep;
        forward = push(forward, g, steep, along);
        if (ride.horizontalCollision) {
            forward *= .55;
            slip *= .55;
        }
        speed = skis.scale(forward).add(new Vec3(skis.z, 0, -skis.x).scale(slip));
        if (brake && speed.length() < .05 && Math.abs(across) < hold) {
            speed = Vec3.ZERO;
        }
        if (g == Ride.Ground.ROUGH && speed.length() > .3) {
            speed = speed.scale(.93);
        }
        boost();
        cap = speed.length();

        double tilt = Math.toDegrees(Math.atan(Math.min(hold, load) / GRAVITY)) * Math.signum(want == 0 ? turn : want);
        ride.lean += (float) ((Math.max(-52, Math.min(52, tilt * (brake ? .5 : 1))) - ride.lean) * .22);
        double up = bumps(pilot, fall, v);
        if (crash > 0) {
            return;
        }
        effort(v, load, hold, tuck, g);
        ride.spin += ((switched ? 180 : 0) - ride.spin) * .3f;
        ride.flip *= .7f;
        launched = false;
        up = pop(up);
        go(up);
        prevRise = rise;
        rise = dy;
        wasGround = true;
        if (carved > 0 && carved % 40 == 0) {
            ride.trick(T.pack("Carved turn • %s g", String.format("%.1f", 1 + carving / GRAVITY)));
        }
    }

    private Snow.Quality under(Entity pilot, boolean run) {
        var on = ride.level().getBlockState(ride.getOnPos());
        if (on.is(net.minecraft.tags.BlockTags.ICE)) {
            return Snow.Quality.ICE;
        }
        run |= Snow.prepared(ride.level(), ride.getX(), ride.getY(), ride.getZ());
        return Snow.at(ride.level(), ride.getX(), ride.getY(), ride.getZ(), run, slope[0], slope[1]);
    }

    /** Turn of the skis in one tick: along the arc of their side cut when they carve, swivelled when they skid. */
    private double pivot(double heading, double aim, double v, boolean carve) {
        double left = Mth.wrapDegrees(aim - heading);
        double free = (13 - 7 * Math.min(1, v)) * (.35 + .65 * plank.handling()) * (.7 + .3 * legs) * (1 - .3 * snow.depth);
        if (carve) {
            // A tilted ski turns much tighter than the radius written on it.
            double arc = Math.toDegrees(v / (plank.radius() * .46)) + 1.3 * plank.handling();
            free = Math.min(free, arc);
        }
        return Math.max(-free, Math.min(free, left));
    }

    /** Poles, skating steps, skins. */
    private double push(double forward, Ride.Ground g, double steep, double along) {
        if (!ride.forward || ride.back) {
            return forward;
        }
        double most = nordic ? .46 : SKATE, rhythm = nordic ? (ride.tickCount % 14 < 7 ? 1.6 : .4) : 1;
        double help = plank.push() * rhythm * Math.max(0, 1 - Math.abs(forward) / most) * (.5 + .5 * legs);
        if (along < 0) {
            // Uphill only skins grip; other skis can just step up gentle slopes.
            double grip = touring ? 1 : nordic ? .75 : .42;
            if (touring && forward < .16) {
                return Math.min(.16, forward + .03 + -along);
            }
            help *= grip;
            if (!touring && steep < .16 && forward < .07) {
                return Math.min(.07, forward + .02 - along);
            }
        }
        if (g == Ride.Ground.ROUGH && forward < .12) {
            return Math.min(.12, forward + .03 - Math.min(0, along));
        }
        return forward + help;
    }

    private void boost() {
        if (ride.level().getBlockState(ride.getOnPos()).is(Mountain.blocks.get("boost"))) {
            boost = 15;
        }
        if (boost > 0) {
            boost--;
            double v = speed.length();
            if (v > .05 && v < 1.42) {
                speed = speed.scale(Math.min(1.42, v + .12) / v);
            }
        }
    }

    /** Moguls, chopped snow and ruts shake the rider; bent legs, or brakes, soak them up. */
    private double bumps(Entity pilot, double fall, double v) {
        double rough = snow.bumps * Math.min(1.2, v) * (sled ? .6 : 1);
        if (rough < .09) {
            return fall;
        }
        boolean absorb = ride.jump || ride.back;
        double loss = rough * .021 * (1.45 - plank.stability()) * (absorb ? .25 : 1) * (1.5 - legs);
        poise -= loss;
        if (poise <= 0) {
            fallOver(snow == Snow.Quality.MOGULS ? "Thrown by a mogul" : "Lost balance", v);
            return .1;
        }
        int beat = Math.max(4, (int) (3.4 / Math.max(.2, v)));
        if (snow == Snow.Quality.MOGULS && v > .3 && !absorb && ride.tickCount % beat == 0) {
            wasGround = false;
            return .1 + .12 * Math.min(1, v) + .05 * ride.random().nextDouble();
        }
        return fall;
    }

    /** What the turn costs the legs, and what the rider gets back. */
    private void effort(double v, double load, double hold, boolean tuck, Ride.Ground g) {
        double work = load / GRAVITY * .00036 + (tuck ? .0002 : 0) + snow.bumps * v * .0009 + snow.depth * v * .0003;
        legs = Settings.rules.fatigue ? Math.max(0, Math.min(1, legs - work + (v < .12 ? .0014 : .00022))) : 1;
        // Skis shake above the speed they were made for.
        double calm = .75 + 1.15 * plank.stability(), shake = Math.max(0, v / calm - 1) * .03;
        if (load > hold && v > .75) {
            shake += .007 * v * (snow == Snow.Quality.ICE ? 1.8 : 1);
        }
        poise = Math.min(1, poise - shake + .011 * (.45 + .55 * legs) * (1.1 - .1 * plank.level()));
        if (poise <= 0) {
            fallOver(load > hold ? "Caught an edge" : "Lost balance", v);
        }
        if (g == Ride.Ground.ROUGH && v > .75) {
            fallOver("Off the snow", v);
        }
    }

    /** Hold jump to load the legs, release to pop. */
    private double pop(double up) {
        if (sled) {
            if (ride.jump && !ride.wasJump) {
                launched = true;
                return .3;
            }
            return up;
        }
        if (ride.jump) {
            charge = Math.min(15, charge + 1);
        } else if (charge > 0) {
            up = (park ? .42 : board ? .38 : .34) + charge * (park ? .022 : .016) * (.6 + .4 * legs);
            launched = true;
            charge = 0;
            ride.level().playLocalSound(ride.getX(), ride.getY(), ride.getZ(), Noise.of("block.snow.hit"), SoundSource.PLAYERS, .8f, 1.1f, false);
        }
        return up;
    }

    // ---- On the rails --------------------------------------------------------------------
    private boolean slide(double dy) {
        var state = ride.level().getBlockState(ride.getOnPos());
        if (!state.hasProperty(Rail.AXIS)) {
            return false;
        }
        boolean x = state.getValue(Rail.AXIS) == Direction.Axis.X;
        double s = Math.max(.35, speed.length()) * .996, up = (ride.getDeltaMovement().y - FALL) * FALL_KEPT;
        speed = (x ? new Vec3(Math.signum(speed.x == 0 ? 1 : speed.x), 0, 0) : new Vec3(0, 0, Math.signum(speed.z == 0 ? 1 : speed.z))).scale(Math.min(s, 1.1));
        rail++;
        if (board && rail == 1) {
            ride.spin += 90;
        }
        if (rail % 10 == 0) {
            ride.trick((board ? "Boardslide" : "Slide") + "  " + rail / 4 + " m");
        }
        if (ride.jump && !ride.wasJump) {
            up = .42;
            launched = true;
        }
        go(up);
        prevRise = rise;
        rise = dy;
        wasGround = true;
        return true;
    }

    private void endSlide() {
        if (rail == 0) {
            return;
        }
        int points = rail * (park ? 12 : 6);
        String t = (board ? "Boardslide" : "Slide") + " • " + rail / 4 + " m";
        ride.trick(t + " • " + points + " pts");
        ride.share(Ride.TRICK, points, t);
        rail = 0;
        ride.spin = 0;
    }

    // ---- In the air ----------------------------------------------------------------------
    private void fly(Entity pilot, double fall) {
        double v = speed.length();
        int turn = (ride.right ? 1 : 0) - (ride.left ? 1 : 0);
        if (wasGround && !launched && rise > .08 && prevRise > .04 && rise < .75 && v > .3) {
            // Off the lip of a kicker: keep the climb as vertical speed, more with a well-timed pop.
            fall = Math.max(fall, Math.min(1.05, rise * 1.15 + (charge > 3 ? .12 + .012 * Math.min(14, charge) : 0)));
            launched = true;
            charge = 0;
        }
        air++;
        impact = fall;
        if (!launched && air <= 2 && fall <= 0 && !ride.level().noCollision(ride, ride.getBoundingBox().move(0, -1.25, 0))) {
            fall = -1;
        }
        // Keys still held from the run-up only steer; a trick needs a fresh press in the air.
        if (air == 1) {
            freeTurn = freeFlip = false;
        }
        freeTurn |= turn == 0;
        freeFlip |= ride.forward == ride.back;
        if (tricks() && air > 3) {
            if (turn != 0 && freeTurn) {
                ride.spin += turn * (park ? 17 : 13);
            }
            if (ride.forward != ride.back && freeFlip) {
                ride.flip += (ride.forward ? 1 : -1) * (park ? 15 : 12);
            }
            if (ride.jump) {
                grab++;
                grabName = ride.left ? "Method" : ride.right ? "Mute" : ride.forward ? "Nose" : ride.back ? "Tail" : board ? "Indy" : "Safety";
            }
        }
        if (jumper && fall < 0 && v > .5) {
            // The V of the skis carries.
            fall += .034 * Math.min(1.6, v) * (ride.forward ? 1.15 : 1);
        }
        Vec3 look = Ride.heading(sled ? ride.getYRot() : pilot.getYRot(), 0);
        Vec3 dir = v < .05 ? look : speed.normalize().lerp(look, park ? .05 : .02).normalize();
        speed = dir.scale(v * (jumper ? .998 : 1) - plank.drag() * (jumper ? .3 : ride.sprint ? .55 : 1) * v * v);
        ride.lean *= .9f;
        if (v > .05) {
            ride.setYRot(ride.getYRot() + Mth.wrapDegrees((float) angle(speed) - ride.getYRot()) * .5f);
        }
        go(fall);
        wasGround = false;
    }

    /** Judges the landing: rotation finished, square enough to the slope, or a tumble. True when the ride is interrupted. */
    private boolean land(Ride.Ground g) {
        int time = air;
        air = 0;
        launched = false;
        // Only the speed square to the snow hurts: a steep landing swallows a big jump.
        double n = Math.sqrt(1 + slope[0] * slope[0] + slope[1] * slope[1]);
        double hit = Math.max(0, (speed.x * slope[0] + speed.z * slope[1] - Math.min(0, impact)) / n);
        double soft = 1 + .7 * snow.depth + (jumper ? .35 : 0) + (g == Ride.Ground.FRESH ? .25 : 0);
        float s = Mth.wrapDegrees(ride.spin - (switched ? 180 : 0)), fl = Mth.wrapDegrees(ride.flip);
        int turns = Math.round(Math.abs(ride.spin - (switched ? 180 : 0)) / 180), rolls = Math.round(Math.abs(ride.flip) / 360);
        boolean straight = Math.abs(s) < 50, back = Math.abs(s) > 130, upright = Math.abs(fl) < 62;
        if (time > 3) {
            poise -= Math.max(0, hit / soft - SOFT) * (1.25 - .35 * plank.stiffness()) * (1.35 - .35 * legs) * (ride.jump ? .75 : 1);
            legs = Settings.rules.fatigue ? Math.max(0, legs - hit * .02) : 1;
        }
        boolean hard = time > 3 && (hit / soft > BRUTAL || poise <= 0);
        if (time > 6 && tricks() && (!(straight || back) || !upright) || hard) {
            fallOver(hard ? "Landed too hard" : !upright ? "Unfinished flip" : "Landed sideways", Math.max(speed.length(), hit));
            ride.setDeltaMovement(speed.x, .1, speed.z);
            return true;
        }
        if (tricks() && time >= 7 && speed.length() > .12) {
            score(time, turns, rolls, back, s, fl);
        }
        if (back && tricks()) {
            switched = !switched;
        }
        ride.spin = (switched ? 180 : 0) + (back ? 0 : s * .5f);
        ride.flip = fl * .5f;
        grab = 0;
        return false;
    }

    private void score(int time, int turns, int rolls, boolean back, float s, float fl) {
        StringBuilder n = new StringBuilder();
        if (rolls > 0) {
            n.append(rolls == 1 ? "" : rolls == 2 ? "Double " : rolls == 3 ? "Triple " : "Quad ").append(ride.flip > 0 ? "Frontflip" : "Backflip");
        }
        if (turns > 0) {
            boolean right = ride.spin > (switched ? 180 : 0);
            n.append(n.length() > 0 ? " • " : "").append(T.pack(right ? board ? "Frontside %s" : "Right %s" : board ? "Backside %s" : "Left %s", turns * 180));
        }
        if (grab > 4) {
            n.append(n.length() > 0 ? " • " : "").append(grabName);
        }
        if (back || switched) {
            n.append(n.length() > 0 ? " • " : "").append("Switch");
        }
        int points = turns * 180 + rolls * 520 + (grab > 4 ? grab * 8 : 0) + time * 4 + (back ? 150 : 0) + (switched && turns + rolls > 0 ? 200 : 0);
        if (turns > 0 && rolls > 0) {
            points = points * 5 / 4;
        }
        if (Math.abs(s) < 14 && Math.abs(fl) < 18 && n.length() > 0) {
            points = points * 6 / 5;
            n.append(" • Perfect!");
        }
        if (park) {
            points = points * 3 / 2;
        }
        if (n.length() > 0 || time > 18) {
            String t = (n.length() > 0 ? n.toString() : "Air") + "  •  " + String.format("%.1f s", time / 20.0);
            ride.trick(t + "  •  " + points + " pts");
            ride.share(Ride.TRICK, points, t);
        }
    }

    /** A fall; the violent ones open the bindings, and the skis stay behind. */
    private void fallOver(String why, double violence) {
        crash = 26;
        poise = .75;
        speed = speed.scale(.55);
        grab = 0;
        charge = 0;
        switched = false;
        ride.trick("Fall!  •  " + why);
        boolean opens = Settings.rules.bindings && !board && !sled && violence > .95 - .25 * plank.stiffness() + .35;
        ride.share(opens ? Ride.RELEASE : Ride.CRASH, (int) Math.round(violence * 13), why);
    }
}
