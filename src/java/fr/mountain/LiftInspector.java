package fr.mountain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

/** Walks round the stations of a resort, one after the other, and tells what stands in the way of the vehicles. */
final class LiftInspector {
    /** Ticks between two stations, so that the ground of the last one can be put away first. */
    private static final int PAUSE = 12;

    private record Visit(ServerLevel level, Ropeway lift, int head) {
    }

    private static final Deque<Visit> VISITS = new ArrayDeque<>();
    private static CommandSourceStack asker;
    private static int wait, seen, bad;
    private static List<BlockPos> found = new ArrayList<>();

    private LiftInspector() {
    }

    static int start(CommandSourceStack s, double range) {
        asker = s;
        if (VISITS.isEmpty()) {
            seen = bad = 0;
        }
        ServerLevel l = s.getLevel();
        for (Ropeway w : LiftNetwork.around(l, s.getPosition().x, s.getPosition().z, range)) {
            for (int k = 0; k < w.heads.length; k++) {
                if (w.heads[k].station()) {
                    VISITS.add(new Visit(l, w, k));
                }
            }
        }
        if (VISITS.isEmpty()) {
            s.sendFailure(T.of("No lift around here"));
        }
        return VISITS.size();
    }

    static void tick(MinecraftServer server) {
        if (VISITS.isEmpty() || --wait > 0) {
            return;
        }
        wait = PAUSE;
        Visit v = VISITS.poll();
        LiftTrack.Head h = v.lift.heads[v.head];
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                v.level.getChunk((Mth.floor(h.x()) >> 4) + i, (Mth.floor(h.z()) >> 4) + j);
            }
        }
        LiftClearance.sweep(v.level, v.lift, 0, v.lift.track.length, found);
        if (VISITS.isEmpty() || !VISITS.peek().lift.id.equals(v.lift.id)) {
            report(v);
        }
        if (VISITS.isEmpty()) {
            asker.sendSuccess(() -> T.of("%s lifts inspected, %s with something in the way", seen, bad), false);
        }
    }

    private static void report(Visit v) {
        seen++;
        String crossed = null;
        for (Ropeway o : LiftNetwork.around(v.level, v.lift.heads[0].x(), v.lift.heads[0].z(), 3000)) {
            if (!o.id.equals(v.lift.id) && LiftClearance.crosses(v.lift, o)) {
                crossed = o.name;
            }
        }
        if (!found.isEmpty() || crossed != null) {
            bad++;
            MutableComponent text = T.of(v.lift.name).append(": ");
            if (crossed != null) {
                text.append(T.of("crosses %s", T.of(crossed))).append("  ");
            }
            for (BlockPos p : found.subList(0, Math.min(4, found.size()))) {
                String block = v.level.isLoaded(p) ? BuiltInRegistries.BLOCK.getKey(v.level.getBlockState(p).getBlock()).getPath() : "?";
                text.append("[" + p.getX() + " " + p.getY() + " " + p.getZ() + "] " + block + "  ");
            }
            asker.sendSuccess(() -> text, false);
        }
        found = new ArrayList<>();
    }
}
