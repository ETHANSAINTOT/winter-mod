package fr.mountain;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import static fr.mountain.Mountain.*;

final class Race {
    /** Hiking boots step up whole blocks. */
    private static final net.minecraft.world.entity.ai.attributes.AttributeModifier BOOTS = new net.minecraft.world.entity.ai.attributes.AttributeModifier(
        Mountain.id("boots"), .4, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
    static final Map<UUID, Race> players = new HashMap<>();
    /** What the altimeter can lead to, in order; the first entry only shows the altitude. */
    static final String[] STOPS = {"", "village", "ski_lift", "ski_run", "slalom", "giant_slalom", "ski_cross", "snowpark", "big_air",
        "ski_jump", "speed_skiing", "sled_run",
        "nordic_track", "canyon", "rafting", "climbing_wall", "hiking_trail", "hut", "paragliding_takeoff", "base_jump", "castle",
        "monastery", "lighthouse", "crystal_mine", "giant"};

    static void navigate(ServerPlayer p) {
        var tag = Tags.of(p.getMainHandItem());
        int i = Math.floorMod(tag.getIntOr("Waypoint", 0), STOPS.length);
        if (i == 0 || p.level().dimension() != WORLD) {
            info(p, "▲ " + Mountain.altitude(p.getBlockY()) + "  •  " + p.blockPosition().toShortString()
                + "  •  right-click to pick a destination");
            return;
        }
        // Searching is costly: keep the answer until the waypoint changes or the player travels far.
        if (tag.getIntOr("WI", 0) != i || Math.hypot(tag.getIntOr("FX", 0) - p.getBlockX(), tag.getIntOr("FZ", 0) - p.getBlockZ()) > 400) {
            int[] t = Places.find(STOPS[i], Terrain.seed, p.getBlockX(), p.getBlockZ());
            tag.putInt("WI", i);
            tag.putInt("FX", p.getBlockX());
            tag.putInt("FZ", p.getBlockZ());
            tag.putBoolean("WF", t != null);
            if (t != null) {
                tag.putInt("WX", t[0]);
                tag.putInt("WY", t[1]);
                tag.putInt("WZ", t[2]);
            }
        }
        String label = Places.ALL.get(STOPS[i]).label();
        if (!tag.getBooleanOr("WF", false)) {
            p.sendOverlayMessage(T.of("%s  •  nothing around here", label));
            return;
        }
        int x = tag.getIntOr("WX", 0), z = tag.getIntOr("WZ", 0);
        int dx = x - p.getBlockX(), dz = z - p.getBlockZ();
        double bearing = Math.atan2(-dx, dz) - Math.toRadians(p.getYRot());
        int k = Math.floorMod((int) Math.round(bearing * 4 / Math.PI), 8);
        p.sendOverlayMessage(T.of(label).append("  " + "↑↗→↘↓↙←↖".charAt(k) + "  " + Math.round(Math.hypot(dx, dz)) + " m  •  ▲ "
            + Mountain.altitude(tag.getIntOr("WY", 0)) + "  •  X " + x + "  Z " + z));
    }

    static void leave(ServerPlayer p) {
        players.remove(p.getUUID());
    }

    static Race state(ServerPlayer p) {
        var r = players.computeIfAbsent(p.getUUID(), id -> new Race());
        if (r.level != p.level()) {
            r = new Race();
            r.level = p.level();
            players.put(p.getUUID(), r);
        }
        return r;
    }

    ServerLevel level;
    Vec3 previous;
    final List<BlockPos> draft = new ArrayList<>();
    List<BlockPos> route;
    String category;
    int next, missed;
    double start;
    BlockPos startPos;
    long messageUntil;
    Block last;
    double trapStart = Double.NaN, lastSpeed;
    long jumpTime;
    Resort.Path jump;
    double jumpS;

    int runPoints, runTricks, runFalls, runShots;
    /** How short of breath the rider is, 0 to 1. */
    double breath;
    /** Course of the timed run, null when a player has drawn it. */
    Resort.Path course;
    /** Way followed since the start, for the ghosts and the replays. */
    final List<int[]> way = new ArrayList<>();

    void depart(ServerPlayer p, Resort.Path on) {
        way.clear();
        runPoints = 0;
        runTricks = 0;
        runFalls = 0;
        runShots = 0;
        Contest.chase(p, on, active(p));
    }

    private void film(ServerPlayer p, Vec3 at, long time) {
        if (time % Rankings.Ghost.EVERY != 0 || way.size() >= Rankings.Ghost.LONGEST) {
            return;
        }
        boolean on = p.getVehicle() instanceof Ride;
        Ride r = on ? (Ride) p.getVehicle() : null;
        way.add(new int[] {(int) Math.round(at.x * 32), (int) Math.round(at.y * 32), (int) Math.round(at.z * 32),
            Math.round(on ? r.getYRot() : p.getYRot()), on ? Math.round(r.shownLean()) : 0});
    }

    void message(ServerPlayer p, String text) {
        info(p, text);
        messageUntil = level.getGameTime() + 22;
    }

    static void select(ServerPlayer p, BlockPos pos) {
        Race r = state(p);
        if (p.isShiftKeyDown()) {
            r.draft.clear();
            r.route = null;
            info(p, "Course and timing cancelled");
            return;
        }
        if (pos == null || !(p.level().getBlockState(pos).getBlock() instanceof Gate gate)) {
            info(p, "Click the start, the gates in order, then the finish");
            return;
        }
        var state = p.level().getBlockState(pos);
        int part = state.getValue(Gate.PART);
        if (part >= gate.layout().length) {
            return;
        }
        BlockPos mat = gate.position(pos, state.getValue(Gate.FACE), part, -1);
        if (!p.level().getBlockState(mat).is(gate)) {
            return;
        }
        if (gate.name.equals("start")) {
            r.draft.clear();
            r.draft.add(mat);
            info(p, "Start chosen • Now the gates, then the finish");
            return;
        }
        if (r.draft.isEmpty()) {
            info(p, "Click the start first");
            return;
        }
        if (r.draft.contains(mat)) {
            info(p, "Gate already on the course");
            return;
        }
        if (r.draft.size() > 64 && !gate.arch) {
            info(p, "64 gates at most");
            return;
        }
        r.draft.add(mat);
        if (!gate.arch) {
            info(p, T.pack("Gate %s added", r.draft.size() - 1));
            return;
        }
        Records data = Records.of(r.level);
        data.routes.put(r.draft.get(0), List.copyOf(r.draft.subList(1, r.draft.size())));
        data.setDirty();
        info(p, "Course saved • " + T.pack("%s gates", r.draft.size() - 2));
        r.draft.clear();
    }

    void tryStart(ServerPlayer p, Vec3 a, Vec3 b, long time) {
        // Search only planes crossed since the preceding tick.
        for (int axis = 0; axis < 2; axis++) {
            boolean z = axis == 0;
            int first = (int) Math.floor((z ? a.z : a.x) - .5), end = (int) Math.floor((z ? b.z : b.x) - .5);
            if (first == end) {
                continue;
            }
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int plane = Math.min(first, end) + 1; plane <= Math.max(first, end); plane++) {
                for (int off = -4; off <= 4; off++) {
                    for (int dy = -4; dy <= 1; dy++) {
                        int side = (z ? p.getBlockX() : p.getBlockZ()) + off;
                        pos.set(z ? side : plane, p.getBlockY() + dy, z ? plane : side);
                        var state = level.getBlockState(pos);
                        if (!state.is(gates.get("start")) || state.getValue(Gate.PART) != 0) {
                            continue;
                        }
                        double t = CourseFinder.crossing(a, b, pos, state.getValue(Gate.FACE), true);
                        if (t < 0) {
                            continue;
                        }
                        startPos = pos.immutable();
                        route = Records.of(level).routes.get(startPos);
                        if (route == null && level.dimension() == WORLD) {
                            route = CourseFinder.builtIn(startPos);
                        }
                        if (route == null) {
                            message(p, "Link this start with the slalom tracer");
                            return;
                        }
                        start = time - 1 + t;
                        next = 0;
                        missed = 0;
                        category = active(p);
                        descent.trip = null;
                        course = level.dimension() == WORLD && !Records.of(level).routes.containsKey(startPos)
                            ? CourseFinder.courseAt(startPos)
                            : null;
                        depart(p, course);
                        signal(p, .85f);
                        message(p, route.size() == 1 ? "▶ Start  •  Head for the arch"
                            : "▶ Start  •  " + T.pack("%s gates", route.size() - 1) + " • Red: pass on the right • Blue: pass on the left");
                        return;
                    }
                }
            }
        }
    }

