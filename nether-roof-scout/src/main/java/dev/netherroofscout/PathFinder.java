package dev.netherroofscout;

import dev.netherroofscout.Terrain.Cell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** Lokalne A* po powierzchni. Gdy cel jest nieosiągalny, zwraca drogę do najbliższego mu miejsca. */
public final class PathFinder {
    public record Node(int x, int y, int z) {}

    /** @param sawUnknown czy wyszukiwanie dotknęło niezaładowanego terenu */
    public record Result(List<Node> path, boolean sawUnknown) {}

    private static final int MAX_EXPANSIONS = 8000;
    private static final int MAX_DROP = 3;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private record Open(Node node, double g, double f) {}

    private final Terrain terrain;
    private final int radius;
    private boolean sawUnknown;

    public PathFinder(Terrain terrain, int radius) {
        this.terrain = terrain;
        this.radius = radius;
    }

    public Result find(Node start, double goalX, double goalZ) {
        sawUnknown = false;
        Map<Node, Double> cost = new HashMap<>();
        Map<Node, Node> parent = new HashMap<>();
        PriorityQueue<Open> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
        cost.put(start, 0.0);
        double startDistance = distance(start, goalX, goalZ);
        open.add(new Open(start, 0, startDistance));
        Node best = start;
        double bestDistance = startDistance;

        for (int n = 0; n < MAX_EXPANSIONS && !open.isEmpty(); ) {
            Open current = open.poll();
            Node node = current.node;
            if (current.g > cost.get(node)) continue;
            n++;
            double d = distance(node, goalX, goalZ);
            if (d < bestDistance - 1e-6) {
                best = node;
                bestDistance = d;
            }
            if (d < 1.0) break;
            for (int[] dir : DIRS) {
                Node next = step(node, dir[0], dir[1]);
                if (next == null || Math.abs(next.x - start.x) > radius || Math.abs(next.z - start.z) > radius) continue;
                double g = current.g + (dir[0] != 0 && dir[1] != 0 ? 1.4142 : 1.0)
                        + Math.abs(next.y - node.y) * 0.8 + (nearHazard(next) ? 3.0 : 0.0);
                Double old = cost.get(next);
                if (old != null && old <= g) continue;
                cost.put(next, g);
                parent.put(next, node);
                open.add(new Open(next, g, g + distance(next, goalX, goalZ)));
            }
        }

        List<Node> path = new ArrayList<>();
        for (Node node = best; node != null; node = parent.get(node)) path.add(node);
        Collections.reverse(path);
        return new Result(path, sawUnknown);
    }

    private static double distance(Node n, double x, double z) {
        return Math.hypot(n.x + 0.5 - x, n.z + 0.5 - z);
    }

    private Cell at(int x, int y, int z) {
        Cell c = terrain.at(x, y, z);
        if (c == Cell.UNKNOWN) sawUnknown = true;
        return c;
    }

    public boolean standable(int x, int y, int z) {
        Cell feet = at(x, y, z);
        if (at(x, y + 1, z) != Cell.OPEN) return false;
        if (feet == Cell.LOW) return at(x, y + 2, z) == Cell.OPEN;
        return feet == Cell.OPEN && at(x, y - 1, z) == Cell.SOLID;
    }

    private Node step(Node from, int dx, int dz) {
        int x = from.x + dx, y = from.y, z = from.z + dz;
        if (dx != 0 && dz != 0) {
            // Po skosie tylko na płaskim i bez ścinania rogów.
            return standable(x, y, z) && standable(from.x + dx, y, from.z) && standable(from.x, y, from.z + dz)
                    ? new Node(x, y, z) : null;
        }
        if (standable(x, y, z)) return new Node(x, y, z);
        if (standable(x, y + 1, z) && at(from.x, y + 2, from.z) == Cell.OPEN) {
            boolean fromLow = at(from.x, y, from.z) == Cell.LOW;
            boolean ontoLow = at(x, y + 1, z) == Cell.LOW;
            // Z pełnego bloku na półpłytkę leżącą na bloku to 1,5 m, czyli za wysoko.
            return ontoLow && !fromLow ? null : new Node(x, y + 1, z);
        }
        if (at(x, y, z) != Cell.OPEN || at(x, y + 1, z) != Cell.OPEN) return null;
        for (int drop = 1; drop <= MAX_DROP; drop++) {
            if (standable(x, y - drop, z)) return new Node(x, y - drop, z);
            if (at(x, y - drop, z) != Cell.OPEN) return null;
        }
        return null;
    }

    /** Krawędź przepaści lub coś groźnego tuż obok: można przejść, ale lepiej ominąć. */
    private boolean nearHazard(Node n) {
        for (int i = 0; i < 4; i++) {
            int x = n.x + DIRS[i][0], z = n.z + DIRS[i][1];
            Cell side = at(x, n.y, z);
            Cell floor = at(x, n.y - 1, z);
            if (side == Cell.DANGER || side == Cell.OPEN && (floor == Cell.DANGER || floor == Cell.OPEN)) return true;
        }
        return false;
    }

    /** Czy po prostej między dwoma punktami idzie się cały czas po tym samym poziomie. */
    public boolean clearLine(double x0, double z0, double x1, double z1, int y) {
        double length = Math.hypot(x1 - x0, z1 - z0);
        int steps = Math.max(1, (int) Math.ceil(length * 4));
        for (int i = 1; i <= steps; i++) {
            double x = x0 + (x1 - x0) * i / steps, z = z0 + (z1 - z0) * i / steps;
            for (int c = 0; c < 4; c++) {
                int bx = (int) Math.floor(x + ((c & 1) == 0 ? -0.35 : 0.35));
                int bz = (int) Math.floor(z + ((c & 2) == 0 ? -0.35 : 0.35));
                if (!standable(bx, y, bz)) return false;
            }
        }
        return true;
    }
}
