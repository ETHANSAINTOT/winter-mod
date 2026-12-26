package fr.mountain;

import fr.mountain.Weather.Sky;
import fr.mountain.Weather.State;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Zones of weather: in the mountains one around every resort and every great summit, elsewhere squares of a kilometre. Each has
 * its own sky, which melts into the next one along the border, and which anybody holding a weather tablet can change.
 */
final class Zones extends SavedData {
    private static final SavedDataType<Zones> TYPE = Tags.saved("weather", Zones::new, Zones::read, Zones::save);
    static final Identifier PACKET = Mountain.id("zones"), ORDER = Mountain.id("zone_order");
    /** Side of a zone outside the mountains, and width of the border between two zones. */
    static final int SQUARE = 1024, BORDER = 420;
    /** Ticks for a new weather to settle in, and for it to leave at its end. */
    private static final int COMES = 240, LEAVES = 600;
    /** How long an order can last, in minutes; 0 until the next one. */
    static final int[] MINUTES = {10, 20, 60, 180, 0};

    /** A zone by the place of its centre; share is how much of its weather reaches the place that was asked about. */
    record Zone(long key, int x, int z, String name, double share) {
    }

    /** A weather somebody asked for, from one hour of the game to another; until is 0 when it stays. */
    record Order(State from, State to, long since, long until, String who) {
        boolean over(long now) {
            return until > 0 && now >= until;
        }

        State over(State natural, long now) {
            State want = Double.isNaN(to.heading()) ? to.turned(natural.heading()) : to;
            State s = Weather.mix(from, want, Alps.smooth(Alps.clamp((now - since) / (double) COMES)));
            return until <= 0 ? s : Weather.mix(natural, s, Alps.smooth(Alps.clamp((until - now) / (double) LEAVES)));
        }
    }

    static final Zones client = new Zones();
    /** Bumped at every change, for whoever remembers a sky. */
    static volatile int version;
    /** Zones of the overworld where it snows on somebody's order, whatever the climate; read by every thread. */
    private static volatile Set<Long> white = Set.of();
    static Consumer<Player> screen = p -> {
    };
    final Map<Long, Order> orders = new HashMap<>();

    static Zones of(Level l) {
        return l instanceof ServerLevel s ? s.getDataStorage().computeIfAbsent(TYPE) : client;
    }

