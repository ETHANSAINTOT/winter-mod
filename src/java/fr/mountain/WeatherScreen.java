package fr.mountain;

import fr.mountain.Weather.Sky;
import fr.mountain.Weather.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

/** The weather tablet: the sky of the zone and its forecast on the left, what to change on the right, or the zones around. */
final class WeatherScreen extends Screen {
    private static final int W = 408, H = 226, LEFT = 150, CELLS_X = 28, CELLS_Z = 19, CELL = 8, SCALE = 680;
    private static final String[] WINDS = {"East", "South-east", "South", "South-west", "West", "North-west", "North", "North-east"};
    private Sky sky;
    private double rain, thunder, wind, fog, warmth, sea, gusts, heading;
    private int lasts = 1;
    private boolean map;
    private int ticks;
    private final Sky[] seen = new Sky[CELLS_X * CELLS_Z];
    private final long[] zones = new long[CELLS_X * CELLS_Z];
    private final List<Zones.Zone> named = new ArrayList<>();

    WeatherScreen() {
        super(T.of("Weather tablet"));
    }

    public boolean isPauseScreen() {
        return false;
    }

    private Level level() {
        return minecraft.level;
    }

    private int left() {
        return width / 2 - W / 2;
    }

    private int top() {
        return height / 2 - H / 2;
    }

    private Zones.Zone zone() {
        return Zones.at(level(), minecraft.player.getX(), minecraft.player.getZ());
    }

    private void take(State s, boolean turns) {
        sky = s.sky();
        rain = s.rain();
        thunder = s.thunder();
        wind = s.wind();
        fog = s.fog();
        warmth = s.warmth();
        sea = s.sea();
        gusts = s.gusts();
        heading = turns ? Double.NaN : s.heading();
    }

    protected void init() {
        if (sky == null) {
            var o = Zones.client.orders.get(zone().key());
            if (o != null && !o.over(level().getGameTime())) {
                take(o.to(), Double.isNaN(o.to().heading()));
            } else {
                take(Weather.over(level(), zone()), true);
            }
        }
        int x = left() + LEFT + 14, y = top() + 12;
        addRenderableWidget(Button.builder(T.of(map ? "Settings" : "Zones around"), b -> {
            map = !map;
            survey();
            rebuildWidgets();
        }).bounds(left() + W - 98, y - 2, 86, 16).build());
        if (map) {
            return;
        }
        y += 20;
        for (Sky s : Sky.values()) {
            int k = s.ordinal();
            var b = Button.builder(T.of(s.label), any -> {
                take(s.usual(0), true);
                rebuildWidgets();
            }).bounds(x + k % 7 * 33, y + k / 7 * 28, 31, 26).tooltip(Tooltip.create(T.of(s.label))).build();
            addRenderableWidget(b);
        }
        y += 60;
        int w = 113, right = x + w + 4;
        slide(x, y, w, 0, 100, rain * 100, v -> rain = v / 100, v -> T.of("Rain and snow: %s %%", Math.round(v)));
        slide(right, y, w, 0, 100, thunder * 100, v -> thunder = v / 100, v -> T.of("Thunder: %s %%", Math.round(v)));
        slide(x, y + 18, w, 0, 150, wind, v -> wind = v, v -> T.of("Wind: %s km/h", Math.round(v)));
        // One notch for the wind of the day, then the eight directions it can come from.
        slide(right, y + 18, w, 0, 8, Double.isNaN(heading) ? 0 : 1 + Math.floorMod(Math.round(heading / (Math.PI / 4)) + 4, 8),
            v -> heading = Math.round(v) == 0 ? Double.NaN : (Math.round(v) - 1 + 4) % 8 * Math.PI / 4,
            v -> Math.round(v) == 0 ? T.of("From: wind of the day") : T.of("From: %s", T.of(WINDS[(int) Math.round(v) - 1])));
        slide(x, y + 36, w, 0, 100, gusts * 100, v -> gusts = v / 100, v -> T.of("Gusts: %s %%", Math.round(v)));
        slide(right, y + 36, w, -30, 30, warmth, v -> warmth = Math.round(v), v -> T.of("Temperature: %s °C", (v >= .5 ? "+" : "") + Math.round(v)));
        slide(x, y + 54, w, 0, 100, fog * 100, v -> fog = v / 100, v -> T.of("Fog: %s %%", Math.round(v)));
        slide(right, y + 54, w, 0, 100, sea * 100, v -> sea = v / 100, v -> T.of("Sea of clouds: %s %%", Math.round(v)));
        y += 76;
        int m = Zones.MINUTES[lasts];
        addRenderableWidget(Button.builder(m == 0 ? T.of("Lasts: until changed") : T.of("Lasts: %s min", m), b -> {
            lasts = (lasts + 1) % Zones.MINUTES.length;
            rebuildWidgets();
        }).bounds(x, y, w, 18).build());
        addRenderableWidget(Button.builder(T.of("Back to the forecast"), b -> {
            var o = Wire.sheet();
            o.writeBoolean(false);
            Wire.ask(Zones.ORDER, o);
            onClose();
        }).bounds(right, y, w, 18).build());
        addRenderableWidget(Button.builder(T.of("Change the weather here"), b -> {
            var o = Wire.sheet();
            o.writeBoolean(true);
            Zones.write(new State(sky, rain, thunder, wind, fog, warmth, sea, heading, gusts), o);
            o.writeVarInt(Zones.MINUTES[lasts]);
            Wire.ask(Zones.ORDER, o);
            onClose();
        }).bounds(x, y + 21, 2 * w + 4, 20).build());
    }

