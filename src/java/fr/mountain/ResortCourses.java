package fr.mountain;

import static fr.mountain.Alps.*;
import static java.lang.Math.*;
import java.util.*;

/** Gates of the slaloms, from the start to the finish. */
final class ResortCourses {
    private final Resort resort;

    ResortCourses(Resort resort) {
        this.resort = resort;
    }

    // ---- Courses ---------------------------------------------------------------
    /** Gates of a slalom: start and finish arches, then poles set alternately either side of the axis. */
    public List<Resort.Spot> gates(Resort.Path p) {
        List<Resort.Spot> all = new ArrayList<>();
        routes(p).forEach(all::addAll);
        return all;
    }

    /** Start, gates in order and finish of each timed line of a course: two lines side by side in a parallel slalom. */
    List<List<Resort.Spot>> routes(Resort.Path p) {
        if (p.dir < 0) {
            return List.of();
        }
        List<List<Resort.Spot>> out = new ArrayList<>();
        for (double lane : p.parallel() ? new double[] {-LANE, LANE} : new double[] {0}) {
            out.add(route(p, lane));
        }
        return out;
    }

    /** Half the distance between the two lines of a parallel slalom. */
    static final double LANE = 6;

    private List<Resort.Spot> route(Resort.Path p, double lane) {
        List<Resort.Spot> out = new ArrayList<>();
        double len = p.length();
        out.add(spot(p, 3, lane, "start", 0));
        if (p.type == Resort.Type.SLALOM || p.type == Resort.Type.GIANT_SLALOM) {
            // Super-G: the same wide gates, further apart.
            boolean giant = p.type == Resort.Type.GIANT_SLALOM;
            int step = p.name.contains("Super-G") ? 38 : giant ? 28 : 15, n = 0;
            for (double s = giant ? 34 : 26; s < len - 24; s += step, n++) {
                int side = n % 2 == 0 ? 1 : -1;
                out.add(spot(p, s, lane + (giant ? 4 : p.parallel() ? 2 : 3) * side,
                    (n % 2 == 0 ? "red" : "blue") + (giant ? "_giant" : "_gate"), side));
            }
        }
        out.add(spot(p, len - 8, lane, "finish", 0));
        return out;
    }

    private Resort.Spot spot(Resort.Path p, double s, double lat, String type, int side) {
        double[] q = p.point(s);
        int x = (int) floor(q[0] - Resort.DIR[p.dir][1] * lat), z = (int) floor(q[2] + Resort.DIR[p.dir][0] * lat);
        return new Resort.Spot(x, Integer.MIN_VALUE, z, p.dir, type, side);
    }
}
