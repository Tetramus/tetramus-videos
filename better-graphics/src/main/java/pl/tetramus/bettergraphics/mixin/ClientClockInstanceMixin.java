package pl.tetramus.bettergraphics.mixin;

import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.tetramus.bettergraphics.client.SleepController;

@Mixin(ClientClockManager.ClientClockInstance.class)
abstract class ClientClockInstanceMixin {
    @Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
    private void bettergraphics$sweep(CallbackInfoReturnable<Long> cir) {
        long offset = SleepController.offset(cir.getReturnValueJ());
        if (offset != 0) cir.setReturnValue(cir.getReturnValueJ() + offset);
    }
}
