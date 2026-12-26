package fr.mountain;

import com.mojang.blaze3d.platform.NativeImage;
import fr.mountain.ControlRoom.Order;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The telephone of a skier, and the screens of a control room: the same resort, with or without the buttons that run it. */
final class ResortScreen extends Screen {
    enum Tab {
        MAP("Plan"), LIFTS("Lifts"), RUNS("Runs"), ROUTE("Route"), WEATHER("Weather"), CAMERAS("Webcams"), FRIENDS("Friends"), ME("Me");
        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private static final Identifier PLAN = Mountain.id("phone_plan"), CAMERA = Mountain.id("phone_camera");
    private static final int WIDTH = 330, HEIGHT = 208, PIXELS = 512, ROW = 22;
    private static final int[] INK = {0xff4ad07a, 0xff5a9aff, 0xffff5a5a, 0xffc8c8d0};
    /** What the server last told, kept from one opening to the next. */
    static CompoundTag resort = new CompoundTag();
    private static Tab tab = Tab.MAP;
    private static int level = 1;

    private final BlockPos desk;
    private int ticks, scroll, view;
    private String chosen = "";
    private double span, planX, planZ;
    private volatile int[] plan, picture;
    private boolean planReady, cameraReady, shooting;
    private Resort subject;

    ResortScreen(BlockPos desk) {
        super(T.of(desk == null ? "Mountain Phone" : "Control room"));
        this.desk = desk;
        if (desk != null) {
            tab = Tab.LIFTS;
        }
        ask();
    }

    static void open(BlockPos desk) {
        Glide.show(new ResortScreen(desk));
    }

    public boolean isPauseScreen() {
        return false;
    }

    private void ask() {
        Wire.ask(ControlRoom.ASK, Wire.sheet());
    }

    private void order(Order o, java.util.function.Consumer<CompoundTag> more) {
        CompoundTag t = new CompoundTag();
        t.putString("Order", o.name());
        if (desk != null) {
            t.putIntArray("Desk", new int[]{desk.getX(), desk.getY(), desk.getZ()});
        }
        more.accept(t);
        var b = Wire.sheet();
        b.writeNbt(t);
        Wire.ask(ControlRoom.ORDER, b);
    }

    // ---- Layout --------------------------------------------------------------------------
    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    protected void init() {
        int x = left() + 8, at = x, words = 0, n = Tab.values().length;
        for (Tab t : Tab.values()) {
            words += font.width(T.of(t.label));
        }
        int spare = WIDTH - 16 - words;
        for (Tab t : Tab.values()) {
            int from = at;
            at += font.width(T.of(t.label)) + spare / n;
            var b = addRenderableWidget(Button.builder(T.of(t.label), k -> {
                tab = t;
                scroll = 0;
                rebuildWidgets();
            }).bounds(from, top() + 20, at - from - 1, 16).build());
            b.active = tab != t;
        }
        int y = top() + HEIGHT - 24;
        switch (tab) {
            case LIFTS -> {
                if (desk != null) {
                    controls(x, y);
                }
            }
            case RUNS -> {
                if (desk != null && resort.getBooleanOr("Boss", false)) {
                    small(x, y, 150, "Open or close the run", () -> order(Order.RUN, t -> t.putInt("Run", chosen.isEmpty() ? -1 : Integer.parseInt(chosen)))).active = !chosen.isEmpty();
                }
            }
            case ROUTE -> {
                String[] names = {"Green", "Blue", "Red", "Black"};
                for (int k = 0; k < 4; k++) {
                    int to = k;
                    small(x + k * 62, y, 60, names[k], () -> {
                        level = to;
                        rebuildWidgets();
                    }).active = level != k;
                }
            }
            case CAMERAS -> {
                small(x, y, 60, "Previous", () -> turn(-1));
                small(x + 62, y, 60, "Next", () -> turn(1));
            }
            case FRIENDS -> small(x, y, 190, resort.getBooleanOr("Shared", false) ? "Hide my position" : "Share my position", () -> order(Order.SHARE, t -> {
            }));
            case MAP -> {
                small(x, y, 120, "Open the big plan", Poster::open);
                small(x + 124, y, 190, "Call the ski patrol", () -> {
                    order(Order.HELP, t -> {
                    });
                    onClose();
                });
            }
            default -> {
            }
        }
    }

