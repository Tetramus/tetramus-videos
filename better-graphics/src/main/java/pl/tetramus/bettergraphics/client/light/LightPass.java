package pl.tetramus.bettergraphics.client.light;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.client.PictureMode;
import pl.tetramus.bettergraphics.client.Settings;
import pl.tetramus.bettergraphics.core.Maths;

/** Full-screen passes over the finished world, before the hand is drawn: coloured light, then rays of the sun or moon. */
public final class LightPass {
    private static final int LOOK_SIZE;
    static {
        var size = new Std140SizeCalculator().putMat4f();
        for (int i = 0; i < 4 + 2 * ColoredLight.MAX_LAMPS; i++) size.putVec4();
        LOOK_SIZE = size.get();
    }

    private static final RenderPipeline LIGHT = pipeline("colored_light", "colored_light", "colored_light",
            new ColorTargetState(new BlendFunction(BlendFactor.DST_COLOR, BlendFactor.SRC_COLOR, BlendFactor.ZERO, BlendFactor.ONE)), "DepthSampler", "GridSampler");
    private static final RenderPipeline RAYS = pipeline("sun_rays", "sun_rays", "sun_rays", ColorTargetState.DEFAULT, "DepthSampler");
    private static final RenderPipeline ADD_RAYS = pipeline("sun_rays_add", "sun_rays", "sun_rays_add",
            new ColorTargetState(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE, BlendFactor.ZERO, BlendFactor.ONE)), "RaySampler");

    private static MappableRingBuffer look;
    private static DynamicTexture grid;
    private static ColoredLight.Result shown;
    private static RenderTarget rays;

    private LightPass() {}

    private static RenderPipeline pipeline(String name, String vertex, String fragment, ColorTargetState color, String... samplers) {
        var layout = BindGroupLayout.builder().withUniform("Look", UniformType.UNIFORM_BUFFER);
        for (String sampler : samplers) layout.withUniform(sampler, UniformType.COMBINED_IMAGE_SAMPLER);
        return RenderPipeline.builder().withLocation(id("pipeline/" + name)).withVertexShader(id("core/" + vertex)).withFragmentShader(id("core/" + fragment))
                .withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(layout.build())
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withColorTargetState(color).withCull(false).build();
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(BetterGraphics.ID, path); }

    public static void render(LevelRenderState state, RenderTarget main) {
        Settings s = Settings.get();
        CameraRenderState camera = state.cameraRenderState;
        boolean light = s.coloredLight && receiveGrid();
        Vector4f sun = new Vector4f(), sunColor = new Vector4f();
        if (s.rays && !PictureMode.active() && camera.fogType == FogType.NONE) sun(state, sun, sunColor);
        boolean shine = sun.w > 0.003f;
        if (!light && !shine) return;

        if (look == null) look = new MappableRingBuffer(() -> "Better Graphics look", 130, LOOK_SIZE);
        List<ColoredLight.Lamp> lamps = light ? ColoredLight.lamps() : List.of();
        try (GpuBufferSlice.MappedView view = look.currentBuffer().map(false, true)) {
            Std140Builder out = Std140Builder.intoBuffer(view.data()).putMat4f(camera.viewRotationMatrix);
            Vec3 eye = camera.pos;
            float zeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1 : 0;
            if (light) out.putVec4((float) (shown.x() - eye.x), (float) (shown.y() - eye.y), (float) (shown.z() - eye.z), zeroToOne);
            else out.putVec4(0, 0, 0, zeroToOne);
            out.putVec4((float) s.lightStrength, daylight(state), lamps.size(), 0).putVec4(sun).putVec4(sunColor);
            float partial = state.worldPartialTicks;
            for (ColoredLight.Lamp lamp : lamps) {
                Entity e = lamp.entity();
                Vec3 p = e.getPosition(partial).subtract(eye).add(0, lamp.up(), 0);
                out.putVec4((float) p.x, (float) p.y, (float) p.z, lamp.reach());
                out.putVec4((lamp.rgb() >> 16 & 255) / 255f, (lamp.rgb() >> 8 & 255) / 255f, (lamp.rgb() & 255) / 255f, 1);
            }
        }
        if (light) {
            draw("Coloured light", LIGHT, main.getColorTextureView(), pass -> {
                pass.setUniform("DepthSampler", main.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                pass.setUniform("GridSampler", grid.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            });
        }
        if (shine) {
            int w = Math.max(1, main.width / 2), h = Math.max(1, main.height / 2);
            if (rays == null) rays = new TextureTarget("Better Graphics rays", w, h, GpuFormat.RGBA8_UNORM, null);
            else if (rays.width != w || rays.height != h) rays.resize(w, h);
            draw("Sun rays", RAYS, rays.getColorTextureView(), pass ->
                    pass.setUniform("DepthSampler", main.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)));
            draw("Add sun rays", ADD_RAYS, main.getColorTextureView(), pass ->
                    pass.setUniform("RaySampler", rays.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)));
        }
        look.rotate();
    }

    private static void draw(String name, RenderPipeline pipeline, GpuTextureView target, java.util.function.Consumer<RenderPass> uniforms) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(RenderPassDescriptor.builder(() -> name).withColorAttachment(target).build())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
            pass.setUniform("Look", look.currentBuffer());
            uniforms.accept(pass);
            pass.draw(3, 1, 0, 0);
        }
    }

    private static boolean receiveGrid() {
        ColoredLight.Result fresh = ColoredLight.take();
        if (fresh != null) {
            if (grid == null) {
                grid = new DynamicTexture(() -> "Better Graphics light grid", fresh.image());
            } else {
                grid.setPixels(fresh.image());
                grid.upload();
            }
            shown = fresh;
        }
        return shown != null && shown.round() == ColoredLight.round();
    }

    /** 1 by day under an open sky, 0 at night and in worlds without sky light. */
    private static float daylight(LevelRenderState state) {
        if (!Minecraft.getInstance().level.dimensionType().hasSkyLight()) return 0;
        if (state.skyRenderState.skybox != DimensionType.Skybox.OVERWORLD) return 0;
        return (float) (Maths.smoothstep((Math.cos(state.skyRenderState.sunAngle) + 0.2) / 0.5) * (0.6 + 0.4 * state.skyRenderState.rainBrightness));
    }

    /** Direction and strength of the brighter of sun and moon. */
    private static void sun(LevelRenderState state, Vector4f direction, Vector4f color) {
        var sky = state.skyRenderState;
        if (sky.skybox != DimensionType.Skybox.OVERWORLD) return;
        boolean day = Math.cos(sky.sunAngle) > -0.12;
        float angle = day ? sky.sunAngle : sky.moonAngle;
        float up = (float) Math.cos(angle);
        direction.set(-(float) Math.sin(angle), up, 0, 0);
        float ahead = -new Vector3f(direction.x, direction.y, direction.z).mulDirection(state.cameraRenderState.viewRotationMatrix).z;
        double strength = Maths.smoothstep((up + 0.12) / 0.2) * Maths.smoothstep((ahead - 0.15) / 0.45) * sky.rainBrightness * Settings.get().rayStrength;
        // Low sun: orange and strong. High sun: pale and weaker.
        double high = Maths.smoothstep(up / 0.6);
        direction.w = (float) (strength * (day ? Maths.lerp(1, 0.6, high) : 0.3));
        if (day) color.set(1, (float) Maths.lerp(0.62, 0.92, high), (float) Maths.lerp(0.34, 0.74, high), 1);
        else color.set(0.55f, 0.68f, 1, 1);
    }
}
