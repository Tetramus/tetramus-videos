package pl.tetramus.farmscanner;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class LogicTest {
    private static ChunkRecord machine(int x, int z) {
        ChunkRecord r = new ChunkRecord(x, z);
        r.blocks = 800;
        r.hoppers = 20;
        r.containers = 6;
        r.minY = 130;
        r.maxY = 150;
        return r;
    }

    @Test
    void nearbyChunksAreOneFarmAndDistantOnesAreNot() {
        List<Farm> farms = FarmFinder.find(List.of(machine(0, 0), machine(2, 1), machine(-50, -50)));
        assertEquals(2, farms.size());
        assertEquals(3, farms.stream().mapToInt(Farm::chunks).sum());
        assertTrue(farms.stream().anyMatch(f -> f.x() == -792 && f.z() == -792 && f.y() == 140));
    }

    @Test
    void activeFarmGoesFirst() {
        ChunkRecord rich = machine(0, 0);
        rich.froglights = 50;
        ChunkRecord running = machine(100, 100);
        running.hoppers = 1;
        running.activity = 3;
        List<Farm> farms = FarmFinder.find(List.of(rich, running));
        assertTrue(farms.get(0).active());
        assertFalse(farms.get(1).active());
        assertEquals("froglight", farms.get(1).type());
    }

    @Test
    void straySettlementIsIgnored() {
        ChunkRecord pillar = new ChunkRecord(0, 0);
        pillar.blocks = 30;
        assertTrue(FarmFinder.find(List.of(pillar)).isEmpty());
    }

    @Test
    void typesFollowMobs() {
        ChunkRecord r = machine(0, 0);
        r.hoglins = 8;
        assertEquals("hoglin", FarmFinder.type(r));
        r.magmaCubes = 3;
        assertEquals("froglight", FarmFinder.type(r));
        assertEquals("building", FarmFinder.type(new ChunkRecord()));
    }

    @Test
    void negativeChunkKeysAreUnique() {
        assertNotEquals(FarmFinder.key(-1, 0), FarmFinder.key(0, -1));
        assertNotEquals(FarmFinder.key(-1, -1), FarmFinder.key(0, -1));
    }

    @Test
    void lanesCoverTheWholeArea() {
        for (int[] a : new int[][] {{0, 0, 1000, 500}, {-300, 700, 200, -900}, {5, 5, 5, 5}}) {
            List<Route.Point> route = Route.lanes(a[0], a[1], a[2], a[3], 200);
            for (int x = Math.min(a[0], a[2]); x <= Math.max(a[0], a[2]); x += 20) {
                for (int z = Math.min(a[1], a[3]); z <= Math.max(a[1], a[3]); z += 20) {
                    assertTrue(distance(route, x, z) <= 101, "nie pokryto " + x + "," + z);
                }
            }
        }
    }

    private static double distance(List<Route.Point> route, int x, int z) {
        double best = Double.MAX_VALUE;
        for (int i = 1; i < route.size(); i++) {
            Route.Point a = route.get(i - 1), b = route.get(i);
            double dx = b.x() - a.x(), dz = b.z() - a.z(), len = dx * dx + dz * dz;
            double t = len == 0 ? 0 : Math.clamp(((x - a.x()) * dx + (z - a.z()) * dz) / len, 0, 1);
            best = Math.min(best, Math.hypot(x - a.x() - t * dx, z - a.z() - t * dz));
        }
        return best;
    }
}
