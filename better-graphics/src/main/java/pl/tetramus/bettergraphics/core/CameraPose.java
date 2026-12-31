package pl.tetramus.bettergraphics.core;

/** Camera position and rotation, using Minecraft's yaw/pitch convention. */
public record CameraPose(double x, double y, double z, double yaw, double pitch) {
    public CameraPose blend(CameraPose o, double t) {
        double e = Maths.smoothstep(t);
        return new CameraPose(Maths.lerp(x, o.x, e), Maths.lerp(y, o.y, e), Maths.lerp(z, o.z, e),
                Maths.lerpAngle(yaw, o.yaw, e), Maths.lerp(pitch, o.pitch, e));
    }

    /** Pose at (x,y,z) looking at the target. */
    public static CameraPose lookAt(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        return new CameraPose(x, y, z, Math.toDegrees(Math.atan2(-dx, dz)),
                -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }
}
