package fr.mountain;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;

/** The plan of the resort on the whole screen: drag, zoom, names of the runs and lifts, and where one stands. */
final class Poster extends Screen {
    private static final int SIZE = 1024;
    private static final Identifier TEXTURE = Mountain.id("plan");

    private record Label(double x, double z, Component text, int color, int rank) {
    }

    private final Resort d;
    private final List<Ropeway> ropes;
    private final double x0, z0, step;
    private volatile int[] image;
    private boolean ready;
    private List<Label> labels = List.of();
    private double zoom = 1, cx, cz;

    Poster(Resort d, List<Ropeway> ropes) {
        super(T.of(d.name));
        this.d = d;
        this.ropes = ropes;
        double span = 2 * (d.radius + 260);
        step = span / SIZE;
        x0 = d.cx - span / 2;
        z0 = d.cz - span / 2;
        cx = d.cx;
        cz = d.cz;
        CompletableFuture.runAsync(() -> {
            int[] i = Plan.paint(Terrain.seed, d, ropes, x0, z0, SIZE, step);
            labels = labels();
            image = i;
        });
    }

    static void open() {
        var p = Minecraft.getInstance().player;
        if (p == null || Terrain.seed == 0) {
            return;
        }
        Resort d = Plan.subject(Terrain.seed, p.getBlockX(), p.getBlockZ());
        if (d != null) {
            Glide.show(new Poster(d, Plan.built(p.level(), d)));
        }
    }

    private List<Label> labels() {
        List<Label> l = new ArrayList<>();
        for (int k = 0; k < d.villages.length; k++) {
            l.add(new Label(d.villages[k][0], d.villages[k][1], T.of(k == 0 ? d.name : "Village"), 0xffffc8e0, 0));
        }
        l.add(new Label(d.cx, d.cz, Component.literal("▲ " + Mountain.altitude(d.yp)), 0xffffffff, 0));
        for (var p : d.ready().paths) {
            if (p.type == Resort.Type.TRAIL && p.number >= 9 || p.type == Resort.Type.TOW) {
                continue;
            }
            int i = p.x.length * (2 + p.index % 3) / 6;
            int c = p.type == Resort.Type.RUN ? new int[] {0xff8af0a8, 0xff9ac0ff, 0xffff9a9a, 0xffd0d0d8}[Math.floorMod(p.color, 4)]
                : p.type.water() ? 0xff9af0ff : p.type == Resort.Type.TRAIL ? 0xffe8c090 : p.type == Resort.Type.BIKE ? 0xffffb070 : 0xffffd890;
            l.add(new Label(p.x[i], p.z[i], Component.literal(p.type == Resort.Type.RUN ? p.number + " " : "").append(T.of(p.name)), c,
                p.type == Resort.Type.TRAIL ? 3 : p.type == Resort.Type.RUN ? 2 : 1));
        }
        List<Ropeway> all = new ArrayList<>(ropes);
        for (var k : d.lifts) {
            Ropeway r = Ropeway.of(d, k);
            if (ropes.stream().noneMatch(o -> o.id.equals(r.id))) {
                all.add(r);
            }
        }
        for (var r : all) {
            var a = r.heads[0];
            var b = r.heads[r.heads.length - 1];
            l.add(new Label(a.x() * .45 + b.x() * .55, a.z() * .45 + b.z() * .55, T.of(r.name), 0xffffe890, 1));
        }
        l.sort(Comparator.comparingInt(Label::rank));
        return l;
    }

    public boolean isPauseScreen() {
        return false;
    }

    protected void init() {
        addRenderableWidget(Button.builder(T.of("Print on a map"), b -> print(1)).bounds(8, height - 26, 130, 20).build());
        addRenderableWidget(Button.builder(T.of("Poster of 9 maps"), b -> print(3)).bounds(142, height - 26, 130, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width - 88, height - 26, 80, 20).build());
    }

    private void print(int side) {
        var b = Wire.sheet();
        b.writeByte(side);
        Wire.ask(Plan.PRINT, b);
        onClose();
    }

