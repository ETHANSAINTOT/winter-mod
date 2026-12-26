package fr.mountain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * Data sheet of a pair of skis, a board or a sled. Length in centimetres, waist in millimetres, side-cut radius in metres;
 * stiffness, grip, float, handling and stability are shares of the best there is; level goes from 1 to 5.
 */
record Plank(String family, int length, int waist, double radius, double stiffness, double grip, double floats, double handling, double stability, int level,
             double push, double drag) {
    static final Map<String, Plank> ALL = new LinkedHashMap<>();

    private static void add(String id, String family, int length, int waist, double radius, double stiffness, double grip, double floats, double handling, double stability, int level, double push, double drag) {
        ALL.put(id, new Plank(family, length, waist, radius, stiffness, grip, floats, handling, stability, level, push, drag));
    }

    static {
        add("skis", "All-mountain piste", 177, 84, 17, .78, .98, .5, .8, .84, 3, .034, .0050);
        add("piste_skis", "Piste performance", 172, 74, 14.5, .82, 1.08, .3, .88, .82, 3, .034, .0049);
        add("slalom_skis", "Slalom", 165, 65, 12.5, .92, 1.2, .18, 1, .62, 4, .040, .0050);
        add("giant_skis", "Giant slalom", 188, 68, 27, .96, 1.14, .2, .56, 1, 5, .034, .0043);
        add("allmountain_skis", "All mountain", 180, 94, 18.5, .7, .9, .7, .74, .78, 3, .033, .0051);
        add("powder_skis", "Freeride", 186, 108, 22, .62, .78, 1, .6, .76, 3, .033, .0052);
        add("park_skis", "Freestyle", 174, 88, 19, .5, .85, .52, .92, .6, 2, .036, .0053);
        add("touring_skis", "Touring", 172, 90, 18, .55, .84, .68, .74, .64, 3, .036, .0053);
        add("nordic_skis", "Cross-country", 195, 44, 60, .3, .6, .2, .6, .35, 2, .046, .0056);
        add("speed_skis", "Speed", 238, 67, 48, 1, .9, .15, .3, 1.25, 5, .028, .0026);
        add("jump_skis", "Ski jumping", 250, 105, 60, .6, .62, .4, .3, 1.1, 5, .028, .0032);
        add("snowboard", "All-mountain board", 158, 250, 8.2, .6, .84, .72, .76, .72, 2, .026, .0051);
        add("slalom_board", "Carving board", 164, 200, 10.5, .95, 1.12, .3, .8, .85, 4, .026, .0047);
        add("powder_board", "Freeride board", 163, 265, 9, .55, .72, 1.05, .66, .74, 3, .026, .0052);
        add("park_board", "Freestyle board", 152, 248, 7.6, .42, .78, .6, .95, .58, 2, .028, .0053);
        add("evacuation_sled", "Rescue", 190, 88, 18, .8, .9, .7, .6, 1.1, 3, .03, .0062);
        add("sled", "Sled", 110, 90, 9, 1, .5, .55, .5, .7, 1, .02, .0040);
    }

    static Plank of(String gear) {
        return ALL.getOrDefault(gear, ALL.get("skis"));
    }

    static final String[] LEVELS = {"beginner", "intermediate", "good skier", "expert", "racer"};

    /** Friction on a kind of snow: a wide ski floats where a narrow one ploughs. */
    double friction(Snow.Quality q) {
        return q.friction + q.depth * .085 * Math.max(0, .92 - floats);
    }

    /** Hold of the edges on a kind of snow. */
    double hold(Snow.Quality q) {
        double soft = q.depth, bite = q.grip * grip;
        return bite * (1 - soft) + soft * q.grip * (.55 + .5 * floats);
    }

    /** Lines of the tooltip. */
    List<Component> sheet() {
        return List.of(T.of(family), T.of("%s cm • %s mm underfoot • radius %s m", length, waist, String.format("%.1f", radius)),
            gauge("Grip", grip), gauge("Float", floats), gauge("Handling", handling), gauge("Stability", stability), gauge("Stiffness", stiffness),
            T.of("For a %s", LEVELS[level - 1]));
    }

    private static Component gauge(String name, double v) {
        int n = (int) Math.round(Math.max(0, Math.min(1, v / 1.05)) * 10);
        return T.of(name).append(Component.literal(" " + "■".repeat(n) + "□".repeat(10 - n)));
    }
}
