package pl.tetramus.bettergraphics.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.core.EnchantStyle;
import pl.tetramus.bettergraphics.core.Maths;
import pl.tetramus.bettergraphics.core.Swing;

/**
 * Bright rim, soft glow, sparks and slashes for enchanted items.
 *
 * <p>Rim and glow are flat copies of the item, shifted across the screen and pushed back along the line of sight.
 * That keeps their place on the screen, but puts them behind the item, which covers their middle. Everything uses the depth test: nothing shows through walls.
 */
public final class EnchantEffects {
    private static final float PIXEL = 1 / 16f;
    private static final int RIM_COPIES = 12, GLOW_COPIES = 14, GLOW_RINGS = 5, SPARK_LIMIT = 40, SMOOTH_STEPS = 6;
    private static final double SLASH_SECONDS = 0.26;
    public static final Identifier WHITE = texture("white");
    public static final Identifier STAR = texture("star");
    private static final Identifier FLAKE = texture("flake");

    private static final RenderPipeline RIM_PIPELINE = pipeline("rim", ColorTargetState.DEFAULT, DepthStencilState.DEFAULT);
    private static final RenderPipeline GLOW_PIPELINE = pipeline("glow", new ColorTargetState(BlendFunction.TRANSLUCENT),
            new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false));
    private static final Function<Identifier, RenderType> RIM = type("rim", RIM_PIPELINE);
    public static final Function<Identifier, RenderType> GLOW = type("glow", GLOW_PIPELINE);

    private static final List<Tracker> TRACKERS = new ArrayList<>();
    private static final Random RANDOM = new Random();

    private EnchantEffects() {}

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(BetterGraphics.ID, "textures/fx/" + name + ".png");
    }

    private static RenderPipeline pipeline(String name, ColorTargetState color, DepthStencilState depth) {
        Identifier shader = Identifier.fromNamespaceAndPath(BetterGraphics.ID, "core/glow");
        return RenderPipeline.builder(RenderPipelines.OUTLINE_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(BetterGraphics.ID, "pipeline/enchant_" + name))
                .withVertexShader(shader).withFragmentShader(shader)
                .withColorTargetState(color).withDepthStencilState(depth).withCull(false).build();
    }

    private static Function<Identifier, RenderType> type(String name, RenderPipeline pipeline) {
        return Util.memoize(texture -> RenderType.create("bettergraphics_enchant_" + name,
                RenderSetup.builder(pipeline).withTexture("Sampler0", texture).createRenderSetup()));
    }

    public static void reset() { TRACKERS.clear(); }

    public static void submit(PoseStack stack, SubmitNodeCollector out, ItemDisplayContext context, ItemQuads quads) {
        Settings s = Settings.get();
        if (!s.enchants || context == ItemDisplayContext.GUI || context == ItemDisplayContext.HEAD || quads.all().isEmpty()) return;
        Matrix4fc pose = stack.last().pose();
        float scale = pose.getScale(new Vector3f()).x;
        if (scale > 4) return; // Player previews inside menus use screen units.

        double time = Util.getNanos() / 1e9;
        EnchantStyle style = s.enchantStyle;
        Shape shape = Shape.of(quads.all(), pose, style, time);
        // Poses here are relative to the camera but keep the world's axes.
        Quaternionf view = new Quaternionf(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
        Vector3f right = view.transform(new Vector3f(1, 0, 0)), up = view.transform(new Vector3f(0, 1, 0)), away = view.transform(new Vector3f(0, 0, -1));
        Identifier atlas = quads.all().getFirst().materialInfo().sprite().atlasLocation();
        PoseStack world = new PoseStack();

        // Items in first person fill much more of the screen, so their effects are finer.
        boolean first = context.firstPerson();
        float rim = (float) s.enchantWidth * PIXEL * scale * (first ? 0.55f : 1), behind = shape.behind(away, rim, scale);
        out.submitCustomGeometry(world, RIM.apply(atlas), (p, buffer) -> shape.ring(buffer, right, up, away, RIM_COPIES, rim, behind, 255));

        boolean held = first || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (s.enchantGlow > 0.01 && shape.centre.lengthSquared() < 32 * 32) {
            float reach = (first ? 1.5f : 2.4f) * PIXEL * scale;
            out.submitCustomGeometry(world, GLOW.apply(atlas), (p, buffer) -> {
                for (int i = 1; i <= GLOW_RINGS; i++) {
                    float t = (float) i / GLOW_RINGS;
                    int alpha = (int) (s.enchantGlow * 34 * (1 - t * 0.75));
                    shape.ring(buffer, right, up, away, GLOW_COPIES, rim + reach * t, shape.behind(away, rim + reach * t, scale), alpha);
                }
            });
        }
        if (held) {
            // First-person items follow the head, all others live in the world.
            Vec3 camera = first ? Vec3.ZERO : Minecraft.getInstance().gameRenderer.mainCamera().position();
            Quaternionf space = first ? view : new Quaternionf();
            Tracker tracker = track(context, shape, camera, space, time);
            tracker.update(shape, camera, space, scale, style, s, time);
            tracker.draw(world, out, right, up, camera, space, style, s, time);
        }
    }

    private static Vec3 store(Vector3fc p, Vec3 camera, Quaternionf space) {
        return new Vec3(space.transformInverse(new Vector3f(p))).add(camera);
    }

    private static Vector3f load(Vec3 p, Vec3 camera, Quaternionf space) {
        return space.transform(p.subtract(camera).toVector3f());
    }

    /** Finds the item drawn close by in the previous frame: render states do not say who holds them. */
    private static Tracker track(ItemDisplayContext context, Shape shape, Vec3 camera, Quaternionf space, double time) {
        TRACKERS.removeIf(t -> time - t.seen > 0.5 || t.seen > time);
        Vec3 tip = store(shape.tip, camera, space);
        Tracker best = null;
        for (Tracker t : TRACKERS) {
            if (t.context != context || t.seen == time || t.tip.distanceToSqr(tip) > 4) continue;
            if (best == null || t.tip.distanceToSqr(tip) < best.tip.distanceToSqr(tip)) best = t;
        }
        if (best == null) TRACKERS.add(best = new Tracker(context, tip));
        return best;
    }

    private static void vertex(VertexConsumer buffer, Vector3fc p, float u, float v, int argb) {
        buffer.addVertex(p.x(), p.y(), p.z()).setUv(u, v).setColor(argb);
    }

    /** Vertices of one item in camera space, without the faces that look away. */
    private static final class Shape {
        private final List<Vector3f> points = new ArrayList<>();
        private final List<float[]> uvs = new ArrayList<>();
        private final List<Integer> colors = new ArrayList<>();
        private final Vector3f centre = new Vector3f(), facing = new Vector3f(), tip = new Vector3f(), middle = new Vector3f();

        static Shape of(List<BakedQuad> quads, Matrix4fc pose, EnchantStyle style, double time) {
            Shape shape = new Shape();
            // Tool textures point to the upper right corner.
            float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
            for (BakedQuad quad : quads) for (int i = 0; i < 4; i++) {
                float along = quad.position(i).x() + quad.position(i).y();
                low = Math.min(low, along);
                high = Math.max(high, along);
            }
            for (BakedQuad quad : quads) {
                Vector3f[] p = new Vector3f[4];
                for (int i = 0; i < 4; i++) p[i] = pose.transformPosition(new Vector3f(quad.position(i)));
                Vector3f normal = new Vector3f(p[2]).sub(p[0]).cross(new Vector3f(p[3]).sub(p[1]));
                if (pose.determinant3x3() < 0) normal.negate();
                if (normal.dot(p[0]) >= 0) continue;
                for (int i = 0; i < 4; i++) {
                    shape.points.add(p[i]);
                    shape.uvs.add(new float[] {UVPair.unpackU(quad.packedUV(i)), UVPair.unpackV(quad.packedUV(i))});
                    shape.colors.add(style.color((quad.position(i).x() + quad.position(i).y()) * 0.4, time));
                }
            }
            pose.transformPosition(0.5f, 0.5f, 0.5f, shape.centre);
            pose.transformDirection(0, 0, 1, shape.facing).normalize();
            pose.transformPosition(high / 2 - PIXEL, high / 2 - PIXEL, 0.5f, shape.tip);
            float inner = low + (high - low) * 0.45f;
            pose.transformPosition(inner / 2, inner / 2, 0.5f, shape.middle);
            return shape;
        }

        /** How far back a copy shifted by the radius must go to clear an item this tilted. */
        float behind(Vector3f away, float radius, float scale) {
            float flat = Math.abs(facing.dot(new Vector3f(centre).normalize())), slope = (float) Math.sqrt(1 - Math.min(1, flat * flat)) / Math.max(0.02f, flat);
            return PIXEL * scale + radius * Math.min(1.2f + 1.5f * slope, 14);
        }

        void ring(VertexConsumer buffer, Vector3f right, Vector3f up, Vector3f away, int copies, float radius, float back, int alpha) {
            Vector3f shifted = new Vector3f();
            // One factor for all vertices: growing around the eye does not change the picture, only its depth.
            float grow = 1 + back / Math.max(0.3f, centre.dot(away));
            for (int c = 0; c < copies; c++) {
                double angle = 2 * Math.PI * c / copies;
                float x = (float) Math.cos(angle) * radius, y = (float) Math.sin(angle) * radius;
                for (int i = 0; i < points.size(); i++) {
                    shifted.set(points.get(i)).fma(x, right).fma(y, up).mul(grow);
                    vertex(buffer, shifted, uvs.get(i)[0], uvs.get(i)[1], alpha << 24 | colors.get(i));
                }
            }
        }
    }

    private record Slash(Vec3 tip, Vec3 middle, double strength, double time) {}

    private record Spark(Vec3 start, Vec3 speed, double born, double life, float size, float spin, int color) {}

    /** What one held item leaves behind while it moves. */
    private static final class Tracker {
        private final ItemDisplayContext context;
        private final ArrayDeque<Slash> slashes = new ArrayDeque<>();
        private final List<Spark> sparks = new ArrayList<>();
        private Vec3 tip;
        private double seen = -1, pending;

        Tracker(ItemDisplayContext context, Vec3 tip) {
            this.context = context;
            this.tip = tip;
        }

        void update(Shape shape, Vec3 camera, Quaternionf space, float scale, EnchantStyle style, Settings s, double time) {
            tip = store(shape.tip, camera, space);
            Vec3 middle = store(shape.middle, camera, space);
            double dt = seen < 0 ? 0 : time - seen, strength = 0;
            Slash last = slashes.peekLast();
            if (last != null && dt > 0) {
                Vec3 a = last.tip.subtract(last.middle), b = tip.subtract(middle);
                strength = Swing.strength(Swing.angle(a.x, a.y, a.z, b.x, b.y, b.z), dt);
            }
            seen = time;
            slashes.addLast(new Slash(tip, middle, strength, time));
            while (time - slashes.peekFirst().time > SLASH_SECONDS) slashes.removeFirst();

            sparks.removeIf(k -> time - k.born > k.life);
            if (!s.enchantSparks || shape.points.isEmpty()) return;
            pending = Math.min(4, pending + dt * (6 + 70 * strength));
            for (; pending >= 1 && sparks.size() < SPARK_LIMIT; pending--) {
                Vec3 from = store(shape.points.get(RANDOM.nextInt(shape.points.size())), camera, space);
                Vec3 speed = new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian() + 0.8, RANDOM.nextGaussian()).scale(0.22 * scale);
                sparks.add(new Spark(from, speed, time, 0.6 + RANDOM.nextDouble() * 0.7, scale * (0.035f + RANDOM.nextFloat() * 0.035f),
                        RANDOM.nextFloat() * 6, style.color(RANDOM.nextDouble(), 0)));
            }
        }

        void draw(PoseStack stack, SubmitNodeCollector out, Vector3f right, Vector3f up, Vec3 camera, Quaternionf space,
                  EnchantStyle style, Settings s, double time) {
            if (s.enchantSlash && slashes.stream().anyMatch(k -> k.strength > 0)) {
                List<Slash> path = smooth(List.copyOf(slashes));
                out.submitCustomGeometry(stack, GLOW.apply(WHITE), (p, buffer) -> {
                    Iterator<Slash> it = path.iterator();
                    for (Slash a = it.next(), b; it.hasNext(); a = b) {
                        b = it.next();
                        Vector3f a0 = load(a.tip, camera, space), b0 = load(b.tip, camera, space);
                        Vector3f a1 = load(a.middle, camera, space), b1 = load(b.middle, camera, space);
                        double fadeA = fade(a, time) * Math.max(a.strength, b.strength), fadeB = fade(b, time) * b.strength;
                        band(buffer, a0, b0, a1, b1, 1, 0.3, 0, fadeA, fadeB, style, time);
                        band(buffer, a0, b0, a1, b1, 0.05, 1, 0.5, fadeA, fadeB, style, time);
                    }
                });
            }
            if (sparks.isEmpty()) return;
            List<Spark> now = List.copyOf(sparks);
            out.submitCustomGeometry(stack, GLOW.apply(style.flakes() ? FLAKE : STAR), (p, buffer) -> {
                for (Spark k : now) {
                    double age = time - k.born, left = 1 - age / k.life;
                    Vector3f at = load(k.start.add(k.speed.scale(age * (1 - 0.35 * age))), camera, space);
                    float size = k.size * (float) Math.min(1, left * 3), turn = k.spin + (float) age;
                    int color = (int) (255 * Math.min(1, left * 2)) << 24 | k.color;
                    for (int i = 0; i < 4; i++) {
                        double angle = turn + Math.PI / 2 * i;
                        vertex(buffer, new Vector3f(at).fma((float) Math.cos(angle) * size, right).fma((float) Math.sin(angle) * size, up),
                                i == 1 || i == 2 ? 1 : 0, i >= 2 ? 1 : 0, color);
                    }
                }
            });
        }

        /** Adds points on a Catmull-Rom curve, because a swing covers a wide angle in few frames. */
        private static List<Slash> smooth(List<Slash> raw) {
            List<Slash> path = new ArrayList<>();
            for (int i = 0; i + 1 < raw.size(); i++) {
                Slash a = raw.get(Math.max(0, i - 1)), b = raw.get(i), c = raw.get(i + 1), d = raw.get(Math.min(raw.size() - 1, i + 2));
                for (int k = 0; k < SMOOTH_STEPS; k++) {
                    double t = (double) k / SMOOTH_STEPS;
                    path.add(new Slash(curve(a.tip, b.tip, c.tip, d.tip, t), curve(a.middle, b.middle, c.middle, d.middle, t),
                            Maths.lerp(b.strength, c.strength, t), Maths.lerp(b.time, c.time, t)));
                }
            }
            path.add(raw.getLast());
            return path;
        }

        private static Vec3 curve(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
            return new Vec3(Maths.catmullRom(a.x, b.x, c.x, d.x, t), Maths.catmullRom(a.y, b.y, c.y, d.y, t), Maths.catmullRom(a.z, b.z, c.z, d.z, t));
        }

        private static double fade(Slash slash, double time) { return Math.max(0, 1 - (time - slash.time) / SLASH_SECONDS); }

        /** One piece of the slash, from the tip inwards. */
        private static void band(VertexConsumer buffer, Vector3f a0, Vector3f b0, Vector3f a1, Vector3f b1, double depth,
                                 double outer, double inner, double fadeA, double fadeB, EnchantStyle style, double time) {
            int rgb = style.color(0.5, time);
            Vector3f a = new Vector3f(a0).lerp(a1, (float) depth), b = new Vector3f(b0).lerp(b1, (float) depth);
            vertex(buffer, a0, 0, 0, alpha(outer * fadeA) | rgb);
            vertex(buffer, b0, 1, 0, alpha(outer * fadeB) | rgb);
            vertex(buffer, b, 1, 1, alpha(inner * fadeB) | rgb);
            vertex(buffer, a, 0, 1, alpha(inner * fadeA) | rgb);
        }

        private static int alpha(double a) { return (int) (255 * Math.max(0, Math.min(1, a))) << 24; }
    }
}
