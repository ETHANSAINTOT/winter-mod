package fr.mountain;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import fr.mountain.LiftKit.Choice;
import fr.mountain.LiftKit.Sort;

/** Choosing a lift: five pictures, then its size and its colour. Nothing else has to be known to build one. */
final class KitScreen extends Screen {
    private static final int CARD = 70, STEP = 74;
    private LiftKind kind;
    private int seats, color;
    private boolean cover;

    KitScreen(ItemStack kit) {
        super(T.of("Lift kit"));
        Choice c = Choice.of(kit);
        kind = c.kind();
        seats = c.seats();
        color = c.color();
        cover = c.cover();
    }

    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return width / 2 - (STEP * Sort.values().length - 4) / 2;
    }

    private int top() {
        return height / 2 - 104;
    }

    private void pick(LiftKind k) {
        kind = k;
        seats = k.usualSeats();
        cover = false;
        rebuildWidgets();
    }

    private Button button(int x, int y, int w, Component text, Runnable r) {
        return addRenderableWidget(Button.builder(text, b -> {
            r.run();
            rebuildWidgets();
        }).bounds(x, y, w, 20).build());
    }

    private static int step(int at, int n) {
        return Math.floorMod(at + (net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? -1 : 1), n);
    }

    protected void init() {
        int x = left(), y = top() + 20;
        for (Sort s : Sort.values()) {
            var b = button(x + s.ordinal() * STEP, y + 58, CARD, T.of(s.label), () -> pick(s.models[0]));
            b.active = Sort.of(kind) != s;
        }
        y += 86;
        Sort sort = Sort.of(kind);
        int half = (STEP * 5 - 8) / 2, right = x + half + 4;
        int at = List.of(sort.models).indexOf(kind);
        button(x, y, half, T.of("Model").append(": ").append(T.of(kind.label)), () -> pick(sort.models[step(at, sort.models.length)])).active = sort.models.length > 1;
        button(right, y, half, T.of("Colour").append(": ").append(Component.translatable("color.minecraft." + DyeColor.byId(color))), () -> color = step(color, 16));
        y += 24;
        button(x, y, 20, Component.literal("−"), () -> seats = kind.fit(seats - kind.step)).active = seats > kind.min;
        button(x + 22, y, half - 44, T.of(seats == 1 ? "%s place" : "%s places", seats), () -> {
        }).active = false;
        button(x + half - 20, y, 20, Component.literal("+"), () -> seats = kind.fit(seats + kind.step)).active = seats < kind.max;
        if (kind == LiftKind.CABLE_CAR) {
            button(right, y, half, T.of(cover ? "One large cabin" : "Two large cabins"), () -> cover = !cover);
        } else if (kind.family == LiftKind.Family.CHAIR || kind == LiftKind.CARPET) {
            button(right, y, half, T.of(kind == LiftKind.CARPET ? "Gallery" : "Bubble").append(": ").append(T.of(cover ? "Yes" : "No")), () -> cover = !cover);
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 60, top() + 196, 120, 20).build());
    }

    private Choice choice() {
        return new Choice(kind, seats, color, cover);
    }

    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int x = left(), y = top() + 20;
        Ink.centred(g, font, title, width / 2, top() + 4, 0xffffff);
        for (Sort s : Sort.values()) {
            int cx = x + s.ordinal() * STEP;
            boolean on = Sort.of(kind) == s;
            g.fill(cx, y, cx + CARD, y + 56, on ? 0xff3f7fb5 : 0xff24384a);
            g.fill(cx + 1, y + 1, cx + CARD - 1, y + 55, on ? 0xffbfe0f5 : 0xff8fb0c8);
            g.blit(Identifier.fromNamespaceAndPath("mountain", "textures/gui/kit_" + s.name().toLowerCase(java.util.Locale.ROOT) + ".png"),
                cx + 11, y + 4, cx + 59, y + 52, 0, 1, 0, 1);
        }
        y += 138;
        Choice c = choice();
        Sort s = Sort.of(kind);
        List<Component> lines = new ArrayList<>();
        lines.add(T.of("From %s to %s m long • up to %s m of climb for 100 m", c.shortest(), s.longest, (int) Math.round(s.steep * 100)));
        lines.add(T.of("Click the ground at the first station, then at the second one."));
        lines.add(T.of("Stations, pylons and cable are built by themselves."));
        for (Component l : lines) {
            Ink.centred(g, font, l, width / 2, y, 0xd8e8f4);
            y += 12;
        }
    }

    public void onClose() {
        CompoundTag t = new CompoundTag();
        choice().write(t);
        var b = Wire.sheet();
        b.writeNbt(t);
        Wire.ask(LiftKit.CHOOSE, b);
        super.onClose();
    }
}
