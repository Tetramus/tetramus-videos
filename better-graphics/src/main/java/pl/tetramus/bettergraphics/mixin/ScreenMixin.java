package pl.tetramus.bettergraphics.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tetramus.bettergraphics.client.CinematicController;

@Mixin(Screen.class)
abstract class ScreenMixin {
    /** Leaves the world undimmed behind a menu that has a cinematic shot. */
    @Inject(method = "extractTransparentBackground", at = @At("HEAD"), cancellable = true)
    private void bettergraphics$undim(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (CinematicController.open()) ci.cancel();
    }
}
