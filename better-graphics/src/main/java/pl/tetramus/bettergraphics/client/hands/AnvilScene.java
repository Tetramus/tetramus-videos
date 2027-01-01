package pl.tetramus.bettergraphics.client.hands;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pl.tetramus.bettergraphics.core.Maths;

/** Items lie on the anvil, the new name is typed above them and a hammer blow finishes the work. */
final class AnvilScene extends Scene {
    private static final double BLOW = 1.1, HIT = 0.56;
    /** Place between the two items where the hammer lands. */
    private static final double LAND_X = -0.14, LAND_Z = 0.02;
    private EditBox name;
    private ItemStack named = ItemStack.EMPTY;
    private double struck = -10;
    private boolean pending, all;

    AnvilScene(LocalPlayer player, BlockPos pos, Direction facing) { super(pos, side(player, pos, facing.getClockWise().getAxis())); }

    private AnvilMenu menu() { return (AnvilMenu) screen.getMenu(); }

    private static double now() { return Util.getNanos() / 1e9; }

    @Override double[] view() { return new double[] {0, 1.86, 1.2, 0, 1.12, -0.02}; }

    @Override double surface() { return 1.04; }

    @Override
    void init() {
        String old = name == null ? "" : name.getValue();
        name = new EditBox(mc.font, -1000, -1000, 103, 12, Component.translatable("container.repair"));
        name.setCanLoseFocus(false);
        name.setMaxLength(50);
        name.setValue(old);
        name.setResponder(this::rename);
        name.setEditable(slot(0).hasItem());
        screen.typeInto(name);
    }

    private void rename(String text) {
        if (!slot(0).hasItem()) return;
        ItemStack stack = slot(0).getItem();
        if (!stack.has(DataComponents.CUSTOM_NAME) && text.equals(stack.getHoverName().getString())) text = "";
        if (menu().setItemName(text)) mc.player.connection.send(new ServerboundRenameItemPacket(text));
    }

    @Override
    void tick() {
        ItemStack stack = slot(0).getItem();
        if (!ItemStack.matches(stack, named)) {
            named = stack.copy();
            name.setEditable(!stack.isEmpty());
            name.setValue(stack.isEmpty() ? "" : stack.getHoverName().getString());
            screen.setFocused(name);
        }
    }

    @Override
    List<Spot> spots() {
        List<Spot> spots = new ArrayList<>();
        Vec3 back = front.scale(-1);
        spots.add(Spot.slot(slot(0), at(-0.31, 1.002, 0), right, back, 0.15, "anvil.input"));
        spots.add(Spot.slot(slot(1), at(0.02, 1.002, 0), right, back, 0.15, "anvil.extra"));
        spots.add(Spot.slot(slot(2), at(0.36, 1.002, 0), right, back, 0.15, "result"));
        return spots;
    }

    @Override
    void draw(Brush b, @Nullable Spot hover) {
        if (pending && strike() >= HIT) hit();
        for (Spot s : spots()) {
            outline(b, s, hover);
            item(b, s, 0.28, hover);
        }
        Vec3 r = b.camRight, u = b.camUp;
        b.centred(Component.literal("+"), at(-0.145, 1.05, 0.05), r, u, 0.009, 0xFFC9C3D6);
        b.centred(Component.literal("→"), at(0.19, 1.05, 0.05), r, u, 0.009, 0xFFC9C3D6);
        if (!slot(0).hasItem()) return;
        String text = name.getValue();
        boolean caret = b.time % 1 < 0.5;
        b.centred(Component.literal(text), at(0, 1.4, -0.2), r, u, 0.0115, 0xFFFFF3C4);
        double end = mc.font.width(text) / 2.0 * 0.0115;
        if (caret) b.text(Component.literal("_").getVisualOrderText(), at(0, 1.4, -0.2).add(r.scale(end + 0.004)).add(u.scale(0.046)), r, u, 0.0115, 0xFFFFF3C4, true);
        if (menu().getCost() > 0 && slot(2).hasItem()) {
            boolean ok = slot(2).mayPickup(mc.player);
            b.centred(Component.translatable("container.repair.cost", menu().getCost()), at(0, 1.55, -0.2), r, u, 0.009, ok ? 0xFF80FF20 : 0xFFFF6060);
        } else if (menu().getCost() >= 40 && !mc.player.hasInfiniteMaterials()) {
            b.centred(Component.translatable("container.repair.expensive"), at(0, 1.55, -0.2), r, u, 0.009, 0xFFFF6060);
        }
    }

    @Override
    boolean click(Spot spot, MouseButtonEvent event) {
        if (spot.slot() != slot(2) || !slot(2).hasItem() || !slot(2).mayPickup(mc.player)) return false;
        if (pending || !menu().getCarried().isEmpty() && !event.hasShiftDown()) return true;
        struck = now();
        pending = true;
        all = event.hasShiftDown();
        return true;
    }

    private void hit() {
        pending = false;
        var random = mc.player.getRandom();
        for (int i = 0; i < 14; i++) {
            Vec3 at = at(LAND_X - 0.1 + random.nextDouble() * 0.2, 1.02, LAND_Z - 0.1 + random.nextDouble() * 0.2);
            mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, random.nextGaussian() * 0.12, 0.1 + random.nextDouble() * 0.12, random.nextGaussian() * 0.12);
        }
        // The slot is clicked in the next tick, outside of drawing.
        mc.execute(() -> {
            if (mc.gui.screen() == screen && slot(2).hasItem()) screen.click(slot(2), all ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
        });
    }

    @Override
    double strike() {
        double t = (now() - struck) / BLOW;
        return t >= 0 && t < 1 ? t : -1;
    }

    /** The hammer hangs in the air beside the anvil and turns slowly. */
    @Override
    Vec3[] tool(double time) {
        double a = time * 0.9;
        Vec3 along = Brush.UP.add(right.scale(0.2)).normalize(), strike = right.scale(Math.cos(a)).add(front.scale(Math.sin(a)));
        strike = strike.subtract(along.scale(strike.dot(along))).normalize();
        return new Vec3[] {at(0.66, 1.16 + 0.02 * Math.sin(time * 1.6), -0.12), along, strike};
    }

    /** Up, down at HIT with the whole face of the head flat on the anvil, a short rest there and a small bounce. */
    @Override
    Vec3[] blow(double t, double sign) {
        double lift = t < 0.36 ? Maths.smoothstep(t / 0.36) : t < HIT ? 1 - Math.pow((t - 0.36) / (HIT - 0.36), 2) : t < 0.68 ? 0 : 0.3 * Maths.smoothstep((t - 0.68) / 0.32);
        double a = Math.toRadians(82 * lift);
        Vec3 flat = right.scale(-sign * 0.84).add(front.scale(-0.54)).normalize();
        Vec3 along = flat.scale(Math.cos(a)).add(0, Math.sin(a), 0), strike = flat.scale(Math.sin(a)).add(0, -Math.cos(a), 0);
        Vec3 fist = at(LAND_X, 1.002 + Hammer.FACE_FORTH * HandScreen.HAMMER + 0.1 * lift, LAND_Z).subtract(flat.scale(Hammer.HEAD * HandScreen.HAMMER));
        return new Vec3[] {fist, along, strike};
    }

    @Override
    boolean key(KeyEvent event) { return name.keyPressed(event) || name.canConsumeInput(); }

    @Override
    boolean type(CharacterEvent event) { return name.charTyped(event); }
}
