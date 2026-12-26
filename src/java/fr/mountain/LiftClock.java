package fr.mountain;

import net.minecraft.nbt.CompoundTag;

/**
 * Time as a lift lives it. It runs faster or slower with the speed asked for, and changes pace along a ramp, so
 * that starting, braking and slowing down never move a vehicle by more than it can travel. Both sides compute it
 * from the game time alone.
 */
final class LiftClock {
    private double phase, from, to;
    private long since;
    private int ramp;

    LiftClock() {
    }

    LiftClock(long now, double rate) {
        since = now;
        from = to = rate;
    }

    double at(double now) {
        double dt = Math.max(0, now - since);
        if (ramp <= 0) {
            return phase + to * dt;
        }
        if (dt < ramp) {
            return phase + from * dt + (to - from) * dt * dt / (2 * ramp);
        }
        return phase + (from + to) / 2 * ramp + to * (dt - ramp);
    }

    /** Pace at an instant: 1 is the speed the lift was designed for. */
    double rate(double now) {
        double dt = now - since;
        return ramp <= 0 || dt >= ramp ? to : dt <= 0 ? from : from + (to - from) * dt / ramp;
    }

    double target() {
        return to;
    }

    /** Ticks since the last change of pace, for the swing it leaves behind; the sign tells a start from a stop. */
    double sinceChange(double now) {
        return now - since;
    }

    double jolt() {
        return ramp <= 0 ? 0 : (to - from) / ramp;
    }

    int ramp() {
        return ramp;
    }

    void pace(long now, double rate, int ticks) {
        double r = rate(now);
        phase = at(now);
        from = r;
        to = rate;
        ramp = Math.abs(r - rate) < 1e-9 ? 0 : ticks;
        since = now;
    }

    /** Same pace, another starting point: for a new fleet leaving the garage. */
    LiftClock restart(long now) {
        LiftClock c = new LiftClock();
        c.from = rate(now);
        c.to = to;
        c.ramp = (int) Math.max(0, ramp - (now - since));
        c.since = now;
        return c;
    }

    LiftClock copy() {
        return load(save());
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putDouble("Phase", phase);
        t.putDouble("From", from);
        t.putDouble("To", to);
        t.putLong("Since", since);
        t.putInt("Ramp", ramp);
        return t;
    }

    static LiftClock load(CompoundTag t) {
        LiftClock c = new LiftClock();
        c.phase = t.getDoubleOr("Phase", 0);
        c.from = t.getDoubleOr("From", 0);
        c.to = t.getDoubleOr("To", 0);
        c.since = t.getLongOr("Since", 0);
        c.ramp = t.getIntOr("Ramp", 0);
        return c;
    }
}
