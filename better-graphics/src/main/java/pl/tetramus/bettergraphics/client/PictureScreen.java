package pl.tetramus.bettergraphics.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import pl.tetramus.bettergraphics.core.PictureView;

public final class PictureScreen extends Screen {
    private int capture;
    private boolean hidHud;

    public PictureScreen() { super(Component.translatable("bettergraphics.picture")); }

    @Override
    protected void init() {
        if (!PictureMode.active()) {
            var p = minecraft.player;
            PictureMode.set(new PictureView(p.getX(), p.getY() + 1, p.getZ(),
                    minecraft.options.getEffectiveRenderDistance() * 16));
            if (!minecraft.gui.hud.isHidden()) {
                minecraft.gui.hud.toggle();
                hidHud = true;
            }
        }
        addRenderableWidget(Button.builder(Component.translatable("bettergraphics.capture"), b -> capture = 3)
                .bounds(width / 2 - 124, height - 28, 120, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 + 4, height - 28, 120, 20).build());
    }

    @Override
    public void removed() {
        PictureMode.set(null);
        if (hidHud) minecraft.gui.hud.toggle();
        hidHud = false;
    }

    /** Runs after each frame; waits until a frame without buttons has been drawn. */
    void afterFrame() {
        if (capture > 0 && --capture == 0) Screenshot.grab(Minecraft.getInstance(), false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        if (capture > 0) return;
        super.extractRenderState(graphics, mouseX, mouseY, a);
        Component hint = Component.translatable("bettergraphics.hint");
        graphics.text(font, hint, (width - font.width(hint)) / 2, height - 42, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (super.mouseDragged(event, dx, dy)) return true;
        PictureView v = PictureMode.view();
        if (v == null) return false;
        double blocks = 2 * v.size() / height;
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) v.rotate(dx * 0.4, dy * 0.4);
        else v.pan(-dx * blocks, dy * blocks / Math.sin(Math.toRadians(v.pitch())));
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (PictureMode.active()) PictureMode.view().zoom(scrollY);
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
