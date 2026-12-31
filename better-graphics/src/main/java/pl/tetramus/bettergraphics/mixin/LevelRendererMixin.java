package pl.tetramus.bettergraphics.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tetramus.bettergraphics.client.Blasts;
import pl.tetramus.bettergraphics.client.hands.Hands;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Inject(method = "submitFeatures", at = @At("HEAD"))
    private void bettergraphics$blasts(LevelRenderState state, SubmitNodeCollector out, boolean outline, CallbackInfo ci) {
        Blasts.submit(out, state.cameraRenderState);
        Hands.submit(out, state.cameraRenderState);
    }
}
