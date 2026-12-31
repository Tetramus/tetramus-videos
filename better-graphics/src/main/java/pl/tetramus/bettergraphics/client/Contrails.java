package pl.tetramus.bettergraphics.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.core.Maths;
import pl.tetramus.bettergraphics.core.Trail;

/** Ribbons behind gliding players, arrows, experience and allays. */
public final class Contrails {
    private record Key(int entity, int wing) {}
    private record Ribbon(Trail trail, int color, double width) {}
    private static final Map<Key, Ribbon> RIBBONS = new HashMap<>();
    private static double clock;
    private static long last;

    private Contrails() {}

    public static void reset() { RIBBONS.clear(); }

    public static void draw(ClientLevel level, Vec3 camera, float partial) {
        long now = net.minecraft.util.Util.getNanos();
        if (!Minecraft.getInstance().isPaused()) clock += Math.min(0.25, (now - last) / 1e9);
        last = now;
        Settings s = Settings.get();
        if (s.contrails) {
            for (Entity e : level.entitiesForRendering()) {
                if (e.distanceToSqr(camera) > 128 * 128 || e.isInvisible()) continue;
                Vec3 pos = e.getPosition(partial);
                if (s.trailElytra && e instanceof Player p && p.isFallFlying()) {
                    Vec3 look = p.getViewVector(partial);
                    double yaw = Math.toRadians(p.getViewYRot(partial));
                    Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
                    Vec3 body = pos.add(0, p.getBbHeight() / 2, 0).subtract(look.scale(0.3));
                    add(e, 0, body.add(right.scale(0.95)), 0xFFFFFF, 0.05, 2.5, 0.35);
                    add(e, 1, body.subtract(right.scale(0.95)), 0xFFFFFF, 0.05, 2.5, 0.35);
                } else if (s.trailXp && (e instanceof ExperienceOrb || e instanceof ThrownExperienceBottle)) {
                    add(e, 0, pos.add(0, 0.2, 0), 0xA6F02A, 0.05, 0.6, 0.08);
                } else if (s.trailArrows && e instanceof AbstractArrow && e.getDeltaMovement().lengthSqr() > 0.01) {
                    add(e, 0, pos, 0xFFFFFF, 0.05, 0.8, 0.2);
                } else if (s.trailAllays && e instanceof Allay) {
                    add(e, 0, pos.add(0, 0.35, 0), 0x5CE6F5, 0.08, 0.8, 0.1);
                }
            }
        }
        RIBBONS.values().removeIf(r -> {
            r.trail.expire(clock);
            return r.trail.points().isEmpty();
        });
        RIBBONS.values().forEach(r -> ribbon(r, camera));
    }

    private static void add(Entity e, int wing, Vec3 p, int color, double width, double life, double spacing) {
        RIBBONS.computeIfAbsent(new Key(e.getId(), wing), k -> new Ribbon(new Trail(life * Settings.get().trailLength, spacing, 160), color, width))
                .trail.add(p.x, p.y, p.z, clock);
    }

    private static void ribbon(Ribbon r, Vec3 camera) {
        List<Trail.Point> pts = r.trail.points();
        int n = pts.size();
        if (n < 2) return;
        Vec3[] left = new Vec3[n], right = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 p = vec(pts.get(i));
            Vec3 along = vec(pts.get(Math.min(n - 1, i + 1))).subtract(vec(pts.get(Math.max(0, i - 1))));
            Vec3 across = along.cross(camera.subtract(p));
            across = across.lengthSqr() < 1e-9 ? Vec3.ZERO : across.normalize().scale(r.width * Settings.get().trailWidth * r.trail.alpha(pts.get(i), clock));
            left[i] = p.add(across);
            right[i] = p.subtract(across);
        }
        // Teleports leave long gaps: do not bridge them.
        Gizmos.addGizmo((out, alpha) -> {
            for (int i = 1; i < n; i++) {
                if (left[i].distanceToSqr(left[i - 1]) > 64) continue;
                int a = (int) (190 * Maths.clamp01(r.trail.alpha(pts.get(i), clock)) * alpha);
                if (a > 2) out.addQuad(left[i - 1], left[i], right[i], right[i - 1], a << 24 | r.color);
            }
        });
    }

    private static Vec3 vec(Trail.Point p) { return new Vec3(p.x(), p.y(), p.z()); }
}
