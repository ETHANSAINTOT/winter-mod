package fr.mountain;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What every player has done in the mountains, looked at once a second. */
final class Stats {
    static final String[] NAMES = {"rides", "climbed", "descended", "distance", "top_speed", "falls", "avalanches", "minutes"};
    static final String[] LABELS = {"Lift rides", "Metres climbed by lift", "Metres skied down", "Kilometres of sliding", "Top speed (km/h)", "Falls", "Avalanches met", "Minutes in the mountains"};

    private record Seen(Vec3 at, double metres, double drop) {
    }

    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private Stats() {
    }

    private static String key(UUID who, String stat) {
        return who + "_stat_" + stat;
    }

    static void add(ServerPlayer p, String stat, int n) {
        Records r = Records.of(p.level());
        r.best.merge(key(p.getUUID(), stat), n, Integer::sum);
        r.setDirty();
    }

    static int get(ServerPlayer p, String stat) {
        return Records.of(p.level()).best.getOrDefault(key(p.getUUID(), stat), 0);
    }

    static void tick(ServerPlayer p) {
        if (p.level().getGameTime() % 20 != 0 || p.level().dimension() != Mountain.WORLD || p.isSpectator()) {
            return;
        }
        Vec3 now = p.position();
        Seen was = SEEN.get(p.getUUID());
        double metres = was == null ? 0 : was.metres, drop = was == null ? 0 : was.drop;
        if (was != null && p.getVehicle() instanceof Ride r && Ride.slides(r.gear()) && now.distanceToSqr(was.at) < 4900) {
            double run = Math.hypot(now.x - was.at.x, now.z - was.at.z);
            metres += run;
            drop += Math.max(0, was.at.y - now.y);
            int kmh = (int) Math.round(run * 3.6);
            if (kmh > get(p, "top_speed")) {
                Records rec = Records.of(p.level());
                rec.best.put(key(p.getUUID(), "top_speed"), kmh);
                rec.setDirty();
            }
        }
        // Whole units only go to disk: the rest waits here.
        if (metres >= 1000) {
            add(p, "distance", (int) (metres / 1000));
            metres %= 1000;
        }
        if (drop >= 10) {
            add(p, "descended", (int) drop);
            drop %= 1;
        }
        if (p.tickCount % 1200 < 20) {
            add(p, "minutes", 1);
        }
        SEEN.put(p.getUUID(), new Seen(now, metres, drop));
    }

    static void leave(ServerPlayer p) {
        SEEN.remove(p.getUUID());
    }

    static CompoundTag all(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        for (String s : NAMES) {
            t.putInt(s, get(p, s));
        }
        int points = Logbook.total(p);
        t.putInt("points", points);
        t.putInt("rank", Logbook.rank(points));
        return t;
    }
}
