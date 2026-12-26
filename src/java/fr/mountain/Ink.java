package fr.mountain;

import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;

/** Texts on the screens. A colour written without its opacity is a full one. */
final class Ink {
    private Ink() {
    }

    private static int full(int c) {
        return (c >>> 24) == 0 ? c | 0xff000000 : c;
    }

    static void text(GuiGraphicsExtractor g, Font f, String s, int x, int y, int c, boolean shadow) {
        g.text(f, s, x, y, full(c), shadow);
    }

    static void text(GuiGraphicsExtractor g, Font f, Component s, int x, int y, int c, boolean shadow) {
        g.text(f, s, x, y, full(c), shadow);
    }

    static void text(GuiGraphicsExtractor g, Font f, String s, int x, int y, int c) {
        g.text(f, s, x, y, full(c), true);
    }

    static void text(GuiGraphicsExtractor g, Font f, Component s, int x, int y, int c) {
        g.text(f, s, x, y, full(c), true);
    }

    static void text(GuiGraphicsExtractor g, Font f, net.minecraft.util.FormattedCharSequence s, int x, int y, int c, boolean shadow) {
        g.text(f, s, x, y, full(c), shadow);
    }

    static void text(GuiGraphicsExtractor g, Font f, net.minecraft.util.FormattedCharSequence s, int x, int y, int c) {
        g.text(f, s, x, y, full(c), true);
    }

    static void centred(GuiGraphicsExtractor g, Font f, Component s, int x, int y, int c) {
        g.text(f, s, x - f.width(s) / 2, y, full(c), true);
    }

    static void centred(GuiGraphicsExtractor g, Font f, String s, int x, int y, int c) {
        g.text(f, s, x - f.width(s) / 2, y, full(c), true);
    }

    private static final java.util.Map<net.minecraft.resources.Identifier, net.minecraft.client.renderer.texture.TextureResources> PICTURES = new java.util.HashMap<>();

    /** Hands a picture to the screen under a name; the one it replaces is thrown away, and so is the copy in memory. */
    static void picture(net.minecraft.resources.Identifier id, com.mojang.blaze3d.platform.NativeImage image) {
        var fresh = net.minecraft.client.renderer.texture.TextureResources.from2dImage(id::toString, image);
        image.close();
        net.minecraft.client.Minecraft.getInstance().getTextureManager().registerProvider(id, new net.minecraft.client.renderer.texture.ExternalTextureProvider(fresh));
        var old = PICTURES.put(id, fresh);
        if (old != null) {
            old.close();
        }
    }
}
