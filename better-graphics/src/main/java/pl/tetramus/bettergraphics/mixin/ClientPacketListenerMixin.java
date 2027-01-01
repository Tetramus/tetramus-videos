package pl.tetramus.bettergraphics.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import pl.tetramus.bettergraphics.client.Blasts;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    @Redirect(method = "handleExplosion", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void bettergraphics$flash(ClientLevel level, ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd) {
        if (!Blasts.replaces(level, new Vec3(x, y, z), particle)) level.addParticle(particle, x, y, z, xd, yd, zd);
    }

    @Redirect(method = "handleExplosion", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;trackExplosionEffects(Lnet/minecraft/world/phys/Vec3;FILnet/minecraft/util/random/WeightedList;)V"))
    private void bettergraphics$blast(ClientLevel level, Vec3 center, float radius, int blocks, WeightedList<ExplosionParticleInfo> particles,
                                      ClientboundExplodePacket packet) {
        if (Blasts.replaces(level, center, packet.explosionParticle())) Blasts.explode(level, center, radius);
        else level.trackExplosionEffects(center, radius, blocks, particles);
    }
}
