package pl.tetramus.bettergraphics.client.hands;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Everything the stone can become floats in arcs above the saw; a click cuts one piece, with shift the whole stack. */
final class StonecutterScene extends Scene {
    private static final int ROW = 9;
    private int wanted = -1, patience;
    private boolean all;

    StonecutterScene(LocalPlayer player, BlockPos pos, Direction facing) { super(pos, side(player, pos, facing.getAxis())); }

    private StonecutterMenu menu() { return (StonecutterMenu) screen.getMenu(); }

    @Override double[] view() { return new double[] {0, 1.5, 1.28, 0, 0.84, 0}; }

    private ItemStack result(int i) {
        return menu().getVisibleRecipes().entries().get(i).recipe().optionDisplay().resolveForFirstStack(SlotDisplayContext.fromLevel(mc.level));
    }

    @Override
    List<Spot> spots() {
        List<Spot> spots = new ArrayList<>();
        spots.add(Spot.slot(slot(0), at(0, 0.565, 0.3), right, front.scale(-1), 0.15, "cutter.input"));
        int n = slot(0).hasItem() ? menu().getNumberOfVisibleRecipes() : 0, rows = (n + ROW - 1) / ROW;
        for (int i = 0; i < n; i++) {
            int row = i / ROW, count = Math.min(ROW, n - row * ROW);
            double t = count == 1 ? 0.5 : (double) (i % ROW) / (count - 1), spread = Math.min(1, 0.35 + count * 0.09);
            double a = Math.PI * (0.5 + (0.5 - t) * 0.94 * spread), radius = 0.62 + row * (rows > 3 ? 0.13 : 0.19);
            Vec3 at = at(Math.cos(a) * radius, 0.74 + Math.sin(a) * radius * 0.66, -0.1 - row * 0.08);
            spots.add(Spot.option(i, at, right, Brush.UP, 0.085));
        }
        return spots;
    }

    @Override
    void draw(Brush b, @Nullable Spot hover) {
        for (Spot s : spots()) {
            if (s.slot() != null) {
                outline(b, s, hover);
                item(b, s, 0.24, hover);
                continue;
            }
            boolean hovered = s.same(hover);
            double turn = hovered ? b.time * 2.2 : 0.5 + s.option() * 0.35 + Math.sin(b.time * 0.9 + s.option()) * 0.25;
            Vec3 r = right.scale(Math.cos(turn)).add(front.scale(Math.sin(turn))), at = s.at().add(0, 0.01 * Math.sin(b.time * 2 + s.option()), 0);
            ItemStack stack = result(s.option());
            if (hovered) b.glow(Brush.DISC, at.subtract(front.scale(0.12)), b.camRight, b.camUp, 0.13, 0.13, 0x50FFFFFF);
            b.item(stack, at, r, Brush.UP, hovered ? 0.19 : 0.14);
            if (stack.getCount() > 1) b.centred(Component.literal("×" + stack.getCount()), at.add(b.camRight.scale(0.1)).add(b.camUp.scale(-0.075)).add(b.camBack.scale(0.1)), b.camRight, b.camUp, 0.0055, -1);
        }
    }

    @Override
    boolean click(Spot spot, MouseButtonEvent event) {
        if (spot.option() < 0) return false;
        ItemStack carried = menu().getCarried(), result = result(spot.option());
        boolean fits = carried.isEmpty() || ItemStack.isSameItemSameComponents(carried, result) && carried.getCount() + result.getCount() <= carried.getMaxStackSize();
        if (!fits && !event.hasShiftDown()) return true;
        if (menu().getSelectedRecipeIndex() != spot.option() && menu().clickMenuButton(mc.player, spot.option())) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1));
            mc.gameMode.handleInventoryButtonClick(menu().containerId, spot.option());
        }
        wanted = spot.option();
        all = event.hasShiftDown();
        patience = 40;
        return true;
    }

    /** The server may need a moment to put the chosen piece into the result slot. */
    @Override
    void tick() {
        if (wanted < 0) return;
        if (--patience <= 0 || menu().getSelectedRecipeIndex() != wanted || !slot(0).hasItem()) {
            wanted = -1;
        } else if (slot(1).hasItem()) {
            wanted = -1;
            screen.click(slot(1), all ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
        }
    }

    @Override
    List<Component> tooltip(Spot spot) {
        if (spot.option() < 0) return super.tooltip(spot);
        List<Component> lines = new ArrayList<>(List.of(result(spot.option()).getHoverName()));
        lines.add(text("cutter.how").copy().withStyle(net.minecraft.ChatFormatting.GRAY));
        return lines;
    }
}