    private Button small(int x, int y, int w, String text, Runnable r) {
        return addRenderableWidget(Button.builder(T.of(text), b -> r.run()).bounds(x, y, w, 16).build());
    }

    private void controls(int x, int y) {
        CompoundTag l = lift();
        boolean mine = l != null && l.getBooleanOr("Mine", false);
        Object[][] keys = {{"Open", Order.OPEN}, {"Slow", Order.SLOW}, {"Close", Order.CLOSE}, {"Stop!", Order.STOP}, {"Works", Order.MAINTENANCE}, {"Repair", Order.REPAIR}};
        for (int k = 0; k < keys.length; k++) {
            Order o = (Order) keys[k][1];
            small(x + k * 40, y, 39, (String) keys[k][0], () -> order(o, t -> t.putIntArray("Id", Tags.ints(lift(), "Id")))).active = mine && (o != Order.REPAIR || l.getBooleanOr("Repair", false));
        }
        small(x + 240, y, 73, "Settings", () -> {
            int[] i = Tags.ints(lift(), "Id");
            Ropeway w = LiftNetwork.find(minecraft.level, new BlockPos(i[0], i[1], i[2]));
            if (w != null) {
                Glide.show(new Panel(w));
            }
        }).active = mine;
        // On the line above: the whole resort at once, and who else may run this lift.
        small(x, y - 18, 78, "Open all", () -> order(Order.OPEN_ALL, t -> {
        }));
        small(x + 80, y - 18, 78, "Close all", () -> order(Order.CLOSE_ALL, t -> {
        }));
        var other = friend();
        var staff = small(x + 160, y - 18, 153, "Staff: add or remove", () -> order(Order.STAFF, t -> {
            t.putIntArray("Id", Tags.ints(lift(), "Id"));
            t.putString("Who", other);
        }));
        staff.active = mine && !other.isEmpty();
        staff.setTooltip(Tooltip.create(other.isEmpty() ? T.of("Nobody else is here") : Component.literal(other)));
    }

    /** The player nearest to the desk: the one to hire. */
    private String friend() {
        String best = "";
        double near = 1e9;
        var me = minecraft.player;
        for (var o : minecraft.level.players()) {
            if (o != me && o.distanceToSqr(me) < near) {
                near = o.distanceToSqr(me);
                best = o.getScoreboardName();
            }
        }
        return best;
    }

    private CompoundTag lift() {
        for (Tag t : resort.getListOrEmpty("Lifts")) {
            if (key((CompoundTag) t).equals(chosen)) {
                return (CompoundTag) t;
            }
        }
        return null;
    }

    private static String key(CompoundTag lift) {
        return java.util.Arrays.toString(Tags.ints(lift, "Id"));
    }

    void told() {
        rebuildWidgets();
    }

    public void tick() {
        if (++ticks % 40 == 0) {
            ask();
        }
    }

    // ---- Mouse ---------------------------------------------------------------------------
    private int rows() {
        return switch (tab) {
            case LIFTS -> resort.getListOrEmpty("Lifts").size();
            case RUNS -> resort.getListOrEmpty("Runs").size();
            default -> 0;
        };
    }

    private int room() {
        return (HEIGHT - 66 - (desk != null && tab == Tab.LIFTS ? 18 : 0)) / ROW;
    }

    public boolean mouseScrolled(double x, double y, double h, double v) {
        scroll = Math.clamp(scroll - (int) Math.signum(v), 0, Math.max(0, rows() - room()));
        return true;
    }

    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e, boolean twice) {
        if (super.mouseClicked(e, twice)) {
            return true;
        }
        double x = e.x(), y = e.y();
        int row = (int) (y - top() - 40) / ROW + scroll;
        if (x < left() + 8 || x > left() + WIDTH - 8 || y < top() + 40 || row - scroll >= room() || row >= rows()) {
            return false;
        }
        chosen = tab == Tab.LIFTS ? key(resort.getListOrEmpty("Lifts").getCompoundOrEmpty(row)) : String.valueOf(resort.getListOrEmpty("Runs").getCompoundOrEmpty(row).getIntOr("Index", 0));
        rebuildWidgets();
        return true;
    }

