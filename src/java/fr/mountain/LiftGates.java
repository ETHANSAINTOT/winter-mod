package fr.mountain;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import fr.mountain.LiftService.Halt;
import fr.mountain.LiftTrack.Spot;
import fr.mountain.LiftTrack.Stop;

/** Queues at the stations: who asks, whose turn it is, which vehicle they get. */
final class LiftGates {
    private LiftGates() {
    }

    // ---- Queues ------------------------------------------------------------------------
    record Place(Ropeway lift, Stop stop, double away) {
    }

    /** The station and direction whose boarding line is nearest to a player. */
    static Place nearest(ServerPlayer p, double reach) {
        Place best = null;
        for (Ropeway w : LiftNetwork.around(p.level(), p.getX(), p.getZ(), reach + 4)) {
            for (Stop s : w.track.stops) {
                if (w.kind.motion == LiftKind.Motion.ONE_WAY && s.head() > 0) {
                    continue;
                }
                double middle = s.distance()
                    + (w.kind.motion == LiftKind.Motion.JIG_BACK || w.kind.motion == LiftKind.Motion.SHUTTLE ? 0 : w.reach() / 2);
                if (!w.serves(s)) {
                    continue;
                }
                // The way down ends at the lower wheel: nobody boards there.
                if (!s.up() && s.head() == 0 && w.kind.loop()) {
                    continue;
                }
                if (s.up() && s.head() == w.heads.length - 1 && w.kind.loop()) {
                    continue;
                }
                Spot q = w.floor(0, Math.min(w.track.length, middle));
                double away = q.flat(p.getX(), p.getZ());
                if (away <= reach && Math.abs(q.y() - p.getY()) < 5 && (best == null || away < best.away)) {
                    best = new Place(w, s, away);
                }
            }
        }
        return best;
    }

    /** Whether somebody has walked into a cabin that stands open at a boarding line. */
    static boolean within(ServerPlayer p, Place at) {
        Ropeway w = at.lift;
        if (!w.kind.closed()) {
            return false;
        }
        double now = p.level().getGameTime();
        for (int i : w.around(at.stop.distance(), w.reach(), now)) {
            double d = w.distance(i, now);
            if (w.travels(i, now) && w.boarding(d) == at.stop) {
                Spot q = w.floor(i, d);
                if (q.flat(p.getX(), p.getZ()) < Math.min(w.width(i), w.depth(i)) / 2 + .5 && Math.abs(q.y() - p.getY()) < 1.6) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Somebody asks for a seat at a gate. */
    static void ask(ServerPlayer p, BlockPos gate) {
        Place at = nearest(p, 14);
        if (at == null) {
            Mountain.info(p, "This gate is not linked to any lift");
            return;
        }
        Ropeway w = at.lift;
        if (w.halt != Halt.NONE) {
            Mountain.info(p, T.pack("%s: %s", w.name, w.halt.label));
            return;
        }
        if (!SkiPass.admit(p, w)) {
            return;
        }
        LiftGate.swing(p.level(), gate);
        int n = LiftQueue.join(p.getUUID(), new LiftQueue.Line(p.level().dimension(), w.id, at.stop.head(), at.stop.up()), gate,
            p.level().getGameTime());
        Mountain.info(p, n == 1 ? T.pack("%s: the next free seat is yours", w.name) : T.pack("%s: number %s in the queue", w.name, n));
    }

    /** Fills the vehicles standing at a boarding line, in the order of the queue. */
    static void serve(ServerLevel l, LiftQueue.Line q) {
        Ropeway w = LiftNetwork.find(l, q.lift());
        List<LiftQueue.Ticket> all = LiftQueue.waiting(q);
        Stop stop = null;
        if (w != null) {
            for (Stop s : w.track.stops) {
                stop = s.head() == q.head() && s.up() == q.up() ? s : stop;
            }
        }
        if (w == null || stop == null || w.halt != Halt.NONE) {
            for (var t : all) {
                LiftQueue.leave(t.player());
                if (l.getPlayerByUUID(t.player()) instanceof ServerPlayer p) {
                    Mountain.info(p, w == null ? "The lift is gone" : T.pack("%s: %s", w.name, w.halt.label));
                }
            }
            return;
        }
        double now = l.getGameTime();
        List<Integer> here = w.around(stop.distance(), w.reach(), now);
        int offered = Math.max(1, (int) Math.ceil(w.places() * w.service.flow / 100.0));
        for (var t : all) {
            ServerPlayer p = l.getPlayerByUUID(t.player()) instanceof ServerPlayer s ? s : null;
            if (p == null || p.isShiftKeyDown() || p.getVehicle() instanceof LiftVehicle || p.isSpectator() || far(p, w, stop)) {
                LiftQueue.leave(t.player());
                continue;
            }
            for (int i : here) {
                double d = w.distance(i, now);
                if (!w.travels(i, now) || w.boarding(d) != stop) {
                    continue;
                }
                Spot at = w.floor(i, d);
                double reach = (t.gate() == null ? 1.6 : 4.5) + w.width(i) / 2 + (w.kind.closed() ? w.depth(i) / 2 : 0);
                if (at.flat(p.getX(), p.getZ()) > reach || Math.abs(at.y() - p.getY()) > (w.kind.family == LiftKind.Family.TOW ? 6 : 2.6)) {
                    continue;
                }
                if (LiftVehicle.board(p, w, i, stop, offered)) {
                    LiftQueue.leave(t.player());
                    w.service.carried++;
                    ControlRoom.boarded(w, l.getGameTime());
                    SkiPass.ridden(p, w);
                    break;
                }
            }
        }
    }

    private static boolean far(ServerPlayer p, Ropeway w, Stop s) {
        return w.floor(0, s.distance()).flat(p.getX(), p.getZ()) > 22;
    }
}
