package pl.tetramus.bettergraphics.client.hands;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pl.tetramus.bettergraphics.core.Lens;

/** A square place under the cursor: a slot, or an option (slot is null) with its index. Positions are relative to the camera for the backpack and in the world for blocks. */
record Spot(@Nullable Slot slot, int option, Vec3 at, Vec3 right, Vec3 up, double half, @Nullable String hint) {
    static Spot slot(Slot slot, Vec3 at, Vec3 right, Vec3 up, double half, @Nullable String hint) { return new Spot(slot, -1, at, right, up, half, hint); }

    static Spot option(int option, Vec3 at, Vec3 right, Vec3 up, double half) { return new Spot(null, option, at, right, up, half, null); }

    Vec3 normal() { return right.cross(up); }

    boolean hit(Lens lens, Vec3 eye, double x, double y) {
        double[][] corners = new double[4][];
        for (int i = 0; i < 4; i++) {
            Vec3 p = at.subtract(eye).add(right.scale(i == 0 || i == 3 ? -half : half)).add(up.scale(i < 2 ? half : -half));
            corners[i] = lens.project(p.x, p.y, p.z);
        }
        return Lens.inside(corners, x, y);
    }

    /** Several options can share a spot's look only if they are the same place in the menu. */
    boolean same(@Nullable Spot o) { return o != null && slot == o.slot && option == o.option; }
}
