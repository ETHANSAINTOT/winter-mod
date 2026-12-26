package fr.mountain;

import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What skiers, machines and snowfalls have done to the snow, by squares of four metres. Only the squares somebody touched are
 * kept; the others follow from the weather. Nothing ticks: a square catches up when it is looked at.
 */
final class SnowCover extends SavedData {
    private static final net.minecraft.world.level.saveddata.SavedDataType<SnowCover> TYPE = Tags.saved("snow", SnowCover::new, SnowCover::read, SnowCover::save);
    static final Identifier PACKET = Mountain.id("snow");
    /** Snow fallen, in centimetres since the world began, with its mark at the last three dawns. */
    static final class Fall {
        float total, dawn, before, earlier;
        int day = Integer.MIN_VALUE;
        /** Hour of the world up to which the snow has been counted, and what the players were last told. */
        long last = Long.MIN_VALUE;
        float told = -1;

        int[] figures() {
            return new int[] {Float.floatToIntBits(total), Float.floatToIntBits(dawn), Float.floatToIntBits(before), Float.floatToIntBits(earlier), day};
        }

        void set(int[] f) {
            total = Float.intBitsToFloat(f[0]);
            dawn = Float.intBitsToFloat(f[1]);
            before = Float.intBitsToFloat(f[2]);
            earlier = Float.intBitsToFloat(f[3]);
            day = f[4];
        }

        double sinceDawn() {
            return total - dawn;
        }

        double recent() {
            return total - earlier;
        }

        /** The groomers go out at five in the morning. */
        boolean turn(int today) {
            if (today == day) {
                return false;
            }
            earlier = day == Integer.MIN_VALUE || today - day > 2 ? total : before;
            before = day == Integer.MIN_VALUE ? total : dawn;
            dawn = total;
            day = today;
            return true;
        }
    }

    /** Sixteen squares of one chunk. */
    static final class Patch {
        final float[] wear = new float[16], fresh = new float[16];
        /** Squares on the runs of a resort, and squares packed by a machine. */
        int runs, packed;
        int day;
        float seen;
        int version;
    }

    static SnowCover client = new SnowCover();
    final Map<Long, Patch> patches = new HashMap<>();
    /** Snow fallen over every zone of weather somebody has been to. */
    private final Map<Long, Fall> falls = new HashMap<>();
    /** Snow counted before there were zones. */
    private float base;
    private final Map<UUID, Map<Long, Integer>> known = new HashMap<>();
    private int versions;

    static SnowCover of(Level l) {
        return l instanceof ServerLevel s ? s.getDataStorage().computeIfAbsent(TYPE) : client;
    }

    static int day(Level l) {
        return day(l.getOverworldClockTime());
    }

    private static int day(long clock) {
        return (int) Math.floorDiv(clock + 1000, 24000L);
    }

    private static int cell(int x, int z) {
        return (x >> 2 & 3) | (z >> 2 & 3) << 2;
    }

    // ---- Snowfall --------------------------------------------------------------------------
    /** Snow fallen over a place; on the server it is brought up to the present hour. */
    Fall fall(Level l, int x, int z) {
        Zones.Zone q = Zones.at(l, x, z);
        Fall f = falls.computeIfAbsent(q.key(), k -> {
            Fall n = new Fall();
            n.total = n.dawn = n.before = n.earlier = base;
            return n;
        });
        if (l instanceof ServerLevel s && l.dimension() == Mountain.WORLD && Settings.server.livingSnow) {
            count(s, q, f);
        }
        return f;
    }

    /** Four centimetres a minute in the heaviest snowfall. */
    private static float rate(Weather.State s) {
        return (float) (s.rain() * (4 / 1200.0) * (.6 + s.wind() / 90));
    }