    // ---- Where ---------------------------------------------------------------------------
    static long key(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    private static boolean peaks(Level l) {
        return l.dimension() == Mountain.WORLD && Terrain.seed != 0;
    }

    /** Every zone whose weather is felt at a place, the nearest first; the shares add up to one. */
    static List<Zone> around(Level l, double x, double z) {
        Map<Long, Zone> near = new LinkedHashMap<>();
        boolean peaks = peaks(l);
        int side = peaks ? Resort.CELL : SQUARE, a = (int) Math.floor(x / side + .5), b = (int) Math.floor(z / side + .5);
        for (int i = a - 1; i <= a + 1; i++) {
            for (int j = b - 1; j <= b + 1; j++) {
                Resort d = peaks ? Lattice.cell(Terrain.seed, i, j) : null;
                boolean named = d != null && !d.absent;
                int cx = named ? d.cx : i * side, cz = named ? d.cz : j * side;
                near.putIfAbsent(key(cx, cz), new Zone(key(cx, cz), cx, cz, named ? d.name : T.pack(peaks ? "Wild country %s %s" : "Area %s %s", i, j), Math.hypot(x - cx, z - cz)));
            }
        }
        List<Zone> all = new ArrayList<>(near.values());
        all.sort(java.util.Comparator.comparingDouble(Zone::share));
        double least = all.getFirst().share, sum = 0;
        List<Zone> out = new ArrayList<>();
        for (Zone q : all) {
            double w = Alps.smooth(1 - (q.share - least) / BORDER);
            if (w > 0) {
                out.add(new Zone(q.key, q.x, q.z, q.name, w));
                sum += w;
            }
        }
        double whole = sum;
        out.replaceAll(q -> new Zone(q.key, q.x, q.z, q.name, q.share / whole));
        return out;
    }

    static Zone at(Level l, double x, double z) {
        return around(l, x, z).getFirst();
    }

    /** Does the weather of this world differ from place to place? */
    static boolean zoned(Level l) {
        return Weather.ours(l) || !of(l).orders.isEmpty();
    }

    /** Snow ordered over a place of the overworld. */
    static boolean white(int x, int z) {
        Set<Long> w = white;
        return !w.isEmpty() && w.contains(key((int) Math.floor(x / (double) SQUARE + .5) * SQUARE, (int) Math.floor(z / (double) SQUARE + .5) * SQUARE));
    }

    private void bleach(Level l) {
        if (l.dimension() == Level.OVERWORLD) {
            Set<Long> w = new HashSet<>();
            orders.forEach((k, o) -> {
                if (o.to.sky().white) {
                    w.add(k);
                }
            });
            white = Set.copyOf(w);
        }
        version++;
    }

    // ---- Orders --------------------------------------------------------------------------
    /** Changes the weather around a player; a null state gives the zone back to its forecast. */
    static void order(ServerPlayer p, State want, int minutes) {
        ServerLevel l = p.level();
        Zones all = of(l);
        Zone z = at(l, p.getX(), p.getZ());
        long now = l.getGameTime();
        Order had = all.orders.get(z.key);
        if (want == null) {
            if (had == null) {
                Mountain.info(p, T.of("The weather already follows its forecast"));
                return;
            }
            all.orders.put(z.key, new Order(had.from, had.to, had.since, now + LEAVES, ""));
        } else {
            all.orders.put(z.key, new Order(Weather.over(l, z), want, now, minutes <= 0 ? 0 : now + minutes * 1200L + LEAVES, p.getGameProfile().name()));
        }
        all.setDirty();
        all.bleach(l);
        String told = want == null ? T.pack("%s: the weather follows its forecast again", z.name)
            : T.pack("%s: %s, ordered by %s", z.name, Weather.label(l, want.sky(), p.blockPosition()), T.raw(p.getGameProfile().name()));
        for (ServerPlayer q : l.players()) {
            all.send(q);
            if (at(l, q.getX(), q.getZ()).key == z.key) {
                Mountain.info(q, told);
            }
        }
    }

    static void clear(ServerLevel l) {
        Zones all = of(l);
        all.orders.clear();
        all.setDirty();
        all.bleach(l);
        l.players().forEach(all::send);
    }

    static void tick(ServerLevel l) {
        if (l.getGameTime() % 100 == 0) {
            Zones all = of(l);
            if (all.orders.values().removeIf(o -> o.over(l.getGameTime()))) {
                all.setDirty();
                all.bleach(l);
                l.players().forEach(all::send);
            }
        }
    }

    /** At the start of a world, and once it is closed. */
    static void open(ServerLevel l) {
        of(l).bleach(l);
    }

    static void stop() {
        white = Set.of();
        version++;
    }

    static boolean allowed(ServerPlayer p) {
        return Settings.server.sharedWeather || p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    // ---- Messages ------------------------------------------------------------------------
    void send(ServerPlayer p) {
        var b = Wire.sheet();
        b.writeVarInt(orders.size());
        orders.forEach((k, o) -> {
            b.writeLong(k);
            write(o.from, b);
            write(o.to, b);
            b.writeLong(o.since);
            b.writeLong(o.until);
            b.writeUtf(o.who);
        });
        Wire.send(p, PACKET, b);
    }

    static Runnable received(FriendlyByteBuf b) {
        Map<Long, Order> all = new HashMap<>();
        for (int n = b.readVarInt(); n > 0; n--) {
            all.put(b.readLong(), new Order(state(b), state(b), b.readLong(), b.readLong(), b.readUtf()));
        }
        return () -> {
            client.orders.clear();
            client.orders.putAll(all);
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.level != null && !mc.hasSingleplayerServer()) {
                client.bleach(mc.level);
            }
            version++;
        };
    }

    static void write(State s, FriendlyByteBuf b) {
        b.writeByte(s.sky().ordinal());
        for (double d : s.figures()) {
            b.writeFloat((float) d);
        }
    }

    /** A weather read from a message or a file, brought back within what a sky can do. */
    static State state(FriendlyByteBuf b) {
        int k = b.readUnsignedByte();
        double[] a = new double[State.FIGURES];
        for (int i = 0; i < a.length; i++) {
            a[i] = b.readFloat();
        }
        return State.of(k, a);
    }

    static void hear() {
        Wire.onServer(ORDER, (server, p, b) -> {
            State want = b.readBoolean() ? state(b) : null;
            int minutes = want == null ? 0 : Math.max(0, Math.min(600, b.readVarInt()));
            server.execute(() -> {
                if (!(p.getMainHandItem().getItem() instanceof Tablet) && !(p.getOffhandItem().getItem() instanceof Tablet)) {
                    return;
                }
                if (!allowed(p)) {
                    Mountain.info(p, T.of("Only operators change the weather here"));
                    return;
                }
                order(p, want, minutes);
            });
        });
    }

    // ---- On disk ---------------------------------------------------------------------------
    CompoundTag save(CompoundTag t) {
        ListTag all = new ListTag();
        orders.forEach((k, o) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Zone", k);
            c.put("From", tag(o.from));
            c.put("To", tag(o.to));
            c.putLong("Since", o.since);
            c.putLong("Until", o.until);
            c.putString("Who", o.who);
            all.add(c);
        });
        t.put("Orders", all);
        return t;
    }

