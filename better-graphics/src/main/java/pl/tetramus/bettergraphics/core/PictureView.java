package pl.tetramus.bettergraphics.core;

/** Orbit, pan and zoom state of the isometric picture mode. */
public final class PictureView {
    public static final double ISO_PITCH = Math.toDegrees(Math.atan(1 / Math.sqrt(2)));
    private final double x, y, z, reach;
    private double panX, panZ, yaw = 45, pitch = ISO_PITCH, size = 32;

    /** The camera stays at this point, so the world around it stays loaded; panning only shifts the picture. */
    public PictureView(double x, double y, double z, double reach) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.reach = reach;
    }

    public void rotate(double dYaw, double dPitch) {
        yaw = ((yaw + dYaw) % 360 + 360) % 360;
        pitch = Math.max(5, Math.min(90, pitch + dPitch));
    }

    /** Pans in the ground plane, relative to the view direction. */
    public void pan(double right, double forward) {
        double r = Math.toRadians(yaw);
        panX += -Math.cos(r) * right - Math.sin(r) * forward;
        panZ += -Math.sin(r) * right + Math.cos(r) * forward;
        double d = Math.hypot(panX, panZ);
        if (d > reach) {
            panX *= reach / d;
            panZ *= reach / d;
        }
    }

    /** Positive steps zoom in. */
    public void zoom(double steps) { size = Math.max(4, Math.min(512, size * Math.pow(0.9, steps))); }

    /** Position of the panned point on screen, in blocks right of the camera. */
    public double offsetX() {
        double r = Math.toRadians(yaw);
        return -Math.cos(r) * panX - Math.sin(r) * panZ;
    }

    /** As offsetX, in blocks above the camera. */
    public double offsetY() {
        double r = Math.toRadians(yaw);
        return (-Math.sin(r) * panX + Math.cos(r) * panZ) * Math.sin(Math.toRadians(pitch));
    }

    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public double yaw() { return yaw; }
    public double pitch() { return pitch; }
    /** Half of the visible height, in blocks. */
    public double size() { return size; }
}
