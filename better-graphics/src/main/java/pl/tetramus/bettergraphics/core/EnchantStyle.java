package pl.tetramus.bettergraphics.core;

import java.awt.Color;

/** Colours of an enchanted item: a gradient that flows along it. */
public enum EnchantStyle {
    CHERRY(0xFF5FB0, 0xFFE39A, false),
    SUN(0xFFE93B, 0xFFFFD8, false),
    FROST(0x7CC8FF, 0xFFFFFF, true),
    MAGIC(0xB45CFF, 0xFFD977, false),
    RAINBOW(0, 0, false);

    private final int primary, secondary;
    private final boolean flakes;

    EnchantStyle(int primary, int secondary, boolean flakes) {
        this.primary = primary;
        this.secondary = secondary;
        this.flakes = flakes;
    }

    public boolean flakes() { return flakes; }

    /** Colour at a place along the item; one unit of {@code along} is one full gradient. */
    public int color(double along, double seconds) {
        double phase = along - seconds * 0.35;
        if (this == RAINBOW) return Color.HSBtoRGB((float) (phase - Math.floor(phase)), 0.6f, 1) & 0xFFFFFF;
        return Maths.mixColor(primary, secondary, 0.5 - 0.5 * Math.cos(2 * Math.PI * phase));
    }
}