    /** Screen pixels per block. */
    private double scale() {
        return zoom * (Math.min(width, height - 32) - 12) / (SIZE * step);
    }

    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent e, double dx, double dy) {
        if (super.mouseDragged(e, dx, dy)) {
            return true;
        }
        cx -= dx / scale();
        cz -= dy / scale();
        return true;
    }

    public boolean mouseScrolled(double x, double y, double h, double v) {
        double s = scale(), bx = cx + (x - width / 2.0) / s, bz = cz + (y - (height - 32) / 2.0) / s;
        zoom = Math.max(1, Math.min(8, zoom * Math.pow(1.2, v)));
        s = scale();
        cx = bx - (x - width / 2.0) / s;
        cz = bz - (y - (height - 32) / 2.0) / s;
        return true;
    }

    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        int mx = g.mouseX(), my = g.mouseY();
        if (image != null && !ready) {
            NativeImage n = new NativeImage(SIZE, SIZE, false);
            for (int j = 0; j < SIZE; j++) {
                for (int i = 0; i < SIZE; i++) {
                    int c = image[j * SIZE + i];
                    n.setPixel(i, j, c);
                }
            }
            Ink.picture(TEXTURE, n);
            ready = true;
        }
        int bottom = height - 32;
        double s = scale(), mid = bottom / 2.0;
        g.enableScissor(0, 0, width, bottom);
        if (!ready) {
            Ink.centred(g, font, T.of("Drawing the plan…"), width / 2, bottom / 2, 0xffffff);
        } else {
            int px = (int) Math.round(width / 2.0 + (x0 - cx) * s), py = (int) Math.round(mid + (z0 - cz) * s),
                w = (int) Math.round(SIZE * step * s);
            g.fill(px - 3, py - 3, px + w + 3, py + w + 3, 0xfff4ead0);
            g.blit(TEXTURE, px, py, px + w, py + w, 0, 1, 0, 1);
            // Names in order of importance, each only where there is room left.
            List<int[]> taken = new ArrayList<>();
            for (Label l : labels) {
                if (l.rank == 3 && zoom < 2) {
                    continue;
                }
                int tw = (int) (font.width(l.text) * .75) + 4, lx = (int) (width / 2.0 + (l.x - cx) * s) - tw / 2,
                    ly = (int) (mid + (l.z - cz) * s) - (l.rank == 0 ? 14 : 4);
                if (lx + tw < 0 || ly < 0 || lx > width || ly > bottom) {
                    continue;
                }
                boolean free = true;
                for (int[] o : taken) {
                    if (lx < o[0] + o[2] && o[0] < lx + tw && ly < o[1] + 9 && o[1] < ly + 9) {
                        free = false;
                        break;
                    }
                }
                if (!free) {
                    continue;
                }
                taken.add(new int[] {lx, ly, tw});
                g.fill(lx, ly, lx + tw, ly + 9, 0xb0101820);
                g.pose().pushMatrix();
                g.pose().translate((float) (lx + 2), (float) (ly + 1.5));
                g.pose().scale(.75f, .75f);
                Ink.text(g, font, l.text, 0, 0, l.color, false);
                g.pose().popMatrix();
            }
            var p = minecraft.player;
            int ux = (int) (width / 2.0 + (p.getX() - cx) * s), uy = (int) (mid + (p.getZ() - cz) * s);
            g.pose().pushMatrix();
            g.pose().translate(ux, uy);
            g.pose().rotate((float) Math.toRadians(p.getYRot() + 180));
            g.fill(-3, -1, 3, 3, 0xffffffff);
            g.fill(-2, -5, 2, 2, 0xffff2a2a);
            g.fill(-1, -7, 1, -4, 0xffff2a2a);
            g.pose().popMatrix();
        }
        g.disableScissor();
        // Legend.
        Object[][] key = {{Plan.INK[0], "Green run"}, {Plan.INK[1], "Blue run"}, {Plan.INK[2], "Red run"}, {Plan.INK[3], "Black run"},
            {Plan.COURSE, "Course"}, {Plan.WATER, "Canyon, river"}, {Plan.PATH, "Trail"}, {Plan.CABLE, "Lift"}, {Plan.TOWN, "Village"}};
        int kw = 0;
        for (Object[] k : key) {
            kw = Math.max(kw, font.width(T.of((String) k[1])));
        }
        g.fill(4, 4, kw + 26, 8 + key.length * 11, 0xc0101820);
        for (int i = 0; i < key.length; i++) {
            g.fill(9, 9 + i * 11, 18, 13 + i * 11, (int) key[i][0]);
            Ink.text(g, font, T.of((String) key[i][1]), 22, 7 + i * 11, 0xe8eef4, false);
        }
        Component head = T.of(d.name).append(" • ").append(T.of(d.kind.label));
        g.fill(width - font.width(head) - 14, 4, width - 4, 18, 0xc0101820);
        Ink.text(g, font, head, width - font.width(head) - 9, 7, 0xffffff, false);
    }

    public void removed() {
        if (ready) {
            minecraft.getTextureManager().release(TEXTURE);
        }
    }
}
