package pl.tetramus.bettergraphics.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pl.tetramus.bettergraphics.core.CameraPose;
import pl.tetramus.bettergraphics.core.Debris;
import pl.tetramus.bettergraphics.core.Maths;

/**
 * Pixelated fireball, shock wave, smoke and flying block fragments for explosions.
 *
 * <p>The server announces an explosion just before it removes the blocks. Blocks that vanish near a fresh blast become fragments.
 */
public final class Blasts {
    private static final int BLAST_LIMIT = 24, PIECE_LIMIT = 600, PIECES_PER_BLAST = 190;
    private static final double REMOVAL_SECONDS = 0.5, FIRE_SECONDS = 0.42, WAVE_SECONDS = 0.55, SHAKE_SECONDS = 0.6, STREAK_SECONDS = 0.3;

    private record Puff(Vec3 start, Vec3 speed, double size, double born, double life, int shade) {}

    private record Removed(BlockPos pos, BlockState state) {}

    private static final class Blast {
        final Vec3 at;
        final double radius, born, light;
        /** Blocks removed since the last frame. */
        final List<Removed> removed = new ArrayList<>();
        final List<Puff> puffs = new ArrayList<>();
        final List<Vec3> streaks = new ArrayList<>();

        Blast(Vec3 at, double radius, double born, double light) {
            this.at = at; this.radius = radius; this.born = born; this.light = light;
        }
    }

    private static final class Piece {
        final Debris body;
        final BlockState state;
        final BlockPos origin;
        final Vector3f axis;

        Piece(Debris body, BlockState state, BlockPos origin, Vector3f axis) {
            this.body = body; this.state = state; this.origin = origin; this.axis = axis;
        }
    }

    private static final List<Blast> BLASTS = new ArrayList<>();
    private static final List<Piece> PIECES = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static final double JOLT_SECONDS = 0.35;
    private static double clock, jolt, jolted = -10;
    private static long last;

    private Blasts() {}

    public static void reset() {
        BLASTS.clear();
        PIECES.clear();
    }

    /** True where this mod replaces the vanilla look. Wind charges and explosions in water keep theirs. */
    public static boolean replaces(ClientLevel level, Vec3 at, ParticleOptions particle) {
        return Settings.get().blasts && (particle.getType() == ParticleTypes.EXPLOSION || particle.getType() == ParticleTypes.EXPLOSION_EMITTER)
                && !level.getFluidState(BlockPos.containing(at)).is(FluidTags.WATER);
    }

    public static void explode(ClientLevel level, Vec3 at, float power) {
        double radius = Math.max(1.2, Math.min(9, power * 0.95));
        BlockPos above = BlockPos.containing(at.add(0, 1, 0));
        double light = Math.max(0.4, Math.min(1, level.getMaxLocalRawBrightness(above) / 13.0));
        Blast b = new Blast(at, radius, clock, light);
        int puffs = (int) (8 + radius * 2);
        for (int i = 0; i < puffs; i++) {
            Vec3 way = direction();
            b.puffs.add(new Puff(at.add(way.scale(radius * 0.45)), new Vec3(way.x * radius * 0.35, 0.8 + RANDOM.nextDouble() * 1.8, way.z * radius * 0.35),
                    radius * (0.09 + RANDOM.nextDouble() * 0.12), clock + 0.06 + RANDOM.nextDouble() * 0.15, 0.9 + RANDOM.nextDouble() * 1.1, 120 + RANDOM.nextInt(60)));
        }
        for (int i = 0; i < 9; i++) b.streaks.add(direction());
        if (BLASTS.size() >= BLAST_LIMIT) BLASTS.removeFirst();
        BLASTS.add(b);
    }

    private static Vec3 direction() {
        return new Vec3(RANDOM.nextGaussian(), Math.abs(RANDOM.nextGaussian()), RANDOM.nextGaussian()).normalize();
    }

    /** Called when the server changes a block. */
    public static void changed(ClientLevel level, BlockPos pos, BlockState now) {
        if (BLASTS.isEmpty() || !Settings.get().blasts || !now.isAir() && !now.is(Blocks.FIRE)) return;
        BlockState old = level.getBlockState(pos);
        if (old.isAir() || old.is(Blocks.TNT) || old.is(Blocks.FIRE) || old.getRenderShape() != RenderShape.MODEL) return;
        Vec3 centre = Vec3.atCenterOf(pos);
        Blast blast = null;
        for (Blast b : BLASTS) {
            double reach = b.radius * 2.2 + 1;
            if (clock - b.born < REMOVAL_SECONDS && b.at.distanceToSqr(centre) < reach * reach) blast = b;
        }
        if (blast != null) blast.removed.add(new Removed(pos.immutable(), old));
    }

