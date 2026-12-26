package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import fr.mountain.LiftService.Mode;

/** Controls of one lift: a page for its vehicles, a page for the way it is run. */
final class Panel extends Screen {
    /** Ticks without a new change after which the changes are sent. */
    private static final int PAUSE = 8;

    private final BlockPos id;
    /** What the server last said, and what the player is making of it. */
    private Ropeway shown, draft;
    private EditBox name;
    /** Text in the name box, kept from one layout to the next; null as long as nobody typed. */
    private String typed;
    private int page, ticks, asked = -1;

    Panel(Ropeway w) {
        super(T.of("Lift controls"));
        id = w.id;
        take(w);
    }

    private void take(Ropeway w) {
        shown = w;
        draft = Ropeway.load(w.save());
        typed = null;
    }

    public boolean isPauseScreen() {
        return false;
    }

    /** Something was set: it leaves for the server once the player pauses. */
    private void edited() {
        asked = ticks;
    }

    private void change(Runnable r) {
        r.run();
        draft.build();
        edited();
        rebuildWidgets();
    }

    private void send() {
        asked = -1;
        var t = draft.save();
        t.remove("Former");
        if (typed != null) {
            t.putString("Typed", typed);
        }
        var b = Wire.sheet();
        b.writeNbt(t);
        Wire.ask(LiftNetwork.SET, b);
    }

    // ---- Widgets -------------------------------------------------------------------------
    private static Component line(String label, Object value) {
        return T.of(label).append(": ").append(value instanceof Component c ? c : T.of(value.toString()));
    }

    private Button button(int x, int y, int w, Component text, Runnable r) {
        return addRenderableWidget(Button.builder(text, b -> change(r)).bounds(x, y, w, 20).build());
    }

    /** Next value of a list, the previous one with shift held. */
    private static int step(int at, int n) {
        return Math.floorMod(at + (net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? -1 : 1), n);
    }