    /** Adds what has fallen since the last count: the sky of the moment, or that of the bulletins for the days nobody was there. */
    private void count(ServerLevel l, Zones.Zone q, Fall f) {
        long now = l.getOverworldClockTime();
        if (f.last == Long.MIN_VALUE || now < f.last) {
            f.last = f.last == Long.MIN_VALUE ? now - 48000 : now;
        }
        if (now - f.last < 20) {
            return;
        }
        if (now - f.last <= 200) {
            f.total += rate(Weather.over(l, q)) * (now - f.last);
        } else {
            f.last = Math.max(f.last, now - 24000 * 12);
            f.turn(day(f.last));
            while (f.last < now) {
                long quarter = Math.floorDiv(f.last, (long) Weather.SPELL), next = Math.min(now, (quarter + 1) * Weather.SPELL), dawn = day(f.last) * 24000L + 23000;
                next = Math.min(next, dawn > f.last ? dawn : next);
                Weather.Sky s = Weather.forced != null ? Weather.forced : Weather.spell(Terrain.seed, q.key(), quarter);
                f.total += rate(s.usual(0)) * (next - f.last);
                f.last = next;
                f.turn(day(next));
            }
        }
        f.last = now;
        f.turn(day(l));
        setDirty();
    }

    // ---- Reading -------------------------------------------------------------------------
    /** Traces of passage, 0 for untouched to 100 for ploughed up. */
    double wear(Level l, int x, int z) {
        Patch p = patches.get(ChunkPos.pack(x >> 4, z >> 4));
        if (p == null) {
            return 0;
        }
        settle(p, fall(l, x, z));
        return p.wear[cell(x, z)];
    }

    /** Loose snow lying on the surface, in centimetres. */
    double fresh(Level l, int x, int z, boolean run) {
        Patch p = patches.get(ChunkPos.pack(x >> 4, z >> 4));
        if (p == null) {
            return natural(fall(l, x, z), run);
        }
        settle(p, fall(l, x, z));
        return p.fresh[cell(x, z)];
    }

    /** Has a machine been over this square since the last big snowfall? */
    boolean packed(int x, int z) {
        Patch p = patches.get(ChunkPos.pack(x >> 4, z >> 4));
        return p != null && (p.packed >> cell(x, z) & 1) == 1 && p.fresh[cell(x, z)] < 15;
    }

    private static double natural(Fall fall, boolean run) {
        return run ? fall.sinceDawn() : 14 + fall.recent();
    }

    /** Snowfalls cover the tracks, the night grooming wipes them from the runs. */
    private static void settle(Patch p, Fall fall) {
        int nights = fall.day - p.day;
        float more = fall.total - p.seen;
        if (nights <= 0 && more <= 0) {
            return;
        }
        for (int c = 0; c < 16; c++) {
            if (nights > 0) {
                if ((p.runs >> c & 1) == 1 && Settings.rules.nightGrooming) {
                    p.wear[c] = 0;
                    p.fresh[c] = (float) fall.sinceDawn();
                    continue;
                }
                p.wear[c] *= Math.pow(.8, Math.min(20, nights));
            }
            if (more > 0) {
                p.fresh[c] = Math.min(90, p.fresh[c] + more);
                p.wear[c] = Math.max(0, p.wear[c] - more * 2.2f);
            }
        }
        p.day = fall.day;
        p.seen = fall.total;
    }

    // ---- Changing ------------------------------------------------------------------------
    private Patch touch(ServerLevel l, int x, int z) {
        Fall fall = fall(l, x >> 4 << 4, z >> 4 << 4);
        Patch p = patches.computeIfAbsent(ChunkPos.pack(x >> 4, z >> 4), k -> {
            Patch n = new Patch();
            for (int c = 0; c < 16; c++) {
                int cx = (x >> 4 << 4) + (c & 3) * 4 + 2, cz = (z >> 4 << 4) + (c >> 2) * 4 + 2;
                boolean run = Snow.run(l, cx, cz) != null;
                if (run) {
                    n.runs |= 1 << c;
                }
                n.fresh[c] = (float) natural(fall, run);
            }
            n.day = fall.day;
            n.seen = fall.total;
            return n;
        });
        settle(p, fall);
        p.version = ++versions;
        setDirty();
        return p;
    }

