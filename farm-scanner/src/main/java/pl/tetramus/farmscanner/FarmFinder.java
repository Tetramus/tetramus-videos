package pl.tetramus.farmscanner;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Łączy chunki w farmy, ocenia je i zgaduje typ. Czysta logika, testowana bez uruchamiania gry. */
public final class FarmFinder {
    /** Chunki oddalone najwyżej o tyle są traktowane jako jedna farma. */
    static final int JOIN_DISTANCE = 2;
    static final int MIN_SCORE = 20;

    private FarmFinder() {}

    public static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    public static List<Farm> find(Collection<ChunkRecord> records) {
        Map<Long, ChunkRecord> open = new HashMap<>();
        for (ChunkRecord r : records) {
            if (r.interesting()) open.put(key(r.x, r.z), r);
        }
        List<Farm> farms = new ArrayList<>();
        for (ChunkRecord start : List.copyOf(open.values())) {
            if (open.remove(key(start.x, start.z)) == null) continue;
            List<ChunkRecord> group = new ArrayList<>();
            ArrayDeque<ChunkRecord> queue = new ArrayDeque<>(List.of(start));
            while (!queue.isEmpty()) {
                ChunkRecord c = queue.poll();
                group.add(c);
                for (int dx = -JOIN_DISTANCE; dx <= JOIN_DISTANCE; dx++) {
                    for (int dz = -JOIN_DISTANCE; dz <= JOIN_DISTANCE; dz++) {
                        ChunkRecord n = open.remove(key(c.x + dx, c.z + dz));
                        if (n != null) queue.add(n);
                    }
                }
            }
            Farm farm = describe(group);
            if (farm.score() >= MIN_SCORE) farms.add(farm);
        }
        farms.sort(Comparator.comparing(Farm::active).thenComparingInt(Farm::score).reversed());
        return farms;
    }

    private static Farm describe(List<ChunkRecord> group) {
        ChunkRecord sum = new ChunkRecord();
        sum.minY = Integer.MAX_VALUE;
        sum.maxY = Integer.MIN_VALUE;
        double wx = 0, wz = 0, weight = 0;
        for (ChunkRecord c : group) {
            sum.blocks += c.blocks;
            sum.hoppers += c.hoppers;
            sum.containers += c.containers;
            sum.redstone += c.redstone;
            sum.portals += c.portals;
            sum.froglights += c.froglights;
            sum.magmaCubes += c.magmaCubes;
            sum.frogs += c.frogs;
            sum.hoglins += c.hoglins;
            sum.piglins += c.piglins;
            sum.ghasts += c.ghasts;
            sum.otherMobs += c.otherMobs;
            sum.minecarts += c.minecarts;
            sum.activity += c.activity;
            if (c.blocks > 0) {
                sum.minY = Math.min(sum.minY, c.minY);
                sum.maxY = Math.max(sum.maxY, c.maxY);
            }
            if (!c.player.isEmpty()) sum.player = c.player;
            sum.lastSeen = Math.max(sum.lastSeen, c.lastSeen);
            double w = 1 + c.blocks;
            wx += (c.x * 16 + 8) * w;
            wz += (c.z * 16 + 8) * w;
            weight += w;
        }
        int y = sum.minY > sum.maxY ? 0 : (sum.minY + sum.maxY) / 2;
        return new Farm(type(sum), (int) Math.round(wx / weight), y, (int) Math.round(wz / weight),
                group.size(), score(sum), sum.activity >= 3, sum.player, sum.hoppers, sum.containers,
                sum.mobs(), sum.activity, sum.lastSeen);
    }

    /** Im wyżej, tym bardziej opłaca się sprawdzić miejsce. Limity chronią przed dominacją jednej cechy. */
    static int score(ChunkRecord s) {
        int score = Math.min(20, s.blocks / 100)
                + Math.min(25, s.hoppers)
                + Math.min(20, s.containers * 2)
                + Math.min(10, s.redstone / 4)
                + Math.min(30, s.froglights * 5 + s.frogs * 5 + s.magmaCubes * 2)
                + Math.min(15, s.hoglins + s.piglins + s.ghasts * 2)
                + Math.min(10, s.minecarts * 3)
                + Math.min(30, s.activity * 3);
        return s.player.isEmpty() ? score : score + 15;
    }

    static String type(ChunkRecord s) {
        boolean machine = s.hoppers > 0 || s.minecarts > 0 || s.containers >= 2;
        if (s.frogs > 0 || s.froglights >= 2 || (machine && s.magmaCubes >= 3)) return "froglight";
        if (machine && s.hoglins >= 3 && s.hoglins >= s.piglins) return "hoglin";
        if (machine && s.ghasts >= 3) return "ghast";
        if (machine && s.piglins >= 5) return "gold";
        if (machine) return "farm";
        return s.portals > 0 ? "portal" : "building";
    }
}
