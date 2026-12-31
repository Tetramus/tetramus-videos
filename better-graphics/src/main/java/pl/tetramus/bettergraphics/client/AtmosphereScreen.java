package pl.tetramus.bettergraphics.client;

import java.awt.Color;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import pl.tetramus.bettergraphics.core.Atmosphere;

/** Live editor for the biome the player stands in. */
public final class AtmosphereScreen extends Screen {
    private static final String[] PARTS = {"fog", "sky", "clouds"}, CHANNELS = {"hue", "saturation", "brightness"};
    private final float[][] hsb = new float[3][];
    private double start, end, stars;
    private String biome = "";

    public AtmosphereScreen() { super(Component.translatable("bettergraphics.atmosphere")); }

    @Override
    protected void init() {
        biome = AtmosphereController.biomeAt(minecraft.level, minecraft.gameRenderer.mainCamera());
        Atmosphere a = Settings.get().biomes.getOrDefault(biome, new Atmosphere(0xC0D8FF, 0x78A7FF, 0xFFFFFF, 0.2, 1, 0.5, 0.8));
        int[] rgb = {a.fog(), a.sky(), a.clouds()};
        start = a.fogStart();
        end = a.fogEnd();
        stars = a.stars();
        int w = Math.min(110, (width - 20) / 3 - 4), left = width / 2 - (3 * w + 8) / 2, top = height - 116;
        for (int p = 0; p < 3; p++) {
            float[] c = hsb[p] = Color.RGBtoHSB(rgb[p] >> 16 & 255, rgb[p] >> 8 & 255, rgb[p] & 255, null);
            for (int ch = 0; ch < 3; ch++) {
                int channel = ch;
                Component name = Component.translatable("bettergraphics." + PARTS[p]).append(" - ")
                        .append(Component.translatable("bettergraphics." + CHANNELS[ch]));
                addRenderableWidget(new Slider(left + p * (w + 4), top + ch * 22, w, name, c[ch], v -> c[channel] = (float) v));
            }
        }
        addRenderableWidget(new Slider(left, top + 66, w, Component.translatable("bettergraphics.fogStart"), start, v -> start = v));
        addRenderableWidget(new Slider(left + w + 4, top + 66, w, Component.translatable("bettergraphics.fogEnd"), end, v -> end = v));
        addRenderableWidget(new Slider(left + 2 * (w + 4), top + 66, w, Component.translatable("bettergraphics.stars"), stars, v -> stars = v));
        addRenderableWidget(Button.builder(Component.translatable("bettergraphics.reset"), b -> {
            Atmosphere preset = Settings.defaults().get(biome);
            if (preset == null) Settings.get().biomes.remove(biome);
            else Settings.get().biomes.put(biome, preset);
            rebuildWidgets();
        }).bounds(width / 2 - 104, top + 90, 100, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 + 4, top + 90, 100, 20).build());
    }

    private void apply() {
        int[] rgb = new int[3];
        for (int i = 0; i < 3; i++) rgb[i] = Color.HSBtoRGB(hsb[i][0], hsb[i][1], hsb[i][2]) & 0xFFFFFF;
        Settings.get().biomes.put(biome, new Atmosphere(rgb[0], rgb[1], rgb[2], start, end, stars, 0.9));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, biome, (width - font.width(biome)) / 2, 12, 0xFFFFFFFF);
    }

    @Override
    public void removed() { Settings.get().save(); }

    @Override
    public boolean isPauseScreen() { return false; }

    private final class Slider extends AbstractSliderButton {
        private final Component name;
        private final DoubleConsumer setter;

        Slider(int x, int y, int w, Component name, double value, DoubleConsumer setter) {
            super(x, y, w, 20, Component.empty(), value);
            this.name = name;
            this.setter = setter;
            updateMessage();
        }

        @Override
        protected void updateMessage() { setMessage(name.copy().append(": " + Math.round(value * 100) + "%")); }

        @Override
        protected void applyValue() {
            setter.accept(value);
            apply();
        }
    }
}