    /** Somebody went over a square: skis mark it a little, engines and avalanches much more. */
    void pass(ServerLevel l, int x, int z, double weight) {
        Patch p = touch(l, x, z);
        int c = cell(x, z);
        p.wear[c] = (float) Math.min(100, p.wear[c] + weight);
        p.fresh[c] *= (float) (1 - Math.min(.5, weight * .012));
    }

    /** The tiller of a groomer leaves a perfect surface behind. */
    void groom(ServerLevel l, int x, int z) {
        Patch p = touch(l, x, z);
        int c = cell(x, z);
        p.wear[c] = 0;
        p.fresh[c] = 0;
        p.packed |= 1 << c;
    }

    /** Snow made by a gun, or brought by the wind. */
    void add(ServerLevel l, int x, int z, double cm) {
        Patch p = touch(l, x, z);
        int c = cell(x, z);
        p.fresh[c] = (float) Math.max(0, Math.min(90, p.fresh[c] + cm));
        p.wear[c] = (float) Math.max(0, p.wear[c] - cm * 2);
    }

    // ---- Every tick, on the server --------------------------------------------------------
    static void tick(ServerLevel l) {
        if (l.dimension() != Mountain.WORLD || !Settings.server.livingSnow) {
            return;
        }
        SnowCover s = of(l);
        if (l.getGameTime() % 20 == 0) {
            for (ServerPlayer p : l.players()) {
                boolean news = false;
                for (Zones.Zone q : Zones.around(l, p.getX(), p.getZ())) {
                    Fall f = s.fall(l, q.x(), q.z());
                    news |= Math.abs(f.total - f.told) > .5 || f.day != day(l);
                }
                if (news) {
                    s.sendFall(p);
                }
            }
            for (ServerPlayer p : l.players()) {
                for (Zones.Zone q : Zones.around(l, p.getX(), p.getZ())) {
                    Fall f = s.falls.get(q.key());
                    f.told = Math.abs(f.total - f.told) > .5 ? f.total : f.told;
                }
            }
        }
        if (l.getGameTime() % 40 == 0) {
            for (ServerPlayer p : l.players()) {
                s.share(p);
            }
            if (l.getGameTime() % 6000 == 0) {
                s.forget(l);
            }
        }
    }

    /** Squares that have gone back to what the weather makes of them need no memory. */
    private void forget(ServerLevel l) {
        patches.entrySet().removeIf(e -> {
            Patch p = e.getValue();
            Fall fall = fall(l, ChunkPos.getX(e.getKey()) << 4, ChunkPos.getZ(e.getKey()) << 4);
            settle(p, fall);
            if (p.packed != 0) {
                return false;
            }
            for (int c = 0; c < 16; c++) {
                if (p.wear[c] > 4 || Math.abs(p.fresh[c] - natural(fall, (p.runs >> c & 1) == 1)) > 6) {
                    return false;
                }
            }
            return true;
        });
    }

    void leave(UUID player) {
        known.remove(player);
    }

    void sendFall(ServerPlayer p) {
        if (!Wire.hears(p, PACKET)) {
            return;
        }
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        b.writeByte(0);
        var near = Zones.around(p.level(), p.getX(), p.getZ());
        b.writeByte(near.size());
        for (Zones.Zone q : near) {
            b.writeLong(q.key());
            for (int n : fall(p.level(), q.x(), q.z()).figures()) {
                b.writeInt(n);
            }
        }
        Wire.send(p, PACKET, b);
    }

    private void share(ServerPlayer p) {
        if (patches.isEmpty() || !Wire.hears(p, PACKET)) {
            return;
        }
        Map<Long, Integer> has = known.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        ChunkPos at = p.chunkPosition();
        int sent = 0;
        for (int i = -8; i <= 8; i++) {
            for (int j = -8; j <= 8; j++) {
                long k = ChunkPos.pack(at.x() + i, at.z() + j);
                Patch q = patches.get(k);
                if (q == null || has.getOrDefault(k, -1) == q.version || sent > 80) {
                    continue;
                }
                has.put(k, q.version);
                sent++;
                FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
                b.writeByte(1);
                b.writeLong(k);
                write(q, b);
                Wire.send(p, PACKET, b);
            }
        }
    }