    private void slide(int x, int y, int w, double lo, double hi, double at, DoubleConsumer set, DoubleFunction<Component> say) {
        addRenderableWidget(new Slide(x, y, w, lo, hi, at, set, say));
    }

    private static final class Slide extends AbstractSliderButton {
        private final double lo, hi;
        private final DoubleConsumer set;
        private final DoubleFunction<Component> say;

        Slide(int x, int y, int w, double lo, double hi, double at, DoubleConsumer set, DoubleFunction<Component> say) {
            super(x, y, w, 16, Component.empty(), Alps.clamp((at - lo) / (hi - lo)));
            this.lo = lo;
            this.hi = hi;
            this.set = set;
            this.say = say;
            updateMessage();
        }

        protected void updateMessage() {
            setMessage(say.apply(lo + (hi - lo) * value));
        }

        protected void applyValue() {
            set.accept(lo + (hi - lo) * value);
        }
    }

    public void tick() {
        if (++ticks % 20 == 0 && map) {
            survey();
        }
    }

    /** The sky over the country around, one square at a time. */
    private void survey() {
        named.clear();
        int step = step();
        var known = new java.util.HashMap<Long, Sky>();
        for (int k = 0; k < seen.length; k++) {
            Zones.Zone q = Zones.at(level(), minecraft.player.getX() + (k % CELLS_X - CELLS_X / 2 + .5) * step, minecraft.player.getZ() + (k / CELLS_X - CELLS_Z / 2 + .5) * step);
            zones[k] = q.key();
            seen[k] = known.computeIfAbsent(q.key(), any -> {
                named.add(q);
                return Weather.over(level(), q).sky();
            });
        }
    }

    private int step() {
        return level().dimension() == Mountain.WORLD ? SCALE : SCALE / 4;
    }

    private static Identifier picture(Sky s) {
        return Mountain.id("textures/gui/sky_" + s.name().toLowerCase(Locale.ROOT) + ".png");
    }