    private static CompoundTag tag(State s) {
        CompoundTag c = new CompoundTag();
        c.putString("Sky", s.sky().name());
        double[] a = s.figures();
        int[] n = new int[a.length];
        for (int i = 0; i < n.length; i++) {
            n[i] = Float.floatToIntBits((float) a[i]);
        }
        c.putIntArray("Figures", n);
        return c;
    }

    private static State state(CompoundTag c) {
        int[] n = java.util.Arrays.copyOf(Tags.ints(c, "Figures"), State.FIGURES);
        double[] a = new double[n.length];
        for (int i = 0; i < n.length; i++) {
            a[i] = Float.intBitsToFloat(n[i]);
        }
        int k = 0;
        for (Sky s : Sky.values()) {
            if (s.name().equals(c.getStringOr("Sky", ""))) {
                k = s.ordinal();
            }
        }
        return State.of(k, a);
    }

    static Zones read(CompoundTag t) {
        Zones z = new Zones();
        for (Tag e : t.getListOrEmpty("Orders")) {
            CompoundTag c = (CompoundTag) e;
            z.orders.put(c.getLongOr("Zone", 0), new Order(state(c.getCompoundOrEmpty("From")), state(c.getCompoundOrEmpty("To")),
                c.getLongOr("Since", 0), c.getLongOr("Until", 0), c.getStringOr("Who", "")));
        }
        return z;
    }

    // ---- The tablet ------------------------------------------------------------------------
    /** Shows the sky of the zone and changes it. */
    static final class Tablet extends Item {
        Tablet() {
            super(Mountain.goods().stacksTo(1));
        }

        public InteractionResult use(Level l, Player p, InteractionHand hand) {
            if (l.isClientSide()) {
                screen.accept(p);
            }
            return InteractionResult.SUCCESS;
        }

        public void appendHoverText(ItemStack s, TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay shown, Consumer<Component> out, TooltipFlag f) {
            out.accept(T.of("Click: see and change the weather of the zone you are in").withStyle(ChatFormatting.GRAY));
        }
    }
}
