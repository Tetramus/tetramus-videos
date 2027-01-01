package pl.tetramus.bettergraphics.client.hands;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.client.EnchantEffects;
import pl.tetramus.bettergraphics.core.Lens;

/** Draws pictures, items and text in the world, for one frame. World positions are given; the camera is at eye. */
final class Brush {
    static final Vec3 UP = new Vec3(0, 1, 0);
    static final Identifier RUNE = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/fx/rune.png");
    static final Identifier DISC = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/fx/disc.png");
    final SubmitNodeCollector out;
    final Lens lens;
    final Vec3 eye, camRight, camUp, camBack;
    final int light;
    final double time;
    private final Minecraft mc = Minecraft.getInstance();

    Brush(SubmitNodeCollector out, Lens lens, Vec3 eye, int light, double time) {
        this.out = out;
        this.lens = lens;
        this.eye = eye;
        this.light = light;
        this.time = time;
        camRight = vec(lens.right);
        camUp = vec(lens.up);
        camBack = vec(lens.forward).scale(-1);
    }

    static Vec3 vec(double[] v) { return new Vec3(v[0], v[1], v[2]); }

    /** The same brush for things placed relative to the camera. */
    Brush near(int light) { return new Brush(out, lens, Vec3.ZERO, light, time); }

    Vec3 camera(double x, double y, double depth) { return eye.add(camRight.scale(x)).add(camUp.scale(y)).add(camBack.scale(-depth)); }

    PoseStack place(Vec3 at, Vec3 right, Vec3 up, double size) {
        PoseStack stack = new PoseStack();
        Vec3 p = at.subtract(eye), n = right.cross(up);
        stack.mulPose(new Matrix4f((float) right.x, (float) right.y, (float) right.z, 0, (float) up.x, (float) up.y, (float) up.z, 0,
                (float) n.x, (float) n.y, (float) n.z, 0, (float) p.x, (float) p.y, (float) p.z, 1));
        stack.scale((float) size, (float) size, (float) size);
        return stack;
    }

    ItemStackRenderState model(ItemStack stack, ItemDisplayContext context) {
        ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, stack, context, mc.level, mc.player, 0);
        return state;
    }

    /** Item whose picture faces along right x up. Blocks come out as cubes with edges of about size. */
    void item(ItemStack stack, Vec3 at, Vec3 right, Vec3 up, double size) {
        if (stack.isEmpty()) return;
        ItemStackRenderState state = model(stack, ItemDisplayContext.FIXED);
        PoseStack pose = place(at, right.scale(-1), up, state.usesBlockLight() ? size * 1.7 : size);
        state.submit(pose, out, light, OverlayTexture.NO_OVERLAY, 0);
    }

    static boolean block(ItemStack stack) {
        ItemStackRenderState state = new ItemStackRenderState();
        Minecraft mc = Minecraft.getInstance();
        mc.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.FIXED, mc.level, mc.player, 0);
        return state.usesBlockLight();
    }

    /** Item as menus show it, almost flat. */
    void icon(ItemStack stack, Vec3 at, Vec3 right, Vec3 up, double size) {
        if (stack.isEmpty()) return;
        PoseStack pose = place(at, right, up, size);
        // Nearly flat, but lit as if it were not.
        Matrix3f normals = new Matrix3f(pose.last().normal());
        pose.scale(1, 1, 0.08f);
        pose.last().normal().set(normals);
        model(stack, ItemDisplayContext.GUI).submit(pose, out, light, OverlayTexture.NO_OVERLAY, 0);
    }

    /** Lit picture that hides what is behind it. Corner values are fractions of the picture. */
    void picture(Identifier texture, Vec3 topLeft, Vec3 right, Vec3 down, double u0, double v0, double u1, double v1, int color) {
        PoseStack stack = new PoseStack();
        out.submitCustomGeometry(stack, RenderTypes.entityCutout(texture), (pose, buffer) -> {
            Vec3 p = topLeft.subtract(eye);
            corner(buffer, p, u0, v0, color);
            corner(buffer, p.add(down), u0, v1, color);
            corner(buffer, p.add(down).add(right), u1, v1, color);
            corner(buffer, p.add(right), u1, v0, color);
        });
    }

    private void corner(VertexConsumer buffer, Vec3 p, double u, double v, int color) {
        buffer.addVertex((float) p.x, (float) p.y, (float) p.z).setColor(color).setUv((float) u, (float) v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    /** Self-lit translucent picture around a centre. */
    void glow(Identifier texture, Vec3 at, Vec3 right, Vec3 up, double halfWidth, double halfHeight, int color) {
        PoseStack stack = new PoseStack();
        out.submitCustomGeometry(stack, EnchantEffects.GLOW.apply(texture), (pose, buffer) -> {
            Vec3 p = at.subtract(eye), r = right.scale(halfWidth), u = up.scale(halfHeight);
            shine(buffer, p.subtract(r).subtract(u), 0, 1, color);
            shine(buffer, p.add(r).subtract(u), 1, 1, color);
            shine(buffer, p.add(r).add(u), 1, 0, color);
            shine(buffer, p.subtract(r).add(u), 0, 0, color);
        });
    }

    private static void shine(VertexConsumer buffer, Vec3 p, float u, float v, int color) {
        buffer.addVertex((float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(u, v);
    }

    /** Thin square frame. */
    void frame(Vec3 at, Vec3 right, Vec3 up, double half, double line, int color) {
        for (int s = -1; s <= 1; s += 2) {
            glow(EnchantEffects.WHITE, at.add(up.scale(s * half)), right, up, half + line, line, color);
            glow(EnchantEffects.WHITE, at.add(right.scale(s * half)), right, up, line, half - line, color);
        }
    }

    double width(FormattedCharSequence text) { return mc.font.width(text); }

    /** Text with its top left corner at the place; size is the size of one font pixel. */
    void text(FormattedCharSequence text, Vec3 at, Vec3 right, Vec3 up, double size, int color, boolean shadow) {
        if (shadow) write(text, at.add(right.scale(size)).subtract(up.scale(size)), right, up, size, 0xFF000000 | (color & 0xFCFCFC) >> 2);
        write(text, at.add(right.cross(up).scale(size * 0.4)), right, up, size, color);
    }

    private void write(FormattedCharSequence text, Vec3 at, Vec3 right, Vec3 up, double size, int color) {
        PoseStack pose = place(at, right, up, size);
        pose.scale(1, -1, 1);
        out.submitText(pose, 0, 0, text, false, Font.DisplayMode.NORMAL, 0xF000F0, color, 0, 0);
    }

    void centred(FormattedCharSequence text, Vec3 at, Vec3 right, Vec3 up, double size, int color) {
        text(text, at.subtract(right.scale(width(text) * size / 2)).add(up.scale(size * 4)), right, up, size, color, true);
    }

    void centred(Component text, Vec3 at, Vec3 right, Vec3 up, double size, int color) { centred(text.getVisualOrderText(), at, right, up, size, color); }
}
