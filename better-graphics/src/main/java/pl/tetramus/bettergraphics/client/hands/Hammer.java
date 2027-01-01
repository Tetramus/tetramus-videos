package pl.tetramus.bettergraphics.client.hands;

import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.BetterGraphics;

/** The mod's own smith's hammer, built from boxes: steel head, golden bands, a rune gem and a wooden handle. */
final class Hammer {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/fx/hammer.png");
    /** Left and right edge of each material in the texture, in pixels of 112. */
    private static final int[] STEEL = {0, 32}, FACE = {32, 48}, GOLD = {48, 64}, WOOD = {64, 80}, LEATHER = {80, 96}, GEM = {96, 112};

    private final Brush brush;
    private final Vec3 fist, along, strike, side;

    /** The handle points along; the head hits in the direction of strike. */
    private Hammer(Brush brush, Vec3 fist, Vec3 along, Vec3 strike) {
        this.brush = brush;
        this.fist = fist;
        this.along = along;
        this.strike = strike;
        side = strike.cross(along);
    }

    static void draw(Brush b, Vec3 fist, Vec3 along, Vec3 strike) {
        Hammer h = new Hammer(b, fist, along, strike);
        h.box(0.15, 0, 0.21, 0.017, 0.017, WOOD, WOOD);
        h.box(0, 0, 0.075, 0.021, 0.021, LEATHER, LEATHER);
        h.box(-0.085, 0, 0.014, 0.027, 0.027, GOLD, GOLD);
        h.box(0.085, 0, 0.009, 0.025, 0.025, GOLD, GOLD);
        h.box(0.345, 0, 0.066, 0.105, 0.062, STEEL, FACE);
        for (int s = -1; s <= 1; s += 2) {
            h.box(0.345, s * 0.088, 0.072, 0.013, 0.068, GOLD, GOLD);
            h.box(0.345, s * 0.128, 0.077, 0.027, 0.073, STEEL, FACE);
        }
        h.box(0.345, 0, 0.034, 0.034, 0.068, GEM, GOLD);
        h.box(0.42, 0, 0.012, 0.028, 0.028, GOLD, GOLD);
    }

    /** Box at a height on the handle, moved by forth towards the strike; then half sizes along the handle, the strike and sideways. */
    private void box(double height, double forth, double a, double s, double w, int[] sides, int[] ends) {
        Vec3 c = fist.add(along.scale(height)).add(strike.scale(forth)), x = strike.scale(s), y = along.scale(a), z = side.scale(w);
        for (int i = -1; i <= 1; i += 2) {
            face(c, z.scale(i), x.scale(i), y, sides);
            face(c, x.scale(i), z.scale(-i), y, ends);
            face(c, y.scale(i), x, z.scale(-i), ends);
        }
    }

    private void face(Vec3 centre, Vec3 out, Vec3 right, Vec3 up, int[] part) {
        Vec3 n = out.normalize();
        double lit = 0.74 + 0.2 * n.y + 0.14 * n.dot(brush.camBack) - 0.08 * n.dot(brush.camRight);
        int v = (int) (255 * Math.clamp(lit, 0.4, 1));
        brush.picture(TEXTURE, centre.add(out).subtract(right).add(up), right.scale(2), up.scale(-2), part[0] / 112.0, 0, part[1] / 112.0, 1, 0xFF000000 | v << 16 | v << 8 | v);
    }
}
