package pl.tetramus.bettergraphics.client.hands;

import java.util.Random;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.client.EnchantEffects;
import pl.tetramus.bettergraphics.core.Maths;

/** What a hammer blow looks like: a flash, waves over the metal, flying sparks and a glowing spot. */
final class Impact {
    private static final Identifier RING = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/fx/ring.png");
    private static final Identifier FLARE = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/fx/flare.png");
    private static final int SPARKS = 46;
    private static final double SECONDS = 1.1, GRAVITY = 5.5;

    private Impact() {}

    /** Draws the blow some seconds after it landed; the same seed always gives the same sparks. */
    static void draw(Brush b, Vec3 at, Vec3 right, Vec3 front, double age, long seed) {
        if (age < 0 || age > SECONDS) return;
        double cool = 1 - age / SECONDS;
        b.glow(FLARE, at, right, front.scale(-1), 0.3, 0.3, color(0.75 * cool * cool, cool));
        for (int i = 0; i < 2; i++) {
            double t = (age - i * 0.07) / 0.38;
            if (t <= 0 || t >= 1) continue;
            double size = 0.12 + (0.62 - i * 0.16) * (1 - (1 - t) * (1 - t));
            b.glow(RING, at.add(0, 0.004 + i * 0.003, 0), right, front.scale(-1), size, size, (int) (230 * (1 - t)) << 24 | (i == 0 ? 0xFFF1D0 : 0xFF9C3A));
        }
        double flash = 1 - age / 0.16;
        if (flash > 0) {
            Vec3 middle = at.add(0, 0.05, 0).add(b.camBack.scale(0.2));
            for (int i = 0; i < 2; i++) b.glow(FLARE, middle, b.camRight, b.camUp, 0.75 - 0.25 * flash - i * 0.3, 0.75 - 0.25 * flash - i * 0.3, (int) ((i == 0 ? 130 : 230) * flash * flash) << 24 | (i == 0 ? 0xFFC766 : 0xFFFBEA));
            b.glow(RING, middle, b.camRight, b.camUp, 0.12 + 0.34 * (1 - flash), 0.12 + 0.34 * (1 - flash), (int) (150 * flash) << 24 | 0xFFD890);
        }
        Random random = new Random(seed);
        for (int i = 0; i < SPARKS; i++) {
            double a = random.nextDouble() * Math.PI * 2, out = 0.5 + random.nextDouble() * 1.7, up = 0.5 + random.nextDouble() * 2.1;
            double life = 0.35 + random.nextDouble() * 0.6, wide = 0.004 + random.nextDouble() * 0.004, t = age / life;
            if (t >= 1) continue;
            Vec3 side = right.scale(Math.cos(a)).add(front.scale(Math.sin(a)));
            Vec3 speed = side.scale(out).add(0, up - GRAVITY * age, 0);
            Vec3 p = at.add(side.scale(0.13 + out * age)).add(0, up * age - GRAVITY * age * age / 2, 0), way = speed.normalize();
            b.glow(EnchantEffects.WHITE, p, way, way.cross(b.camBack).normalize(), 0.012 + 0.014 * speed.length() * (1 - t), wide * (1 - t * 0.6), color(1 - t * t, 1 - t));
        }
    }

    /** From dark red over orange to nearly white with the heat. */
    private static int color(double alpha, double heat) {
        int g = (int) (255 * Maths.clamp01(0.15 + heat * 0.95)), blue = (int) (255 * Maths.clamp01(heat * 1.7 - 0.8));
        return (int) (255 * Maths.clamp01(alpha)) << 24 | 0xFF0000 | g << 8 | blue;
    }
}
