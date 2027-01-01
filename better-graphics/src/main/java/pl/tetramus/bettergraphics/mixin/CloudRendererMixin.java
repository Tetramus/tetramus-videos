package pl.tetramus.bettergraphics.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tetramus.bettergraphics.client.CloudLayer;
import pl.tetramus.bettergraphics.client.Clouds;

/** The game's renderer leads; each additional layer is another instance that follows it. */
@Mixin(CloudRenderer.class)
abstract class CloudRendererMixin implements CloudLayer {
    @Shadow private CloudRenderer.TextureData texture;
    @Shadow private boolean needsRebuild;
    @Unique private List<CloudRenderer> bettergraphics$layers = new ArrayList<>();
    @Unique private int bettergraphics$shown;
    @Unique private double bettergraphics$cameraY;
    @Unique private float bettergraphics$height;

    @Override
    public void bettergraphics$follow(CloudRenderer.TextureData map) {
        bettergraphics$layers = null;
        if (texture == map) return;
        texture = map;
        needsRebuild = true;
    }

    @Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("TAIL"))
    private void bettergraphics$prepare(int color, CloudStatus status, float bottomY, int range, Vec3 camera, long time, float partial, CallbackInfo ci) {
        bettergraphics$height = bottomY;
        bettergraphics$cameraY = camera.y;
        if (bettergraphics$layers == null) return;
        bettergraphics$shown = Clouds.extraLayers();
        while (bettergraphics$layers.size() < bettergraphics$shown) {
            bettergraphics$layers.add(new CloudRenderer());
        }
        for (int i = 0; i < bettergraphics$shown; i++) {
            CloudLayer.of(bettergraphics$layers.get(i)).bettergraphics$follow(texture);
            bettergraphics$layers.get(i).prepare(Clouds.color(i + 1, color), status, Clouds.height(i + 1, bottomY), range,
                    Clouds.camera(i + 1, camera, time, partial), time, partial);
        }
    }

    @ModifyConstant(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", constant = @Constant(floatValue = 4))
    private float bettergraphics$thickness(float vanilla) { return Clouds.thickness(vanilla); }

    /** Layers lie above the lead one, so from the far side: highest first until the camera passes half way up. */
    @Unique
    private void bettergraphics$draw(CloudStatus status, RenderPass pass, boolean beforeLead) {
        if (bettergraphics$layers == null) return;
        double lead = bettergraphics$distance();
        bettergraphics$layers.subList(0, bettergraphics$shown).stream()
                .filter(l -> CloudLayer.of(l).bettergraphics$distance() >= lead == beforeLead)
                .sorted((a, b) -> Double.compare(CloudLayer.of(b).bettergraphics$distance(), CloudLayer.of(a).bettergraphics$distance()))
                .forEach(l -> l.render(status, pass));
    }

    @Override
    public double bettergraphics$distance() { return Math.abs(bettergraphics$height - bettergraphics$cameraY); }

    @Inject(method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("HEAD"))
    private void bettergraphics$far(CloudStatus status, RenderPass pass, CallbackInfo ci) { bettergraphics$draw(status, pass, true); }

    @Inject(method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("RETURN"))
    private void bettergraphics$near(CloudStatus status, RenderPass pass, CallbackInfo ci) { bettergraphics$draw(status, pass, false); }

    @Inject(method = "renderOit", at = @At("TAIL"))
    private void bettergraphics$oit(CloudStatus status, OitStage stage, GpuTextureView depth, OitRenderPassProvider.Parameters params, CallbackInfo ci) {
        if (bettergraphics$layers == null) return;
        for (int i = 0; i < bettergraphics$shown; i++) bettergraphics$layers.get(i).renderOit(status, stage, depth, params);
    }

    @ModifyVariable(method = "render(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)V",
            at = @At("HEAD"), argsOnly = true)
    private RenderPipeline bettergraphics$soft(RenderPipeline vanilla) { return Clouds.pipeline(vanilla); }

    @Inject(method = "markForRebuild", at = @At("TAIL"))
    private void bettergraphics$rebuild(CallbackInfo ci) {
        if (bettergraphics$layers != null) bettergraphics$layers.forEach(CloudRenderer::markForRebuild);
    }

    @Inject(method = "endFrame", at = @At("TAIL"))
    private void bettergraphics$endFrame(CallbackInfo ci) {
        if (bettergraphics$layers != null) bettergraphics$layers.forEach(CloudRenderer::endFrame);
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void bettergraphics$close(CallbackInfo ci) {
        if (bettergraphics$layers != null) bettergraphics$layers.forEach(CloudRenderer::close);
    }
}
