package pl.tetramus.bettergraphics.client.hands;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.client.EnchantEffects;
import pl.tetramus.bettergraphics.core.Lens;
import pl.tetramus.bettergraphics.core.Maths;

/** The player's inventory as a backpack that floats in front of the camera. Its own coordinates are menu pixels: x to the right, y down, z towards the viewer. */
final class Backpack {
    static final int WIDTH = 236, HEIGHT = 184, TABLE_WIDTH = 212, TABLE_HEIGHT = 92;
    private static final int GRID_X = 37, GRID_Y = 12, HOTBAR_Y = 81, OVERLAP = 6;
    /** Close enough that no block fits between the camera and the pack. */
    private static final double DEPTH = 0.3;
    private static final int[][] PLAYER_TABLE = new int[46][];

    static {
        PLAYER_TABLE[0] = new int[] {172, 26};
        for (int i = 0; i < 4; i++) {
            PLAYER_TABLE[1 + i] = new int[] {100 + i % 2 * 19, 15 + i / 2 * 19};
            PLAYER_TABLE[5 + i] = new int[] {10, 9 + i * 18};
        }
        PLAYER_TABLE[45] = new int[] {83, 63};
    }

    private record Cell(Slot slot, int x, int y, boolean pocket) {}

    private final List<Cell> cells = new ArrayList<>();
    private final boolean side, table;
    private final int top, frameX, frameWidth;
    private Vec3 origin = Vec3.ZERO, right = Vec3.ZERO, down = Vec3.ZERO, normal = Vec3.ZERO;
    private double pixel, swayX, swayY;

    /** With side the pack hangs at the right edge and holds only the player's items; otherwise it is in the middle and carries all slots. */
    Backpack(AbstractContainerMenu menu, Inventory inventory, boolean side) {
        this.side = side;
        table = !side && menu instanceof InventoryMenu;
        int minX = 999, maxX = 0, minY = 999, maxY = 0;
        List<Slot> others = new ArrayList<>();
        for (Slot slot : menu.slots) {
            int i = slot.getContainerSlot();
            if (slot.container == inventory && i < 36) {
                cells.add(new Cell(slot, GRID_X + i % 9 * 18 + 1, (i < 9 ? HOTBAR_Y : GRID_Y + (i / 9 - 1) * 18) + 1, false));
            } else if (table) {
                int[] at = PLAYER_TABLE[slot.index];
                if (at != null) cells.add(new Cell(slot, (WIDTH - TABLE_WIDTH) / 2 + at[0], at[1] - TABLE_HEIGHT + OVERLAP, false));
            } else if (!side) {
                others.add(slot);
                minX = Math.min(minX, slot.x); maxX = Math.max(maxX, slot.x + 16);
                minY = Math.min(minY, slot.y); maxY = Math.max(maxY, slot.y + 16);
            }
        }
        frameWidth = others.isEmpty() ? 0 : maxX - minX + 22;
        frameX = (WIDTH - frameWidth) / 2;
        int frameHeight = others.isEmpty() ? 0 : maxY - minY + 32;
        for (Slot s : others) cells.add(new Cell(s, frameX + 11 + s.x - minX, s.y - minY - frameHeight + 22 + OVERLAP, true));
        top = table ? OVERLAP - TABLE_HEIGHT : others.isEmpty() ? 0 : OVERLAP - frameHeight;
    }