    protected void init() {
        int x = width / 2 - 155, y = height / 2 - 96;
        name = new EditBox(font, x, y, 206, 20, T.of("Name"));
        name.setMaxLength(40);
        name.setValue(typed != null ? typed : T.of(draft.name).getString());
        name.setResponder(s -> {
            typed = s;
            edited();
        });
        addRenderableWidget(name);
        Mode m = draft.service.mode;
        var state = T.of(MODES[m.ordinal()]).withStyle(m == Mode.OPEN ? ChatFormatting.GREEN : m == Mode.SLOWED ? ChatFormatting.YELLOW : ChatFormatting.RED);
        button(x + 210, y, 100, state, () -> draft.service.mode = Mode.values()[step(m.ordinal(), MODES.length)]);
        y += 24;
        for (int k = 0; k < 2; k++) {
            int to = k;
            var tab = addRenderableWidget(Button.builder(T.of(k == 0 ? "Vehicles" : "Operation"), b -> {
                page = to;
                rebuildWidgets();
            }).bounds(x + k * 158, y, 152, 20).build());
            tab.active = page != k;
        }
        if (page == 0) {
            vehicles(x, y + 24);
        } else {
            operation(x, y + 24);
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 60, height / 2 + 92, 120, 20).build());
    }

    static final String[] MODES = {"Open", "Slowed down", "Closed", "Maintenance"};

    private void vehicles(int x, int y) {
        LiftKind kind = draft.kind;
        button(x, y, 152, T.of(kind.label), () -> {
            var all = LiftKind.values();
            draft.kind = all[step(kind.ordinal(), all.length)];
            draft.seats = draft.kind.usualSeats();
            draft.gap = draft.kind.usualGap();
            draft.speed = draft.kind.speed * 1.4;
            draft.cover = false;
        });
        button(x + 158, y, 20, Component.literal("−"), () -> draft.seats -= kind.step).active = draft.seats > kind.min;
        var seats = addRenderableWidget(Button.builder(T.of("%s places", draft.seats), b -> {
        }).bounds(x + 180, y, 108, 20).build());
        seats.active = false;
        button(x + 290, y, 20, Component.literal("+"), () -> draft.seats += kind.step).active = draft.seats < kind.max;
        y += 24;
        button(x, y, 152, line("Colour", Component.translatable("color.minecraft." + DyeColor.byId(draft.color))), () -> draft.color = step(draft.color, 16));
        String option = kind.family == LiftKind.Family.CHAIR ? "Bubble" : kind == LiftKind.CARPET ? "Gallery" : kind == LiftKind.FUNICULAR ? "Double track" : null;
        if (option != null) {
            button(x + 158, y, 152, line(option, draft.cover ? "Yes" : "No"), () -> draft.cover = !draft.cover);
        } else {
            button(x + 158, y, 152, line("Doors", Ropeway.DOORS[draft.doors]), () -> draft.doors = step(draft.doors, Ropeway.DOORS.length)).active = kind.closed();
        }
        y += 24;
        addRenderableWidget(new Slide(x, y, "Speed: %s m/s", kind.speed * .4, kind.limit, draft.speed, 20, v -> draft.speed = v));
        boolean pulsed = kind.motion == LiftKind.Motion.PULSED;
        var gap = pulsed ? new Slide(x + 158, y, "Cabins in a group: %s", 2, 8, 640 / draft.gap, 1, v -> draft.gap = 640 / Math.round(v))
                : new Slide(x + 158, y, "Spacing: %s m", draft.leastGap(), Math.max(draft.leastGap() + 1, 150), draft.gap, 1, v -> draft.gap = v);
        gap.active = kind.loop() || kind == LiftKind.CARPET;
        addRenderableWidget(gap);
    }

    private void operation(int x, int y) {
        LiftService s = draft.service;
        addRenderableWidget(new Slide(x, y, "Opens at %s h", 0, 24, s.opens, 1, v -> s.opens = (int) Math.round(v)));
        addRenderableWidget(new Slide(x + 158, y, "Closes at %s h", 0, 24, s.closes, 1, v -> s.closes = (int) Math.round(v)));
        y += 24;
        addRenderableWidget(new Slide(x, y, "Wind limit: %s km/h", 0, 150, s.wind, 1, v -> s.wind = (int) Math.round(v)));
        addRenderableWidget(new Slide(x + 158, y, "Seats offered: %s", 10, 100, s.flow, 1, v -> s.flow = (int) Math.round(v)));
        y += 24;
        button(x, y, 152, line("Backup engine", s.backup ? "Yes" : "No"), () -> s.backup = !s.backup);
        List<Integer> middle = new ArrayList<>();
        for (int k = 1; k < draft.heads.length - 1; k++) {
            if (draft.heads[k].station()) {
                middle.add(k);
            }
        }
        middle.add(0);
        var sections = button(x, y + 24, 152, line("In service", s.last == 0 ? "The whole line" : T.pack("Up to station %s", middle.indexOf(s.last) + 1)),
                () -> s.last = middle.get(step(Math.max(0, middle.indexOf(s.last)), middle.size())));
        sections.active = middle.size() > 1;
        // The common choices; anything finer is a matter of commands.
        int[] sets = {LiftService.ALL_PASSES, 1 << SkiPass.Kind.PEDESTRIAN.ordinal() ^ LiftService.ALL_PASSES, 1 << SkiPass.Kind.SEASON.ordinal() | 1 << SkiPass.Kind.MULTI.ordinal(), 1 << SkiPass.Kind.BEGINNER.ordinal() ^ LiftService.ALL_PASSES};
        String[] names = {"All", "Not pedestrians", "Season and multi", "Not beginners"};
        int set = 0;
        for (int k = 0; k < sets.length; k++) {
            set = sets[k] == s.passes ? k : set;
        }
        int now = set;
        button(x + 158, y + 24, 152, line("Passes", names[set]), () -> s.passes = sets[step(now, sets.length)]);
        button(x + 158, y, 152, line("Wind limit", s.wind == 0 ? "None" : "Usual"), () -> s.wind = s.wind == 0 ? draft.kind.wind : 0);
    }

    /** A slider that works with the mouse, the wheel of keys and nothing else: each value counts at once. */
    private final class Slide extends AbstractSliderButton {
        private final String label;
        private final double lo, hi, scale;
        private final DoubleConsumer set;

        Slide(int x, int y, String label, double lo, double hi, double at, double scale, DoubleConsumer set) {
            super(x, y, 152, 20, Component.empty(), Math.max(0, Math.min(1, (at - lo) / (hi - lo))));
            this.label = label;
            this.lo = lo;
            this.hi = hi;
            this.scale = scale;
            this.set = set;
            updateMessage();
        }

        protected void updateMessage() {
            setMessage(T.of(label, Math.round((lo + (hi - lo) * value) * scale)));
        }

        protected void applyValue() {
            set.accept(lo + (hi - lo) * value);
            draft.build();
            edited();
        }
    }

    // ---- Life ----------------------------------------------------------------------------
    public void tick() {
        ticks++;
        if (asked >= 0 && ticks - asked >= PAUSE) {
            send();
        }
        Ropeway now = LiftNetwork.find(minecraft.level, id);
        if (now == null) {
            // Another player has taken the lift down.
            onClose();
        } else if (now != shown && asked < 0) {
            take(now);
            boolean writing = name.isFocused();
            rebuildWidgets();
            if (writing) {
                setFocused(name);
            }
        }
    }

    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int mx = g.mouseX(), my = g.mouseY();
        Ink.centred(g, font, title, width / 2, height / 2 - 112, 0xffffff);
        int x = width / 2 - 150, y = height / 2 + (page == 0 ? 28 : 44);
        for (Component c : page == 0 ? facts() : facts().subList(2, facts().size() - 1)) {
            Ink.text(g, font, c, x, y, 0xd8e8f4);
            y += 12;
        }
    }

    private List<Component> facts() {
        List<Component> out = new ArrayList<>();
        int ride = (int) (draft.ride() / 20);
        out.add(T.of("Length %s m • drop %s m • %s supports", (int) draft.track.top, (int) draft.drop(), draft.heads.length));
        out.add(T.of("%s vehicles • ride %s min %s s • %s people an hour", draft.count, ride / 60, ride % 60, draft.hourly()));
        boolean good = shown.halt == LiftService.Halt.NONE;
        out.add(line("State", T.of(shown.halt.label).withStyle(good ? ChatFormatting.GREEN : ChatFormatting.RED)));
        if (!shown.service.ownerName.isEmpty()) {
            out.add(line("Owner", Component.literal(shown.service.ownerName)));
        }
        out.add(T.of(shown.former != null ? "New vehicles are leaving the garage" : "A redstone signal on a bullwheel stops the lift").withStyle(ChatFormatting.GRAY));
        return out;
    }

    public void onClose() {
        if (asked >= 0) {
            send();
        }
        super.onClose();
    }
}
