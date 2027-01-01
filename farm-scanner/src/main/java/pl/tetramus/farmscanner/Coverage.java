package pl.tetramus.farmscanner;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Zbiór przeskanowanych chunków. Jeden bit na chunk, bo na dachu Netheru są ich miliony. */
public final class Coverage {
    /** Region to 32x32 chunki, czyli 16 longów. */
    public static final int REGION = 32;
    private final Map<Long, long[]> regions = new HashMap<>();
    private int count;

    public boolean contains(int x, int z) {
        long[] bits = regions.get(FarmFinder.key(x >> 5, z >> 5));
        return bits != null && (bits[index(x, z) >> 6] & (1L << index(x, z))) != 0;
    }

    public boolean add(int x, int z) {
        if (contains(x, z)) return false;
        long[] bits = regions.computeIfAbsent(FarmFinder.key(x >> 5, z >> 5), k -> new long[16]);
        bits[index(x, z) >> 6] |= 1L << index(x, z);
        count++;
        return true;
    }

    private static int index(int x, int z) {
        return (z & 31) << 5 | (x & 31);
    }

    public int count() {
        return count;
    }

    public Map<Long, long[]> regions() {
        return regions;
    }

    public void write(DataOutputStream out) throws IOException {
        out.writeInt(regions.size());
        for (Map.Entry<Long, long[]> e : regions.entrySet()) {
            out.writeLong(e.getKey());
            for (long l : e.getValue()) out.writeLong(l);
        }
    }

    public static Coverage read(DataInputStream in) throws IOException {
        Coverage c = new Coverage();
        int size = in.readInt();
        for (int i = 0; i < size; i++) {
            long key = in.readLong();
            long[] bits = new long[16];
            for (int j = 0; j < 16; j++) {
                bits[j] = in.readLong();
                c.count += Long.bitCount(bits[j]);
            }
            c.regions.put(key, bits);
        }
        return c;
    }
}
