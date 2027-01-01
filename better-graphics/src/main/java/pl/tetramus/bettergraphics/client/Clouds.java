package pl.tetramus.bettergraphics.client;

import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.BetterGraphics;

/** Soft-edged clouds and the look of the additional cloud layers. */
public final class Clouds {
    public static final int MAX_LAYERS = 4;
    private static final Identifier SHADER = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "core/soft_clouds");
    private static final DepthStencilState NO_WRITE = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
    private static final RenderPipeline SOFT = RenderPipeline.builder(RenderPipelines.CLOUDS_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(BetterGraphics.ID, "pipeline/soft_clouds"))
            .withVertexShader(SHADER).withFragmentShader(SHADER).withDepthStencilState(NO_WRITE).build();
    private static final OitPipelineSet SOFT_OIT = OitPipelineSet.builder("bettergraphics_soft_clouds",
            RenderPipeline.builder(RenderPipelines.OIT_CLOUDS_SNIPPET).withVertexShader(SHADER).withFragmentShader(SHADER)).build();

    private Clouds() {}

    public static RenderPipeline pipeline(RenderPipeline vanilla) {
        Settings s = Settings.get();
        if (!s.clouds || !s.cloudSoft) return vanilla;
        if (vanilla == RenderPipelines.CLOUDS) return SOFT;
        for (OitStage stage : OitStage.values()) {
            if (vanilla == RenderPipelines.OIT_CLOUDS.getPipeline(stage)) return SOFT_OIT.getPipeline(stage);
        }
        return vanilla;
    }

    public static float thickness(float vanilla) {
        Settings s = Settings.get();
        return s.clouds ? (float) s.cloudThickness : vanilla;
    }

    public static int extraLayers() {
        Settings s = Settings.get();
        return s.clouds && !PictureMode.active() ? s.cloudLayers - 1 : 0;
    }

    public static float height(int layer, float base) { return base + (float) Settings.get().cloudSpacing * layer; }

    /** Upper layers are fainter. */
    public static int color(int layer, int argb) { return ARGB.color(Math.round(ARGB.alpha(argb) * (1 - 0.24f * layer)), argb); }

    /** Every layer shows another part of the cloud map and drifts at its own speed. */
    public static Vec3 camera(int layer, Vec3 camera, long gameTime, float partialTicks) {
        // The map repeats every 3072 blocks; this many ticks keep the wrap invisible for speeds in tenths.
        double drift = (gameTime % 1_024_000 + partialTicks) * 0.03 * 0.6 * layer;
        return camera.add(940 * layer + drift, 0, 1310 * layer);
    }
}
