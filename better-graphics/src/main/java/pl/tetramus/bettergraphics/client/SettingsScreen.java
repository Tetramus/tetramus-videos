package pl.tetramus.bettergraphics.client;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pl.tetramus.bettergraphics.client.ui.FlatButton;
import pl.tetramus.bettergraphics.client.ui.FlatSlider;
import pl.tetramus.bettergraphics.client.ui.Switch;
import pl.tetramus.bettergraphics.client.ui.Theme;
import pl.tetramus.bettergraphics.core.EnchantStyle;

/** Features on the left, details of the chosen one on the right. The world stays visible as a live preview. */
public final class SettingsScreen extends Screen {
    private enum Page { ENCHANTS, ATMOSPHERE, CLOUDSCAPE, LIGHT, RAYS, CONTRAILS, BLASTS, CINEMATIC, SLEEP }

    private static final int SIDE = 138, PAD = 12;
    private static Page page = Page.ENCHANTS;
    private int left, top, panelWidth, panelHeight;

    public SettingsScreen() { super(Component.translatable("bettergraphics.settings")); }

    private static Component text(String key) { return Component.translatable("bettergraphics." + key); }

    private static String name(Page p) { return p.name().toLowerCase(Locale.ROOT); }

    @Override
    protected void init() {
        panelWidth = Math.min(width - 12, 372);
        panelHeight = Math.min(height - 8, 232);
        // Leave room for the held item where the window is wide enough.
        left = width - panelWidth > 150 ? 14 : (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        Settings s = Settings.get();
        // Leaves the button below the list free.
        int row = Math.min(24, (panelHeight - 34 - 30) / Page.values().length), y = top + 34;
        for (Page p : Page.values()) {
            addRenderableWidget(new NavButton(left + 6, y, SIDE - 12 - Switch.KNOB_WIDTH - 5, row - 2, p));
            addRenderableWidget(new Switch(left + SIDE - 6 - Switch.KNOB_WIDTH, y, Switch.KNOB_WIDTH, row - 2, Component.empty(), enabled(s, p), () -> flip(s, p)));
            y += row;
        }
        if (minecraft.level != null) {
            addRenderableWidget(new FlatButton(left + 6, top + panelHeight - 26, SIDE - 12, 20, text("picture"), false,
                    () -> minecraft.gui.setScreen(new PictureScreen())));
        }
        int x = left + SIDE + PAD, w = panelWidth - SIDE - 2 * PAD;
        details(s, x, top + 58, w);
        addRenderableWidget(new FlatButton(x + w - 76, top + panelHeight - 26, 76, 20, CommonComponents.GUI_DONE, true, this::onClose));
    }

    private static BooleanSupplier enabled(Settings s, Page p) {
        return switch (p) {
            case ENCHANTS -> () -> s.enchants;
            case ATMOSPHERE -> () -> s.atmosphere;
            case CLOUDSCAPE -> () -> s.clouds;
            case LIGHT -> () -> s.coloredLight;
            case RAYS -> () -> s.rays;
            case CONTRAILS -> () -> s.contrails;
            case BLASTS -> () -> s.blasts;
            case CINEMATIC -> () -> s.cinematic;
            case SLEEP -> () -> s.sleep;
        };
    }

    private static void flip(Settings s, Page p) {
        switch (p) {
            case ENCHANTS -> s.enchants = !s.enchants;
            case ATMOSPHERE -> s.atmosphere = !s.atmosphere;
            case CLOUDSCAPE -> s.clouds = !s.clouds;
            case LIGHT -> s.coloredLight = !s.coloredLight;
            case RAYS -> s.rays = !s.rays;
            case CONTRAILS -> s.contrails = !s.contrails;
            case BLASTS -> s.blasts = !s.blasts;
            case CINEMATIC -> s.cinematic = !s.cinematic;
            case SLEEP -> s.sleep = !s.sleep;
        }
    }

    private static String percent(double v) { return Math.round(v * 100) + "%"; }

    private static String seconds(double v) { return String.format(Locale.ROOT, "%.1f s", v); }

    private static String blocks(double v) { return String.valueOf(Math.round(v)); }

    private void details(Settings s, int x, int y, int w) {
        int half = (w - 10) / 2, right = x + half + 10;
        switch (page) {
            case ENCHANTS -> {
                EnchantStyle[] styles = EnchantStyle.values();
                int card = (w - 4 * (styles.length - 1)) / styles.length;
                for (int i = 0; i < styles.length; i++) addRenderableWidget(new StyleCard(x + i * (card + 4), y, card, styles[i]));
                addRenderableWidget(new FlatSlider(x, y + 52, half, text("width"), 0.2, 1, s.enchantWidth, v -> percent(v / 0.55), v -> s.enchantWidth = v));
                addRenderableWidget(new FlatSlider(right, y + 52, half, text("glow"), 0, 1.5, s.enchantGlow, SettingsScreen::percent, v -> s.enchantGlow = v));
                addRenderableWidget(new Switch(x, y + 80, half, 14, text("sparks"), () -> s.enchantSparks, () -> s.enchantSparks = !s.enchantSparks));
                addRenderableWidget(new Switch(right, y + 80, half, 14, text("slash"), () -> s.enchantSlash, () -> s.enchantSlash = !s.enchantSlash));
            }
            case ATMOSPHERE -> {
                if (minecraft.level != null) {
                    addRenderableWidget(new FlatButton(x, y + 6, w, 22, text("edit"), false, () -> minecraft.gui.setScreen(new AtmosphereScreen())));
                }
            }
            case CLOUDSCAPE -> {
                addRenderableWidget(new FlatSlider(x, y, w, text("cloudLayers"), 1, Clouds.MAX_LAYERS, s.cloudLayers, v -> String.valueOf(Math.round(v)),
                        v -> s.cloudLayers = (int) Math.round(v)));
                addRenderableWidget(new FlatSlider(x, y + 28, half, text("cloudThickness"), 4, 14, s.cloudThickness, SettingsScreen::blocks, v -> s.cloudThickness = v));
                addRenderableWidget(new FlatSlider(right, y + 28, half, text("cloudSpacing"), 12, 64, s.cloudSpacing, SettingsScreen::blocks, v -> s.cloudSpacing = v));
                addRenderableWidget(new Switch(x, y + 60, w, 14, text("cloudSoft"), () -> s.cloudSoft, () -> s.cloudSoft = !s.cloudSoft));
            }
            case LIGHT -> addRenderableWidget(new FlatSlider(x, y, w, text("strength"), 0.2, 1.5, s.lightStrength, SettingsScreen::percent, v -> s.lightStrength = v));
            case RAYS -> addRenderableWidget(new FlatSlider(x, y, w, text("strength"), 0.2, 2, s.rayStrength, SettingsScreen::percent, v -> s.rayStrength = v));
            case CONTRAILS -> {
                addRenderableWidget(new FlatSlider(x, y, half, text("length"), 0.4, 2, s.trailLength, SettingsScreen::percent, v -> s.trailLength = v));
                addRenderableWidget(new FlatSlider(right, y, half, text("width"), 0.4, 3, s.trailWidth, SettingsScreen::percent, v -> s.trailWidth = v));
                addRenderableWidget(new Switch(x, y + 32, half, 14, text("trail.elytra"), () -> s.trailElytra, () -> s.trailElytra = !s.trailElytra));
                addRenderableWidget(new Switch(right, y + 32, half, 14, text("trail.arrows"), () -> s.trailArrows, () -> s.trailArrows = !s.trailArrows));
                addRenderableWidget(new Switch(x, y + 54, half, 14, text("trail.xp"), () -> s.trailXp, () -> s.trailXp = !s.trailXp));
                addRenderableWidget(new Switch(right, y + 54, half, 14, text("trail.allays"), () -> s.trailAllays, () -> s.trailAllays = !s.trailAllays));
            }
            case BLASTS -> {
                addRenderableWidget(new FlatSlider(x, y, w, text("debris"), 0, 2, s.blastDebris, SettingsScreen::percent, v -> s.blastDebris = v));
                addRenderableWidget(new Switch(x, y + 32, w, 14, text("shake"), () -> s.blastShake, () -> s.blastShake = !s.blastShake));
            }
            case CINEMATIC -> {
                addRenderableWidget(new FlatSlider(x, y, w, text("glide"), 0.3, 2, s.glideSeconds, SettingsScreen::seconds, v -> s.glideSeconds = v));
                addRenderableWidget(new Switch(x, y + 32, w, 14, text("burst"), () -> s.burst, () -> s.burst = !s.burst));
                addRenderableWidget(new Switch(x, y + 54, w, 14, text("hands"), () -> s.hands, () -> s.hands = !s.hands));
                addRenderableWidget(new Switch(x, y + 76, w, 14, text("backpack"), () -> s.backpack, () -> s.backpack = !s.backpack));
                addRenderableWidget(new Switch(x, y + 98, w, 14, text("sounds"), () -> s.sounds, () -> s.sounds = !s.sounds));
            }
            case SLEEP -> addRenderableWidget(new FlatSlider(x, y, w, text("sleepSeconds"), 2, 12, s.sleepSeconds, SettingsScreen::seconds, v -> s.sleepSeconds = v));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        if (minecraft.level == null) super.extractBackground(g, mouseX, mouseY, a);
        Theme.box(g, left - 1, top - 1, panelWidth + 2, panelHeight + 2, Theme.LINE);
        Theme.box(g, left, top, panelWidth, panelHeight, Theme.PANEL);
        Theme.box(g, left, top, SIDE, panelHeight, Theme.SIDE);
        Theme.accent(g, left + 1, top, panelWidth - 2, 2);
        Theme.title(g, font, "BETTER GRAPHICS", left + 10, top + 14, 1.25f);
        int x = left + SIDE + PAD, w = panelWidth - SIDE - 2 * PAD;
        Theme.scaled(g, font, text(name(page)), x, top + 13, 1.5f, Theme.TEXT);
        g.textWithWordWrap(font, text(name(page) + ".about"), x, top + 32, w, Theme.MUTED, false);
    }

    @Override
    public void removed() { Settings.get().save(); }

    @Override
    public boolean isPauseScreen() { return false; }

    private final class NavButton extends FlatButton {
        private final Page target;

        NavButton(int x, int y, int w, int h, Page target) {
            super(x, y, w, h, text(name(target)), false, () -> page == target, () -> {
                page = target;
                rebuildWidgets();
            });
            this.target = target;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            if (selected() || isHoveredOrFocused()) Theme.box(g, getX(), getY(), width, height, selected() ? Theme.CARD : 0x60362A52);
            if (selected()) g.fillGradient(getX(), getY() + 3, getX() + 2, getY() + height - 3, Theme.PINK, Theme.VIOLET);
            boolean on = enabled(Settings.get(), target).getAsBoolean();
            Theme.label(g, font, getMessage(), getX() + 7, getY() + (height - 8) / 2, width - 8, on ? Theme.TEXT : 0xFF7D7198);
        }
    }

    private final class StyleCard extends FlatButton {
        private final EnchantStyle style;
        private final ItemStack icon = new ItemStack(Items.DIAMOND_SWORD);

        StyleCard(int x, int y, int w, EnchantStyle style) {
            super(x, y, w, 44, text("style." + name(style)), false, () -> Settings.get().enchantStyle == style, () -> Settings.get().enchantStyle = style);
            this.style = style;
        }

        private static String name(EnchantStyle style) { return style.name().toLowerCase(Locale.ROOT); }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            double time = Util.getNanos() / 1e9;
            Theme.box(g, getX(), getY(), width, height, isHoveredOrFocused() ? Theme.HOVER : Theme.CARD);
            // Soft disc of the style's flowing colours behind the sword.
            int cx = getX() + width / 2, cy = getY() + 16;
            for (int r = 13; r >= 5; r -= 2) {
                for (int row = -r; row <= r; row++) {
                    int color = 0x48000000 | style.color((row + 13) / 40.0, time);
                    int half = (int) Math.sqrt(r * r - row * row);
                    g.fill(cx - half, cy + row, cx + half, cy + row + 1, color);
                }
            }
            g.item(icon, cx - 8, cy - 8);
            if (selected()) Theme.frame(g, getX(), getY(), width, height, 0xFF000000 | style.color(0.5, time));
            int w = Math.min(width, font.width(getMessage()));
            Theme.label(g, font, getMessage(), cx - w / 2, getY() + 33, width, selected() ? 0xFFFFFFFF : Theme.MUTED);
        }
    }
}
