package pl.tetramus.farmscanner;

import java.util.ArrayList;
import java.util.List;

/** Trasa pasami od krańca do krańca, tak żeby zasięg skanu pokrył cały prostokąt. */
public final class Route {
    public record Point(int x, int z) {}

    private Route() {}

    /** @param width szerokość pasa w blokach, czyli średnica zasięgu skanowania */
    public static List<Point> lanes(int x1, int z1, int x2, int z2, int width) {
        int minX = Math.min(x1, x2), maxX = Math.max(x1, x2);
        int minZ = Math.min(z1, z2), maxZ = Math.max(z1, z2);
        // Pasy idą wzdłuż dłuższego boku, bo wtedy jest mniej zawracania.
        if (maxZ - minZ > maxX - minX) {
            return lanes(minZ, minX, maxZ, maxX, width).stream().map(p -> new Point(p.z, p.x)).toList();
        }
        int span = maxZ - minZ;
        int count = Math.max(1, (int) Math.ceil(span / (double) width));
        List<Point> points = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int z = minZ + (int) Math.round(span * (i + 0.5) / count);
            points.add(new Point(i % 2 == 0 ? minX : maxX, z));
            points.add(new Point(i % 2 == 0 ? maxX : minX, z));
        }
        return points;
    }
}
