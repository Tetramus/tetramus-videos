package pl.tetramus.bettergraphics.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import pl.tetramus.bettergraphics.core.Atmosphere;
import pl.tetramus.bettergraphics.core.Maths;

/** Eases the sky towards the look configured for the biome at the camera. */
public final class AtmosphereController {
    private static Atmosphere current;
    private static long last;

    private AtmosphereController() {}

    public static String biomeAt(ClientLevel level, Camera camera) {
        return level.getBiome(camera.blockPosition()).unwrapKey().map(k -> k.identifier().toString()).orElse("");
    }

    public static void update(ClientLevel level, Camera camera) {
        long now = net.minecraft.util.Util.getNanos();
        double dt = Math.min(0.25, (now - last) / 1e9);
        last = now;
        Settings s = Settings.get();
        Atmosphere target = s.atmosphere ? s.biomes.get(biomeAt(level, camera)) : null;
        if (target == null) {
            if (current == null) return;
            target = current.withStrength(0);
        } else if (current == null) {
            current = target.withStrength(0);
        }
        // Snap while editing so that sliders respond at once.
        current = current.blend(target, Minecraft.getInstance().gui.screen() instanceof AtmosphereScreen ? 1 : Maths.approach(1.2, dt));
        if (current.strength() < 0.002 && target.strength() == 0) current = null;
    }

    /** Applies the tint at the brightness of the vanilla colour, so nights and storms stay dark. */
    private static Vector3f tint(float r, float g, float b, int rgb) {
        float light = Math.max(r, Math.max(g, b)), k = (float) current.strength();
        return new Vector3f(r, g, b).lerp(
                new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f).mul(light), k);
    }

    public static void fog(FogData fog, float renderDistance) {
        if (current == null) return;
        Vector3f c = tint(fog.color.x, fog.color.y, fog.color.z, current.fog());
        fog.color.set(c.x, c.y, c.z, fog.color.w);
        double k = current.strength();
        // Never push fog further out than vanilla already does (rain, boss fights).
        fog.environmentalStart = (float) Maths.lerp(fog.environmentalStart,
                Math.min(fog.environmentalStart, current.fogStart() * renderDistance), k);
        fog.environmentalEnd = (float) Maths.lerp(fog.environmentalEnd,
                Math.min(fog.environmentalEnd, Math.max(16, current.fogEnd() * renderDistance)), k);
    }

    public static void sky(SkyRenderState state) {
        if (current == null || state.skyColor == null) return;
        Vector3fc v = state.skyColor;
        state.skyColor = tint(v.x(), v.y(), v.z(), current.sky());
        state.starBrightness *= (float) Maths.lerp(1, 2 * current.stars(), current.strength());
    }

    public static int clouds(int argb) {
        if (current == null) return argb;
        Vector3f c = tint((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, current.clouds());
        return argb & 0xFF000000 | Math.round(c.x * 255) << 16 | Math.round(c.y * 255) << 8 | Math.round(c.z * 255);
    }
}
