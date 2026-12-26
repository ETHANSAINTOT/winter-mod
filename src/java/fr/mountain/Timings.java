package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.LongAccumulator;
import java.util.concurrent.atomic.LongAdder;

/** Where the time goes: the stages of the work on the chunks and of the drawing, each measured on its own. */
public final class Timings {
    public enum Stage {
        BIOMES("Biomes"), RELIEF("Relief"), BUILDINGS("Buildings"), FEATURES("Trees and plants"), LIGHT("Lighting, waiting included"),
        SAVING("Writing to disk"), LIFTS("Drawing the lifts"), SKY("Drawing the sky"), GEAR("Drawing the coasters and ghosts");

        final String label;
        private final LongAdder count = new LongAdder(), total = new LongAdder();
        private final LongAccumulator longest = new LongAccumulator(Math::max, 0);

        Stage(String label) {
            this.label = label;
        }

        boolean drawing() {
            return ordinal() >= LIFTS.ordinal();
        }

        public void add(long nanos) {
            count.increment();
            total.add(nanos);
            longest.accumulate(nanos);
        }

        public void since(long start) {
            add(System.nanoTime() - start);
        }

        long count() {
            return count.sum();
        }

        /** Average, in milliseconds. */
        double mean() {
            return total.sum() / 1e6 / Math.max(1, count.sum());
        }
    }

    private Timings() {
    }

    static void reset() {
        for (Stage s : Stage.values()) {
            s.count.reset();
            s.total.reset();
            s.longest.reset();
        }
    }

    /** One line per stage that has run, for the server or for the screen. */
    static List<String> report(boolean drawing) {
        var out = new ArrayList<String>();
        for (Stage s : Stage.values()) {
            if (s.drawing() == drawing && s.count() > 0) {
                out.add(T.pack("%s: %s ms on average, %s ms at most, %s times", s.label, figure(s.mean()), figure(s.longest.get() / 1e6), s.count()));
            }
        }
        return out;
    }

    static String figure(double v) {
        return String.format(java.util.Locale.ROOT, v < 10 ? "%.2f" : "%.0f", v);
    }

    /** Share of the memory still in use after the last clean-up, 0 to 1; what is waiting to be swept away does not count. */
    static double memory() {
        long kept = 0, most = Runtime.getRuntime().maxMemory();
        boolean known = false;
        for (var pool : java.lang.management.ManagementFactory.getMemoryPoolMXBeans()) {
            var after = pool.getType() == java.lang.management.MemoryType.HEAP ? pool.getCollectionUsage() : null;
            if (after != null && after.getUsed() > 0) {
                kept += after.getUsed();
                known = true;
            }
        }
        if (!known) {
            kept = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        }
        return Math.min(1, kept / (double) most);
    }
}
