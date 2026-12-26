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
    final Fall fall = new Fall();
    private final Map<UUID, Map<Long, Integer>> known = new HashMap<>();
    private float told = -1;
    private int versions;

    static SnowCover of(Level l) {
        return l instanceof ServerLevel s ? s.getDataStorage().computeIfAbsent(TYPE) : client;
    }

    static int day(Level l) {
        return (int) Math.floorDiv(l.getOverworldClockTime() + 1000, 24000L);
    }

    private static int cell(int x, int z) {
        return (x >> 2 & 3) | (z >> 2 & 3) << 2;
    }

    // ---- Reading -------------------------------------------------------------------------
    /** Traces of passage, 0 for untouched to 100 for ploughed up. */
    double wear(Level l, int x, int z) {
        Patch p = patches.get(ChunkPos.pack(x >> 4, z >> 4));
        if (p == null) {
            return 0;
        }
        settle(p);
        return p.wear[cell(x, z)];
    }

    /** Loose snow lying on the surface, in centimetres. */
    double fresh(Level l, int x, int z, boolean run) {
        Patch p = patches.get(ChunkPos.pack(x >> 4, z >> 4));
        if (p == null) {
            return natural(run);
        }
        settle(p);
        return p.fresh[cell(x, z)];
    }

    /** Has a machine been over this square since the last big snowfall? */
    boolean packed(int x, int z) {
        Patch p = patches.get(ChunkPos.pack(x >> 4, z >> 4));
        return p != null && (p.packed >> cell(x, z) & 1) == 1 && p.fresh[cell(x, z)] < 15;
    }

    private double natural(boolean run) {
        return run ? fall.sinceDawn() : 14 + fall.recent();
    }

    /** Snowfalls cover the tracks, the night grooming wipes them from the runs. */
    void settle(Patch p) {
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
        Patch p = patches.computeIfAbsent(ChunkPos.pack(x >> 4, z >> 4), k -> {
            Patch n = new Patch();
            for (int c = 0; c < 16; c++) {
                int cx = (x >> 4 << 4) + (c & 3) * 4 + 2, cz = (z >> 4 << 4) + (c >> 2) * 4 + 2;
                boolean run = Snow.run(l, cx, cz) != null;
                if (run) {
                    n.runs |= 1 << c;
                }
                n.fresh[c] = (float) natural(run);
            }
            n.day = fall.day;
            n.seen = fall.total;
            return n;
        });
        settle(p);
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
        float before = s.fall.total;
        // Four centimetres a minute in the heaviest snowfall.
        s.fall.total += l.getRainLevel(1) * (4 / 1200f) * (float) (.6 + Weather.at(l).wind() / 90);
        boolean dawn = s.fall.turn(day(l));
        if (s.fall.total != before || dawn) {
            s.setDirty();
        }
        if (dawn || Math.abs(s.fall.total - s.told) > .5) {
            s.told = s.fall.total;
            for (ServerPlayer p : l.players()) {
                s.sendFall(p);
            }
        }
        if (l.getGameTime() % 40 == 0) {
            for (ServerPlayer p : l.players()) {
                s.share(p);
            }
            if (l.getGameTime() % 6000 == 0) {
                s.forget();
            }
        }
    }

    /** Squares that have gone back to what the weather makes of them need no memory. */
    private void forget() {
        patches.values().removeIf(p -> {
            settle(p);
            if (p.packed != 0) {
                return false;
            }
            for (int c = 0; c < 16; c++) {
                if (p.wear[c] > 4 || Math.abs(p.fresh[c] - natural((p.runs >> c & 1) == 1)) > 6) {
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
        for (float f : new float[]{fall.total, fall.dawn, fall.before, fall.earlier}) {
            b.writeFloat(f);
        }
        b.writeInt(fall.day);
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
            float[] f = {b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat()};
            int day = b.readInt();
            return () -> {
                client.fall.total = f[0];
                client.fall.dawn = f[1];
                client.fall.before = f[2];
                client.fall.earlier = f[3];
                client.fall.day = day;
            };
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
        t.putIntArray("Fall", new int[]{Float.floatToIntBits(fall.total), Float.floatToIntBits(fall.dawn), Float.floatToIntBits(fall.before), Float.floatToIntBits(fall.earlier), fall.day});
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
        int[] f = Arrays.copyOf(Tags.ints(t, "Fall"), 5);
        s.fall.total = Float.intBitsToFloat(f[0]);
        s.fall.dawn = Float.intBitsToFloat(f[1]);
        s.fall.before = Float.intBitsToFloat(f[2]);
        s.fall.earlier = Float.intBitsToFloat(f[3]);
        s.fall.day = f[4];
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
