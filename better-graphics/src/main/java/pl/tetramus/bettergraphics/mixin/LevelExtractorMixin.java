package pl.tetramus.bettergraphics.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tetramus.bettergraphics.client.AtmosphereController;
import pl.tetramus.bettergraphics.client.Contrails;
import pl.tetramus.bettergraphics.client.PictureMode;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
    @Shadow private ClientLevel level;
    @Shadow @Final private LevelRenderState levelRenderState;

    @Inject(method = "extract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractGizmos()V"))
    private void bettergraphics$finish(DeltaTracker delta, Camera camera, float partialTicks, CallbackInfo ci) {
        levelRenderState.cloudColor = PictureMode.active() ? 0 : AtmosphereController.clouds(levelRenderState.cloudColor);
        Contrails.draw(level, camera.position(), partialTicks);
    }
}
