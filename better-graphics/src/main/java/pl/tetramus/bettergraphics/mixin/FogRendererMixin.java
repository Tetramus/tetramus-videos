package pl.tetramus.bettergraphics.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.tetramus.bettergraphics.client.AtmosphereController;
import pl.tetramus.bettergraphics.client.PictureMode;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void bettergraphics$fog(Camera camera, int chunks, DeltaTracker delta, float darken, ClientLevel level,
                                    CallbackInfoReturnable<FogData> cir) {
        AtmosphereController.update(level, camera);
        if (PictureMode.active()) PictureMode.fog(cir.getReturnValue());
        else if (camera.getFluidInCamera() == FogType.NONE) AtmosphereController.fog(cir.getReturnValue(), chunks * 16);
    }
}
