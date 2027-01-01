package pl.tetramus.bettergraphics.client.hands;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pl.tetramus.bettergraphics.client.Blasts;
import pl.tetramus.bettergraphics.client.EnchantEffects;
import pl.tetramus.bettergraphics.client.Settings;
import pl.tetramus.bettergraphics.core.Maths;

/** Items lie on the anvil, the new name is typed above them and a hammer blow finishes the work. */
final class AnvilScene extends Scene {
    private static final double RAISE = 0.5, AIM = 0.68, HIT = 0.8, REST = 0.94, BLOW = 1.55, BACK = 156;
    /** Place between the two items where the hammer lands. */
    private static final double LAND_X = -0.14, LAND_Z = 0.02;
    private EditBox name;
    private ItemStack named = ItemStack.EMPTY;
    private double struck = -10;
    private static double hitAt = -10;
    private static Vec3 hitSpot = Vec3.ZERO;
    private boolean pending, all, swung;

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
        double since = now() - struck;
        if (pending && !swung && since >= AIM - 0.04) {
            swung = true;
            sound("anvil_swing", 0.7, 1);
        }
        if (pending && since >= HIT) hit();
        // The blow makes everything on the anvil hop.
        double age = since - HIT, hop = age > 0 && age < 0.6 ? 0.09 * Math.abs(Math.sin(age * 13)) * Math.exp(-age * 6) : 0;
        for (Spot s : spots()) {
            outline(b, s, hover);
            item(b, new Spot(s.slot(), s.option(), s.at().add(0, hop, 0), s.right(), s.up(), s.half(), s.hint()), 0.28, hover);
        }
        streak(b, since);
        Impact.draw(b, at(LAND_X, 1.004, LAND_Z), right, front, age, Double.doubleToLongBits(struck));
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
        swung = false;
        all = event.hasShiftDown();
        return true;
    }

    private void hit() {
        pending = false;
        Blasts.jolt(0.8);
        double pitch = 0.96 + mc.player.getRandom().nextDouble() * 0.08;
        sound("anvil_hit", 1, pitch);
        sound("anvil_thud", 1, pitch);
        if (Settings.get().sounds) {
            hitAt = now();
            hitSpot = Vec3.atCenterOf(pos);
        }
        // The slot is clicked in the next tick, outside of drawing.
        mc.execute(() -> {
            if (mc.gui.screen() == screen && slot(2).hasItem()) screen.click(slot(2), all ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
        });
    }

    /** The game's own sound of a used anvil is three knocks; after one blow of the hammer it would be wrong. */
    static boolean replaces(SoundInstance sound) {
        return now() - hitAt < 1.5 && sound.getIdentifier().equals(SoundEvents.ANVIL_USE.location())
                && hitSpot.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) < 1;
    }

    @Override
    double strike() {
        double t = (now() - struck) / BLOW;
        return t >= 0 && t < 1 ? t : -1;
    }

    /** The hammer hangs in the air beside the anvil and turns slowly to and fro. */
    @Override
    Vec3[] tool(double time) {
        double a = 0.65 + 0.85 * Math.sin(time * 0.8), sign = mc.player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        Vec3 along = Brush.UP.add(right.scale(0.2)).normalize(), strike = right.scale(-sign * Math.cos(a)).add(front.scale(Math.sin(a)));
        strike = strike.subtract(along.scale(strike.dot(along))).normalize();
        return new Vec3[] {at(0.66, 1.16 + 0.02 * Math.sin(time * 1.6), -0.12), along, strike};
    }

    @Override double blowSeconds() { return BLOW; }

    /** Pulled far back over the shoulder, held for a moment, slammed down so that the whole face lands flat at HIT, and a bounce back up. */
    @Override
    Vec3[] blow(double s, double sign) {
        double turn;
        if (s < RAISE) turn = Maths.lerp(85, BACK - 12, Maths.smoothstep(s / RAISE));
        else if (s < AIM) turn = Maths.lerp(BACK - 12, BACK, (s - RAISE) / (AIM - RAISE)) + 0.8 * Math.sin(s * 90);
        else if (s < HIT) turn = BACK * (1 - Math.pow((s - AIM) / (HIT - AIM), 2.2));
        else turn = s < REST ? 0 : 85 * Maths.smoothstep((s - REST) / (BLOW - REST));
        double a = Math.toRadians(turn), lift = turn / BACK;
        Vec3 flat = right.scale(-sign * 0.84).add(front.scale(-0.54)).normalize();
        Vec3 along = flat.scale(Math.cos(a)).add(0, Math.sin(a), 0), strike = flat.scale(Math.sin(a)).add(0, -Math.cos(a), 0);
        Vec3 fist = at(LAND_X, 1.002 + Hammer.FACE_FORTH * HandScreen.HAMMER + 0.34 * lift, LAND_Z)
                .subtract(flat.scale(Hammer.HEAD * HandScreen.HAMMER + 0.16 * lift));
        return new Vec3[] {fist, along, strike};
    }

    /** Bright streak the head leaves while it comes down. */
    private void streak(Brush b, double s) {
        double sign = mc.player.getMainArm() == HumanoidArm.LEFT ? -1 : 1, fade = 1 - Maths.clamp01((s - HIT) / 0.1);
        if (s < AIM || fade <= 0) return;
        Vec3 last = null;
        for (int i = 0; i < 16; i++) {
            Vec3[] p = blow(Math.clamp(s - i * 0.007, AIM - 0.02, HIT), sign);
            Vec3 head = p[0].add(p[1].scale(Hammer.HEAD * HandScreen.HAMMER)), way = last == null ? Vec3.ZERO : last.subtract(head);
            if (way.length() > 0.002) {
                b.glow(EnchantEffects.WHITE, head.add(way.scale(0.5)), way.normalize(), p[2].cross(p[1]), way.length() / 2, 0.07, (int) (150 * fade * (1 - i / 16.0)) << 24 | 0xFFE6BE);
            }
            last = head;
        }
    }

    @Override
    boolean key(KeyEvent event) { return name.keyPressed(event) || name.canConsumeInput(); }

    @Override
    boolean type(CharacterEvent event) { return name.charTyped(event); }
}
