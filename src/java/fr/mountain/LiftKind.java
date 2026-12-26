package fr.mountain;

import java.util.Locale;

/** Every sort of lift that can be built, with what sets it apart from the others. Speeds are in blocks per tick: .05 is 1 m/s. */
public enum LiftKind {
    ROPE_TOW("Rope tow", Family.TOW, Motion.FIXED, Rope.MONO, 1, 1, 1, .08, .2, 90, 60),
    PLATTER("Platter lift", Family.TOW, Motion.FIXED, Rope.MONO, 1, 1, 1, .14, .3, 85, 120),
    DETACHABLE_PLATTER("Detachable platter lift", Family.TOW, Motion.DETACHABLE, Rope.MONO, 1, 1, 1, .2, .35, 85, 120),
    BUTTON_REEL("Reel button lift", Family.TOW, Motion.FIXED, Rope.MONO, 1, 1, 1, .15, .3, 85, 120),
    T_BAR("T-bar lift", Family.TOW, Motion.FIXED, Rope.MONO, 2, 2, 2, .15, .3, 85, 120),
    CARPET("Magic carpet", Family.BELT, Motion.ONE_WAY, Rope.BELT, 1, 1, 1, .05, .12, 120, 96),
    FIXED_CHAIR("Fixed-grip chairlift", Family.CHAIR, Motion.FIXED, Rope.MONO, 1, 4, 1, .13, .25, 65, 300),
    CHAIR("Detachable chairlift", Family.CHAIR, Motion.DETACHABLE, Rope.MONO, 2, 10, 2, .3, .8, 60, 300),
    MIXED("Chondola", Family.CABIN, Motion.DETACHABLE, Rope.MONO, 4, 10, 2, .3, .8, 60, 300),
    GONDOLA("Gondola lift", Family.CABIN, Motion.DETACHABLE, Rope.MONO, 4, 16, 2, .33, .9, 70, 350),
    PULSED("Pulsed gondola", Family.CABIN, Motion.PULSED, Rope.MONO, 4, 10, 2, .3, .8, 65, 300),
    FUNITEL("Funitel", Family.CABIN, Motion.DETACHABLE, Rope.DOUBLE, 16, 30, 2, .36, .9, 110, 500),
    BI_CABLE("2S gondola", Family.CABIN, Motion.DETACHABLE, Rope.TWO, 10, 20, 2, .36, .95, 80, 800),
    TRI_CABLE("3S gondola", Family.CABIN, Motion.DETACHABLE, Rope.THREE, 20, 38, 2, .42, 1, 108, 1500),
    CABLE_CAR("Cable car", Family.CABIN, Motion.JIG_BACK, Rope.TWO, 20, 200, 20, .6, 1.2, 80, 1500),
    FUNICULAR("Funicular", Family.RAIL, Motion.JIG_BACK, Rope.RAIL, 40, 200, 20, .5, 1.2, 150, 64),
    INCLINED_LIFT("Inclined elevator", Family.RAIL, Motion.SHUTTLE, Rope.RAIL, 6, 24, 6, .13, .4, 150, 64),
    RACK_RAILWAY("Rack railway", Family.RAIL, Motion.SHUTTLE, Rope.RAIL, 40, 160, 40, .28, .7, 130, 64);

    /** How the riders travel: towed on their skis, standing on a belt, on a chair, in a cabin, in a car on rails. */
    enum Family { TOW, BELT, CHAIR, CABIN, RAIL }
    /** How the vehicles move: all alike, slowed down in the stations, in groups, two in balance, or one alone. */
    enum Motion { FIXED, DETACHABLE, PULSED, JIG_BACK, SHUTTLE, ONE_WAY }
    /** What they hang from or roll on. */
    enum Rope { MONO, DOUBLE, TWO, THREE, RAIL, BELT }

    final String label;
    final Family family;
    final Motion motion;
    final Rope rope;
    final int min, max, step, wind, span;
    final double speed, limit;

    LiftKind(String label, Family family, Motion motion, Rope rope, int min, int max, int step, double speed, double limit, int wind, int span) {
        this.label = label;
        this.family = family;
        this.motion = motion;
        this.rope = rope;
        this.min = min;
        this.max = max;
        this.step = step;
        this.speed = speed;
        this.limit = limit;
        this.wind = wind;
        this.span = span;
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    static LiftKind of(String name) {
        for (LiftKind k : values()) {
            if (k.name().equalsIgnoreCase(name)) {
                return k;
            }
        }
        return CHAIR;
    }

    /** Runs on the ground, from one track support to the next. */
    boolean ground() {
        return family == Family.RAIL || family == Family.BELT;
    }

    /** Vehicles follow one another round a closed loop. */
    boolean loop() {
        return motion == Motion.FIXED || motion == Motion.DETACHABLE || motion == Motion.PULSED;
    }

    /** Riders keep their skis on. */
    boolean skiing() {
        return family == Family.TOW || family == Family.BELT || family == Family.CHAIR;
    }

    /** Closed vehicles: nobody gets out between two stations. */
    boolean closed() {
        return family == Family.CABIN || family == Family.RAIL;
    }

    int fit(int seats) {
        int n = min + Math.round((seats - min) / (float) step) * step;
        return Math.max(min, Math.min(max, n));
    }

    int usualSeats() {
        return switch (this) {
            case FIXED_CHAIR -> 2;
            case CHAIR -> 6;
            case MIXED, GONDOLA, PULSED -> 8;
            case FUNITEL -> 24;
            case BI_CABLE -> 16;
            case TRI_CABLE -> 30;
            case CABLE_CAR -> 80;
            case FUNICULAR -> 120;
            case INCLINED_LIFT -> 12;
            case RACK_RAILWAY -> 80;
            default -> min;
        };
    }

    double usualGap() {
        return switch (this) {
            case ROPE_TOW -> 5;
            case PLATTER, DETACHABLE_PLATTER, BUTTON_REEL -> 9;
            case T_BAR -> 12;
            case CARPET -> 1.5;
            case FIXED_CHAIR -> 14;
            case CHAIR, MIXED -> 26;
            case PULSED -> 160;
            case FUNITEL, BI_CABLE -> 60;
            case TRI_CABLE -> 90;
            default -> 36;
        };
    }

    /** Length of the level track inside each station. */
    double usualZone() {
        return switch (motion) {
            case FIXED -> family == Family.CHAIR ? 6 : 4;
            case DETACHABLE -> family == Family.CHAIR ? 11 : rope == Rope.MONO ? 11 : 15;
            case PULSED -> 16;
            case JIG_BACK, SHUTTLE -> ground() ? 8 : 7;
            case ONE_WAY -> 2;
        };
    }
}
