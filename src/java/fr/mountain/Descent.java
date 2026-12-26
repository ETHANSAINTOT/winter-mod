package fr.mountain;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import static fr.mountain.Mountain.*;

/** Follows a player down the free runs, trails, canyons and rivers, and rewards the way covered. */
final class Descent {
    private final Race race;

    Descent(Race race) {
        this.race = race;
    }

    /** Path being followed end to end, for the free descents, trails, canyons and rivers. */
    Resort.Path trip;
    boolean tripUp;
    double tripAt, tripBest;
    long tripStart;
    final Map<Integer, Double> seen = new HashMap<>();

    /** Time within the tick when s passed a mark going down, NaN when it did not. */
    private static double pass(double a, double b, double mark) {
        return a < mark && b >= mark ? (mark - a) / (b - a) : Double.NaN;
    }

    /** Jumps, speed trap and end-to-end timing, all read from the network of paths. */
    void measure(ServerPlayer p, Vec3 now, long time, String gear, Resort d) {
        Map<Integer, Double> here = new HashMap<>();
        Resort.Near closest = null;
        for (var n : d.near(now.x, now.z)) {
            here.put(n.path.index, n.s);
            Double was = seen.get(n.path.index);
            var type = n.path.type;
            if (n.d < n.path.half + 3 && CourseFinder.fits(type, gear)
                && (closest == null || n.d - n.path.half < closest.d - closest.path.half)) {
                closest = n;
            }
            if (was == null || n.d > n.path.half + 6) {
                continue;
            }
            boolean air = p.getVehicle() instanceof Ride r && r.flag(Ride.AIR);
            if ((type == Resort.Type.JUMP || type == Resort.Type.AIR) && !gear.isEmpty()) {
                double lip = type == Resort.Type.JUMP ? ResortRuns.TAKEOFF : 84;
                if (!Double.isNaN(pass(was, n.s, lip))) {
                    race.jump = n.path;
                    race.jumpTime = time;
                }
                if (race.jump == n.path && !air && time - race.jumpTime > 6) {
                    double m = Math.round((n.s - lip) * 2) / 2.0;
                    race.jump = null;
                    if (m > 5) {
                        landed(p, gear, type, m, now);
                        Contest.enter(p, n.path, gear, Contest.Event.on(n.path, gear), (int) Math.round(m * 10), race.way);
                    }
                }
            }
            if (type == Resort.Type.SPEED && !gear.isEmpty()) {
                double in = pass(was, n.s, ResortRuns.TRAP_IN), out = pass(was, n.s, ResortRuns.TRAP_OUT);
                if (!Double.isNaN(in)) {
                    race.trapStart = time - 1 + in;
                    race.message(p, "⏱ Speed trap…");
                }
                if (!Double.isNaN(out) && !Double.isNaN(race.trapStart)) {
                    double kmh = (ResortRuns.TRAP_OUT - ResortRuns.TRAP_IN) / ((time - 1 + out - race.trapStart) / 20) * 3.6;
                    race.trapStart = Double.NaN;
                    int best = race.best(p, "kl_" + gear, (int) Math.round(kmh * 100), true);
                    race.tell(p, "⚡ Speed Skiing  •  " + String.format(Locale.ROOT, "%.2f km/h", kmh) + "  •  "
                        + (best < 0 ? "Personal best!" : T.pack("Best %s", String.format(Locale.ROOT, "%.2f km/h", best / 100.0))));
                    Logbook.score(p, "speed", (int) Math.max(10, kmh));
                    if (kmh > 140) {
                        Logbook.grant(p, "speed");
                    }
                    Contest.enter(p, n.path, gear, Contest.Event.SPEED, (int) Math.round(kmh * 100), race.way);
                }
            }
        }
        if (race.jump != null && time - race.jumpTime > 240) {
            race.jump = null;
        }
        follow(p, now, time, gear, closest, here);
        seen.clear();
        seen.putAll(here);
    }

    private void landed(ServerPlayer p, String gear, Resort.Type type, double m, Vec3 now) {
        boolean hill = type == Resort.Type.JUMP;
        int pts = hill ? (int) Math.round(60 + (m - ResortRuns.K_POINT) * 2) : (int) m * 2;
        int best = race.best(p, "jump_" + type + "_" + gear, (int) Math.round(m * 10), true);
        race.tell(p,
            (hill ? "✈ Ski jump  •  " : "✈ Big Air  •  ") + String.format(Locale.ROOT, "%.1f m", m) + "  •  " + Math.max(0, pts) + " pts" +
                (hill ? "  •  K " + ResortRuns.K_POINT + "  •  HS " + ResortRuns.HILL_SIZE : "") + "  •  "
                + (best < 0 ? "Personal best!" : T.pack("Best %s", String.format(Locale.ROOT, "%.1f m", best / 10.0))));
        Race.signal(p, m >= ResortRuns.HILL_SIZE ? 1.95f : m >= ResortRuns.K_POINT ? 1.5f : 1f);
        Logbook.score(p, "ski_jump", Math.max(10, pts));
        if (m >= ResortRuns.K_POINT) {
            Logbook.grant(p, "ski_jump");
            race.level.sendParticles(ParticleTypes.FIREWORK, now.x, now.y + 1, now.z, 24, 1, 1, 1, .12);
        }
    }

