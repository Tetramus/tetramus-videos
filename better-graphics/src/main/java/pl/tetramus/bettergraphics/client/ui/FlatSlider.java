package pl.tetramus.bettergraphics.client.ui;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import pl.tetramus.bettergraphics.core.Maths;

/** Slider with its name and value above a thin track. */
public final class FlatSlider extends AbstractSliderButton {
    public static final int HEIGHT = 20;
    private final Component name;
    private final double min, max;
    private final DoubleFunction<String> format;
    private final DoubleConsumer setter;

    public FlatSlider(int x, int y, int w, Component name, double min, double max, double value, DoubleFunction<String> format, DoubleConsumer setter) {
        super(x, y, w, HEIGHT, name, Maths.clamp01((value - min) / (max - min)));
        this.name = name;
        this.min = min;
        this.max = max;
        this.format = format;
        this.setter = setter;
        updateMessage();
    }

    private String shown() { return format.apply(Maths.lerp(min, max, value)); }

    @Override
    protected void updateMessage() { setMessage(name.copy().append(": " + shown())); }

    @Override
    protected void applyValue() { setter.accept(Maths.lerp(min, max, value)); }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        var font = Minecraft.getInstance().font;
        String number = shown();
        Theme.label(g, font, name, getX(), getY(), width - font.width(number) - 4, isHoveredOrFocused() ? 0xFFFFFFFF : Theme.TEXT);
        g.text(font, number, getRight() - font.width(number), getY(), Theme.MUTED, false);
        // The handle centre follows the vanilla mouse mapping: 4 pixels of margin on both sides.
        int knob = getX() + 4 + (int) Math.round(value * (width - 8)), y = getY() + 13;
        Theme.box(g, getX(), y, width, 4, Theme.CARD);
        if (knob > getX() + 2) Theme.accent(g, getX() + 1, y, knob - getX() - 1, 4);
        Theme.box(g, knob - 3, y - 2, 6, 8, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFE9DDFF);
        handleCursor(g);
    }
}
