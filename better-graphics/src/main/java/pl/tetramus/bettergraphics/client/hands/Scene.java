package pl.tetramus.bettergraphics.client.hands;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.client.Settings;
import pl.tetramus.bettergraphics.core.CameraPose;

/** A block that is used by hand. Its own axes: x to the viewer's right, y up from the block's floor, z towards the viewer; (0, 0, 0) is the middle of the floor. */
abstract class Scene {
    static final double FOV = 60;
    protected final Minecraft mc = Minecraft.getInstance();
    final BlockPos pos;
    protected final Vec3 floor, right, front;
    protected HandScreen<?> screen;

    protected Scene(BlockPos pos, Vec3 front) {
        this.pos = pos;
        this.front = front;
        floor = Vec3.atBottomCenterOf(pos);
        right = Brush.UP.cross(front);
    }

    static Vec3 facing(Direction d) { return new Vec3(d.getStepX(), 0, d.getStepZ()); }

    /** Side of the block the player stands at; with an axis given, one of its two ends. */
    static Vec3 side(LocalPlayer player, BlockPos pos, Direction.@Nullable Axis axis) {
        Vec3 to = player.getEyePosition().subtract(Vec3.atCenterOf(pos));
        if (axis == null) axis = Math.abs(to.x) > Math.abs(to.z) ? Direction.Axis.X : Direction.Axis.Z;
        return axis == Direction.Axis.X ? new Vec3(to.x < 0 ? -1 : 1, 0, 0) : new Vec3(0, 0, to.z < 0 ? -1 : 1);
    }

    protected Vec3 at(double x, double y, double z) { return floor.add(right.scale(x)).add(0, y, 0).add(front.scale(z)); }

    /** Where the camera stands and what it looks at, on the scene's own axes. */
    abstract double[] view();

    /** Camera for this scene with the block in the free space left of the backpack; null if something is in the way. */
    @Nullable CameraPose shot(LocalPlayer player) {
        double[] v = view();
        Vec3 from = at(v[0], v[1], v[2]), to = at(v[3], v[4], v[5]);
        CameraPose p = CameraPose.lookAt(from.x, from.y, from.z, to.x, to.y, to.z);
        double h = Math.tan(Math.toRadians(FOV / 2)), w = h * mc.getWindow().getWidth() / mc.getWindow().getHeight();
        double aside = (1 - Backpack.free(w, h)) * w;
        // A step to the right keeps the block straight. Next to a wall the camera turns on the spot instead.
        Vec3 stepped = from.add(right.scale(aside * from.distanceTo(to)));
        if (clear(player, to, stepped)) return new CameraPose(stepped.x, stepped.y, stepped.z, p.yaw(), p.pitch());
        return clear(player, to, from) ? new CameraPose(p.x(), p.y(), p.z(), p.yaw() + Math.toDegrees(Math.atan(aside)), p.pitch()) : null;
    }

    private boolean clear(LocalPlayer player, Vec3 to, Vec3 from) {
        Vec3 beyond = from.add(from.subtract(to).normalize().scale(0.12)).add(right.scale(0.1));
        return player.level().clip(new ClipContext(to.add(front.scale(0.1)), beyond, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    /** Middle of the work, which the hands rest around. */
    Vec3 focus() { double[] v = view(); return at(v[3], v[4], v[5]); }

    /** Height of a table top the hand glides over, or NaN if it moves freely. */
    double surface() { return Double.NaN; }

    abstract List<Spot> spots();

    abstract void draw(Brush b, @Nullable Spot hover);

    /** Handles a click itself instead of the ordinary slot click. */
    boolean click(Spot spot, MouseButtonEvent event) { return false; }

    void init() {}

    void tick() {}

    /** Runs once the blocks of the world have had their own tick. */
    void afterTick() {}

    /** 0 to 1 while both hands reach for the focus. */
    double embrace() { return 0; }

    /** Tool swing from 0 to 1, or a negative number without one. */
    double strike() { return -1; }

    /** Length of the whole swing in seconds. */
    double blowSeconds() { return 1; }

    /** The tool some seconds into a blow, in the same form as tool; sign is -1 for a left hand. */
    Vec3[] blow(double seconds, double sign) { throw new UnsupportedOperationException(); }

    /** Where the tool floats while it is not in the hand: grip, direction of the handle and of the blow; null without a tool. */
    Vec3 @Nullable [] tool(double time) { return null; }

    boolean key(KeyEvent event) { return false; }

    boolean type(CharacterEvent event) { return false; }

    /** Lines for a place that shows no item. */
    List<Component> tooltip(Spot spot) {
        List<Component> lines = new ArrayList<>();
        if (spot.hint() != null) lines.add(text(spot.hint()));
        return lines;
    }

    /** Plays one of the mod's own sounds at the block. */
    protected void sound(String name, double volume, double pitch) {
        if (!Settings.get().sounds) return;
        Vec3 at = Vec3.atCenterOf(pos);
        mc.level.playLocalSound(at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(BetterGraphics.ID, name)),
                SoundSource.BLOCKS, (float) volume, (float) pitch, false);
    }

    static Component text(String key, Object... args) { return Component.translatable("bettergraphics.hands." + key, args); }

    protected Slot slot(int i) { return screen.getMenu().getSlot(i); }

    /** Draws a slot's item; new ones drop in from above. Blocks stand upright on lying spots. */
    protected void item(Brush b, Spot spot, double size, @Nullable Spot hover) {
        ItemStack stack = screen.shown(spot.slot());
        if (stack.isEmpty()) return;
        double fresh = screen.fresh(spot.slot()), big = spot.same(hover) ? 1.12 : 1;
        Vec3 n = spot.normal(), at = spot.at().add(n.scale(0.015 + fresh * 0.16));
        boolean lying = n.y > 0.7;
        if (lying && Brush.block(stack)) {
            double a = 0.35;
            Vec3 r = right.scale(Math.cos(a)).add(front.scale(-Math.sin(a)));
            b.item(stack, at.add(0, size * 0.42, 0), r, Brush.UP, size * big);
        } else {
            b.item(stack, at, spot.right(), spot.up(), size * big);
        }
        if (stack.getCount() > 1) {
            b.text(Component.literal(Integer.toString(stack.getCount())).getVisualOrderText(),
                    at.add(b.camRight.scale(size * 0.12)).subtract(b.camUp.scale(size * 0.1)).add(b.camBack.scale(size * 0.75)), b.camRight, b.camUp, 0.0062, -1, true);
        }
    }

    /** White outline of the place under the cursor. */
    protected void outline(Brush b, Spot spot, @Nullable Spot hover) {
        if (spot.same(hover) || spot.slot() != null && screen.spreading(spot.slot())) {
            b.frame(spot.at().add(spot.normal().scale(0.012)), spot.right(), spot.up(), spot.half() * 0.95, 0.004, 0xE0FFFFFF);
        }
    }
}
