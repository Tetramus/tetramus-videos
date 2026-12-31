package pl.tetramus.bettergraphics.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tetramus.bettergraphics.client.Blasts;
import pl.tetramus.bettergraphics.client.CinematicController;
import pl.tetramus.bettergraphics.client.PictureMode;
import pl.tetramus.bettergraphics.client.SleepController;
import pl.tetramus.bettergraphics.core.CameraPose;
import pl.tetramus.bettergraphics.core.PictureView;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private Vec3 position;
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow private boolean detached;
    @Shadow private Entity entity;
    @Shadow private Frustum cullFrustum;
    @Shadow @Final private Minecraft minecraft;

    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Shadow public abstract Matrix4f getViewRotationMatrix(Matrix4f dest);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void bettergraphics$direct(float partialTicks, CallbackInfo ci) {
        SleepController.frame();
        CinematicController.frame();
        if (PictureMode.active()) {
            PictureView v = PictureMode.view();
            detached = true;
            setPosition(new Vec3(v.x(), v.y(), v.z()));
            setRotation((float) v.yaw(), (float) v.pitch());
            return;
        }
        if (minecraft.player == null || entity != minecraft.player) return;
        CameraPose vanilla = new CameraPose(position.x, position.y, position.z, yRot, xRot);
        CameraPose pose = Blasts.shake(detached ? vanilla : CinematicController.camera(SleepController.camera(minecraft.player, vanilla)));
        if (pose != vanilla) {
            setPosition(new Vec3(pose.x(), pose.y(), pose.z()));
            setRotation((float) pose.yaw(), (float) pose.pitch());
        }
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void bettergraphics$cull(DeltaTracker delta, CallbackInfo ci) {
        if (!PictureMode.active()) return;
        cullFrustum = new Frustum(getViewRotationMatrix(new Matrix4f()), PictureMode.cullProjection());
        cullFrustum.prepare(position.x, position.y, position.z);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void bettergraphics$project(CameraRenderState state, DeltaTracker delta, CallbackInfo ci) {
        if (!PictureMode.active()) return;
        state.projectionMatrix.set(PictureMode.projection());
        state.smartCull = false;
    }
}
