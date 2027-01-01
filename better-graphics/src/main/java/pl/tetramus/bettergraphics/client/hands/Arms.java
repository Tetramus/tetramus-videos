package pl.tetramus.bettergraphics.client.hands;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Draws the player's own arms from a shoulder outside the picture to a place in the world. */
final class Arms {
    /** Length of the arm model, and where the middle of the fist sits in it, in blocks. */
    private static final double LENGTH = 0.75, FIST_X = 7.0 / 16, FIST_Y = 11.85 / 16;

    private Arms() {}

    static void draw(Brush b, boolean left, Vec3 hand, Vec3 shoulder) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isInvisible()) return;
        Vec3 along = shoulder.subtract(hand);
        double reach = along.length();
        along = along.scale(1 / reach);
        Vec3 side = along.cross(b.camBack).normalize();
        PoseStack stack = b.place(hand, side.scale(-1), along, 1);
        // The model hangs down with a slight lean; stretch it so its end stays out of view.
        stack.scale(0.66f, (float) (Math.max(1, reach / LENGTH) * 1.05), 0.66f);
        stack.scale(1, -1, -1);
        stack.mulPose(new Matrix4f().rotationZ(left ? 0.1f : -0.1f));
        stack.translate(left ? -FIST_X : FIST_X, -FIST_Y, 0);
        var skin = player.getSkin();
        AvatarRenderer<AbstractClientPlayer> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderers().get(skin.model());
        if (renderer == null) return;
        if (left) renderer.renderLeftHand(stack, b.out, b.light, skin.body().texturePath(), player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
        else renderer.renderRightHand(stack, b.out, b.light, skin.body().texturePath(), player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
    }
}
