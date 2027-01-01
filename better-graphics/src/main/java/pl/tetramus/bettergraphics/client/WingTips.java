package pl.tetramus.bettergraphics.client;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Finds the ends of a gliding player's wings by following the same turns the game uses to draw the elytra. */
final class WingTips {
    /** The end of a wing on its own model part, in sixteenths of a block. */
    private static final float OUT = 10, DOWN = 20.5f, THICK = 1;

    private WingTips() {}

    static Vec3 at(Player p, Vec3 pos, float partial, boolean left) {
        float side = left ? 1 : -1, ticks = p.getFallFlyingTicks() + partial, tilt = Mth.clamp(ticks * ticks / 100, 0, 1);
        var wing = p.elytraAnimationState;
        Matrix4f m = new Matrix4f()
                .rotateY((float) Math.toRadians(180 - Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot)))
                .rotateX((float) Math.toRadians(tilt * (-90 - p.getViewXRot(partial))))
                .rotateY(slip(p, partial))
                .scale(-0.9375f, -0.9375f, 0.9375f)
                .translate(side * 5 / 16f, -1.501f, 0.125f)
                .rotateZYX(side * wing.getRotZ(partial), side * wing.getRotY(partial), wing.getRotX(partial));
        Vector3f tip = m.transformPosition(new Vector3f(-side * OUT / 16, DOWN / 16, THICK / 16)).mul(p.getScale());
        return pos.add(tip.x, tip.y, tip.z);
    }

    /** Roll of the body while the flight goes past the direction of view. */
    private static float slip(Player p, float partial) {
        Vec3 look = p.getViewVector(partial).horizontal(), move = p.getDeltaMovement().horizontal();
        if (move.lengthSqr() < 1e-5 || look.lengthSqr() < 1e-5) return 0;
        double dot = Math.abs(move.normalize().dot(look.normalize())), sign = move.x * look.z - move.z * look.x;
        return (float) (Math.signum(sign) * Math.acos(Math.min(1, dot)));
    }
}