    private static int tint(Sky s) {
        return switch (s) {
            case CLEAR -> 0xff4f9fd8;
            case FOEHN -> 0xffc98a4a;
            case CLOUDY -> 0xff7f93a3;
            case CLOUD_SEA -> 0xffa9bfd2;
            case FOG -> 0xff97a0a6;
            case SNOWFALL -> 0xffb9d3ea;
            case FLURRIES -> 0xff9cc0dc;
            case BLIZZARD -> 0xffe3eef8;
            case WHITEOUT -> 0xffcfd8de;
            case GALE -> 0xff5f8f8f;
            case THUNDER -> 0xff5b4a86;
            case FROST -> 0xff62c3dc;
            case RAIN -> 0xff3f6796;
            case SHOWERS -> 0xff5d86ad;
        };
    }

    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int x = left(), y = top();
        // The tablet: a dark frame with round corners, and its glass.
        g.fill(x + 3, y, x + W - 3, y + H, 0xff16181c);
        g.fill(x, y + 3, x + W, y + H - 3, 0xff16181c);
        g.fill(x + 1, y + 1, x + W - 1, y + H - 1, 0xff16181c);
        g.fill(x + 6, y + 6, x + W - 6, y + H - 6, 0xff1d3246);
        g.fill(x + 6, y + 6, x + 6 + LEFT, y + H - 6, 0xff2b5170);
    }

    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        now(g, left() + 12, top() + 11);
        int x = left() + LEFT + 14, y = top() + 12;
        if (map) {
            map(g, x, y + 20);
            return;
        }
        Ink.text(g, font, T.of("Change the weather"), x, y + 2, 0xffffff, false);
        for (Sky s : Sky.values()) {
            int k = s.ordinal(), bx = x + k % 7 * 33, by = y + 20 + k / 7 * 28;
            g.fill(bx + 1, by + 1, bx + 30, by + 25, tint(s));
            if (s == sky) {
                g.fill(bx, by, bx + 31, by + 2, 0xffffd24a);
                g.fill(bx, by + 24, bx + 31, by + 26, 0xffffd24a);
                g.fill(bx, by, bx + 2, by + 26, 0xffffd24a);
                g.fill(bx + 29, by, bx + 31, by + 26, 0xffffd24a);
            }
            g.blit(picture(s), bx + 4, by + 2, bx + 27, by + 25, 0, 1, 0, 1);
        }
    }

    /** The sky of the moment and what is to come. */
    private void now(GuiGraphicsExtractor g, int x, int y) {
        Level l = level();
        var p = minecraft.player.blockPosition();
        State s = Weather.at(l, p.getX(), p.getZ());
        Zones.Zone z = zone();
        cut(g, T.of(z.name()), x, y, 0xffffff);
        double h = Weather.hour(l);
        cut(g, Component.literal(String.format("%02d:%02d", (int) h, (int) (h * 60 % 60))), x, y + 11, 0xa8c4d8);
        g.blit(picture(s.sky()), x, y + 22, x + 40, y + 62, 0, 1, 0, 1);
        g.pose().pushMatrix();
        g.pose().translate(x + 48, y + 28);
        g.pose().scale(2, 2);
        Ink.text(g, font, Math.round(Weather.temperature(l, p)) + " °C", 0, 0, 0xffffff, false);
        g.pose().popMatrix();
        cut(g, T.of(Weather.label(l, s.sky(), p)), x + 48, y + 50, 0xffe9a8, 92);
        y += 67;
        String from = WINDS[Math.floorMod(Math.round(s.heading() / (Math.PI / 4)) + 4, 8)];
        cut(g, T.of("Wind %s km/h", Math.round(Weather.wind(l, p))).append(" • ").append(T.of(from)), x, y, 0xd8e8f4);
        cut(g, T.of("Visibility %s m", Weather.sight(Weather.fog(l, p.getX(), p.getY(), p.getZ()))), x, y + 10, 0xd8e8f4);
        y += 24;
        var o = Zones.client.orders.get(z.key());
        if (o != null && !o.over(l.getGameTime())) {
            Component who = T.of(T.raw(o.who()));
            var lines = font.split(o.who().isEmpty() ? T.of("The weather is going back to its forecast") : o.until() == 0 ? T.of("Weather ordered by %s", who)
                : T.of("Weather ordered by %s for %s min more", who, Math.max(1, (o.until() - l.getGameTime()) / 1200)), 138);
            for (var line : lines) {
                Ink.text(g, font, line, x, y, 0xffd24a, false);
                y += 10;
            }
        } else if (Weather.ours(l) && Weather.forced == null) {
            cut(g, T.of("Forecast"), x, y, 0xa8c4d8);
            y += 12;
            long q = Weather.quarter(l);
            for (int k = 1; k <= 7; k++) {
                int part = (int) Math.floorMod(q + k, 4L);
                Sky next = Weather.spell(Terrain.seed, z.key(), q + k);
                cut(g, Component.literal(String.format("%02dh", (part * 6 + 6) % 24)), x, y + 1, part == 0 ? 0xffffff : 0xa8c4d8);
                g.blit(picture(next), x + 22, y - 1, x + 33, y + 10, 0, 1, 0, 1);
                cut(g, T.of(Weather.label(l, next, p)), x + 38, y + 1, 0xd8e8f4, 101);
                y += 13;
            }
        } else {
            for (var line : font.split(T.of(Weather.ours(l) ? "Weather ordered by an operator" : "Here the weather is the game's own, until somebody changes it."), 138)) {
                Ink.text(g, font, line, x, y, 0xa8c4d8, false);
                y += 10;
            }
        }
    }

    private void cut(GuiGraphicsExtractor g, Component c, int x, int y, int color) {
        cut(g, c, x, y, color, 138);
    }

    private void cut(GuiGraphicsExtractor g, Component c, int x, int y, int color, int room) {
        String s = c.getString();
        Ink.text(g, font, font.width(s) <= room ? s : font.plainSubstrByWidth(s, room - 6) + "…", x, y, color, false);
    }

    private void map(GuiGraphicsExtractor g, int x, int y) {
        for (int k = 0; k < seen.length; k++) {
            if (seen[k] == null) {
                return;
            }
            int cx = x + k % CELLS_X * CELL, cy = y + k / CELLS_X * CELL;
            g.fill(cx, cy, cx + CELL, cy + CELL, tint(seen[k]));
            if (k % CELLS_X > 0 && zones[k - 1] != zones[k]) {
                g.fill(cx, cy, cx + 1, cy + CELL, 0xff1d3246);
            }
            if (k >= CELLS_X && zones[k - CELLS_X] != zones[k]) {
                g.fill(cx, cy, cx + CELL, cy + 1, 0xff1d3246);
            }
        }
        int step = step(), wide = CELLS_X * CELL, high = CELLS_Z * CELL;
        for (Zones.Zone q : named) {
            int cx = x + wide / 2 + (int) ((q.x() - minecraft.player.getX()) / step * CELL), cy = y + high / 2 + (int) ((q.z() - minecraft.player.getZ()) / step * CELL);
            if (cx < x + 14 || cx > x + wide - 14 || cy < y + 14 || cy > y + high - 18) {
                continue;
            }
            Sky s = Weather.over(level(), q).sky();
            g.blit(picture(s), cx - 11, cy - 14, cx + 11, cy + 8, 0, 1, 0, 1);
            String name = T.of(q.name()).getString();
            if (level().dimension() != Mountain.WORLD || Lattice.at(Terrain.seed, q.x(), q.z()) == null) {
                continue;
            }
            name = font.width(name) <= 74 ? name : font.plainSubstrByWidth(name, 68) + "…";
            Ink.text(g, font, name, Math.max(x + 2, Math.min(x + wide - 2 - font.width(name), cx - font.width(name) / 2)), cy + 9, 0xffffff, true);
        }
        int cx = x + wide / 2, cy = y + high / 2;
        g.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0xff000000);
        g.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xffff4a3a);
        Ink.text(g, font, T.of("North is up • red dot: you"), x, y + high + 6, 0xa8c4d8, false);
    }
}
