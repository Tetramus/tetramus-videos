package pl.tetramus.bettergraphics.core;

/** Shared easing and colour helpers. Colours are packed 0xRRGGBB. */
public final class Maths {
    private Maths() {}

    public static double clamp01(double v) { return v < 0 ? 0 : Math.min(v, 1); }

    public static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    public static double smoothstep(double t) { t = clamp01(t); return t * t * (3 - 2 * t); }

    /** Frame-rate independent approach factor; rate is per second. */
    public static double approach(double rate, double seconds) { return 1 - Math.exp(-rate * seconds); }

    /** Interpolates degrees along the shorter arc. */
    public static double lerpAngle(double a, double b, double t) {
        double d = ((b - a) % 360 + 540) % 360 - 180;
        return a + d * t;
    }

    /** Smooth curve through b (t = 0) and c (t = 1), shaped by the neighbours a and d. */
    public static double catmullRom(double a, double b, double c, double d, double t) {
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    public static int mixColor(int a, int b, double t) {
        t = clamp01(t);
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            out |= (int) Math.round(lerp(a >> shift & 255, b >> shift & 255, t)) << shift;
        }
        return out;
    }
}