    static void signal(ServerPlayer p, float pitch) {
        Noise.tell(p, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .65f, pitch);
    }

    static String seconds(int cs) {
        return String.format(Locale.ROOT, "%.2f s", cs / 100.0);
    }

    void update(ServerPlayer p, Vec3 now, long time) {
        if (!category.equals(active(p)) || time - start > 12000 || (p.getAbilities().flying && !p.isPassenger())) {
            route = null;
            Contest.lose(p);
            message(p, "Timing cancelled • You changed gear or way of moving");
            return;
        }
        for (int i = next; i < route.size(); i++) {
            BlockPos mat = route.get(i);
            if (!mat.closerToCenterThan(now, 14)) {
                continue;
            }
            var state = level.getBlockState(mat);
            if (!(state.getBlock() instanceof Gate gate) || state.getValue(Gate.PART) != 0) {
                continue;
            }
            boolean finish = i == route.size() - 1;
            if (finish ? !gate.name.equals("finish") : gate.arch) {
                continue;
            }
            double t = CourseFinder.crossing(previous, now, mat, state.getValue(Gate.FACE), false, gate.arch ? 0 : gate.side(),
                gate.giant() ? 1 : 0);
            if (t < 0) {
                // Straddled or passed on the wrong side: told at once, the run goes on.
                if (!finish && i == next
                    && CourseFinder.crossing(previous, now, mat, state.getValue(Gate.FACE), false, -gate.side(), 0) >= 0) {
                    missed++;
                    next = i + 1;
                    signal(p, .5f);
                    message(p, "✖ Gate missed  •  +2 s");
                    return;
                }
                continue;
            }
            int skipped = i - next;
            missed += skipped;
            next = i + 1;
            int raw = (int) Math.round((time - 1 + t - start) * 5);
            signal(p, finish ? 1.95f : skipped > 0 ? .5f : 1.35f);
            if (!finish) {
                message(p,
                    "◆ " + next + "/" + (route.size() - 1) + "  •  " + seconds(raw) + (skipped == 0 ? "" : "  +" + skipped * 2 + " s"));
                return;
            }
            int result = raw + missed * 200;
            Records data = Records.of(level);
            String key = p.getUUID() + "_" + startPos.asLong() + "_" + route.hashCode() + "_" + category;
            int best = data.best.getOrDefault(key, Integer.MAX_VALUE);
            if (result < best) {
                data.best.put(key, result);
                data.setDirty();
            }
            String report = "★ " + seconds(result) + "  •  " + seconds(raw)
                + (missed > 0 ? "  •  " + T.pack("%s s of penalty", missed * 2) : "") + "  •  " +
                (best > result ? "Personal best!" : T.pack("Best %s", seconds(best)));
            if (runTricks > 0) {
                report += "  •  " + T.pack("%s tricks", runTricks) + "  •  " + runPoints + " pts";
            }
            p.sendSystemMessage(T.of(report));
            message(p, report);
            if (route.size() > 1) {
                Logbook.score(p, "slalom", Math.max(20, (route.size() - 1 - missed) * 14));
                if (missed == 0) {
                    Logbook.grant(p, "slalom");
                }
            } else {
                Logbook.score(p, "ski", 80);
            }
            level.sendParticles(ParticleTypes.FIREWORK, now.x, now.y + 1, now.z, 36, 1.3, 1, .4, .15);
            rank(p, result);
            route = null;
            Contest.lose(p);
            return;
        }
        if (time >= messageUntil && time % 3 == 0) {
            info(p,
                "⏱ " + seconds((int) Math.round((time - start) * 5))
                    + (route.size() > 1 ? "   ◆ " + next + "/" + (route.size() - 1) + (missed > 0 ? "  +" + missed * 2 + " s" : "")
                        : runTricks > 0
                            ? "   ★ " + T.pack(runTricks > 1 ? "%s tricks" : "%s trick", runTricks) + "  •  " + runPoints + " pts"
                            : ""));
        }
    }