    /** Shares the fragments of a blast evenly between its blocks. */
    private static void shatter(Blast b) {
        double each = Math.min(2.5, (double) PIECES_PER_BLAST / Math.max(1, b.removed.size())) * Settings.get().blastDebris;
        for (Removed r : b.removed) {
            for (int i = (int) (each + RANDOM.nextDouble()); i > 0; i--) launch(b, Vec3.atCenterOf(r.pos), r.state, r.pos);
        }
        b.removed.clear();
    }

    private static void launch(Blast b, Vec3 centre, BlockState state, BlockPos origin) {
        Vec3 way = centre.subtract(b.at);
        double far = way.length();
        way = far < 0.1 ? direction() : way.scale(1 / far);
        // The ground sends the lower half of the blast upwards.
        way = new Vec3(way.x, Math.abs(way.y) * 0.7 + 0.95, way.z).add(direction().scale(0.45)).normalize();
        double speed = (8 + RANDOM.nextDouble() * 10) * Math.sqrt(b.radius / 3.8) * Math.max(0.5, 1.2 - far / (b.radius * 2.5));
        double size = RANDOM.nextInt(5) < 2 ? 0.32 + RANDOM.nextDouble() * 0.26 : 0.12 + RANDOM.nextDouble() * 0.16;
        Vec3 at = centre.add((RANDOM.nextDouble() - 0.5) * 0.6, (RANDOM.nextDouble() - 0.5) * 0.6, (RANDOM.nextDouble() - 0.5) * 0.6);
        Debris body = new Debris(at.x, at.y, at.z, way.x * speed, way.y * speed, way.z * speed, size,
                1.4 + RANDOM.nextDouble() * 1.6, (5 + RANDOM.nextDouble() * 9) * (RANDOM.nextBoolean() ? 1 : -1));
        if (PIECES.size() >= PIECE_LIMIT) PIECES.removeFirst();
        PIECES.add(new Piece(body, state, origin, new Vector3f((float) RANDOM.nextGaussian(), (float) RANDOM.nextGaussian(), 0.3f).normalize()));
    }

    /** Shakes the camera once, as a blow nearby does. */
    public static void jolt(double power) {
        jolt = power;
        jolted = clock;
    }

    /** Small, quickly fading camera shake. */
    public static CameraPose shake(CameraPose p) {
        if (!Settings.get().blastShake) return p;
        double calm = Math.max(0, 1 - (clock - jolted) / JOLT_SECONDS), power = jolt * calm * calm;
        for (Blast b : BLASTS) {
            double age = (clock - b.born) / SHAKE_SECONDS;
            double near = 1 - b.at.distanceTo(new Vec3(p.x(), p.y(), p.z())) / (b.radius * 8);
            if (age < 1 && near > 0) power = Math.max(power, near * (1 - age) * (1 - age) * Math.min(1.3, b.radius / 3.8));
        }
        return power == 0 ? p : new CameraPose(p.x(), p.y(), p.z(), p.yaw() + 1.7 * power * Math.sin(clock * 43), p.pitch() + 1.5 * power * Math.sin(clock * 57 + 1));
    }

