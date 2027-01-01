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
    private static final int FIRE_TICKS = 46;
    private final int[] counts = {-1, -1, -1};
    private boolean lit;
    private int fire;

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
    void tick() {
        boolean first = counts[0] < 0, burning = ((AbstractFurnaceMenu) screen.getMenu()).isLit();
        if (more(0) && !first) sound("furnace_put", 0.7, 1);
        if (more(1) && !first) sound("furnace_fuel", 0.8, 1);
        if (more(2) && !first) sound("furnace_done", 0.6, 1);
        if (burning && !lit && !first) sound("furnace_ignite", 0.8, 1);
        // Overlapping pieces make one steady fire.
        fire = burning ? lit || first ? fire - 1 : 12 : 0;
        if (burning && fire <= 0) {
            sound("furnace_fire", 0.6, 0.94 + mc.player.getRandom().nextDouble() * 0.12);
            fire = FIRE_TICKS;
        }
        lit = burning;
    }

    private boolean more(int i) {
        int old = counts[i];
        counts[i] = slot(i).getItem().getCount();
        return counts[i] > old;
    }

    @Override
    List<Component> tooltip(Spot spot) {
        List<Component> lines = super.tooltip(spot);
        AbstractFurnaceMenu menu = (AbstractFurnaceMenu) screen.getMenu();
        if (spot.slot() == slot(0) && spot.slot().hasItem()) lines.add(text("furnace.progress", Math.round(menu.getBurnProgress() * 100)));
        return lines;
    }
}
