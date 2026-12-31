package pl.tetramus.bettergraphics.client.hands;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import org.jspecify.annotations.Nullable;
import pl.tetramus.bettergraphics.client.EnchantEffects;

/** Food goes into the upper opening, fuel into the fire below; the finished item waits at the right. */
final class FurnaceScene extends Scene {
    FurnaceScene(BlockPos pos, Direction facing) { super(pos, facing(facing)); }

    @Override double[] view() { return new double[] {0, 0.72, 1.62, 0, 0.5, 0.5}; }

    @Override
    List<Spot> spots() {
        List<Spot> spots = new ArrayList<>();
        spots.add(Spot.slot(slot(0), at(-0.15, 0.69, 0.53), right, Brush.UP, 0.13, "furnace.input"));
        spots.add(Spot.slot(slot(2), at(0.16, 0.69, 0.53), right, Brush.UP, 0.13, "furnace.result"));
        spots.add(Spot.slot(slot(1), at(0, 0.2, 0.53), right, Brush.UP, 0.16, "furnace.fuel"));
        return spots;
    }

    @Override
    void draw(Brush b, @Nullable Spot hover) {
        for (Spot s : spots()) {
            outline(b, s, hover);
            item(b, s, 0.23, hover);
        }
        AbstractFurnaceMenu menu = (AbstractFurnaceMenu) screen.getMenu();
        if (menu.isLit() || menu.getBurnProgress() > 0) {
            double done = menu.getBurnProgress(), y = 0.485, half = 0.3;
            b.glow(EnchantEffects.WHITE, at(0, y, 0.508), right, Brush.UP, half + 0.008, 0.02, 0xC0201410);
            b.glow(EnchantEffects.WHITE, at(half * (done - 1), y, 0.512), right, Brush.UP, half * done, 0.012, 0xFFFFC94A);
        }
    }

    @Override
    List<Component> tooltip(Spot spot) {
        List<Component> lines = super.tooltip(spot);
        AbstractFurnaceMenu menu = (AbstractFurnaceMenu) screen.getMenu();
        if (spot.slot() == slot(0) && spot.slot().hasItem()) lines.add(text("furnace.progress", Math.round(menu.getBurnProgress() * 100)));
        return lines;
    }
}
