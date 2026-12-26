package fr.mountain;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The pages of the booklet: chapters on the left, text on the right. The texts are files, one for each language. */
final class GuideScreen extends Screen {
    private static final int W = 412, H = 228, SIDE = 132, PAPER = 0xfff4ead5, EDGE = 0xffe3d4b4, INK = 0xff33261a, SOFT = 0xff7a6650, BLUE = 0xff1f5c8c;
    private static final String[] LANGUAGES = {"fr_fr", "en_us"};

    record Chapter(ItemStack icon, String title, List<String> lines) {
    }

    /** A piece of a page, once it is known how wide the paper is; draw is told where its top is. */
    private record Piece(int height, Draw draw) {
        interface Draw {
            void at(GuiGraphicsExtractor g, int x, int y);
        }
    }

    record Recipe(ItemStack made, int count, List<List<ItemStack>> squares) {
    }

    private static int language = -1, chapter;
    private static double scroll;
    private static List<Recipe> recipes;
    private List<Chapter> chapters = List.of();
    private List<Piece> page = List.of();
    private int tall, ticks;
    private boolean dragging;
    private EditBox search;

    GuideScreen() {
        super(T.of("Mountain guide"));
    }

    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return width / 2 - W / 2;
    }

    private int top() {
        return height / 2 - H / 2;
    }

    private int room() {
        return W - SIDE - 36;
    }

    /** Height of the part of the page that is seen. */
    private int window() {
        return H - 56 - (recipes() ? 20 : 0);
    }

    private boolean recipes() {
        return chapter == chapters.size();
    }

    private String word(String fr, String en) {
        return language == 0 ? fr : en;
    }

    // ---- Reading ---------------------------------------------------------------------------
    static ItemStack stack(String id) {
        Identifier k = id.indexOf(':') < 0 ? Mountain.id(id) : Identifier.parse(id);
        return new ItemStack(BuiltInRegistries.ITEM.getValue(k));
    }

    static List<Chapter> read(String language) {
        List<Chapter> out = new ArrayList<>();
        try (var in = GuideScreen.class.getResourceAsStream("/assets/mountain/guide/" + language + ".txt")) {
            for (String s : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (s.startsWith("# ")) {
                    String[] a = s.substring(2).split("\\|", 2);
                    out.add(new Chapter(stack(a[0]), a[1], new ArrayList<>()));
                } else if (!s.isBlank()) {
                    out.getLast().lines.add(s);
                }
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out;
    }

    private static List<ItemStack> choice(JsonElement e) {
        List<ItemStack> out = new ArrayList<>();
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(k -> out.addAll(choice(k)));
        } else if (e.getAsString().startsWith("#")) {
            for (var h : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, Identifier.parse(e.getAsString().substring(1))))) {
                out.add(new ItemStack(h.value()));
            }
        } else {
            out.add(stack(e.getAsString()));
        }
        return out;
    }

    /** Every recipe of the mod, drawn from the very files the game crafts with. */
    static List<Recipe> all() {
        List<Recipe> out = new ArrayList<>();
        for (Item i : Mountain.items.values()) {
            String id = BuiltInRegistries.ITEM.getKey(i).getPath();
            try (var in = GuideScreen.class.getResourceAsStream("/data/mountain/recipe/" + id + ".json")) {
                if (in == null) {
                    continue;
                }
                JsonObject r = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                List<List<ItemStack>> squares = new ArrayList<>();
                for (int k = 0; k < 9; k++) {
                    squares.add(List.of());
                }
                if (r.has("pattern")) {
                    var rows = r.getAsJsonArray("pattern");
                    for (int y = 0; y < rows.size(); y++) {
                        String row = rows.get(y).getAsString();
                        for (int x = 0; x < row.length(); x++) {
                            if (row.charAt(x) != ' ') {
                                squares.set(y * 3 + x, choice(r.getAsJsonObject("key").get(String.valueOf(row.charAt(x)))));
                            }
                        }
                    }
                } else {
                    var parts = r.getAsJsonArray("ingredients");
                    for (int k = 0; k < parts.size(); k++) {
                        squares.set(k, choice(parts.get(k)));
                    }
                }
                JsonObject made = r.getAsJsonObject("result");
                out.add(new Recipe(new ItemStack(i), made.has("count") ? made.get("count").getAsInt() : 1, squares));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        out.sort(java.util.Comparator.comparing(q -> java.text.Normalizer.normalize(q.made.getHoverName().getString(), java.text.Normalizer.Form.NFD)));
        return out;
    }

    // ---- Laying out ------------------------------------------------------------------------
    protected void init() {
        if (language < 0) {
            language = minecraft.getLanguageManager().getSelected().startsWith("fr") ? 0 : 1;
        }
        chapters = read(LANGUAGES[language]);
        chapter = Math.min(chapter, chapters.size());
        int x = left() + SIDE + 12, y = top() + H - 25;
        addRenderableWidget(Button.builder(Component.literal(language == 0 ? "English" : "Français"), b -> {
            language = 1 - language;
            rebuildWidgets();
        }).bounds(left() + W - 70, top() + 7, 60, 16).build());
        addRenderableWidget(Button.builder(Component.literal("←"), b -> open(chapter - 1)).bounds(x, y, 30, 16).build()).active = chapter > 0;
        addRenderableWidget(Button.builder(Component.literal("→"), b -> open(chapter + 1)).bounds(left() + W - 40, y, 30, 16).build()).active = chapter < chapters.size();
        search = null;
        if (recipes()) {
            search = addRenderableWidget(new EditBox(font, x, top() + 26, room() + 8, 16, T.of("Look for a recipe")));
            search.setHint(Component.literal(word("Chercher une recette", "Look for a recipe")));
            search.setResponder(s -> {
                scroll = 0;
                compose();
            });
        }
        compose();
    }

    private void open(int k) {
        chapter = Math.max(0, Math.min(chapters.size(), k));
        scroll = 0;
        rebuildWidgets();
    }

    private void compose() {
        List<Piece> out = new ArrayList<>();
        if (recipes()) {
            if (recipes == null) {
                recipes = all();
            }
            String want = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT).strip();
            for (Recipe r : recipes) {
                if (r.made.getHoverName().getString().toLowerCase(Locale.ROOT).contains(want)) {
                    out.add(new Piece(74, (g, x, y) -> recipe(g, r, x, y)));
                }
            }
        } else {
            for (String s : chapters.get(chapter).lines) {
                out.add(piece(s));
            }
        }
        page = out;
        tall = out.stream().mapToInt(Piece::height).sum();
        scroll = Math.max(0, Math.min(scroll, tall - window()));
    }

    private List<FormattedCharSequence> split(Component c, int room) {
        return font.split(c, room);
    }

    private void lines(GuiGraphicsExtractor g, List<FormattedCharSequence> all, int x, int y, int color) {
        for (var s : all) {
            Ink.text(g, font, s, x, y, color, false);
            y += 10;
        }
    }

    private Piece piece(String s) {
        String body = s.length() > 2 ? s.substring(2).strip().replace('\\', '/') : s;
        if (s.startsWith("==")) {
            var all = split(Component.literal(body).withStyle(Style.EMPTY.withBold(true)), room());
            return new Piece(all.size() * 10 + 10, (g, x, y) -> {
                lines(g, all, x, y + 6, BLUE);
                g.fill(x, y + 6 + all.size() * 10, x + room(), y + 7 + all.size() * 10, EDGE);
            });
        }
        if (s.startsWith("- ")) {
            String[] a = body.split(" \\| ", 2);
            ItemStack icon = stack(a[0]);
            var all = split(Component.literal(a[1]), room() - 24);
            int h = Math.max(18, all.size() * 10) + 5;
            return new Piece(h, (g, x, y) -> {
                g.fill(x, y, x + 18, y + 18, EDGE);
                g.item(icon, x + 1, y + 1);
                lines(g, all, x + 24, y + (all.size() == 1 ? 5 : 0), INK);
            });
        }
        if (s.startsWith("/ ")) {
            // A term and what it means: side by side when the term is short, one under the other otherwise.
            String[] a = body.split(" \\| ", 2);
            Component term = Component.literal(a[0]).withStyle(Style.EMPTY.withBold(a[0].length() < 3));
            int w = font.width(term);
            boolean beside = w <= 96;
            int in = beside ? w < 14 ? 16 : 104 : 10;
            var all = split(Component.literal(a[1]), room() - in);
            return new Piece(all.size() * 10 + (beside ? 4 : 14), (g, x, y) -> {
                Ink.text(g, font, term, x, y, BLUE, false);
                lines(g, all, x + in, beside ? y : y + 10, INK);
            });
        }
        if (s.startsWith("! ")) {
            var all = split(Component.literal(body), room() - 14);
            return new Piece(all.size() * 10 + 14, (g, x, y) -> {
                g.fill(x, y + 2, x + room(), y + all.size() * 10 + 8, 0xffd9e9f2);
                g.fill(x, y + 2, x + 3, y + all.size() * 10 + 8, BLUE);
                lines(g, all, x + 9, y + 6, INK);
            });
        }
        var all = split(Component.literal(s), room());
        return new Piece(all.size() * 10 + 5, (g, x, y) -> lines(g, all, x, y, INK));
    }

    private void recipe(GuiGraphicsExtractor g, Recipe r, int x, int y) {
        Ink.text(g, font, r.made.getHoverName(), x, y, BLUE, false);
        for (int k = 0; k < 9; k++) {
            int cx = x + k % 3 * 18, cy = y + 11 + k / 3 * 18;
            g.fill(cx, cy, cx + 17, cy + 17, EDGE);
            var all = r.squares.get(k);
            if (!all.isEmpty()) {
                g.item(all.get(ticks / 20 % all.size()), cx, cy);
            }
        }
        Ink.text(g, font, "→", x + 62, y + 34, SOFT, false);
        g.fill(x + 78, y + 27, x + 100, y + 49, EDGE);
        g.item(r.made, x + 81, y + 30);
        Ink.text(g, font, "× " + r.count, x + 105, y + 34, INK, false);
        List<Component> names = new ArrayList<>();
        java.util.Map<String, Integer> count = new java.util.LinkedHashMap<>();
        for (var all : r.squares) {
            if (!all.isEmpty()) {
                count.merge(all.getFirst().getHoverName().getString(), 1, Integer::sum);
            }
        }
        count.forEach((n, c) -> names.add(Component.literal(c + " " + n)));
        int ty = y + 11;
        for (Component n : names) {
            Ink.text(g, font, font.plainSubstrByWidth(n.getString(), room() - 132), x + 132, ty, SOFT, false);
            ty += 10;
        }
    }

    // ---- Drawing ---------------------------------------------------------------------------
    public void tick() {
        ticks++;
    }

    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int x = left(), y = top();
        g.fill(x - 3, y - 3, x + W + 3, y + H + 3, 0xff1c3f5e);
        g.fill(x, y, x + W, y + H, PAPER);
        g.fill(x, y, x + SIDE, y + H, EDGE);
        g.fill(x + SIDE, y, x + SIDE + 1, y + H, 0xffcbb78f);
    }

    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int x = left(), y = top() + 5, step = step();
        for (int k = 0; k <= chapters.size(); k++) {
            boolean on = k == chapter;
            if (on) {
                g.fill(x, y, x + SIDE, y + step, PAPER);
                g.fill(x, y, x + 2, y + step, BLUE);
            }
            ItemStack icon = k < chapters.size() ? chapters.get(k).icon : new ItemStack(Items.CRAFTING_TABLE);
            g.pose().pushMatrix();
            g.pose().translate(x + 5, y + (step - 11) / 2f);
            g.pose().scale(.7f, .7f);
            g.item(icon, 0, 0);
            g.pose().popMatrix();
            String t = k < chapters.size() ? chapters.get(k).title : word("Recettes", "Recipes");
            Ink.text(g, font, font.width(t) <= SIDE - 24 ? t : font.plainSubstrByWidth(t, SIDE - 30) + "…", x + 20, y + (step - 8) / 2, on ? BLUE : INK, false);
            y += step;
        }
        x = left() + SIDE + 12;
        y = top() + 10;
        String title = recipes() ? word("Recettes", "Recipes") : chapters.get(chapter).title;
        Ink.text(g, font, Component.literal(title).withStyle(Style.EMPTY.withBold(true)), x, y, INK, false);
        int from = top() + H - 28 - window(), at = from - (int) scroll;
        g.enableScissor(x - 2, from, left() + W - 8, from + window());
        for (Piece p : page) {
            if (at + p.height > from && at < from + window()) {
                p.draw.at(g, x, at);
            }
            at += p.height;
        }
        g.disableScissor();
        if (tall > window()) {
            int bar = left() + W - 9, size = Math.max(14, window() * window() / tall), off = (int) ((window() - size) * scroll / (tall - window()));
            g.fill(bar, from, bar + 4, from + window(), EDGE);
            g.fill(bar, from + off, bar + 4, from + off + size, 0xffa58f66);
        }
        Ink.centred(g, font, Component.literal(chapter + 1 + " / " + (chapters.size() + 1)).withoutShadow(), x + (W - SIDE - 22) / 2, top() + H - 21, SOFT);
    }

    private int step() {
        return (H - 10) / (chapters.size() + 1);
    }

    // ---- Mouse -----------------------------------------------------------------------------
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Math.max(0, Math.min(Math.max(0, tall - window()), scroll - dy * 24));
        return true;
    }

    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e, boolean twice) {
        int k = (int) Math.floor((e.y() - top() - 5) / step());
        if (e.x() >= left() && e.x() < left() + SIDE && k >= 0 && k <= chapters.size()) {
            open(k);
            return true;
        }
        dragging = e.x() >= left() + W - 12 && e.x() < left() + W && tall > window() && e.y() > top() + 24 && e.y() < top() + H - 28;
        return dragging || super.mouseClicked(e, twice);
    }

    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent e) {
        dragging = false;
        return super.mouseReleased(e);
    }

    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent e, double dx, double dy) {
        if (dragging) {
            scroll = Math.max(0, Math.min(tall - window(), scroll + dy * tall / window()));
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }
}
