package fr.mountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** The best marks of everybody on every course, with one line per player, and the run behind the best one. */
final class Rankings extends SavedData {
    private static final net.minecraft.world.level.saveddata.SavedDataType<Rankings> TYPE = Tags.saved("rankings", Rankings::new, Rankings::read, Rankings::save);
    /** Lines kept on each course. */
    static final int KEPT = 20;

    /** What a mark measures: hundredths of a second, points, hundredths of km/h or decimetres. */
    enum Unit {
        TIME(false), POINTS(true), SPEED(true), METRES(true);

        final boolean high;

        Unit(boolean high) {
            this.high = high;
        }

        boolean better(int a, int b) {
            return high ? a > b : a < b;
        }

        String show(int v) {
            return switch (this) {
                case TIME -> v >= 6000 ? v / 6000 + ":" + String.format(java.util.Locale.ROOT, "%05.2f", v % 6000 / 100.0) : Race.seconds(v);
                case POINTS -> v + " pts";
                case SPEED -> String.format(java.util.Locale.ROOT, "%.2f km/h", v / 100.0);
                case METRES -> String.format(java.util.Locale.ROOT, "%.1f m", v / 10.0);
            };
        }
    }

    record Mark(UUID who, String name, int value) {
    }

    /** The way somebody went, five points a second: x, y, z in thirty-seconds of a block, heading and lean in degrees. */
    record Ghost(UUID who, String name, String gear, int[] frames) {
        static final int STRIDE = 5, EVERY = 4, LONGEST = 3000;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            Tags.uuid(t, "Who", who);
            t.putString("Name", name);
            t.putString("Gear", gear);
            t.putIntArray("Frames", frames);
            return t;
        }

        static Ghost read(CompoundTag t) {
            return t.contains("Who") ? new Ghost(Tags.uuid(t, "Who"), t.getStringOr("Name", ""), t.getStringOr("Gear", ""), Tags.ints(t, "Frames")) : null;
        }
    }

    final Map<String, List<Mark>> courses = new HashMap<>();
    final Map<String, Ghost> ghosts = new HashMap<>();

    static Rankings of(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Skis, boards, bikes and sledges are not ranked together. */
    static String family(String gear) {
        return gear.isEmpty() ? "foot" : Ride.board(gear) ? "board" : gear.endsWith("skis") ? "ski" : gear.endsWith("bike") ? "bike" : gear;
    }

    /** Enters a mark; returns the rank it takes, from 1, or 0 when the player had done better before. */
    int submit(ServerPlayer p, String course, Unit unit, int value, Ghost ghost) {
        List<Mark> l = courses.computeIfAbsent(course, k -> new ArrayList<>());
        for (Mark m : l) {
            if (m.who.equals(p.getUUID()) && !unit.better(value, m.value)) {
                return 0;
            }
        }
        l.removeIf(m -> m.who.equals(p.getUUID()));
        int at = 0;
        while (at < l.size() && !unit.better(value, l.get(at).value)) {
            at++;
        }
        l.add(at, new Mark(p.getUUID(), p.getGameProfile().name(), value));
        if (l.size() > KEPT) {
            l.subList(KEPT, l.size()).clear();
        }
        if (ghost != null) {
            ghosts.put(course + "@" + p.getUUID(), ghost);
            if (at == 0) {
                ghosts.put(course, ghost);
            }
        }
        setDirty();
        return at + 1;
    }

    /** The one to chase: the record of the course, or one's own best run when it is the record already. */
    Ghost rival(String course, UUID who) {
        Ghost g = ghosts.get(course);
        return g != null ? g : ghosts.get(course + "@" + who);
    }

    public CompoundTag save(CompoundTag t) {
        CompoundTag marks = new CompoundTag(), runs = new CompoundTag();
        courses.forEach((k, l) -> {
            ListTag lines = new ListTag();
            for (Mark m : l) {
                CompoundTag c = new CompoundTag();
                Tags.uuid(c, "Who", m.who);
                c.putString("Name", m.name);
                c.putInt("Value", m.value);
                lines.add(c);
            }
            marks.put(k, lines);
        });
        ghosts.forEach((k, g) -> runs.put(k, g.save()));
        t.put("Marks", marks);
        t.put("Ghosts", runs);
        return t;
    }

    static Rankings read(CompoundTag t) {
        Rankings r = new Rankings();
        CompoundTag marks = t.getCompoundOrEmpty("Marks"), runs = t.getCompoundOrEmpty("Ghosts");
        for (String k : marks.keySet()) {
            List<Mark> l = new ArrayList<>();
            for (Tag c : marks.getListOrEmpty(k)) {
                CompoundTag m = (CompoundTag) c;
                l.add(new Mark(Tags.uuid(m, "Who"), m.getStringOr("Name", ""), m.getIntOr("Value", 0)));
            }
            r.courses.put(k, l);
        }
        for (String k : runs.keySet()) {
            Ghost g = Ghost.read(runs.getCompoundOrEmpty(k));
            if (g != null) {
                r.ghosts.put(k, g);
            }
        }
        return r;
    }
}