    /** Into the lists of the course: the clock, or the points of the judges. */
    private void rank(ServerPlayer p, int cs) {
        if (course == null) {
            Contest.enter(p, "own_" + startPos.asLong() + "_" + route.hashCode() + "_" + Rankings.family(category), "Home-made course",
                null, Contest.Event.OWN, cs, category, way);
            return;
        }
        Contest.Event e = Contest.Event.on(course, category);
        if (e == null) {
            return;
        }
        if (e.unit == Rankings.Unit.TIME) {
            Contest.enter(p, course, category, e, cs, way);
        } else if (e.unit == Rankings.Unit.POINTS && runPoints > 0) {
            Contest.enter(p, course, category, e, Math.max(1, runPoints - runFalls * 400), way);
        }
    }

    void tell(ServerPlayer p, String t) {
        p.sendSystemMessage(T.of(t));
        message(p, t);
    }

    /** Keeps the best mark; returns -1 when it was beaten, else the standing record. */
    int best(ServerPlayer p, String key, int v, boolean high) {
        Records data = Records.of(level);
        key = p.getUUID() + "_" + key;
        Integer old = data.best.get(key);
        if (old == null || (high ? v > old : v < old)) {
            data.best.put(key, v);
            data.setDirty();
            return -1;
        }
        return old;
    }

