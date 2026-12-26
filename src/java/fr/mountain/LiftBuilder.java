package fr.mountain;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import fr.mountain.LiftTrack.Head;
import fr.mountain.LiftTrack.Role;

/** Laying a cable from support to support: what is allowed, and what comes of it. */
final class LiftBuilder {
    private LiftBuilder() {
    }

    // ---- Building ----------------------------------------------------------------------
    /** Why a cable cannot go from one support to the next, or null. */
    static String refuse(Level l, List<BlockPos> line, BlockPos next) {
        if (line.contains(next)) {
            return "The cable already passes here";
        }
        if (line.size() >= LiftNetwork.MAX_HEADS) {
            return "This cable has enough supports";
        }
        BlockPos a = line.get(line.size() - 1);
        double dx = next.getX() - a.getX(), dz = next.getZ() - a.getZ(), h = Math.hypot(dx, dz);
        if (h < 4) {
            return "Too close to the last support";
        }
        if (h > LiftNetwork.MAX_SPAN) {
            return T.pack("Too far: %s blocks at most between two supports", LiftNetwork.MAX_SPAN);
        }
        if (Math.abs(next.getY() - a.getY()) > h * 1.7) {
            return "Too steep for a cable";
        }
        if (line.size() > 1) {
            BlockPos o = line.get(line.size() - 2);
            double ox = a.getX() - o.getX(), oz = a.getZ() - o.getZ();
            // Inside a station the vehicles leave the cable: it may set off in quite another direction.
            boolean station = l.getBlockState(a).getBlock() instanceof Support s && s.role == Role.STATION;
            if ((ox * dx + oz * dz) / (h * Math.hypot(ox, oz)) < (station ? 0 : .7)) {
                return "The cable cannot turn that sharply";
            }
        }
        return null;
    }

    /** Why these supports do not suit a kind of lift, or null. */
    static String unfit(LiftKind kind, Head[] heads) {
        for (int i = 1; i < heads.length; i++) {
            Head a = heads[i - 1], b = heads[i];
            double run = Math.hypot(b.x() - a.x(), b.z() - a.z()), slope = Math.abs(b.y() - a.y()) / Math.max(1e-6, run);
            if (run > kind.span) {
                return T.pack("Too far for this lift: %s blocks at most between two supports", kind.span);
            }
            double steepest = switch (kind.family) {
                case BELT -> .5;
                case TOW -> .9;
                case RAIL -> kind == LiftKind.RACK_RAILWAY ? .65 : 1.2;
                default -> 2;
            };
            if (slope > steepest) {
                return "Too steep for this lift";
            }
            if (i < heads.length - 1 && heads[i].station()
                && (kind.motion == LiftKind.Motion.JIG_BACK || kind.motion == LiftKind.Motion.ONE_WAY)) {
                return "This lift cannot have an intermediate station";
            }
        }
        return null;
    }

    static Ropeway create(ServerLevel l, ServerPlayer builder, List<BlockPos> line) {
        LiftNetwork r = LiftNetwork.of(l);
        Head[] heads = new Head[line.size()];
        double longest = 0;
        for (int i = 0; i < heads.length; i++) {
            heads[i] = LiftNetwork.head(l, line.get(i), i == 0 || i == heads.length - 1);
            if (i > 0) {
                longest = Math.max(longest, Math.hypot(heads[i].x() - heads[i - 1].x(), heads[i].z() - heads[i - 1].z()));
            }
        }
        Ropeway w = new Ropeway(line.get(0), heads, false);
        w.kind = longest <= LiftKind.CHAIR.span ? LiftKind.CHAIR
            : longest <= LiftKind.BI_CABLE.span ? LiftKind.BI_CABLE : LiftKind.TRI_CABLE;
        w.seats = w.kind == LiftKind.CHAIR ? 4 : w.kind.usualSeats();
        w.gap = w.kind.usualGap();
        w.speed = w.kind.speed * 1.5;
        w.clock = new LiftClock(l.getGameTime(), 0);
        w.name = T.pack("Lift %s", r.lifts.all().size() + 1);
        if (builder != null) {
            w.service.owner = builder.getUUID();
            w.service.ownerName = builder.getGameProfile().name();
        }
        w.build();
        r.inspect(l, w);
        w.powered = r.signal(l, w);
        r.regulate(l, w);
        r.changed(l, w);
        return w;
    }
}
