package pl.tetramus.bettergraphics.core;

/** Turns places in the world into places on the screen and back. All points are relative to the camera; fov is vertical. */
public final class Lens {
    public final double width, height, halfHeight, halfWidth;
    public final double[] right, up, forward;

    /** halfHeight and halfWidth are the half sizes of the view one block away from the camera. */
    public Lens(double yaw, double pitch, double fov, double width, double height) {
        this.width = width;
        this.height = height;
        halfHeight = Math.tan(Math.toRadians(fov / 2));
        halfWidth = halfHeight * width / height;
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        forward = new double[] {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
        right = new double[] {-Math.cos(y), 0, -Math.sin(y)};
        up = new double[] {-Math.sin(y) * Math.sin(p), Math.cos(p), Math.cos(y) * Math.sin(p)};
    }

    private static double dot(double[] a, double x, double y, double z) { return a[0] * x + a[1] * y + a[2] * z; }

    /** Screen position, or null behind the camera. */
    public double[] project(double x, double y, double z) {
        double depth = dot(forward, x, y, z);
        if (depth < 0.01) return null;
        return new double[] {width / 2 * (1 + dot(right, x, y, z) / depth / halfWidth), height / 2 * (1 - dot(up, x, y, z) / depth / halfHeight)};
    }

    /** Point at a depth of 1 that lies under the given screen position. */
    public double[] ray(double sx, double sy) {
        double x = (sx / width * 2 - 1) * halfWidth, y = (1 - sy / height * 2) * halfHeight;
        return new double[] {forward[0] + right[0] * x + up[0] * y, forward[1] + right[1] * x + up[1] * y, forward[2] + right[2] * x + up[2] * y};
    }

    /** Whether the point is inside a convex shape given as screen positions in order. */
    public static boolean inside(double[][] shape, double x, double y) {
        int side = 0;
        for (int i = 0; i < shape.length; i++) {
            double[] a = shape[i], b = shape[(i + 1) % shape.length];
            if (a == null || b == null) return false;
            int s = (int) Math.signum((b[0] - a[0]) * (y - a[1]) - (b[1] - a[1]) * (x - a[0]));
            if (s != 0 && side != 0 && s != side) return false;
            if (s != 0) side = s;
        }
        return true;
    }
}