    /** Tricks, tumbles and landings reported by the rider's client. */
    static void event(ServerPlayer p, Ride r, byte event, int points, String text) {
        Race race = state(p);
        long time = p.level().getGameTime();
        switch (event) {
            case Ride.TRICK -> {
                // One trick every half second at most.
                if (time - race.lastTrick < 8) {
                    return;
                }
                race.lastTrick = time;
                race.runPoints += points;
                race.runTricks++;
                Logbook.score(p, r.gear().equals("wingsuit") ? "flight" : r.gear().equals("raft") ? "rafting" : "freestyle", points / 6);
                if (text.contains("flip")) {
                    Logbook.grant(p, "flip");
                }
                if (points >= 1500) {
                    Logbook.grant(p, "trick");
                }
            }
            case Ride.CRASH, Ride.RELEASE -> {
                if (event == Ride.RELEASE) {
                    // The bindings let go: the skis stop where they are, their rider goes on a little further.
                    Vec3 on = r.getDeltaMovement();
                    p.stopRiding();
                    p.setDeltaMovement(on.x * .8 + .05, .25, on.z * .8);
                    p.syncVelocity = true;
                    info(p, "Your bindings opened: go back for your skis");
                }
                Stats.add(p, "falls", 1);
                race.runFalls++;
                float hurt = Math.max(0, points - 12) * .55f * Outfit.padding(p);
                if (RunFittings.soft(p.level(), p.blockPosition())) {
                    hurt *= .15f;
                    info(p, "Caught by the padding");
                }
                p.level().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + .4, p.getZ(), 16, .5, .3, .5, .08);
                p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BIG_FALL, SoundSource.PLAYERS, .7f, .8f);
                if (hurt >= 1 && !p.isCreative()) {
                    p.hurt(p.damageSources().flyIntoWall(), Math.min(17, hurt));
                }
            }
            case Ride.CAPSIZE -> {
                for (var e : List.copyOf(r.getPassengers())) {
                    e.stopRiding();
                    e.setDeltaMovement(e.getDeltaMovement().add(0, .3, 0));
                    if (e instanceof ServerPlayer q && !q.isCreative() && !Outfit.wears(q, "life_jacket")) {
                        q.hurt(q.damageSources().drown(), 3);
                    }
                }
                p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1, .7f);
            }
            case Ride.LANDED -> {
                int m = Math.min(600, points / 20);
                if (m < 5) {
                    return;
                }
                boolean spot = p.level().getBlockState(p.blockPosition().below()).is(net.minecraft.tags.BlockTags.WOOL);
                int pts = m * 3 + (spot ? 250 : 0);
                Logbook.score(p, "flight", pts);
                Logbook.grant(p, "flight");
                race.tell(p, text + "  •  " + m + " s" + (spot ? "  •  Landed on the target!" : "") + "  •  +" + pts + " pts");
            }
            default -> {
            }
        }
    }

    long lastTrick;

    static void tick(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) {
            leave(p);
            return;
        }
        Race r = state(p);
        Vec3 now = p.position();
        long time = r.level.getGameTime();
        String gear = active(p);
        boolean alps = r.level.dimension() == WORLD;
        var legs = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);
        if (legs != null) {
            if (Outfit.climbs(p)) {
                legs.addOrUpdateTransientModifier(BOOTS);
            } else {
                legs.removeModifier(BOOTS.id());
            }
        }
        if (alps) {
            Outfit.weather(p);
        }
        if (held(p).equals("axes") && p.horizontalCollision) {
            p.fallDistance = 0;
        }
        // Sliding down a canyon chute never hurts.
        if (p.getBlockStateOn().is(Mountain.slide)) {
            p.fallDistance = 0;
        }
        if (r.previous == null || now.distanceToSqr(r.previous) > 64) {
            r.previous = now;
            if (r.route != null || r.descent.trip != null) {
                Contest.lose(p);
            }
            r.route = null;
            r.descent.trip = null;
            r.descent.seen.clear();
            r.lastSpeed = 0;
            return;
        }
        double moved = now.subtract(r.previous).horizontalDistance();
        Block tile = r.level.getBlockState(BlockPos.containing(now.x, now.y - .3, now.z)).getBlock();
        if (tile != r.last && tile == blocks.get("rescue")) {
            p.heal(6);
            p.setTicksFrozen(0);
            r.message(p, "First aid • Healed");
        }
        r.last = tile;
        boolean glide = !gear.isEmpty() && !Ride.flies(gear) && !gear.equals("raft") && (!Machine.is(gear) || gear.endsWith("bike"));
        if (r.route != null || r.descent.trip != null) {
            r.film(p, now, time);
        }
        if (alps) {
            Resort d = Lattice.at(Terrain.seed, p.getBlockX(), p.getBlockZ());
            if (d != null) {
                r.descent.measure(p, now, time, gear, d);
            }
        }
        if (r.route != null) {
            r.update(p, now, time);
        } else if (glide && !(p.getAbilities().flying && !p.isPassenger())) {
            r.tryStart(p, r.previous, now, time);
        }
        if (r.route == null && time >= r.messageUntil && time % 8 == 0) {
            if (held(p).equals("altimeter") && !p.isPassenger()) {
                navigate(p);
            } else if (glide) {
                // Speed and altitude have their own panel on screen when riding.
                String t = p.getVehicle() instanceof Ride ? ""
                    : Math.round(Units.kmh(moved)) + " km/h   •   ▲ " + Mountain.altitude(p.getBlockY());
                if (r.descent.trip != null) {
                    t += (t.isEmpty() ? "" : "   •   ") + r.descent.trip.title() + "   •   "
                        + Math.round(100 * (r.descent.tripUp ? 1 - r.descent.tripAt / r.descent.trip.length()
                            : r.descent.tripAt / r.descent.trip.length()))
                        + " %   ⏱ "
                        + (time - r.descent.tripStart) / 20 + " s";
                }
                if (!t.isEmpty()) {
                    info(p, t);
                }
            }
        }
        r.previous = now;
        r.lastSpeed = moved;
        r.breath = Math.max(0, Math.min(1, r.breath + (moved > .12 ? .006 : -.012)));
    }

    // ---- Parts ----
    /** Follows a player down the free runs, trails, canyons and rivers, and rewards the way covered. */
    final Descent descent = new Descent(this);
}
