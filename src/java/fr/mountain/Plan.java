package fr.mountain;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.*;

/** The plan of a resort as printed for its visitors: relief, runs in their colours, lifts, streams and villages. */
final class Plan {
    private Plan() {
    }

    static final Identifier PRINT = Mountain.id("print_map");
    static final int[] INK = {0xff1fa04a, 0xff2060d8, 0xffd8242c, 0xff16161a};
    static final int CABLE = 0xff303038, WATER = 0xff18b4d8, PATH = 0xff9a5a20, COURSE = 0xffe88a10, TOWN = 0xffb02868;

    /** The mountain a plan is about: the one underfoot, else the nearest resort. */
    static Resort subject(long seed, int x, int z) {
        Resort d = Lattice.at(seed, x, z);
        if (d != null) {
            return d;
        }
        var l = CourseFinder.around(seed, x, z);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Picture of size by size pixels whose top left corner is at x0, z0; north is up. */
    static int[] paint(long seed, Resort d, Collection<Ropeway> built, double x0, double z0, int size, double step) {
        int grid = Math.min(size, 320), n = grid + 1;
        double cell = size * step / grid;
        double[] h = new double[n * n];
        int[] tone = new int[n * n];
        IntStream.range(0, n).parallel().forEach(j -> {
            for (int i = 0; i < n; i++) {
                var c = Alps.sample(seed, (int) Math.floor(x0 + i * cell), (int) Math.floor(z0 + j * cell));
                h[j * n + i] = Math.max(c.ground(), c.water());
                tone[j * n + i] = c.water() > c.ground() ? c.water() - c.ground() > 12 ? 0x3f78b8 : 0x62a4d8
                    : c.ground() >= c.snow() ? 0xf4f8ff : c.biome() == Relief.Biome.BEACH ? 0xeadfae : 0x9cc47a;
            }
        });
        int[] out = new int[size * size];
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                double gx = px * (double) grid / size, gz = py * (double) grid / size;
                int i = (int) gx, j = (int) gz, k = j * n + i;
                double fx = gx - i, fz = gz - j;
                double sx = (h[k + 1] - h[k] + h[k + n + 1] - h[k + n]) / 2 / cell,
                    sz = (h[k + n] - h[k] + h[k + n + 1] - h[k + 1]) / 2 / cell;
                double y = (h[k] * (1 - fx) + h[k + 1] * fx) * (1 - fz) + (h[k + n] * (1 - fx) + h[k + n + 1] * fx) * fz;
                // Light from the north-west, bare rock where it is steep, a line every hundred metres.
                double light = 1 - Math.max(-.28, Math.min(.5, (sx * -.55 + sz * -.55) * -.55)), slope = Math.hypot(sx, sz);
                int c = tone[k], r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                boolean water = c == 0x3f78b8 || c == 0x62a4d8;
                if (!water) {
                    double rock = Math.max(0, Math.min(.75, (slope - .75) * .9));
                    r = (int) ((r * (1 - rock) + 138 * rock) * light);
                    g = (int) ((g * (1 - rock) + 132 * rock) * light);
                    b = (int) ((b * (1 - rock) + 134 * rock) * light);
                    double line = Math.abs(y / 100 - Math.rint(y / 100)) * 100 / Math.max(.05, slope * step);
                    if (line < .55) {
                        r -= 22;
                        g -= 20;
                        b -= 14;
                    }
                }
                out[py * size + px] = 0xff000000 | clip(r) << 16 | clip(g) << 8 | clip(b);
            }
        }
        Pen pen = new Pen(out, size, x0, z0, step);
        double w = Math.max(1, size / 420.0);
        for (int pass = 0; pass < 2; pass++) {
            for (var p : d.ready().paths) {
                if (p.type == Resort.Type.TOW) {
                    continue;
                }
                boolean run = p.type == Resort.Type.RUN;
                if (run != (pass == 1)) {
                    continue;
                }
                int ink = run ? INK[Math.floorMod(p.color, 4)]
                    : p.type == Resort.Type.TRAIL ? PATH : p.type == Resort.Type.BIKE ? 0xff9a5a2a
                        : p.type.water() ? WATER : p.type == Resort.Type.NORDIC_TRACK ? 0xff7a58c0 : COURSE;
                double t = run ? 1.5 * w : p.type == Resort.Type.TRAIL ? .45 * w : p.type == Resort.Type.BIKE ? .8 * w : p.type.water() ? 1.1 * w : 1.8 * w;
                for (int i = 1; i < p.x.length; i++) {
                    if (p.type != Resort.Type.TRAIL || i % 3 != 0) {
                        pen.line(p.x[i - 1], p.z[i - 1], p.x[i], p.z[i], t, ink);
                    }
                }
            }
        }
        List<Ropeway> lifts = new ArrayList<>(built);
        for (var l : d.lifts) {
            Ropeway r = Ropeway.of(d, l);
            if (built.stream().noneMatch(o -> o.id.equals(r.id))) {
                lifts.add(r);
            }
        }
        for (Ropeway r : lifts) {
            for (int i = 1; i < r.heads.length; i++) {
                pen.line(r.heads[i - 1].x(), r.heads[i - 1].z(), r.heads[i].x(), r.heads[i].z(), .9 * w, CABLE);
            }
            for (var e : r.heads) {
                pen.dot(e.x(), e.z(), 1.3 * w, CABLE);
            }
            int ink = switch (r.kind.family) {
                case CHAIR -> 0xffffd23c;
                case TOW -> 0xff7ae08a;
                case BELT -> 0xffc08aff;
                case RAIL -> 0xff5ab4ff;
                case CABIN -> r.kind == LiftKind.CABLE_CAR ? 0xffffffff : 0xffff5a3c;
            };
            for (var e : r.heads) {
                if (e.station()) {
                    pen.dot(e.x(), e.z(), 3.2 * w, CABLE);
                    pen.dot(e.x(), e.z(), 1.9 * w, ink);
                }
            }
        }
        for (var c : d.crags) {
            pen.dot(c.x(), c.z(), 1.6 * w, 0xff6a4a3a);
        }
        for (int[] v : d.villages) {
            pen.square(v[0], v[1], 4.2 * w, 0xffffffff);
            pen.square(v[0], v[1], 3 * w, TOWN);
        }
        pen.dot(d.cx, d.cz, 3 * w, 0xffffffff);
        pen.dot(d.cx, d.cz, 1.8 * w, 0xff202028);
        return out;
    }

    private static int clip(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private record Pen(int[] px, int size, double x0, double z0, double step) {
        void line(double ax, double az, double bx, double bz, double w, int ink) {
            double d = Math.hypot(bx - ax, bz - az) / step;
            int n = Math.max(1, (int) Math.ceil(d * 1.6));
            for (int i = 0; i <= n; i++) {
                dot(ax + (bx - ax) * i / n, az + (bz - az) * i / n, w, ink);
            }
        }

        void dot(double x, double z, double r, int ink) {
            double cx = (x - x0) / step, cz = (z - z0) / step;
            if (r <= .8) {
                int i = (int) cx, j = (int) cz;
                if (i >= 0 && j >= 0 && i < size && j < size) {
                    px[j * size + i] = ink;
                }
                return;
            }
            for (int j = (int) Math.floor(cz - r); j <= cz + r; j++) {
                for (int i = (int) Math.floor(cx - r); i <= cx + r; i++) {
                    if (i >= 0 && j >= 0 && i < size && j < size && Math.hypot(i + .5 - cx, j + .5 - cz) <= r) {
                        px[j * size + i] = ink;
                    }
                }
            }
        }

        void square(double x, double z, double r, int ink) {
            double cx = (x - x0) / step, cz = (z - z0) / step;
            for (int j = (int) Math.floor(cz - r); j < cz + r; j++) {
                for (int i = (int) Math.floor(cx - r); i < cx + r; i++) {
                    if (i >= 0 && j >= 0 && i < size && j < size) {
                        px[j * size + i] = ink;
                    }
                }
            }
        }
    }

    static List<Ropeway> built(Level l, Resort d) {
        List<Ropeway> out = new ArrayList<>();
        out.addAll(LiftNetwork.index(l).around(d.cx, d.cz, d.radius + 250));
        return out;
    }

    // ---- Printed on maps -------------------------------------------------------------------------
    private static final byte[] TABLE = new byte[1 << 15];

    private static synchronized byte ink(int rgb) {
        int key = (rgb >> 19 & 31) << 10 | (rgb >> 11 & 31) << 5 | rgb >> 3 & 31;
        if (TABLE[key] != 0) {
            return TABLE[key];
        }
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        double best = 1e9;
        byte id = 0;
        for (int i = 1; i < 62; i++) {
            for (var shade : MapColor.Brightness.values()) {
                MapColor c = MapColor.byId(i);
                if (c == MapColor.NONE) {
                    continue;
                }
                int v = c.calculateARGBColor(shade), dr = (v >> 16 & 255) - r, dg = (v >> 8 & 255) - g, db = (v & 255) - b;
                double e = dr * dr * .6 + dg * dg + db * db * .5;
                if (e < best) {
                    best = e;
                    id = c.getPackedId(shade);
                }
            }
        }
        return TABLE[key] = id;
    }

    /** A single map, or a poster of side by side maps, of the resort the player stands in. */
    static int give(ServerPlayer p, int side) {
        if (p.level().dimension() != Mountain.WORLD) {
            Mountain.info(p, "Only in the mountain world");
            return 0;
        }
        ServerLevel l = p.level();
        long seed = Terrain.seed;
        Resort d = subject(seed, p.getBlockX(), p.getBlockZ());
        if (d == null) {
            Mountain.info(p, "No resort around here");
            return 0;
        }
        int sheets = side * side;
        if (!p.isCreative()) {
            if (p.getInventory().countItem(Items.MAP) < sheets) {
                p.sendOverlayMessage(T.of("%s empty maps are needed", sheets));
                return 0;
            }
            p.getInventory().clearOrCountMatchingItems(s -> s.is(Items.MAP), false, sheets, p.inventoryMenu.getCraftSlots());
        }
        boolean giant = d.kind == Resort.Kind.TITAN;
        int scale = side > 1 && !giant ? 3 : 4;
        double half = Math.max(side * 64.0 * (1 << scale), side == 1 ? d.radius + 200 : 0), step = half / (side * 64), cx = d.cx, cz = d.cz;
        // A single sheet always shows the whole resort. Beyond the largest scale of the game it no longer follows the player.
        boolean follows = step == 1 << scale;
        double x0 = Math.floor(cx - half), z0 = Math.floor(cz - half);
        var ropes = built(l, d);
        Mountain.info(p, "Printing the plan…");
        CompletableFuture.supplyAsync(() -> paint(seed, d, ropes, x0, z0, side * 128, step))
            .thenAccept(image -> l.getServer().execute(() -> {
                for (int j = 0; j < side; j++) {
                    for (int i = 0; i < side; i++) {
                        byte[] ink = new byte[128 * 128];
                        for (int y = 0; y < 128; y++) {
                            for (int x = 0; x < 128; x++) {
                                ink[y * 128 + x] = ink(image[(j * 128 + y) * side * 128 + i * 128 + x]);
                            }
                        }
                        CompoundTag t = new CompoundTag();
                        t.putString("dimension", Mountain.WORLD.identifier().toString());
                        t.putInt("xCenter", (int) (x0 + (i * 128 + 64) * step));
                        t.putInt("zCenter", (int) (z0 + (j * 128 + 64) * step));
                        t.putByte("scale", (byte) scale);
                        t.putByteArray("colors", ink);
                        t.putBoolean("trackingPosition", follows);
                        t.putBoolean("unlimitedTracking", false);
                        t.putBoolean("locked", true);
                        var id = l.getFreeMapId();
                        MapItemSavedData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, t).result().ifPresent(m -> l.setMapData(id, m));
                        ItemStack s = new ItemStack(Items.FILLED_MAP);
                        s.set(net.minecraft.core.component.DataComponents.MAP_ID, id);
                        Component name = T.of("Plan of %s", d.name);
                        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, sheets > 1 ? name.copy().append(" " + (char) ('A' + j) + (i + 1)) : name);
                        if (!p.addItem(s)) {
                            p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
                        }
                    }
                }
                Mountain.info(p, sheets > 1 ? "Hang the sheets in item frames, A1 at the top left" : "The plan is in your bag");
                Logbook.grant(p, "plan");
            }));
        return sheets;
    }

    /** Opens the big plan; from there it can be printed. */
    static final class Leaflet extends Item {
        static Consumer<Player> open = p -> {
        };

        Leaflet() {
            super(Mountain.goods().stacksTo(1));
        }

        public void appendHoverText(ItemStack s, net.minecraft.world.item.Item.TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay shown, java.util.function.Consumer<Component> out, TooltipFlag f) {
            out.accept(T.of("Click: open the plan of the resort, and print it on maps").withStyle(net.minecraft.ChatFormatting.GRAY));
        }

        public InteractionResult use(Level l, Player p, InteractionHand hand) {
            if (l.dimension() != Mountain.WORLD) {
                if (p instanceof ServerPlayer s) {
                    Mountain.info(s, "Only in the mountain world");
                }
                return InteractionResult.PASS;
            }
            if (l.isClientSide()) {
                open.accept(p);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
