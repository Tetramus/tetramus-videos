package pl.tetramus.bettergraphics.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import pl.tetramus.bettergraphics.core.Maths;

/** Colours and shapes shared by all Better Graphics screens. */
public final class Theme {
    public static final int PANEL = 0xF01A1328, SIDE = 0xF0130D1F, CARD = 0xFF2A2040, HOVER = 0xFF3A2D58, LINE = 0xFF44356A;
    public static final int TEXT = 0xFFF6F0FF, MUTED = 0xFFAFA2CC, PINK = 0xFFFF7FC0, VIOLET = 0xFF8F7BFF;

    private Theme() {}

    /** Rectangle with its corner pixels cut off. */
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + 1, color);
        g.fill(x, y + 1, x + w, y + h - 1, color);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
    }

    public static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + 1, color);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** Horizontal pink to violet gradient. */
    public static void accent(GuiGraphicsExtractor g, int x, int y, int w, int h) { gradient(g, x, y, w, h, PINK, VIOLET); }

    public static void gradient(GuiGraphicsExtractor g, int x, int y, int w, int h, int from, int to) {
        int strips = Math.max(1, Math.min(w, 48));
        for (int i = 0; i < strips; i++) {
            g.fill(x + w * i / strips, y, x + w * (i + 1) / strips, y + h, 0xFF000000 | Maths.mixColor(from, to, (i + 0.5) / strips));
        }
    }

    /** Title with the accent gradient running through its letters. */
    public static void title(GuiGraphicsExtractor g, Font font, String text, int x, int y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y).scale(scale);
        int total = Math.max(1, font.width(text)), at = 0;
        for (int i = 0; i < text.length(); i++) {
            String letter = text.substring(i, i + 1);
            g.text(font, letter, at, 0, 0xFF000000 | Maths.mixColor(PINK, VIOLET, (double) at / total));
            at += font.width(letter);
        }
        g.pose().popMatrix();
    }

    public static void scaled(GuiGraphicsExtractor g, Font font, Component text, int x, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y).scale(scale);
        g.text(font, text, 0, 0, color);
        g.pose().popMatrix();
    }

    /** Draws a label, shortened if it would leave its space. */
    public static void label(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int room, int color) {
        String s = text.getString();
        if (font.width(s) > room) s = font.plainSubstrByWidth(s, Math.max(0, room - font.width("..."))) + "...";
        g.text(font, s, x, y, color, false);
    }
}
