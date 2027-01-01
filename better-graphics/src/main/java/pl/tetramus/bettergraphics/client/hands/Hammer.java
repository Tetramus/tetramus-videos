package pl.tetramus.bettergraphics.client.hands;

import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.BetterGraphics;

/** The mod's own blacksmith's hammer in the game's style: an iron block with a narrow back on a stick, made of whole pixels. */
final class Hammer {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/fx/hammer.png");
    /** Edge of one pixel before scaling, in blocks. */
    private static final double PIXEL = 0.056;
    /** Height of the head on the handle and the distance of its face from the handle, before scaling. */
    static final double HEAD = 0.345, FACE_FORTH = 2.5 * PIXEL;
    /** Places in the texture: left, top, right, bottom in pixels of 16. */
    private static final int[] BLOCK_SIDE = {0, 0, 4, 3}, BLOCK_TOP = {4, 0, 8, 3}, BLOCK_FACE = {8, 0, 11, 3},
            BACK_SIDE = {0, 4, 2, 5}, BACK_TOP = {4, 4, 6, 7}, BACK_END = {8, 4, 11, 5}, HANDLE = {12, 0, 13, 10}, HANDLE_END = {13, 0, 14, 1};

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
        h.box(HEAD - 2.9 * PIXEL, 0, 10, 1, 1, HANDLE, HANDLE, HANDLE_END);
        h.box(HEAD, 0.5, 3, 4, 3, BLOCK_SIDE, BLOCK_FACE, BLOCK_TOP);
        h.box(HEAD, -2.5, 1, 2, 3, BACK_SIDE, BACK_END, BACK_TOP);
    }

    /** Box at a height on the handle, moved by some pixels towards the strike; then its size in pixels along the handle, the strike and sideways. */
    private void box(double height, double forth, int a, int s, int w, int[] sides, int[] ends, int[] tops) {
        double half = PIXEL * scale / 2;
        Vec3 c = fist.add(along.scale(height * scale)).add(strike.scale(forth * PIXEL * scale)), x = strike.scale(s * half), y = along.scale(a * half), z = side.scale(w * half);
        for (int i = -1; i <= 1; i += 2) {
            face(c, z.scale(i), x.scale(i), y, sides);
            face(c, x.scale(i), z.scale(-i), y, ends);
            face(c, y.scale(i), x, z.scale(-i), tops);
        }
    }

    private void face(Vec3 centre, Vec3 out, Vec3 right, Vec3 up, int[] part) {
        Vec3 n = out.normalize();
        double lit = 0.76 + 0.22 * n.y + 0.12 * n.dot(brush.camBack) - 0.14 * n.dot(brush.camRight);
        int v = (int) (255 * Math.clamp(lit, 0.45, 1));
        brush.picture(TEXTURE, centre.add(out).subtract(right).add(up), right.scale(2), up.scale(-2), part[0] / 16.0, part[1] / 16.0, part[2] / 16.0, part[3] / 16.0, 0xFF000000 | v << 16 | v << 8 | v);
    }
}
