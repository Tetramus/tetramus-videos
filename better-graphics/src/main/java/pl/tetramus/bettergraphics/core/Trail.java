package pl.tetramus.bettergraphics.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Fading ribbon behind a moving entity (elytra wing tip, XP orb, allay). */
public final class Trail {
    public record Point(double x, double y, double z, double time) {}
    private final ArrayDeque<Point> points = new ArrayDeque<>();
    private Point head;
    private final double lifetime, spacing;
    private final int limit;

    public Trail(double lifetimeSeconds, double spacing, int limit) {
        this.lifetime = lifetimeSeconds;
        this.spacing = spacing;
        this.limit = limit;
    }

    public void add(double x, double y, double z, double now) {
        head = new Point(x, y, z, now);
        Point last = points.peekLast();
        if (last != null) {
            double dx = x - last.x, dy = y - last.y, dz = z - last.z;
            if (dx * dx + dy * dy + dz * dz < spacing * spacing) return;
        }
        points.addLast(head);
        if (points.size() > limit) points.removeFirst();
    }

    public void expire(double now) {
        while (!points.isEmpty() && now - points.peekFirst().time >= lifetime) points.removeFirst();
    }

    public double alpha(Point p, double now) { return Maths.clamp01(1 - (now - p.time) / lifetime); }

    /** Recorded points, oldest first, ending exactly at the latest position. */
    public List<Point> points() {
        List<Point> all = new ArrayList<>(points);
        if (!all.isEmpty() && all.getLast() != head) all.add(head);
        return all;
    }
}