    public static void submit(SubmitNodeCollector out, CameraRenderState view) {
        long now = Util.getNanos();
        Minecraft mc = Minecraft.getInstance();
        double dt = mc.isPaused() ? 0 : Math.min(0.25, (now - last) / 1e9);
        last = now;
        clock += dt;
        ClientLevel level = mc.level;
        if (level == null || BLASTS.isEmpty() && PIECES.isEmpty()) return;
        Debris.Terrain terrain = (x, y, z) -> solid(level, BlockPos.containing(x, y, z));
        BLASTS.forEach(Blasts::shatter);
        for (double left = dt; left > 1e-6; left -= 0.025) {
            for (Piece p : PIECES) p.body.advance(Math.min(0.025, left), terrain);
        }
        PIECES.removeIf(p -> p.body.gone());
        BLASTS.removeIf(b -> clock - b.born > 2.6);

        PoseStack stack = new PoseStack();
        for (Piece p : PIECES) {
            BlockPos pos = BlockPos.containing(p.body.x, p.body.y, p.body.z);
            MovingBlockRenderState state = new MovingBlockRenderState();
            state.randomSeedPos = p.origin;
            // Each side takes the light of the block next to it. Resting on the ground, the underside would turn black.
            state.blockPos = solid(level, pos.below()) && !solid(level, pos.above()) ? pos.above() : pos;
            state.blockState = p.state;
            state.biome = level.getBiome(pos);
            state.cardinalLighting = level.cardinalLighting();
            state.lightEngine = level.getLightEngine();
            stack.pushPose();
            stack.translate(p.body.x - view.pos.x, p.body.y - view.pos.y, p.body.z - view.pos.z);
            stack.mulPose(new Matrix4f().rotation((float) p.body.turn(), p.axis));
            float scale = (float) p.body.scale();
            stack.scale(scale, scale, scale);
            stack.translate(-0.5, -0.5, -0.5);
            out.submitMovingBlock(stack, state, 0);
            stack.popPose();
        }
        if (BLASTS.isEmpty()) return;
        double time = clock;
        List<Blast> blasts = new ArrayList<>(BLASTS);
        blasts.sort(Comparator.comparingDouble(b -> -b.at.distanceToSqr(view.pos)));
        Vector3f right = view.orientation.transform(new Vector3f(1, 0, 0)), up = view.orientation.transform(new Vector3f(0, 1, 0));
        Vec3 eye = view.pos;
        out.submitCustomGeometry(stack, EnchantEffects.GLOW.apply(EnchantEffects.WHITE), (pose, buffer) -> {
            for (Blast b : blasts) {
                double age = time - b.born;
                if (age < WAVE_SECONDS) wave(buffer, b, eye, age / WAVE_SECONDS);
                if (age < FIRE_SECONDS) fire(buffer, b, eye, right, up, age / FIRE_SECONDS);
                if (age < STREAK_SECONDS) streaks(buffer, b, eye, age / STREAK_SECONDS);
                smoke(buffer, b, eye, right, up, time);
            }
        });
    }

