package pl.tetramus.bettergraphics.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import org.joml.Matrix4f;
import pl.tetramus.bettergraphics.core.PictureView;

/** Orthographic view state shared by the picture screen and the rendering hooks. */
public final class PictureMode {
    private static final float DEPTH = 1024;
    private static PictureView view;

    private PictureMode() {}

    public static PictureView view() { return view; }

    public static boolean active() { return view != null; }

    static void set(PictureView v) { view = v; }

    public static Matrix4f projection() {
        var window = Minecraft.getInstance().getWindow();
        float h = (float) view.size();
        return ortho(h * window.getWidth() / Math.max(1, window.getHeight()), h, (float) view.offsetX(), (float) view.offsetY());
    }

    /** Wide enough to hold everything loaded, so panning and zooming never wait for culling. */
    public static Matrix4f cullProjection() { return ortho(DEPTH, DEPTH, 0, 0); }

    // The game uses a reversed depth range. The near plane lies behind the camera, which floats inside the scene.
    private static Matrix4f ortho(float w, float h, float x, float y) {
        return new Matrix4f().setOrtho(x - w, x + w, y - h, y + h, DEPTH, -DEPTH, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());
    }

    public static void fog(FogData fog) {
        fog.environmentalStart = fog.environmentalEnd = fog.renderDistanceStart = fog.renderDistanceEnd = Float.MAX_VALUE;
        fog.skyEnd = fog.cloudEnd = Float.MAX_VALUE;
        fog.color.set(0.66f, 0.74f, 0.84f, 1);
    }
}
