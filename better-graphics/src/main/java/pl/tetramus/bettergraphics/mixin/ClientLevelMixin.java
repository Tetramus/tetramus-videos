package pl.tetramus.bettergraphics.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tetramus.bettergraphics.client.Blasts;
import pl.tetramus.bettergraphics.client.light.ColoredLight;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"))
    private void bettergraphics$debris(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        Blasts.changed((ClientLevel) (Object) this, pos, state);
        ColoredLight.changed(pos);
    }
}
