package pl.tetramus.bettergraphics.mixin;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tetramus.bettergraphics.client.SleepController;

@Mixin(ClientClockManager.class)
abstract class ClientClockManagerMixin {
    @Shadow @Final private Map<Holder<WorldClock>, ClientClockManager.ClientClockInstance> clocks;

    @Inject(method = "handleUpdates", at = @At("HEAD"))
    private void bettergraphics$detectJump(long gameTime, Map<Holder<WorldClock>, ClockNetworkState> updates, CallbackInfo ci) {
        Map<Holder<WorldClock>, Long> before = new HashMap<>();
        clocks.forEach((clock, instance) -> before.put(clock, instance.totalTicks()));
        updates.forEach((clock, state) -> {
            Long old = before.get(clock);
            if (old != null) SleepController.clockJumped(old, state.totalTicks());
        });
    }
}
