package pl.tetramus.bettergraphics.client.ui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Util;
import pl.tetramus.bettergraphics.core.Maths;

/** Row with a label and a sliding switch at its right end. */
public final class Switch extends AbstractButton {
    public static final int KNOB_WIDTH = 20;
    private final BooleanSupplier value;
    private final Runnable flip;
    private double shown;
    private long last = Util.getNanos();

    public Switch(int x, int y, int w, int h, Component text, BooleanSupplier value, Runnable flip) {
        super(x, y, w, h, text);
        this.value = value;
        this.flip = flip;
        shown = value.getAsBoolean() ? 1 : 0;
    }

    @Override
    public void onPress(InputWithModifiers input) { flip.run(); }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        long now = Util.getNanos();
        shown = Maths.lerp(shown, value.getAsBoolean() ? 1 : 0, Maths.approach(16, Math.min(0.1, (now - last) / 1e9)));
        last = now;
        var font = Minecraft.getInstance().font;
        if (!getMessage().getString().isEmpty()) {
            Theme.label(g, font, getMessage(), getX(), getY() + (height - 8) / 2, width - KNOB_WIDTH - 6, isHoveredOrFocused() ? 0xFFFFFFFF : Theme.TEXT);
        }
        int x = getX() + width - KNOB_WIDTH, y = getY() + (height - 10) / 2;
        Theme.box(g, x, y, KNOB_WIDTH, 10, 0xFF000000 | Maths.mixColor(0x3B3050, 0xB56BE8, shown));
        if (isHoveredOrFocused()) Theme.frame(g, x, y, KNOB_WIDTH, 10, 0xFFFFFFFF);
        Theme.box(g, x + 1 + (int) Math.round(shown * 10), y + 1, 8, 8, 0xFFFFFFFF);
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        return CommonComponents.optionStatus(getMessage(), value.getAsBoolean()).copy();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
