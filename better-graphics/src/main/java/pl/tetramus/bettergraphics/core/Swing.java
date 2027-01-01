package pl.tetramus.bettergraphics.core;

/** Turns how fast a held item rotates into how visible its slash should be. */
public final class Swing {
    private static final double QUIET = 5, FULL = 12;

    private Swing() {}

    /** Angle in radians between two directions given as x, y, z triples. */
    public static double angle(double ax, double ay, double az, double bx, double by, double bz) {
        double length = Math.sqrt((ax * ax + ay * ay + az * az) * (bx * bx + by * by + bz * bz));
        if (length < 1e-9) return 0;
        return Math.acos(Math.max(-1, Math.min(1, (ax * bx + ay * by + az * bz) / length)));
    }

    /** 0 for walking arms, 1 for a full attack swing. */
    public static double strength(double radians, double seconds) {
        return seconds <= 0 ? 0 : Maths.clamp01((radians / seconds - QUIET) / (FULL - QUIET));
    }
}
