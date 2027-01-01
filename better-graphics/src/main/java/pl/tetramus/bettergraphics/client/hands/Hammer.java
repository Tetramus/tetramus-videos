package pl.tetramus.bettergraphics.client.hands;

import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.BetterGraphics;

/** The mod's own smith's hammer, built from boxes: steel head, golden bands, a rune gem and a wooden handle. */
final class Hammer {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/fx/hammer.png");
    /** Left and right edge of each material in the texture, in pixels of 112. */
    private static final int[] STEEL = {0, 32}, FACE = {32, 48}, GOLD = {48, 64}, WOOD = {64, 80}, LEATHER = {80, 96}, GEM = {96, 112};

    /** Height of the head on the handle and the distance of its face from the handle, before scaling. */
    static final double HEAD = 0.345, FACE_FORTH = 0.17;

    private final Brush brush;
    private final Vec3 fist, along, strike, side;
    private final double scale;

    /** The handle points along; the head hits in the direction of strike. */
    private Hammer(Brush brush, Vec3 fist, Vec3 along, Vec3 strike, double scale) {
        this.scale = scale;
        this.brush = brush;
        this.fist = fist;
        this.along = along;
        this.strike = strike;
        side = strike.cross(along);
    }

    static void draw(Brush b, Vec3 fist, Vec3 along, Vec3 strike, double scale) {
        Hammer h = new Hammer(b, fist, along, strike, scale);
        h.box(0.15, 0, 0.21, 0.017, 0.017, WOOD, WOOD);
        h.box(0, 0, 0.075, 0.021, 0.021, LEATHER, LEATHER);
        h.box(-0.085, 0, 0.014, 0.027, 0.027, GOLD, GOLD);
        h.box(0.085, 0, 0.009, 0.025, 0.025, GOLD, GOLD);
        // Three boxes through each other give the head bevelled edges.
        h.box(0.345, 0, 0.062, 0.1, 0.062, STEEL, FACE);
        h.box(0.345, 0, 0.076, 0.096, 0.044, STEEL, FACE);
        h.box(0.345, 0, 0.044, 0.096, 0.076, STEEL, FACE);
        for (int s = -1; s <= 1; s += 2) {
            h.box(0.345, s * 0.075, 0.084, 0.014, 0.066, GOLD, GOLD);
            h.box(0.345, s * 0.075, 0.066, 0.014, 0.084, GOLD, GOLD);
            h.box(0.345, s * 0.122, 0.088, 0.03, 0.07, STEEL, FACE);
            h.box(0.345, s * 0.122, 0.07, 0.03, 0.088, STEEL, FACE);
            h.box(0.345, s * 0.158, 0.064, 0.012, 0.064, FACE, FACE);
        }
        h.box(0.345, 0, 0.034, 0.034, 0.086, GEM, GOLD);
        h.box(0.435, 0, 0.012, 0.028, 0.028, GOLD, GOLD);
    }

    /** Box at a height on the handle, moved by forth towards the strike; then half sizes along the handle, the strike and sideways. */
    private void box(double height, double forth, double a, double s, double w, int[] sides, int[] ends) {
        Vec3 c = fist.add(along.scale(height * scale)).add(strike.scale(forth * scale)), x = strike.scale(s * scale), y = along.scale(a * scale), z = side.scale(w * scale);
        for (int i = -1; i <= 1; i += 2) {
            face(c, z.scale(i), x.scale(i), y, sides);
            face(c, x.scale(i), z.scale(-i), y, ends);
            face(c, y.scale(i), x, z.scale(-i), ends);
        }
    }

    private void face(Vec3 centre, Vec3 out, Vec3 right, Vec3 up, int[] part) {
        Vec3 n = out.normalize();
        double lit = 0.62 + 0.3 * n.y + 0.14 * n.dot(brush.camBack) - 0.22 * n.dot(brush.camRight);
        int v = (int) (255 * Math.clamp(lit, 0.3, 1));
        brush.picture(TEXTURE, centre.add(out).subtract(right).add(up), right.scale(2), up.scale(-2), part[0] / 112.0, 0, part[1] / 112.0, 1, 0xFF000000 | v << 16 | v << 8 | v);
    }
}
