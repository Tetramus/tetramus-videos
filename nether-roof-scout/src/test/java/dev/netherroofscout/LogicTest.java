package dev.netherroofscout;

import dev.netherroofscout.PathFinder.Node;
import dev.netherroofscout.Terrain.Cell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LogicTest {
    /** Płaski dach z y=127 i podanymi wyjątkami. */
    private static final class Roof implements Terrain {
        final Map<Node, Cell> cells = new HashMap<>();
        int loadedTo = Integer.MAX_VALUE;

        Roof set(int x, int y, int z, Cell c) {
            cells.put(new Node(x, y, z), c);
            return this;
        }

        public Cell at(int x, int y, int z) {
            if (x > loadedTo) return Cell.UNKNOWN;
            return cells.getOrDefault(new Node(x, y, z), y < 128 ? Cell.SOLID : Cell.OPEN);
        }
    }

    private static PathFinder.Result walk(Roof roof) {
        return new PathFinder(roof, 48).find(new Node(0, 128, 0), 20.5, 0.5);
    }

    private static Node end(Roof roof) {
        return walk(roof).path().getLast();
    }

    @Test
    void walksStraightOnFlatRoof() {
        assertEquals(21, walk(new Roof()).path().size());
        assertEquals(new Node(20, 128, 0), end(new Roof()));
    }

    @Test
    void goesAroundWallAndHole() {
        Roof roof = new Roof();
        for (int z = -5; z <= 5; z++) {
            for (int y = 128; y < 132; y++) roof.set(5, y, z, Cell.SOLID);
            for (int y = 100; y < 128; y++) roof.set(12, y, z, Cell.OPEN);
        }
        PathFinder.Result result = walk(roof);
        assertEquals(new Node(20, 128, 0), result.path().getLast());
        assertTrue(result.path().stream().allMatch(n -> n.y() == 128 && !roof.cells.containsKey(n)));
        assertTrue(result.path().stream().noneMatch(n -> n.x() == 12 && Math.abs(n.z()) <= 5));
    }

    @Test
    void stepsOverOneBlockButNotTwo() {
        Roof one = new Roof(), two = new Roof();
        for (int z = -60; z <= 60; z++) {
            one.set(5, 128, z, Cell.SOLID);
            two.set(5, 128, z, Cell.SOLID).set(5, 129, z, Cell.SOLID);
        }
        assertEquals(20, end(one).x());
        assertEquals(4, end(two).x());
    }

    @Test
    void neverEntersPortal() {
        Roof roof = new Roof();
        for (int z = -60; z <= 60; z++)
            for (int y = 128; y < 131; y++) roof.set(7, y, z, Cell.DANGER);
        assertTrue(end(roof).x() < 7);
    }

    @Test
    void crossesSlabs() {
        Roof roof = new Roof();
        for (int x = 3; x < 10; x++) for (int z = -60; z <= 60; z++) roof.set(x, 128, z, Cell.LOW);
        assertEquals(20, end(roof).x());
    }

    @Test
    void reportsUnloadedTerrain() {
        Roof roof = new Roof();
        roof.loadedTo = 8;
        assertTrue(walk(roof).sawUnknown());
        assertEquals(8, end(roof).x());
    }

    @Test
    void classifies() {
        Finding.Counts c = new Finding.Counts();
        assertNull(c.classify(8));
        c.hole = 1;
        assertEquals(Finding.Type.HOLE, c.classify(8));
        c.total = c.road = 20;
        assertEquals(Finding.Type.ROAD, c.classify(8));
        c.total = 60;
        assertEquals(Finding.Type.BUILD, c.classify(8));
        c.storage = 4;
        assertEquals(Finding.Type.STORAGE, c.classify(8));
        c.magma = 16;
        assertEquals(Finding.Type.FARM, c.classify(8));
    }

    @Test
    void mapSurvivesSaveAndCorruption(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("a/map.dat");
        MapStore map = new MapStore(file);
        Finding farm = new Finding(Finding.Type.FARM, -100, 130, 200, 50);
        assertTrue(map.record(-7, 12, farm));
        assertFalse(map.record(-6, 12, farm), "sąsiedni chunk to ta sama baza");
        map.record(-1000, -2000, null);
        map.save();
        MapStore loaded = new MapStore(file);
        assertEquals(farm, loaded.findings.get(MapStore.key(-7, 12)));
        assertEquals(3, loaded.explored.size());
        assertTrue(loaded.explored.contains(MapStore.key(-1000, -2000)));

        Files.writeString(file, "smieci");
        assertTrue(new MapStore(file).explored.isEmpty());
        assertTrue(Files.exists(dir.resolve("a/map.dat.broken")));
    }
}
