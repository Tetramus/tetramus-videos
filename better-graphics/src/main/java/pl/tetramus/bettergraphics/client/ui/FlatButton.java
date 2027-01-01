package pl.tetramus.bettergraphics.client.ui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** Flat button; the main one of a screen carries the accent gradient. */
public class FlatButton extends AbstractButton {
    private final Runnable action;
    private final boolean main;
    private final BooleanSupplier selected;

    public FlatButton(int x, int y, int w, int h, Component text, boolean main, Runnable action) {
        this(x, y, w, h, text, main, () -> false, action);
    }

    public FlatButton(int x, int y, int w, int h, Component text, boolean main, BooleanSupplier selected, Runnable action) {
        super(x, y, w, h, text);
        this.main = main;
        this.selected = selected;
        this.action = action;
    }

    protected boolean selected() { return selected.getAsBoolean(); }

    @Override
    public void onPress(InputWithModifiers input) { action.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        var font = Minecraft.getInstance().font;
        Theme.box(g, getX(), getY(), width, height, isHoveredOrFocused() ? Theme.HOVER : Theme.CARD);
        if (main) {
            Theme.accent(g, getX() + 1, getY(), width - 2, height);
            Theme.frame(g, getX(), getY(), width, height, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF6C5CC8);
        } else if (selected()) {
            Theme.accent(g, getX() + 2, getY() + height - 2, width - 4, 2);
        }
        int w = Math.min(font.width(getMessage()), width - 6);
        Theme.label(g, font, getMessage(), getX() + (width - w) / 2, getY() + (height - 8) / 2, width - 6,
                main || selected() || isHoveredOrFocused() ? 0xFFFFFFFF : Theme.TEXT);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
