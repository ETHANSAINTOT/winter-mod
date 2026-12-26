package fr.mountain;

/** One block is one metre and a second lasts twenty ticks: the constants every motion and every display relies on. */
final class Units {
    /** From blocks per tick to kilometres per hour. */
    static final double KMH = 20 * 3.6;
    /** Weight: in metres per second squared, then in blocks per tick squared. */
    static final double G = 9.81, GRAVITY = G / 400;

    private Units() {
    }

    static double kmh(double pace) {
        return pace * KMH;
    }

    static double pace(double kmh) {
        return kmh / KMH;
    }
}