    // ---- Drawing -------------------------------------------------------------------------
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int mx = g.mouseX(), my = g.mouseY();
        int x = left(), y = top();
        g.fill(x - 5, y - 5, x + WIDTH + 5, y + HEIGHT + 5, 0xff16181e);
        g.fill(x - 3, y - 3, x + WIDTH + 3, y + HEIGHT + 3, desk == null ? 0xff2a2e38 : 0xff3a4048);
        g.fill(x, y, x + WIDTH, y + HEIGHT, 0xff10161e);
        g.fill(x, y, x + WIDTH, y + 17, 0xff1c4a78);
        String name = resort.getStringOr("Name", "");
        Ink.text(g, font, name.isEmpty() ? title : T.of(name), x + 8, y + 5, 0xffffff, false);
        Component clock = Component.literal(SkiPass.clock(resort.getLongOr("Day", 0)));
        Ink.text(g, font, clock, x + WIDTH - 8 - font.width(clock), y + 5, 0xc8e0f4, false);
        if (desk != null) {
            Component kw = T.of("%s kW", resort.getIntOr("Power", 0));
            Ink.text(g, font, kw, x + WIDTH - 52 - font.width(kw), y + 5, 0xffd24a, false);
        }
        if (resort.isEmpty()) {
            Ink.centred(g, font, T.of("Connecting…"), x + WIDTH / 2, y + 100, 0xa0b0c0);
            return;
        }
        g.enableScissor(x, y + 38, x + WIDTH, y + HEIGHT);
        switch (tab) {
            case MAP -> map(g, x + 8, y + 40);
            case LIFTS -> lifts(g, x + 8, y + 40);
            case RUNS -> runs(g, x + 8, y + 40);
            case ROUTE -> route(g, x + 8, y + 42);
            case WEATHER -> lines(g, x + 8, y + 42);
            case CAMERAS -> cameras(g, x + 8, y + 40);
            case FRIENDS -> friends(g, x + 8, y + 42);
            case ME -> me(g, x + 8, y + 42);
        }
        g.disableScissor();
    }

    private void text(GuiGraphicsExtractor g, Component c, int x, int y, int color, int room) {
        // A long name shrinks rather than running over its neighbour.
        float k = Math.min(1, room / (float) Math.max(1, font.width(c)));
        g.pose().pushMatrix();
        g.pose().translate(x, (float) (y + (1 - k) * 4));
        g.pose().scale(k, k);
        Ink.text(g, font, c, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private void bar(GuiGraphicsExtractor g, int row, int x, int y, boolean on) {
        g.fill(x, y, x + WIDTH - 16, y + ROW - 2, on ? 0xff2a4a68 : row % 2 == 0 ? 0xff18202a : 0xff1c2632);
    }

    private void lifts(GuiGraphicsExtractor g, int x, int y) {
        var all = resort.getListOrEmpty("Lifts");
        if (all.isEmpty()) {
            Ink.text(g, font, T.of("No lift around here"), x, y + 4, 0xa0b0c0, false);
        }
        for (int k = scroll; k < all.size() && k - scroll < room(); k++) {
            CompoundTag l = all.getCompoundOrEmpty(k);
            int light = new int[]{0xff4ad07a, 0xffffc83c, 0xffff4a3a}[Math.clamp(l.getIntOr("Light", 0), 0, 2)];
            bar(g, k, x, y, key(l).equals(chosen));
            g.fill(x, y, x + 3, y + ROW - 2, light);
            text(g, T.of(l.getStringOr("Name", "")), x + 7, y + 2, 0xffffff, 148);
            text(g, T.of(l.getStringOr("State", "")), x + 7, y + 11, light, 148);
            if (desk == null) {
                text(g, T.of("%s min wait", l.getIntOr("Wait", 0)), x + 160, y + 2, 0xd8e8f4, 70);
                text(g, T.of(l.getStringOr("Kind", "")), x + 160, y + 11, 0x90a4b8, 70);
                text(g, hours(l), x + 238, y + 2, 0xd8e8f4, 74);
                text(g, away(Tags.ints(l, "From")), x + 238, y + 11, 0x90a4b8, 74);
            } else {
                text(g, T.of("%s/%s people/h", l.getIntOr("Flow", 0), l.getIntOr("Offered", 0)), x + 160, y + 2, 0xd8e8f4, 74);
                text(g, T.of("Queue %s • aboard %s", l.getIntOr("Queue", 0), l.getIntOr("Aboard", 0)), x + 160, y + 11, 0x90a4b8, 74);
                boolean strong = l.getIntOr("Limit", 0) > 0 && l.getIntOr("Wind", 0) > l.getIntOr("Limit", 0) * .75;
                text(g, T.of("Wind %s km/h", l.getIntOr("Wind", 0)), x + 238, y + 2, strong ? 0xffff8a3a : 0xffd8e8f4, 74);
                text(g, T.of("%s kW • worn %s", l.getIntOr("Power", 0), l.getIntOr("Wear", 0) + " %"), x + 238, y + 11, l.getIntOr("Wear", 0) > 75 ? 0xffff8a3a : 0xff90a4b8, 74);
            }
            y += ROW;
        }
    }

    private static MutableComponent hours(CompoundTag l) {
        return l.getIntOr("Opens", 0) == 0 && l.getIntOr("Closes", 0) == 24 ? T.of("Day and night") : T.of("Closes at %s h", l.getIntOr("Closes", 0));
    }

    private Component away(int[] at) {
        var p = minecraft.player;
        double b = Math.atan2(-(at[0] - p.getX()), at[2] - p.getZ()) - Math.toRadians(p.getYRot());
        return Component.literal("↑↗→↘↓↙←↖".charAt(Math.floorMod((int) Math.round(b * 4 / Math.PI), 8)) + " " + Math.round(Math.hypot(at[0] - p.getX(), at[2] - p.getZ())) + " m");
    }

    private void runs(GuiGraphicsExtractor g, int x, int y) {
        var all = resort.getListOrEmpty("Runs");
        for (int k = scroll; k < all.size() && k - scroll < room(); k++) {
            CompoundTag r = all.getCompoundOrEmpty(k);
            boolean shut = r.getBooleanOr("Closed", false);
            int c = r.getIntOr("Color", 0);
            bar(g, k, x, y, String.valueOf(r.getIntOr("Index", 0)).equals(chosen));
            g.fill(x, y, x + 3, y + ROW - 2, c < 0 ? 0xffe8a03a : INK[c]);
            text(g, Component.literal(c < 0 ? "" : r.getIntOr("Number", 0) + "  ").append(T.of(r.getStringOr("Name", ""))), x + 7, y + 2, 0xffffff, 148);
            text(g, T.of(shut ? "Closed" : "Open"), x + 7, y + 11, shut ? 0xffff4a3a : 0xff4ad07a, 148);
            text(g, T.of("%s m • drop %s m", r.getIntOr("Length", 0), r.getIntOr("Drop", 0)), x + 160, y + 2, 0xd8e8f4, 90);
            if (r.contains("Snow")) {
                text(g, T.of(r.getStringOr("Snow", "")), x + 160, y + 11, 0xffe9a8, 90);
                text(g, T.of("Busy at %s", r.getIntOr("Crowd", 0) + " %"), x + 254, y + 11, 0x90a4b8, 58);
            }
            text(g, away(Tags.ints(r, "From")), x + 254, y + 2, 0xd8e8f4, 58);
            y += ROW;
        }
    }

    private void route(GuiGraphicsExtractor g, int x, int y) {
        var p = minecraft.player;
        var legs = Route.suggest(resort, p.getX(), p.getZ(), level);
        Ink.text(g, font, T.of("Where to ski next, up to this colour:"), x, y, 0xa8c4d8, false);
        y += 14;
        if (legs.isEmpty()) {
            Ink.text(g, font, T.of("No open run of this level can be reached from a lift"), x, y, 0xffb0a0, false);
        }
        for (Route.Leg l : legs) {
            bar(g, 0, x, y, false);
            text(g, T.of("Take %s", T.of(l.lift().getStringOr("Name", ""))).append(" ").append(away(Tags.ints(l.lift(), "From"))), x + 5, y + 2, 0xffffff, 300);
            int c = l.run().getIntOr("Color", 0);
            text(g, T.of("then run %s", l.run().getIntOr("Number", 0)).append("  ").append(T.of(l.run().getStringOr("Name", ""))).append(Component.literal("  •  ").append(T.of(l.run().getStringOr("Snow", ""))).withStyle(ChatFormatting.GRAY)), x + 5, y + 11, INK[c], 300);
            y += ROW + 4;
        }
    }

    private void lines(GuiGraphicsExtractor g, int x, int y) {
        for (Tag t : resort.getListOrEmpty("Weather")) {
            text(g, T.of(t.asString().orElse("")), x, y, 0xe8f0f8, WIDTH - 20);
            y += 13;
        }
    }

    private void friends(GuiGraphicsExtractor g, int x, int y) {
        var all = resort.getListOrEmpty("Friends");
        if (all.isEmpty()) {
            Ink.text(g, font, T.of("Nobody shares a position here"), x, y, 0xa0b0c0, false);
        }
        for (int k = 0; k < Math.min(all.size(), 7); k++) {
            CompoundTag f = all.getCompoundOrEmpty(k);
            bar(g, k, x, y, false);
            text(g, Component.literal(f.getStringOr("Name", "")), x + 5, y + 6, 0xffffff, 110);
            String on = f.getStringOr("On", "");
            text(g, on.startsWith("item.") ? Component.translatable(on) : T.of(on), x + 120, y + 6, 0xffe9a8, 110);
            int[] at = Tags.ints(f, "At");
            text(g, away(at).copy().append("  ▲ " + Mountain.altitude(at[1])), x + 235, y + 6, 0xa8c4d8, 78);
            y += ROW;
        }
    }

    private void me(GuiGraphicsExtractor g, int x, int y) {
        CompoundTag s = resort.getCompoundOrEmpty("Stats");
        Ink.text(g, font, T.of(Logbook.RANKS[Math.clamp(s.getIntOr("rank", 0), 0, 9)]).append("  •  " + s.getIntOr("points", 0) + " pts"), x, y, 0xffd24a, false);
        y += 15;
        for (int k = 0; k < Stats.NAMES.length; k++) {
            Ink.text(g, font, T.of(Stats.LABELS[k]), x, y, 0xa8c4d8, false);
            Component v = Component.literal("" + s.getIntOr(Stats.NAMES[k], 0));
            Ink.text(g, font, v, x + 200 - font.width(v), y, 0xffffff, false);
            y += 12;
        }
        var bag = minecraft.player.getInventory();
        for (int i = 0; i < bag.getContainerSize(); i++) {
            if (bag.getItem(i).is(Mountain.items.get("lift_pass"))) {
                int py = top() + 57;
                for (Component c : SkiPass.read(bag.getItem(i), SkiPass.today(minecraft.level), false)) {
                    text(g, c, x + 215, py, 0xffffff, 98);
                    py += 12;
                }
                break;
            }
        }
    }

    // ---- Pictures ------------------------------------------------------------------------
    private static void upload(Identifier id, int[] image, int w, int h) {
        NativeImage n = new NativeImage(w, h, false);
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int c = image[j * w + i];
                n.setPixel(i, j, c);
            }
        }
        Ink.picture(id, n);
    }

    private Resort subject() {
        if (subject == null && Terrain.seed != 0 && minecraft.level.dimension() == Mountain.WORLD) {
            subject = Plan.subject(Terrain.seed, minecraft.player.getBlockX(), minecraft.player.getBlockZ());
        }
        return subject;
    }

    private void map(GuiGraphicsExtractor g, int x, int y) {
        Resort d = subject();
        if (d == null) {
            Ink.text(g, font, T.of("No resort around here"), x, y + 4, 0xa0b0c0, false);
            return;
        }
        if (plan == null && span == 0) {
            span = 2 * (d.radius + 200);
            planX = d.cx - span / 2;
            planZ = d.cz - span / 2;
            var ropes = Plan.built(minecraft.level, d);
            CompletableFuture.runAsync(() -> plan = Plan.paint(Terrain.seed, d, ropes, planX, planZ, PIXELS, span / PIXELS));
        }
        if (plan != null && !planReady) {
            upload(PLAN, plan, PIXELS, PIXELS);
            planReady = true;
        }
        int size = HEIGHT - 68;
        if (!planReady) {
            Ink.text(g, font, T.of("Drawing the plan…"), x, y + 4, 0xa0b0c0, false);
            return;
        }
        g.blit(PLAN, x, y, x + size, y + size, 0, 1, 0, 1);
        for (Tag t : resort.getListOrEmpty("Lifts")) {
            CompoundTag l = (CompoundTag) t;
            if (l.getIntOr("Light", 0) == 2) {
                int[] a = Tags.ints(l, "From");
                spot(g, x, y, size, a[0], a[2], 0xffff2a2a, 2);
            }
        }
        for (Tag t : resort.getListOrEmpty("Friends")) {
            int[] a = Tags.ints((CompoundTag) t, "At");
            spot(g, x, y, size, a[0], a[2], 0xffffe23a, 2);
        }
        spot(g, x, y, size, minecraft.player.getX(), minecraft.player.getZ(), (ticks / 8 & 1) == 0 ? 0xffffffff : 0xffff3a8a, 2);
        // What matters right now, beside the plan.
        int tx = x + size + 8, open = 0, runs = 0;
        var lifts = resort.getListOrEmpty("Lifts");
        for (Tag t : lifts) {
            open += ((CompoundTag) t).getIntOr("Light", 0) < 2 ? 1 : 0;
        }
        var all = resort.getListOrEmpty("Runs");
        for (Tag t : all) {
            runs += ((CompoundTag) t).getBooleanOr("Closed", false) ? 0 : 1;
        }
        text(g, T.of("%s of %s lifts open", open, lifts.size()), tx, y + 2, 0xffffff, 160);
        text(g, T.of("%s of %s runs open", runs, all.size()), tx, y + 15, 0xffffff, 160);
        var sky = resort.getListOrEmpty("Weather");
        int ty = y + 34;
        for (int k = 0; k < Math.min(5, sky.size()); k++) {
            for (var part : font.split(T.of(sky.getStringOr(k, "")), 160)) {
                Ink.text(g, font, part, tx, ty, 0xa8c4d8, false);
                ty += 10;
            }
            ty += 2;
        }
    }

    private void spot(GuiGraphicsExtractor g, int x, int y, int size, double wx, double wz, int color, int r) {
        int px = x + (int) ((wx - planX) / span * size), py = y + (int) ((wz - planZ) / span * size);
        if (px >= x && py >= y && px < x + size && py < y + size) {
            g.fill(px - r - 1, py - r - 1, px + r + 1, py + r + 1, 0xff000000);
            g.fill(px - r, py - r, px + r, py + r, color);
        }
    }

    private void turn(int by) {
        view += by;
        picture = null;
        cameraReady = false;
    }

    private void cameras(GuiGraphicsExtractor g, int x, int y) {
        Resort d = subject();
        if (d == null || !d.isReady()) {
            Ink.text(g, font, T.of("No resort around here"), x, y + 4, 0xa0b0c0, false);
            return;
        }
        var all = Webcam.views(d);
        var v = all.get(Math.floorMod(view, all.size()));
        if (picture == null && !shooting) {
            shooting = true;
            double hour = Weather.hour(minecraft.level), fog = Weather.fog(minecraft.level, v.x(), v.y(), v.z());
            var ropes = Plan.built(minecraft.level, d);
            CompletableFuture.supplyAsync(() -> Webcam.shoot(Terrain.seed, d, ropes, v, hour, fog)).whenComplete((p, e) -> {
                picture = p;
                shooting = false;
            });
        }
        if (picture != null && !cameraReady) {
            upload(CAMERA, picture, Webcam.WIDTH, Webcam.HEIGHT);
            cameraReady = true;
        }
        int w = 270, h = w * Webcam.HEIGHT / Webcam.WIDTH;
        if (cameraReady) {
            g.blit(CAMERA, x, y, x + w, y + h, 0, 1, 0, 1);
        } else {
            Ink.text(g, font, T.of("Waiting for the picture…"), x, y + 4, 0xa0b0c0, false);
        }
        text(g, T.of(v.name()).append("  ▲ " + Mountain.altitude((int) v.y())), x + 130, y + h + 5, 0xffffff, 180);
    }

    public void removed() {
        for (Identifier id : new Identifier[]{PLAN, CAMERA}) {
            minecraft.getTextureManager().release(id);
        }
    }
}
