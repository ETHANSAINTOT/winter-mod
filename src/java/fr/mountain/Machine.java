package fr.mountain;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Data sheet of a vehicle. Speeds in blocks a tick, power in blocks a tick squared, turn in degrees a tick; road and snow are
 * the grip on hard ground and on loose snow; fuel in seconds of driving, 0 for what needs none.
 */
record Machine(String id, Kind kind, int seats, double width, double height, double top, double power, double turn, double road, double snow, int fuel) {
    enum Kind { TRACKS, WHEELS, BIKE, HELICOPTER }

    /** Meaning of the shared flags of a mount when it is a machine. */
    static final int BLADE = 1, WORK = 2, WINCH = 4, LIGHTS = 8;
    static final Map<String, Machine> ALL = new LinkedHashMap<>();

    private static void add(String id, Kind kind, int seats, double width, double height, double top, double power, double turn, double road, double snow, int fuel) {
        ALL.put(id, new Machine(id, kind, seats, width, height, top, power, turn, road, snow, fuel));
    }

    static {
        add("snowmobile", Kind.TRACKS, 2, 1.2, 1.9, 1.3, .034, 4.6, .55, 1, 900);
        add("rescue_snowmobile", Kind.TRACKS, 3, 1.3, 1.9, 1.05, .030, 4, .55, 1, 1200);
        add("groomer", Kind.TRACKS, 2, 3.2, 2.9, .34, .030, 2.4, .8, 1, 2400);
        add("winch_groomer", Kind.TRACKS, 2, 3.2, 3, .34, .034, 2.4, .8, 1, 2400);
        add("snowplough", Kind.WHEELS, 2, 2.2, 2.8, .7, .018, 3, 1, .7, 2400);
        add("maintenance_truck", Kind.WHEELS, 3, 2, 2.5, .95, .018, 3.2, 1, .45, 2400);
        add("shuttle", Kind.WHEELS, 9, 2.2, 2.9, .95, .015, 2.8, 1, .4, 2400);
        add("quad", Kind.WHEELS, 2, 1.2, 1.7, 1.05, .030, 4.6, .95, .6, 900);
        add("downhill_bike", Kind.BIKE, 1, .7, 1.8, 1.3, .014, 6, 1, .35, 0);
        add("electric_bike", Kind.BIKE, 1, .7, 1.8, .85, .022, 6, 1, .35, 0);
        add("helicopter", Kind.HELICOPTER, 5, 2.6, 2.8, 2.6, .03, 3, 1, 1, 1800);
    }

    static Machine of(String gear) {
        return ALL.get(gear);
    }

    static boolean is(String gear) {
        return ALL.containsKey(gear);
    }

    boolean grooms() {
        return id.endsWith("groomer");
    }

    boolean engine() {
        return !id.equals("downhill_bike");
    }

    Motion motion(Ride r) {
        return switch (kind) {
            case BIKE -> new BikeMotion(r, this);
            case HELICOPTER -> new HelicopterMotion(r, this);
            default -> new EngineMotion(r, this);
        };
    }

    /** How far back the outside camera has to stand. */
    double distance() {
        return switch (id) {
            case "helicopter" -> 11;
            case "groomer", "winch_groomer", "shuttle" -> 9;
            case "snowplough", "maintenance_truck" -> 8;
            case "rescue_snowmobile" -> 6;
            default -> 4.5;
        };
    }

    /** Place of a passenger in the frame of the machine: right, up, forward. */
    double[] seat(int i) {
        return switch (id) {
            case "snowmobile" -> new double[]{0, .28, i == 0 ? -.05 : -.72};
            case "rescue_snowmobile" -> i == 2 ? new double[]{0, .22, -3.6} : new double[]{0, .28, i == 0 ? -.05 : -.72};
            case "groomer", "winch_groomer" -> new double[]{i == 0 ? 0 : .72, .82, i == 0 ? .75 : .45};
            case "snowplough" -> new double[]{i == 0 ? -.5 : .5, .38, 1};
            case "maintenance_truck" -> new double[]{i == 0 ? -.5 : i == 1 ? .5 : 0, .38, i == 2 ? .2 : 1};
            case "shuttle" -> i == 0 ? new double[]{-.55, .3, 1.75} : new double[]{(i - 1) % 2 == 0 ? -.6 : .6, .3, .75 - (i - 1) / 2 * .85};
            case "quad" -> new double[]{0, .38, i == 0 ? 0 : -.55};
            case "helicopter" -> i < 2 ? new double[]{i == 0 ? .5 : -.5, .12, 1.15} : new double[]{(i - 3) * .62, .12, 0};
            default -> new double[]{0, .32, -.18};
        };
    }
}
