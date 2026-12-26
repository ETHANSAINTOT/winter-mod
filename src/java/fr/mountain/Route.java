package fr.mountain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Finds the next thing to ski for somebody of a given level: which lift, then which run. */
final class Route {
    record Leg(CompoundTag lift, CompoundTag run, int walk, double score) {
    }

    private Route() {
    }

    /** Best lift and run pairs, nearest and least crowded first; level is the hardest colour, 0 green to 3 black. */
    static List<Leg> suggest(CompoundTag resort, double x, double z, int level) {
        List<Leg> out = new ArrayList<>();
        for (Tag a : resort.getListOrEmpty("Lifts")) {
            CompoundTag l = (CompoundTag) a;
            if (l.getIntOr("Light", 0) == 2) {
                continue;
            }
            int[] from = Tags.ints(l, "From"), to = Tags.ints(l, "To");
            for (Tag b : resort.getListOrEmpty("Runs")) {
                CompoundTag r = (CompoundTag) b;
                int c = r.getIntOr("Color", 0);
                int[] top = Tags.ints(r, "From");
                if (r.getBooleanOr("Closed", false) || c < 0 || c > level || Math.hypot(top[0] - to[0], top[2] - to[2]) > 170 || top[1] > to[1] + 25) {
                    continue;
                }
                double walk = Math.hypot(from[0] - x, from[2] - z);
                // A run of one's own level is worth a detour; so is a quiet one.
                double score = walk / 100 + l.getIntOr("Wait", 0) * 1.5 + r.getIntOr("Crowd", 0) / 40.0 + (level - c) * 2 - r.getIntOr("Length", 0) / 900.0;
                out.add(new Leg(l, r, (int) walk, score));
            }
        }
        out.sort(Comparator.comparingDouble(Leg::score));
        List<Leg> best = new ArrayList<>();
        for (Leg g : out) {
            if (best.size() < 4 && best.stream().noneMatch(o -> o.run == g.run)) {
                best.add(g);
            }
        }
        return best;
    }
}
