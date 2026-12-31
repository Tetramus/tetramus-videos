package pl.tetramus.bettergraphics.core;

/** Outline and aura of an enchanted item. */
public record EnchantStyle(int primary, int secondary, double pulsesPerSecond, double width) {
    private double wave(double seconds) { return 0.5 - 0.5 * Math.cos(2 * Math.PI * pulsesPerSecond * seconds); }

    public int color(double seconds) { return Maths.mixColor(primary, secondary, wave(seconds)); }

    public double outlineWidth(double seconds) { return width * (0.85 + 0.15 * wave(seconds)); }
}