    private static Identifier texture(String name) { return Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/gui/" + name + ".png"); }

    /** Share of the view's width that the pack leaves free on its left. */
    static double free(double halfWidth, double halfHeight) { return 1 - packHalf(halfWidth, halfHeight) / halfWidth; }

    private static double packHalf(double halfWidth, double halfHeight) { return Math.min(0.72 * halfHeight, 0.42 * halfWidth); }

    void aim(Lens lens, double mouseX, double mouseY, double open, double time, double seconds, boolean besideBlock) {
        double ease = 1 - Math.pow(1 - open, 3);
        double w = lens.halfWidth, h = lens.halfHeight, tall = HEIGHT - top;
        double half = packHalf(w, h);
        double size = side ? 2 * half / WIDTH : Math.min(1.86 * h / tall, 1.6 * w / WIDTH);
        size = Math.min(size, 0.0105 * h);
        double x = side ? w - half - 0.03 * h : besideBlock ? Math.max(0, w - size * WIDTH / 2 - 0.12 * h) : 0, y = side ? -0.04 * h : -0.01 * h;
        y += 0.012 * h * Math.sin(time * 1.4) - 0.35 * h * (1 - ease);
        double blend = Maths.approach(9, seconds);
        swayX = Maths.lerp(swayX, mouseX / lens.width - 0.5, blend);
        swayY = Maths.lerp(swayY, mouseY / lens.height - 0.5, blend);
        double yaw = Math.toRadians((side ? -11 : -5) + swayX * 7), pitch = Math.toRadians(-6 + swayY * 6), roll = Math.toRadians(side ? -2 : 0);
        Vec3 r = Brush.vec(lens.right), u = Brush.vec(lens.up), b = Brush.vec(lens.forward).scale(-1);
        Vec3 right = r.scale(Math.cos(yaw)).add(b.scale(-Math.sin(yaw))), n = right.cross(u);
        Vec3 up = u.scale(Math.cos(pitch)).add(n.scale(Math.sin(pitch)));
        right = right.scale(Math.cos(roll)).add(up.scale(Math.sin(roll)));
        up = right.cross(up).cross(right).normalize();
        pixel = size * DEPTH * (0.85 + 0.15 * ease);
        this.right = right;
        down = up.scale(-1);
        normal = right.cross(up);
        Vec3 centre = r.scale(x * DEPTH).add(u.scale(y * DEPTH)).subtract(b.scale(DEPTH));
        origin = centre.subtract(right.scale(WIDTH / 2.0 * pixel)).subtract(down.scale((HEIGHT + top) / 2.0 * pixel));
    }

    Vec3 at(double x, double y, double z) { return origin.add(right.scale(x * pixel)).add(down.scale(y * pixel)).add(normal.scale(z * pixel)); }

    List<Spot> spots() {
        List<Spot> spots = new ArrayList<>();
        for (Cell c : cells) if (c.slot.isActive()) spots.add(Spot.slot(c.slot, at(c.x + 8, c.y + 8, 1), right, down.scale(-1), 9 * pixel, null));
        return spots;
    }

    boolean over(Lens lens, double x, double y) {
        double[][] shape = new double[4][];
        for (int i = 0; i < 4; i++) {
            Vec3 p = at(i == 0 || i == 3 ? 0 : WIDTH, i < 2 ? top : HEIGHT, 0);
            shape[i] = lens.project(p.x, p.y, p.z);
        }
        return Lens.inside(shape, x, y);
    }

    /** Place of the mirror on the table: left, top, right, bottom on the screen, or null. */
    int[] mirror(Lens lens) {
        if (!table) return null;
        int x = (WIDTH - TABLE_WIDTH) / 2, y = OVERLAP - TABLE_HEIGHT;
        Vec3 a = at(x + 38, y + 10, 2), b = at(x + 72, y + 78, 2);
        double[] p = lens.project(a.x, a.y, a.z), q = lens.project(b.x, b.y, b.z);
        return p == null || q == null ? null : new int[] {(int) p[0], (int) p[1], (int) q[0], (int) q[1]};
    }

    private void layer(Brush b, String name, double x, double y, double w, double h, double z, int color) {
        b.picture(texture(name), at(x, y, z), right.scale(w * pixel), down.scale(h * pixel), 0, 0, 1, 1, color);
    }

    private void slice(Brush b, double x, double y, double w, double h, double z) {
        double[] xs = {x, x + 12, x + w - 12, x + w}, ys = {y, y + 12, y + h - 12, y + h};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            b.picture(texture("frame"), at(xs[i], ys[j], z), right.scale((xs[i + 1] - xs[i]) * pixel), down.scale((ys[j + 1] - ys[j]) * pixel),
                    i / 3.0, j / 3.0, (i + 1) / 3.0, (j + 1) / 3.0, -1);
        }
    }

