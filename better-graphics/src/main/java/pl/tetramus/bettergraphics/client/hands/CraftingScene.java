package pl.tetramus.bettergraphics.client.hands;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Items lie on the table's own 3 x 3 grid; the result floats behind it. */
final class CraftingScene extends Scene {
    private static final double CELL = 3 / 16.0;

    CraftingScene(LocalPlayer player, BlockPos pos) { super(pos, side(player, pos, null)); }

    @Override double[] view() { return new double[] {0, 1.95, 1.05, 0, 1.06, -0.03}; }

    @Override double surface() { return 1.03; }

    @Override
    List<Spot> spots() {
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            spots.add(Spot.slot(slot(1 + i), at((i % 3 - 1) * CELL, 1.002, (i / 3 - 1) * CELL), right, front.scale(-1), CELL / 2, null));
        }
        spots.add(Spot.slot(slot(0), at(0, 1.27, -0.45), right, Brush.UP, 0.15, "result"));
        return spots;
    }

    @Override
    void draw(Brush b, @Nullable Spot hover) {
        for (Spot s : spots()) {
            if (s.slot().index > 0) {
                outline(b, s, hover);
                item(b, s, CELL * 0.92, hover);
            } else if (s.slot().hasItem()) {
                double turn = Math.sin(b.time * 1.3) * 0.35, big = s.same(hover) ? 0.36 : 0.3;
                Vec3 r = right.scale(Math.cos(turn)).add(front.scale(Math.sin(turn))), at = s.at().add(0, 0.015 * Math.sin(b.time * 2), 0);
                b.glow(Brush.RUNE, at.subtract(front.scale(0.12)), b.camRight, b.camUp, big * 0.75, big * 0.75, s.same(hover) ? 0xB0FFD27A : 0x70FFD27A);
                b.glow(Brush.DISC, at.subtract(front.scale(0.13)), b.camRight, b.camUp, big * 0.74, big * 0.74, 0x40301408);
                b.item(s.slot().getItem(), at, r, Brush.UP, big);
                if (s.slot().getItem().getCount() > 1) {
                    b.centred(net.minecraft.network.chat.Component.literal("×" + s.slot().getItem().getCount()), at.add(b.camRight.scale(0.22)).add(b.camUp.scale(-0.1)), b.camRight, b.camUp, 0.008, -1);
                }
            }
        }
    }
}