    private static void write(Patch q, FriendlyByteBuf b) {
        for (int c = 0; c < 16; c++) {
            b.writeByte(Math.round(q.wear[c]));
            b.writeByte(Math.round(q.fresh[c]));
        }
        b.writeShort(q.runs);
        b.writeShort(q.packed);
        b.writeInt(q.day);
        b.writeFloat(q.seen);
    }

    /** What the server told, on the client. */
    static Runnable received(FriendlyByteBuf b) {
        if (b.readByte() == 0) {
            Map<Long, int[]> told = new HashMap<>();
            for (int n = b.readByte(); n > 0; n--) {
                told.put(b.readLong(), new int[] {b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readInt()});
            }
            return () -> told.forEach((k, f) -> client.falls.computeIfAbsent(k, any -> new Fall()).set(f));
        }
        long k = b.readLong();
        Patch q = new Patch();
        for (int c = 0; c < 16; c++) {
            q.wear[c] = b.readUnsignedByte();
            q.fresh[c] = b.readUnsignedByte();
        }
        q.runs = b.readUnsignedShort();
        q.packed = b.readUnsignedShort();
        q.day = b.readInt();
        q.seen = b.readFloat();
        return () -> client.patches.put(k, q);
    }

    // ---- On disk ---------------------------------------------------------------------------
    public CompoundTag save(CompoundTag t) {
        t.putInt("Version", 1);
        t.putFloat("Base", base);
        ListTag sky = new ListTag();
        falls.forEach((k, f) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Zone", k);
            c.putIntArray("Fall", f.figures());
            c.putLong("Last", f.last);
            sky.add(c);
        });
        t.put("Falls", sky);
        ListTag all = new ListTag();
        patches.forEach((k, p) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Chunk", k);
            byte[] a = new byte[32];
            for (int i = 0; i < 16; i++) {
                a[i] = (byte) Math.round(p.wear[i]);
                a[i + 16] = (byte) Math.round(p.fresh[i]);
            }
            c.putByteArray("Squares", a);
            c.putIntArray("Marks", new int[]{p.runs, p.packed, p.day, Float.floatToIntBits(p.seen)});
            all.add(c);
        });
        t.put("Patches", all);
        return t;
    }

    static SnowCover read(CompoundTag t) {
        SnowCover s = new SnowCover();
        int[] old = Tags.ints(t, "Fall");
        s.base = old.length > 0 ? Float.intBitsToFloat(old[0]) : t.getFloatOr("Base", 0);
        for (Tag e : t.getListOrEmpty("Falls")) {
            CompoundTag c = (CompoundTag) e;
            Fall f = new Fall();
            f.set(Arrays.copyOf(Tags.ints(c, "Fall"), 5));
            f.last = c.getLongOr("Last", Long.MIN_VALUE);
            s.falls.put(c.getLongOr("Zone", 0), f);
        }
        for (Tag e : t.getListOrEmpty("Patches")) {
            CompoundTag c = (CompoundTag) e;
            Patch p = new Patch();
            byte[] a = Arrays.copyOf(Tags.bytes(c, "Squares"), 32);
            for (int i = 0; i < 16; i++) {
                p.wear[i] = a[i];
                p.fresh[i] = a[i + 16];
            }
            int[] m = Arrays.copyOf(Tags.ints(c, "Marks"), 4);
            p.runs = m[0];
            p.packed = m[1];
            p.day = m[2];
            p.seen = Float.intBitsToFloat(m[3]);
            p.version = ++s.versions;
            s.patches.put(c.getLongOr("Chunk", 0), p);
        }
        return s;
    }

    static boolean squareOf(BlockPos a, BlockPos b) {
        return a.getX() >> 2 == b.getX() >> 2 && a.getZ() >> 2 == b.getZ() >> 2;
    }
}
