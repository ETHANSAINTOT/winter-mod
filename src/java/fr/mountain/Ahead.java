package fr.mountain;

import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

/** The chunks in the way of a fast traveller are raised and sent before those behind: skis, wings and machines go faster than the ground. */
public final class Ahead {
    /** Speed in blocks a tick from which it is worth it (43 km/h), and jump that is a teleportation rather than a movement. */
    private static final double FAST = .6, JUMP = 14;
    /** How far ahead the ground is prepared and how far the sending is shifted, in ticks of travel. */
    private static final int PREPARED = 110, SENT = 40;
    static final TicketType TICKET = new TicketType(60, TicketType.FLAG_LOADING);

    private static final class Course {
        double x, z, vx, vz;
    }

    private static final Map<ServerPlayer, Course> COURSES = new WeakHashMap<>();

    private Ahead() {
    }

    static void tick(ServerPlayer p) {
        Course c = COURSES.get(p);
        if (c == null) {
            COURSES.put(p, c = new Course());
            c.x = p.getX();
            c.z = p.getZ();
        }
        double dx = p.getX() - c.x, dz = p.getZ() - c.z;
        c.x = p.getX();
        c.z = p.getZ();
        if (Math.hypot(dx, dz) > JUMP) {
            c.vx = c.vz = 0;
            return;
        }
        c.vx += (dx - c.vx) * .15;
        c.vz += (dz - c.vz) * .15;
        if (p.level().dimension() == Mountain.WORLD && p.tickCount % 10 == 0 && Math.hypot(c.vx, c.vz) > FAST) {
            for (int part = 1; part <= 2; part++) {
                ChunkPos q = shifted(p.chunkPosition(), c.vx, c.vz, PREPARED * part / 2, 12);
                p.level().getChunkSource().addTicketWithRadius(TICKET, q, 2);
            }
        }
    }

    /** Where a traveller will be after some ticks, a given number of chunks away at most. */
    static ChunkPos shifted(ChunkPos from, double vx, double vz, int ticks, int most) {
        return new ChunkPos(from.x() + Math.clamp((int) Math.round(vx * ticks / 16), -most, most),
            from.z() + Math.clamp((int) Math.round(vz * ticks / 16), -most, most));
    }

    /** Centre around which the chunks to send are sorted, nearest first. */
    public static ChunkPos centre(ServerPlayer p, ChunkPos own) {
        Course c = COURSES.get(p);
        return c == null || Math.hypot(c.vx, c.vz) < FAST ? own : shifted(own, c.vx, c.vz, SENT, 4);
    }
}
