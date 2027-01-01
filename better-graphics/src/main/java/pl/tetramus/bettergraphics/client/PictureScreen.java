package pl.tetramus.bettergraphics.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import pl.tetramus.bettergraphics.client.ui.FlatButton;
import pl.tetramus.bettergraphics.client.ui.Theme;
import pl.tetramus.bettergraphics.core.PictureView;

public final class PictureScreen extends Screen {
    private int capture;
    private long flash = Long.MIN_VALUE / 2;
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
        addRenderableWidget(new FlatButton(width / 2 - 114, height - 32, 134, 20, Component.translatable("bettergraphics.capture"), true, () -> capture = 3));
        addRenderableWidget(new FlatButton(width / 2 + 26, height - 32, 88, 20, CommonComponents.GUI_DONE, false, this::onClose));
    }

    @Override
    public void removed() {
        PictureMode.set(null);
        if (hidHud) minecraft.gui.hud.toggle();
        hidHud = false;
    }

    /** Runs after each frame; waits until a frame without buttons has been drawn. */
    void afterFrame() {
        if (capture > 0 && --capture == 0) {
            Screenshot.grab(Minecraft.getInstance(), false);
            flash = Util.getNanos();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        if (capture > 0) return;
        viewfinder(graphics);
        Theme.box(graphics, width / 2 - 122, height - 58, 244, 52, Theme.LINE);
        Theme.box(graphics, width / 2 - 121, height - 57, 242, 50, Theme.PANEL);
        hints(graphics);
        super.extractRenderState(graphics, mouseX, mouseY, a);
        double since = (Util.getNanos() - flash) / 1e9;
        if (since < 0.45) graphics.fill(0, 0, width, height, (int) (220 * (1 - since / 0.45)) << 24 | 0xFFFFFF);
    }

    private void viewfinder(GuiGraphicsExtractor g) {
        int size = 18, m = 12, color = 0xD0FFFFFF;
        for (int side = 0; side < 4; side++) {
            boolean right = side % 2 == 1, bottom = side >= 2;
            int x = right ? width - m : m, y = bottom ? height - m : m;
            g.fill(right ? x - size : x, bottom ? y - 2 : y, right ? x : x + size, bottom ? y : y + 2, color);
            g.fill(right ? x - 2 : x, bottom ? y - size : y, right ? x : x + 2, bottom ? y : y + size, color);
        }
    }

    /** Mouse controls, each with its key on a small chip. */
    private void hints(GuiGraphicsExtractor g) {
        String[] keys = {"rotate", "move", "zoom"};
        int total = -10;
        for (String k : keys) total += chip(g, k, 0, false) + 10;
        int x = (width - total) / 2;
        for (String k : keys) x += chip(g, k, x, true) + 10;
    }

    private int chip(GuiGraphicsExtractor g, String name, int x, boolean draw) {
        Component key = Component.translatable("bettergraphics.key." + name), what = Component.translatable("bettergraphics.do." + name);
        int w = font.width(key) + 6, y = height - 51;
        if (draw) {
            Theme.box(g, x, y, w, 12, Theme.CARD);
            g.text(font, key, x + 3, y + 2, Theme.PINK, false);
            g.text(font, what, x + w + 4, y + 2, Theme.TEXT, false);
        }
        return w + 4 + font.width(what);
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
