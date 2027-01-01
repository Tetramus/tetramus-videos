package pl.tetramus.bettergraphics.client.ui;

import java.awt.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import pl.tetramus.bettergraphics.core.Maths;

/** Saturation and brightness field with a hue bar next to it. */
public final class ColorPicker extends AbstractWidget {
    private static final int BAR = 10, GAP = 5;
    private final float[] hsb;
    private final Runnable changed;
    private boolean onBar;

    public ColorPicker(int x, int y, int w, int h, Component name, float[] hsb, Runnable changed) {
        super(x, y, w, h, name);
        this.hsb = hsb;
        this.changed = changed;
    }

    private int field() { return width - BAR - GAP; }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int x = getX(), y = getY(), w = field();
        for (int i = 0; i < w; i++) g.fillGradient(x + i, y, x + i + 1, y + height, Color.HSBtoRGB(hsb[0], (float) i / (w - 1), 1), 0xFF000000);
        int bar = getRight() - BAR;
        for (int i = 0; i < height; i++) g.fill(bar, y + i, bar + BAR, y + i + 1, Color.HSBtoRGB((float) i / height, 1, 1));
        Theme.frame(g, x - 1, y - 1, w + 2, height + 2, Theme.LINE);
        Theme.frame(g, bar - 1, y - 1, BAR + 2, height + 2, Theme.LINE);
        int px = x + Math.round(hsb[1] * (w - 1)), py = y + Math.round((1 - hsb[2]) * (height - 1));
        Theme.box(g, px - 3, py - 3, 7, 7, 0xFFFFFFFF);
        g.fill(px - 2, py - 2, px + 3, py + 3, Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]));
        int hy = y + Math.round(hsb[0] * (height - 1));
        Theme.frame(g, bar - 2, hy - 2, BAR + 4, 5, 0xFFFFFFFF);
        handleCursor(g);
    }

    private void pick(MouseButtonEvent event) {
        float v = (float) Maths.clamp01((event.y() - getY()) / (height - 1));
        if (onBar) {
            hsb[0] = Math.min(v, 0.999f);
        } else {
            hsb[1] = (float) Maths.clamp01((event.x() - getX()) / (field() - 1));
            hsb[2] = 1 - v;
        }
        changed.run();
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        onBar = event.x() >= getX() + field() + GAP / 2;
        pick(event);
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy) { pick(event); }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