    private void follow(ServerPlayer p, Vec3 now, long time, String gear, Resort.Near n, Map<Integer, Double> here) {
        if (trip == null) {
            if (n == null || n.path.type == Resort.Type.TOW || race.route != null || (p.getAbilities().flying && !p.isPassenger())) {
                return;
            }
            Double was = seen.get(n.path.index);
            double len = n.path.length();
            if (was == null || len < 80) {
                return;
            }
            boolean up = n.path.type == Resort.Type.TRAIL && n.s > len - 26 && was > n.s;
            boolean down = n.path.type != Resort.Type.NORDIC_TRACK ? n.s < 34 && n.s > 4 && was < n.s : n.s < 20 && was < n.s;
            if (!up && !down) {
                return;
            }
            trip = n.path;
            tripUp = up;
            tripStart = time;
            tripAt = n.s;
            tripBest = 0;
            race.depart(p, up || !gear.isEmpty() && Contest.Event.on(trip, gear) != null ? trip : null);
            int drop = (int) Math.abs(trip.y[0] - trip.y[trip.y.length - 1]);
            Resort d = Lattice.at(Terrain.seed, p.getBlockX(), p.getBlockZ());
            if (!up && d != null && ControlRoom.closed(race.level, d, trip)) {
                // Nobody is held back, but nobody can say they had not been warned.
                Travel.title(p, "Closed run", trip.title() + "  •  "
                    + (Weather.avalanche(race.level, p.blockPosition()) >= 4 ? "Avalanche danger" : "No patrol, no rescue"));
                Race.signal(p, .5f);
                return;
            }
            Travel.title(p, "", trip.title() + "  •  " + (int) len + " m  •  " + (up ? "+" : "−") + drop + " m");
            Race.signal(p, .9f);
            return;
        }
        Double s = here.get(trip.index);
        if (!CourseFinder.fits(trip.type, gear) && !(trip.type == Resort.Type.CANYON && p.getVehicle() instanceof RopeParty)
            || time - tripStart > 36000
            || (p.getAbilities().flying && !p.isPassenger())) {
            trip = null;
            Contest.lose(p);
            return;
        }
        if (s == null) {
            // Off the path: a minute of grace, enough to swim round a pool or ride the powder beside the run.
            if (time - tripStart > 200 && Math.abs(tripBest - time) > 1200) {
                trip = null;
                Contest.lose(p);
            }
            return;
        }
        tripAt = s;
        tripBest = time;
        double len = trip.length();
        if (tripUp ? s > 14 : s < len - 22) {
            return;
        }
        int cs = (int) (time - tripStart) * 5;
        double speed = len / (cs / 100.0) * 3.6;
        String key = "trace_" + trip.type + "_" + (int) trip.x[0] + "_" + (int) trip.z[0] + (tripUp ? "_h" : "")
            + (gear.isEmpty() ? "" : "_" + gear);
        int best = race.best(p, key, cs, false);
        int climb = (int) Math.abs(trip.y[0] - trip.y[trip.y.length - 1]);
        int pts = switch (trip.type) {
            case CANYON -> (int) (len * .9);
            case RAFT -> (int) (len * .35);
            case TRAIL -> climb + (int) (len * .1);
            case NORDIC_TRACK -> (int) (len * .12);
            default -> (int) (len * .12) * (1 + trip.color);
        };
        race.tell(p,
            "★ " + trip.title() + "  •  " + (cs >= 6000 ? cs / 6000 + " min " + cs / 100 % 60 + " s" : Race.seconds(cs)) + "  •  "
                + String.format(Locale.ROOT, "%.1f km/h", speed) +
                (race.runTricks > 0 ? "  •  " + T.pack("%s tricks", race.runTricks) : "") + "  •  +" + pts + " pts  •  "
                + (best < 0 ? "Personal best!" : T.pack("Best %s", Race.seconds(best))));
        String sport = switch (trip.type) {
            case CANYON -> "canyoning";
            case RAFT -> "rafting";
            case TRAIL -> "hiking";
            case BIKE -> "biking";
            default -> "ski";
        };
        Logbook.score(p, sport, pts);
        Logbook.grant(p, switch (trip.type) {
            case CANYON -> "canyon";
            case RAFT -> "rafting";
            case TRAIL -> tripUp && climb > 1500 ? "roof" : "hiking";
            case BIKE -> trip.color == 3 ? "black_bike_run" : "bike_run";
            default -> trip.color == 3 ? "black_run" : "piste";
        });
        race.level.sendParticles(ParticleTypes.FIREWORK, now.x, now.y + 1, now.z, 24, 1, 1, 1, .12);
        Race.signal(p, 1.8f);
        if (!tripUp && !gear.isEmpty()) {
            judge(p, trip, gear, cs, speed);
        }
        trip = null;
        Contest.lose(p);
    }

    /** End of a free descent: against the clock, and before the judges on the black runs. */
    private void judge(ServerPlayer p, Resort.Path run, String gear, int cs, double speed) {
        Contest.Event e = Contest.Event.on(run, gear);
        if (e == null) {
            return;
        }
        // Biathlon: twenty seconds for every target left standing.
        if (e == Contest.Event.BIATHLON) {
            int left = 5 - Math.min(5, race.runShots);
            if (left > 0) {
                p.sendSystemMessage(T.of("%s targets left standing: +%s s", left, left * 20));
            }
            cs += left * 2000;
        }
        Contest.enter(p, run, gear, e, cs, race.way);
        if (run.type == Resort.Type.RUN && run.color == 3 && Ride.slides(gear)) {
            Contest.enter(p, run, gear, Contest.Event.FREERIDE, Math.max(1, (int) (speed * 12) + race.runPoints - race.runFalls * 400),
                race.way);
        }
    }
}