    private static boolean solid(ClientLevel level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static Vector3f local(Vec3 at, Vec3 eye) { return at.subtract(eye).toVector3f(); }

    private static void fire(VertexConsumer out, Blast b, Vec3 eye, Vector3f right, Vector3f up, double t) {
        double radius = b.radius * (1 - Math.pow(1 - Math.min(1, t * 2.2), 3));
        double fade = Maths.clamp01((1 - t) / 0.22), cool = Maths.clamp01(t * 1.6);
        Vec3 toEye = eye.subtract(b.at);
        // In front of the crater floor, but never at the camera.
        Vec3 at = b.at.add(toEye.normalize().scale(Math.min(b.radius * 0.35, toEye.length() * 0.3))).add(0, b.radius * 0.25, 0);
        Vector3f centre = local(at, eye);
        int[] colors = {Maths.mixColor(0xFF7A1E, 0xD93A18, cool), Maths.mixColor(0xFFB52B, 0xF2701C, cool), Maths.mixColor(0xFFE45A, 0xFFB030, cool), Maths.mixColor(0xFFFFFF, 0xFFE9B0, cool)};
        double[] sizes = {1, 0.91, 0.76, Maths.lerp(0.62, 0.3, cool)};
        double pixel = b.radius / 13;
        for (int i = 0; i < 4; i++) disc(out, centre, right, up, radius * sizes[i], pixel, (int) (235 * fade) << 24 | colors[i]);
    }

    private static void smoke(VertexConsumer out, Blast b, Vec3 eye, Vector3f right, Vector3f up, double time) {
        for (Puff p : b.puffs) {
            double age = time - p.born, t = age / p.life;
            if (t < 0 || t >= 1) continue;
            double slow = (1 - Math.exp(-2.2 * age)) / 2.2;
            Vec3 at = p.start.add(p.speed.x * slow, p.speed.y * (0.5 * age + slow), p.speed.z * slow);
            double size = p.size * Math.min(1, 0.4 + t * 6) * (t > 0.7 ? (1 - t) / 0.3 : 1);
            int grey = (int) (p.shade * b.light) * 0x010101;
            double hot = Maths.clamp01(1 - age / 0.3);
            Vector3f centre = local(at, eye);
            disc(out, centre, right, up, size, p.size / 5, 0xF0000000 | Maths.mixColor(Maths.mixColor(grey, 0, 0.22), 0xE8541C, hot));
            Vector3f shine = new Vector3f(centre).fma((float) (-size * 0.12), right).fma((float) (size * 0.14), up);
            disc(out, shine, right, up, size * 0.8, p.size / 5, 0xF0000000 | Maths.mixColor(grey, 0xFFC04A, hot));
        }
    }

    /** Circle made of rows of square pixels. */
    private static void disc(VertexConsumer out, Vector3f centre, Vector3f right, Vector3f up, double radius, double pixel, int color) {
        int rows = (int) Math.round(radius / pixel);
        for (int row = -rows; row < rows; row++) {
            double half = Math.round(Math.sqrt(Math.max(0, rows * rows - (row + 0.5) * (row + 0.5)))) * pixel;
            if (half > 0) cell(out, centre, right, up, -half, half, row * pixel, (row + 1) * pixel, color);
        }
    }

    /** Flat ring of the same square pixels that runs over the ground. */
    private static void wave(VertexConsumer out, Blast b, Vec3 eye, double t) {
        double outer = b.radius * (0.5 + 1.9 * (1 - (1 - t) * (1 - t))), pixel = b.radius / 11;
        int alpha = (int) (240 * Maths.clamp01((1 - t) * 3)) << 24;
        Vector3f centre = local(b.at.add(0, 0.35, 0), eye), right = new Vector3f(1, 0, 0), up = new Vector3f(0, 0, 1);
        double thick = Maths.lerp(3, 1.2, t);
        ring(out, centre, right, up, outer / pixel, thick, pixel, alpha | Maths.mixColor(0xFF9A1E, 0xE8321A, t));
        ring(out, centre, right, up, outer / pixel - thick, thick * 0.7, pixel, alpha | Maths.mixColor(0xFFE45A, 0xFF7A1E, t));
    }

    private static void ring(VertexConsumer out, Vector3f centre, Vector3f right, Vector3f up, double outer, double thick, double pixel, int color) {
        double inner = Math.max(0, outer - thick);
        int rows = (int) Math.ceil(outer);
        for (int row = -rows; row < rows; row++) {
            double line = (row + 0.5) * (row + 0.5);
            double from = Math.round(Math.sqrt(Math.max(0, inner * inner - line))) * pixel, to = Math.round(Math.sqrt(Math.max(0, outer * outer - line))) * pixel;
            if (to <= from) continue;
            cell(out, centre, right, up, from, to, row * pixel, (row + 1) * pixel, color);
            cell(out, centre, right, up, -to, -from, row * pixel, (row + 1) * pixel, color);
        }
    }

    private static void streaks(VertexConsumer out, Blast b, Vec3 eye, double t) {
        int color = (int) (230 * (1 - t)) << 24 | 0xFFE9A8;
        for (Vec3 way : b.streaks) {
            Vec3 head = b.at.add(way.scale(b.radius * (0.7 + 2.2 * t))), tail = b.at.add(way.scale(b.radius * (0.4 + 1.5 * t)));
            Vector3f side = way.cross(eye.subtract(head)).normalize().scale(b.radius * 0.016).toVector3f();
            Vector3f h = local(head, eye), l = local(tail, eye);
            vertex(out, new Vector3f(h).add(side), color);
            vertex(out, new Vector3f(h).sub(side), color);
            vertex(out, l, color & 0xFFFFFF);
            vertex(out, l, color & 0xFFFFFF);
        }
    }

    private static void cell(VertexConsumer out, Vector3f centre, Vector3f right, Vector3f up, double x0, double x1, double y0, double y1, int color) {
        vertex(out, new Vector3f(centre).fma((float) x0, right).fma((float) y0, up), color);
        vertex(out, new Vector3f(centre).fma((float) x1, right).fma((float) y0, up), color);
        vertex(out, new Vector3f(centre).fma((float) x1, right).fma((float) y1, up), color);
        vertex(out, new Vector3f(centre).fma((float) x0, right).fma((float) y1, up), color);
    }

    private static void vertex(VertexConsumer out, Vector3f at, int color) {
        out.addVertex(at.x, at.y, at.z).setColor(color).setUv(0.5f, 0.5f);
    }
}
