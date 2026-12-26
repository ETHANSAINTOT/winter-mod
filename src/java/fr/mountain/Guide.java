package fr.mountain;

import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.server.permissions.Permissions;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.*;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import static net.minecraft.commands.Commands.*;

/** /mountain: where things are. Open to everybody; only the teleport link needs the rights of /tp. */
final class Guide {
    private Guide() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("mountain")
            .then(literal("locate").then(argument("place", StringArgument.word())
                .suggests(offer((source, b) -> net.minecraft.commands.suggestions.SuggestionContext.suggest(Places.ALL.keySet(), b)))
                .executes(c -> locate(c.getSource(), StringArgument.getString(c, "place")))))
            .then(literal("lifts").executes(c -> lifts(c.getSource())))
            .then(literal("inspect").requires(hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(c -> LiftInspector.start(c.getSource(), 2600)))
            .then(literal("bulletin").executes(c -> bulletin(c.getSource())))
            .then(literal("snow").executes(c -> snow(c.getSource())))
            .then(literal("weather").requires(hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(literal("auto").executes(c -> weather(c.getSource(), null)))
                .then(argument("sky", StringArgument.word())
                    .suggests(offer((source, b) -> net.minecraft.commands.suggestions.SuggestionContext
                        .suggest(java.util.Arrays.stream(Weather.Sky.values()).map(k -> k.name().toLowerCase()), b)))
                    .executes(c -> weather(c.getSource(), StringArgument.getString(c, "sky")))))
            .then(literal("reload").requires(hasPermission(CommandPermissionLevels.LEVEL_ADMINS)).executes(c -> reload(c.getSource())))
            .then(literal("building").requires(hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).then(argument("kind", StringArgument.word())
                .suggests(offer((source, b) -> net.minecraft.commands.suggestions.SuggestionContext.suggest(kinds(source), b)))
                .executes(c -> buildings(c.getSource(), StringArgument.getString(c, "kind")))))
            .then(literal("build").requires(hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(literal("undo").executes(c -> {
                    boolean done = Works.undo(c.getSource().getPlayerOrException());
                    c.getSource().sendSuccess(() -> T.of(done ? "The last building is gone" : "Nothing to take down"), false);
                    return done ? 1 : 0;
                }))
                .then(argument("kind", StringArgument.word())
                    .suggests(offer((source, b) -> net.minecraft.commands.suggestions.SuggestionContext.suggest(Works.KINDS.keySet(), b)))
                    .executes(c -> {
                        String no = Works.build(c.getSource().getPlayerOrException(), StringArgument.getString(c, "kind"));
                        if (no != null) {
                            c.getSource().sendFailure(T.of(no));
                            return 0;
                        }
                        c.getSource().sendSuccess(() -> T.of("Built in front of you • /mountain build undo takes it down"), false);
                        return 1;
                    })))
            .then(literal("pregen").requires(hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                .then(literal("resort").executes(c -> pregenResort(c.getSource())))
                .then(literal("radius").then(argument("chunks", IntegerArgument.integer(1, Pregen.WIDEST))
                    .executes(c -> pregenHere(c.getSource(), IntegerArgument.getInteger(c, "chunks")))))
                .then(literal("pause").executes(c -> pregen(c.getSource(), Pregen.of(world(c.getSource())).pause())))
                .then(literal("resume").executes(c -> pregen(c.getSource(), Pregen.of(world(c.getSource())).resume())))
                .then(literal("status").executes(c -> pregen(c.getSource(), true))))
            .then(literal("performance").requires(hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(c -> performance(c.getSource()))
                .then(literal("reset").executes(c -> {
                    Timings.reset();
                    c.getSource().sendSuccess(() -> T.of("Measures started again"), false);
                    return 1;
                })))
            .then(literal("around").executes(c -> around(c.getSource())))
            .then(literal("map").executes(c -> Plan.give(c.getSource().getPlayerOrException(), 1))));
    }

    /** Suggestions the server works out: the game wants to know that the client cannot. */
    private static <S> com.mojang.brigadier.suggestion.SuggestionProvider<S> offer(
        java.util.function.BiFunction<CommandSourceStack, com.mojang.brigadier.suggestion.SuggestionsBuilder,
            java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions>> made) {
        net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion s = (server, c, b) -> c.getSource() instanceof CommandSourceStack source ? made.apply(source, b) : com.mojang.brigadier.suggestion.Suggestions.empty();
        return s.toBrigadier();
    }

    private static Component link(CommandSourceStack s, int[] q) {
        var t = Component.literal("[" + q[0] + " " + q[1] + " " + q[2] + "]").withStyle(ChatFormatting.GREEN);
        return s.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
            ? t.withStyle(
                y -> y.withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + q[0] + " " + q[1] + " " + q[2]))
                    .withHoverEvent(new HoverEvent.ShowText(Component.translatable("chat.coordinates.tooltip"))))
            : t;
    }

    private static String arrow(ServerPlayer p, int[] q) {
        double b = Math.atan2(-(q[0] - p.getX()), q[2] - p.getZ()) - Math.toRadians(p.getYRot());
        return "" + "↑↗→↘↓↙←↖".charAt(Math.floorMod((int) Math.round(b * 4 / Math.PI), 8));
    }

    private static boolean here(CommandSourceStack s) {
        if (s.getLevel().dimension() == Mountain.WORLD) {
            return true;
        }
        s.sendFailure(T.of("Only in the mountain world"));
        return false;
    }

    private static Component line(CommandSourceStack s, Component label, int[] q) {
        var p = s.getPlayer();
        int x = (int) s.getPosition().x, z = (int) s.getPosition().z;
        return Component.empty().append(label)
            .append("  " + (p == null ? "" : arrow(p, q) + " ") + Math.round(Math.hypot(q[0] - x, q[2] - z)) + " m  ").append(link(s, q));
    }

    private static int locate(CommandSourceStack s, String id) {
        if (!here(s)) {
            return 0;
        }
        var place = Places.ALL.get(id);
        if (place == null) {
            s.sendFailure(T.of("Unknown place: %s", Component.literal(id)));
            return 0;
        }
        // Rare places are looked for ten kilometres around: not on the server's own time.
        int x = (int) s.getPosition().x, z = (int) s.getPosition().z;
        long seed = Terrain.seed;
        java.util.concurrent.CompletableFuture.supplyAsync(() -> Places.find(id, seed, x, z), net.minecraft.util.Util.backgroundExecutor())
            .whenCompleteAsync((q, e) -> {
                if (q == null) {
                    s.sendFailure(T.of("%s  •  nothing around here", T.of(place.label())));
                } else {
                    s.sendSuccess(() -> line(s, T.of(place.label()).withStyle(ChatFormatting.AQUA), q), false);
                }
            }, s.getServer());
        return 1;
    }

    /** Both stations of every lift of the resort one stands in, and of those built around. */
    private static int lifts(CommandSourceStack s) {
        int n = 0;
        double x = s.getPosition().x, z = s.getPosition().z;
        for (Ropeway w : LiftNetwork.around(s.getLevel(), x, z, 2600)) {
            var a = w.heads[0];
            var b = w.heads[w.heads.length - 1];
            Component state = T.of(w.halt == LiftService.Halt.NONE ? w.service.mode.label : w.halt.label)
                .withStyle(w.halt == LiftService.Halt.NONE ? ChatFormatting.GREEN : ChatFormatting.RED);
            s.sendSuccess(() -> line(s,
                T.of(w.name).withStyle(ChatFormatting.AQUA)
                    .append(Component.literal("  ").append(T.of(w.kind.label)).append(" " + w.seats + "  ").withStyle(ChatFormatting.GRAY))
                    .append(state),
                new int[] {(int) a.x(), (int) a.y(), (int) a.z()}).copy().append(" → ")
                .append(link(s, new int[] {(int) b.x(), (int) b.y(), (int) b.z()})), false);
            if (++n == 12) {
                break;
            }
        }
        if (n == 0) {
            s.sendFailure(T.of("No lift around here"));
        }
        return n;
    }

    private static int bulletin(CommandSourceStack s) {
        s.sendSuccess(() -> T.of("— Mountain weather —").withStyle(ChatFormatting.AQUA), false);
        for (String l : Weather.bulletin(s.getLevel(), net.minecraft.core.BlockPos.containing(s.getPosition()))) {
            s.sendSuccess(() -> T.of(l), false);
        }
        return 1;
    }

    /** What the snow is like underfoot, and why. */
    private static int snow(CommandSourceStack s) {
        if (!here(s)) {
            return 0;
        }
        var l = s.getLevel();
        var p = s.getPosition();
        int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
        double[] g = Snow.gradient(l, p.x, p.y, p.z);
        boolean run = Snow.run(l, x, z) != null;
        var cover = SnowCover.of(l);
        var q = Snow.at(l, p.x, p.y, p.z, run || Snow.prepared(l, p.x, p.y, p.z), g[0], g[1]);
        s.sendSuccess(() -> T.of(q.label).withStyle(ChatFormatting.AQUA).append("  •  ")
            .append(T.of("%s cm of fresh snow • worn at %s %% • slope of %s°", Math.round(cover.fresh(l, x, z, run)),
                Math.round(Math.min(100, cover.wear(l, x, z) + (run ? Snow.crowd(l, x, z, Weather.hour(l)) : 0))),
                Math.round(Math.toDegrees(Math.atan(Math.hypot(g[0], g[1])))))),
            false);
        return 1;
    }

    private static int weather(CommandSourceStack s, String sky) {
        Weather.Sky k = null;
        for (var o : Weather.Sky.values()) {
            if (o.name().equalsIgnoreCase(sky)) {
                k = o;
            }
        }
        if (sky != null && k == null) {
            s.sendFailure(T.of("Unknown weather: %s", Component.literal(sky)));
            return 0;
        }
        Weather.forced = k;
        s.getServer().getAllLevels().forEach(Zones::clear);
        s.getServer().getPlayerList().getPlayers().forEach(Mountain::rules);
        String told = k == null ? "The weather follows its forecast again" : k.label;
        s.sendSuccess(() -> T.of(told), true);
        return 1;
    }

    private static int reload(CommandSourceStack s) {
        Settings.loadServer();
        s.getServer().getPlayerList().getPlayers().forEach(Mountain::rules);
        s.sendSuccess(() -> T.of("Configuration read again"), true);
        return 1;
    }

    /** The mountain world, whatever dimension the command comes from. */
    private static net.minecraft.server.level.ServerLevel world(CommandSourceStack s) {
        return s.getServer().getLevel(Mountain.WORLD);
    }

    private static int pregen(CommandSourceStack s, boolean done) {
        s.sendSuccess(() -> T.of(Pregen.of(world(s)).status()), false);
        return done ? 1 : 0;
    }

    private static int pregenHere(CommandSourceStack s, int chunks) {
        if (!here(s)) {
            return 0;
        }
        var at = net.minecraft.world.level.ChunkPos.containing(net.minecraft.core.BlockPos.containing(s.getPosition()));
        Pregen.of(s.getLevel()).start(at.x(), at.z(), chunks);
        return pregen(s, true);
    }

    private static int pregenResort(CommandSourceStack s) {
        Resort d = here(s) ? resort(s) : null;
        if (d == null) {
            s.sendFailure(T.of("No resort here"));
            return 0;
        }
        Pregen.of(s.getLevel()).start(d.cx >> 4, d.cz >> 4, (int) Math.ceil((d.radius + Resort.EDGE) / 16.0));
        return pregen(s, true);
    }

    private static int performance(CommandSourceStack s) {
        s.sendSuccess(() -> T.of("— Work of the server —").withStyle(ChatFormatting.AQUA), false);
        for (String l : Timings.report(false)) {
            s.sendSuccess(() -> T.of(l), false);
        }
        String load = T.pack("Tick: %s ms", Timings.figure(s.getServer().getAverageTickTimeNanos() / 1e6)) + " • "
            + T.pack("%s chunks loaded", world(s).getChunkSource().getLoadedChunksCount()) + " • "
            + T.pack("memory in use: %s %%", Math.round(Timings.memory() * 100));
        s.sendSuccess(() -> T.of(load), false);
        return 1;
    }

    /** The resorts around, nearest first. */
    private static Resort resort(CommandSourceStack s) {
        var at = s.getPosition();
        return s.getLevel().dimension() == Mountain.WORLD ? Lattice.at(Terrain.seed, (int) at.x, (int) at.z) : null;
    }

    private static java.util.Set<String> kinds(CommandSourceStack s) {
        Resort d = resort(s);
        var out = new java.util.TreeSet<String>();
        if (d != null) {
            for (var q : d.ready().structs) {
                out.add(q.kind());
            }
            for (var part : d.slopeside().values()) {
                for (var q : part) {
                    out.add(q.name());
                }
            }
        }
        return out;
    }

    /** Where the buildings of one kind stand in this resort, the nearest first. */
    private static int buildings(CommandSourceStack s, String kind) {
        if (!here(s)) {
            return 0;
        }
        Resort d = resort(s);
        var at = s.getPosition();
        var all = new java.util.ArrayList<int[]>();
        if (d != null) {
            for (var q : d.ready().structs) {
                if (q.kind().equals(kind)) {
                    all.add(new int[] {q.x(), q.y() == -999 ? Landmarks.ground(Terrain.seed, q.x(), q.z()) + 1 : q.y() + 1, q.z()});
                }
            }
            for (var part : d.slopeside().values()) {
                for (var q : part) {
                    if (q.name().equals(kind)) {
                        all.add(new int[] {q.x(), Landmarks.ground(Terrain.seed, q.x(), q.z()) + 1, q.z()});
                    }
                }
            }
        }
        all.sort(java.util.Comparator.comparingDouble(q -> Math.hypot(q[0] - at.x, q[2] - at.z)));
        if (all.isEmpty()) {
            s.sendFailure(T.of("Nothing of the kind in this resort"));
            return 0;
        }
        for (var q : all.subList(0, Math.min(8, all.size()))) {
            s.sendSuccess(() -> line(s, Component.literal(kind).withStyle(ChatFormatting.AQUA), q), false);
        }
        return all.size();
    }

    private static int around(CommandSourceStack s) {
        if (!here(s)) {
            return 0;
        }
        int n = 0;
        for (Resort d : CourseFinder.around(Terrain.seed, (int) s.getPosition().x, (int) s.getPosition().z)) {
            int[] v = d.main();
            s.sendSuccess(() -> line(s,
                T.of(d.name).withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(" (").append(T.of(d.kind.label)).append(")").withStyle(ChatFormatting.GRAY)),
                new int[] {v[0] - Resort.DIR[v[2]][0] * 12, d.yb + 1, v[1] - Resort.DIR[v[2]][1] * 12}), false);
            if (++n == 8) {
                break;
            }
        }
        return n;
    }
}
