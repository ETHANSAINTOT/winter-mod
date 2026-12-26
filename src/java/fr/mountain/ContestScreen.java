package fr.mountain;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The office of the competitions: the courses on the left, the best of the chosen one on the right. */
final class ContestScreen extends Screen {
    private static final int WIDTH = 330, HEIGHT = 210, ROW = 20, LEFT = 176;
    private static final String[] FAMILIES = {"ski", "board", "bike", "sled"}, LABELS = {"Skis", "Board", "Bike", "Sled"};
    static CompoundTag news = new CompoundTag();
    private int chosen, scroll, family, ticks;

    ContestScreen() {
        super(T.of("Competitions"));
        news = new CompoundTag();
        Wire.ask(Contest.ASK, Wire.sheet());
    }

    public boolean isPauseScreen() {
        return false;
    }

    private ListTag courses() {
        return news.getListOrEmpty("Courses");
    }

    private CompoundTag course() {
        return courses().getCompoundOrEmpty(chosen);
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    private int room() {
        return (HEIGHT - 26) / ROW;
    }

    private void send(String what) {
        var b = Wire.sheet();
        b.writeVarInt(chosen);
        b.writeUtf(what);
        b.writeUtf(FAMILIES[family]);
        Wire.ask(Contest.ORDER, b);
    }

    protected void init() {
        if (courses().isEmpty()) {
            return;
        }
        int x = left() + LEFT + 6, y = top() + 34;
        for (int k = 0; k < FAMILIES.length; k++) {
            int f = k;
            addRenderableWidget(Button.builder(T.of(LABELS[k]), b -> {
                family = f;
                rebuildWidgets();
            }).bounds(x + k * 37, y, 36, 14).build()).active = family != k;
        }
        int heat = course().getIntOr("Heat", 0);
        String text = heat == 0 ? "Open an event" : heat == 1 ? course().getBooleanOr("Host", false) ? "Start now" : "Riders are gathering" : "Race under way";
        addRenderableWidget(Button.builder(T.of(text), b -> send("START")).bounds(x, top() + HEIGHT - 40, 148, 16).build()).active = heat == 0 || heat == 1 && course().getBooleanOr("Host", false);
        addRenderableWidget(Button.builder(T.of("Watch the best run"), b -> {
            send("REPLAY");
            onClose();
        }).bounds(x, top() + HEIGHT - 22, 148, 16).build()).active = course().getCompoundOrEmpty("Tops").contains(FAMILIES[family]);
    }

    void told() {
        chosen = Math.clamp(chosen, 0, Math.max(0, courses().size() - 1));
        rebuildWidgets();
    }

    public void tick() {
        if (++ticks % 40 == 0) {
            Wire.ask(Contest.ASK, Wire.sheet());
        }
    }

    public boolean mouseScrolled(double x, double y, double h, double v) {
        scroll = Math.clamp(scroll - (int) Math.signum(v), 0, Math.max(0, courses().size() - room()));
        return true;
    }

    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e, boolean twice) {
        if (super.mouseClicked(e, twice)) {
            return true;
        }
        double x = e.x(), y = e.y();
        int row = (int) Math.floor((y - top() - 22) / ROW);
        if (x < left() + 4 || x > left() + LEFT || row < 0 || row >= room() || row + scroll >= courses().size()) {
            return false;
        }
        chosen = row + scroll;
        rebuildWidgets();
        return true;
    }

    private void text(GuiGraphicsExtractor g, Component c, int x, int y, int color, int room) {
        float k = Math.min(1, room / (float) Math.max(1, font.width(c)));
        g.pose().pushMatrix();
        g.pose().translate(x, (float) (y + (1 - k) * 4));
        g.pose().scale(k, k);
        Ink.text(g, font, c, 0, 0, color, false);
        g.pose().popMatrix();
    }

    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int mx = g.mouseX(), my = g.mouseY();
        int x = left(), y = top();
        g.fill(x - 3, y - 3, x + WIDTH + 3, y + HEIGHT + 3, 0xff5a3a22);
        g.fill(x, y, x + WIDTH, y + HEIGHT, 0xff14181f);
        g.fill(x, y, x + WIDTH, y + 17, 0xffa8261c);
        String resort = news.getStringOr("Resort", "");
        Ink.text(g, font, title.copy().append(resort.isEmpty() ? Component.empty() : Component.literal("  •  ").append(T.of(resort))), x + 8, y + 5, 0xffffff, false);
        var all = courses();
        if (all.isEmpty()) {
            Ink.centred(g, font, T.of(news.isEmpty() ? "Connecting…" : "No course around here"), x + WIDTH / 2, y + 90, 0xa0b0c0);
            return;
        }
        for (int k = scroll; k < all.size() && k - scroll < room(); k++) {
            CompoundTag c = all.getCompoundOrEmpty(k);
            int ry = y + 22 + (k - scroll) * ROW;
            g.fill(x + 4, ry, x + LEFT, ry + ROW - 2, k == chosen ? 0xff2a4a68 : 0xff1c2430);
            if (c.getIntOr("Heat", 0) > 0) {
                g.fill(x + 4, ry, x + 7, ry + ROW - 2, 0xffffc83c);
            }
            text(g, T.of(c.getStringOr("Event", "")), x + 10, ry + 1, 0xffffff, LEFT - 14);
            text(g, T.of(c.getStringOr("Name", "")), x + 10, ry + 10, 0x90a4b8, LEFT - 14);
        }
        CompoundTag c = course();
        int tx = x + LEFT + 6, ty = y + 54;
        text(g, T.of(c.getStringOr("Name", "")), tx, y + 22, 0xffd24a, 148);
        int[] from = Tags.ints(c, "From");
        var tops = c.getCompoundOrEmpty("Tops").getListOrEmpty(FAMILIES[family]);
        if (tops.isEmpty()) {
            text(g, T.of("Nobody yet: be the first"), tx, ty, 0xa0b0c0, 148);
        }
        for (int k = 0; k < tops.size(); k++) {
            text(g, Component.literal(tops.getStringOr(k, "")), tx, ty + k * 12, k == 0 ? 0xffffd24a : 0xffe8f0f8, 148);
        }
        if (from.length == 3) {
            text(g, T.of("Start: %s", from[0] + " " + from[2]).append("  ▲ " + Mountain.altitude(from[1])), tx, y + HEIGHT - 52, 0xa8c4d8, 148);
        }
    }

    static void open() {
        Glide.show(new ContestScreen());
    }
}
