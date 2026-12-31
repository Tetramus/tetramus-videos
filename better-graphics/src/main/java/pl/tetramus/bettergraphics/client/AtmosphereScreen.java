package pl.tetramus.bettergraphics.client;

import java.awt.Color;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import pl.tetramus.bettergraphics.client.ui.ColorPicker;
import pl.tetramus.bettergraphics.client.ui.FlatButton;
import pl.tetramus.bettergraphics.client.ui.FlatSlider;
import pl.tetramus.bettergraphics.client.ui.Theme;
import pl.tetramus.bettergraphics.core.Atmosphere;

/** Live editor for the biome the player stands in. */
public final class AtmosphereScreen extends Screen {
    private static final String[] PARTS = {"fog", "sky", "clouds"};
    private static final int[] SWATCHES = {0xFFFFFF, 0xF3C6E8, 0xFF9AC8, 0xE8A878, 0xF0D9A8, 0x7FD8F0, 0x6FA8FF, 0x9C86FF, 0x6E8F62, 0x4A5570};
    private static final int WIDTH = 216, HEIGHT = 212, PICKER = 118, PICKER_HEIGHT = 70;
    private final float[][] hsb = new float[3][];
    private double start, end, stars;
    private String biome = "";
    private int part = 1, left, top;

    public AtmosphereScreen() { super(Component.translatable("bettergraphics.atmosphere")); }

    private static Component text(String key) { return Component.translatable("bettergraphics." + key); }

    private static String percent(double v) { return Math.round(v * 100) + "%"; }

    @Override
    protected void init() {
        // Keep editing the same biome when the window changes size or the player moves on.
        if (biome.isEmpty()) load();
        left = width > WIDTH + 150 ? 14 : (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        int x = left + 12, w = WIDTH - 24, tab = (w - 8) / 3;
        for (int i = 0; i < 3; i++) {
            int p = i;
            addRenderableWidget(new FlatButton(x + i * (tab + 4), top + 38, tab, 18, text(PARTS[i]), false, () -> part == p, () -> {
                part = p;
                rebuildWidgets();
            }));
        }
        addRenderableWidget(new ColorPicker(x, top + 63, PICKER, PICKER_HEIGHT, text(PARTS[part]), hsb[part], this::apply));
        int side = x + PICKER + 10;
        for (int i = 0; i < SWATCHES.length; i++) addRenderableWidget(new Swatch(side + i % 5 * 13, top + 107 + i / 5 * 13, SWATCHES[i]));
        int half = (w - 10) / 2, y = top + 140;
        addRenderableWidget(new FlatSlider(x, y, half, text("fogStart"), 0, 1, start, AtmosphereScreen::percent, v -> { start = v; apply(); }));
        addRenderableWidget(new FlatSlider(x + half + 10, y, half, text("fogEnd"), 0, 1, end, AtmosphereScreen::percent, v -> { end = v; apply(); }));
        addRenderableWidget(new FlatSlider(x, y + 22, w, text("stars"), 0, 1, stars, AtmosphereScreen::percent, v -> { stars = v; apply(); }));
        addRenderableWidget(new FlatButton(x, top + HEIGHT - 26, half, 20, text("reset"), false, this::reset));
        addRenderableWidget(new FlatButton(x + half + 10, top + HEIGHT - 26, half, 20, CommonComponents.GUI_DONE, true, this::onClose));
    }

    private void load() {
        biome = AtmosphereController.biomeAt(minecraft.level, minecraft.gameRenderer.mainCamera());
        Atmosphere a = Settings.get().biomes.getOrDefault(biome, new Atmosphere(0xC0D8FF, 0x78A7FF, 0xFFFFFF, 0.2, 1, 0.5, 0.8));
        int[] rgb = {a.fog(), a.sky(), a.clouds()};
        for (int i = 0; i < 3; i++) hsb[i] = toHsb(rgb[i]);
        start = a.fogStart();
        end = a.fogEnd();
        stars = a.stars();
    }

    private void reset() {
        Atmosphere preset = Settings.defaults().get(biome);
        if (preset == null) Settings.get().biomes.remove(biome);
        else Settings.get().biomes.put(biome, preset);
        load();
        rebuildWidgets();
    }

    private static float[] toHsb(int rgb) { return Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null); }

    private int rgb(int i) { return Color.HSBtoRGB(hsb[i][0], hsb[i][1], hsb[i][2]) & 0xFFFFFF; }

    private void apply() { Settings.get().biomes.put(biome, new Atmosphere(rgb(0), rgb(1), rgb(2), start, end, stars, 0.9)); }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Theme.box(g, left - 1, top - 1, WIDTH + 2, HEIGHT + 2, Theme.LINE);
        Theme.box(g, left, top, WIDTH, HEIGHT, Theme.PANEL);
        Theme.accent(g, left + 1, top, WIDTH - 2, 2);
        int x = left + 12;
        Theme.title(g, font, title.getString().toUpperCase(Locale.ROOT), x, top + 9, 1.25f);
        Theme.label(g, font, Component.translatable("biome." + biome.replace(':', '.')), x, top + 24, WIDTH - 24, Theme.MUTED);
        int side = x + PICKER + 10, w = left + WIDTH - 12 - side, c = rgb(part);
        Theme.box(g, side, top + 62, w, 18, 0xFF000000 | c);
        Theme.frame(g, side, top + 62, w, 18, Theme.LINE);
        g.text(font, String.format("#%06X", c), side, top + 84, Theme.TEXT, false);
        g.text(font, (c >> 16 & 255) + " " + (c >> 8 & 255) + " " + (c & 255), side, top + 95, Theme.MUTED, false);
    }

    @Override
    public void removed() { Settings.get().save(); }

    @Override
    public boolean isPauseScreen() { return false; }

    private final class Swatch extends FlatButton {
        private final int color;

        Swatch(int x, int y, int color) {
            super(x, y, 11, 11, Component.literal(String.format("#%06X", color)), false, () -> {
                System.arraycopy(toHsb(color), 0, hsb[part], 0, 3);
                apply();
            });
            this.color = color;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            Theme.box(g, getX(), getY(), width, height, isHoveredOrFocused() ? 0xFFFFFFFF : Theme.LINE);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF000000 | color);
        }
    }
}