    void draw(Brush b, Component title, Spot hover, HandScreen<?> screen) {
        for (int i = 4; i > 0; i--) layer(b, "pack_back", 0, 0, WIDTH, HEIGHT, -16 - i * 1.6, 0xFF7A6A66);
        layer(b, "pack_back", 0, 0, WIDTH, HEIGHT, -16, -1);
        for (int i = 6; i > 0; i--) layer(b, "pack_front", 0, 0, WIDTH, HEIGHT, -i * 2.2, 0xFF8A7466);
        if (table) {
            double x = (WIDTH - TABLE_WIDTH) / 2.0, y = OVERLAP - TABLE_HEIGHT;
            for (int i = 3; i > 0; i--) layer(b, "table", x, y, TABLE_WIDTH, TABLE_HEIGHT, -1 - i * 1.5, 0xFF7A5A48);
            layer(b, "table", x, y, TABLE_WIDTH, TABLE_HEIGHT, -1, -1);
        } else if (frameWidth > 0) {
            double h = OVERLAP - top;
            for (int i = 3; i > 0; i--) {
                b.picture(texture("frame"), at(frameX, top, -1 - i * 1.5), right.scale(frameWidth * pixel), down.scale(h * pixel), 0, 0, 1, 1, 0xFF6A4A3A);
            }
            slice(b, frameX, top, frameWidth, h, -1);
            b.text(title.getVisualOrderText(), at(frameX + 12, top + 9, 0.4), right, down.scale(-1), pixel, 0xFFFFE9C9, true);
        }
        layer(b, "pack_front", 0, 0, WIDTH, HEIGHT, 0, -1);
        layer(b, "pack_gear", 0, 0, WIDTH, HEIGHT, 4, -1);
        for (Cell c : cells) {
            if (!c.slot.isActive()) continue;
            if (c.pocket) layer(b, "slot", c.x - 1, c.y - 1, 18, 18, -0.6, -1);
            boolean hovered = hover != null && hover.slot() == c.slot;
            Identifier empty = c.slot.getNoItemIcon();
            ItemStack stack = screen.shown(c.slot);
            if (stack.isEmpty() && empty != null) {
                b.picture(Identifier.fromNamespaceAndPath(empty.getNamespace(), "textures/gui/sprites/" + empty.getPath() + ".png"), at(c.x, c.y, 0.5),
                        right.scale(16 * pixel), down.scale(16 * pixel), 0, 0, 1, 1, 0xFFB88A6A);
            }
            if (hovered || screen.spreading(c.slot)) b.glow(EnchantEffects.WHITE, at(c.x + 8, c.y + 8, 0.3), right, down, 8 * pixel, 8 * pixel, 0x60FFE2B8);
            if (stack.isEmpty()) continue;
            double pop = screen.fresh(c.slot);
            // Everything stays close to the cloth, or it would slide out of its pocket when seen at an angle.
            double size = (hovered ? 14.8 : 13.8) * (1 - 0.4 * pop);
            b.icon(stack, at(c.x + 8, c.y + 8, 1.2), right, down.scale(-1), size * pixel);
            decorate(b, stack, c.x, c.y, 2.2);
        }
    }

    private void decorate(Brush b, ItemStack stack, int x, int y, double z) {
        if (stack.isBarVisible()) {
            b.picture(EnchantEffects.WHITE, at(x + 2, y + 13, z), right.scale(13 * pixel), down.scale(2 * pixel), 0, 0, 1, 1, 0xFF000000);
            b.picture(EnchantEffects.WHITE, at(x + 2, y + 13, z + 0.2), right.scale(stack.getBarWidth() * pixel), down.scale(pixel), 0, 0, 1, 1, 0xFF000000 | stack.getBarColor());
        }
        if (stack.getCount() == 1) return;
        String count = Integer.toString(stack.getCount());
        double size = 0.85, w = Minecraft.getInstance().font.width(count) * size;
        b.text(Component.literal(count).getVisualOrderText(), at(x + 16 - w, y + 9.3, z), right, down.scale(-1), size * pixel, -1, true);
    }
}
