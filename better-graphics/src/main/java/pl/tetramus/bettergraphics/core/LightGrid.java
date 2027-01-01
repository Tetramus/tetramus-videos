package pl.tetramus.bettergraphics.core;

import java.util.Arrays;

/** Box of cells through which coloured light spreads, one level weaker per block, around solid blocks and tinted by coloured glass. */
public final class LightGrid {
    public static final int MAX = 15;
    private static final byte OPEN = 0, SOLID = 1, GLASS = 2;
    private final int sx, sy, sz;
    private final byte[] kind;
    private final int[] glass;
    private final byte[][] levels = new byte[3][];
    private final int[][] queue = new int[MAX + 1][256];
    private final int[] queued = new int[MAX + 1];
    private boolean anyGlass;

    public LightGrid(int sx, int sy, int sz) {
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        kind = new byte[sx * sy * sz];
        glass = new int[kind.length];
        for (int c = 0; c < 3; c++) levels[c] = new byte[kind.length];
    }

    public void clear() {
        Arrays.fill(kind, OPEN);
        for (byte[] channel : levels) Arrays.fill(channel, (byte) 0);
        anyGlass = false;
    }

    private int index(int x, int y, int z) { return (y * sz + z) * sx + x; }

    public void solid(int x, int y, int z) { kind[index(x, y, z)] = SOLID; }

    /** Light passing through this cell takes the given colour. */
    public void glass(int x, int y, int z, int rgb) {
        int i = index(x, y, z);
        kind[i] = GLASS;
        glass[i] = rgb;
        anyGlass = true;
    }

    public void source(int x, int y, int z, int level, int rgb) {
        int i = index(x, y, z);
        for (int c = 0; c < 3; c++) levels[c][i] = (byte) Math.round(level * (rgb >> 16 - 8 * c & 255) / 255f);
    }

    private void push(int level, int i) {
        if (queued[level] == queue[level].length) queue[level] = Arrays.copyOf(queue[level], queued[level] * 2);
        queue[level][queued[level]++] = i;
    }

    public void spread() {
        flow();
        // Glass holds light back at first, then shines on in its own colour. Twice, for two panes in a row.
        for (int round = 0; anyGlass && round < 2; round++) {
            for (int i = 0; i < kind.length; i++) if (kind[i] == GLASS) shineThrough(i);
            flow();
        }
    }

    private void shineThrough(int i) {
        int x = i % sx, z = i / sx % sz, y = i / sx / sz, best = 0;
        for (byte[] light : levels) {
            if (x > 0) best = Math.max(best, light[i - 1]);
            if (x < sx - 1) best = Math.max(best, light[i + 1]);
            if (z > 0) best = Math.max(best, light[i - sx]);
            if (z < sz - 1) best = Math.max(best, light[i + sx]);
            if (y > 0) best = Math.max(best, light[i - sx * sz]);
            if (y < sy - 1) best = Math.max(best, light[i + sx * sz]);
        }
        for (int c = 0; c < 3; c++) {
            levels[c][i] = (byte) Math.max(levels[c][i], Math.round((best - 1) * (glass[i] >> 16 - 8 * c & 255) / 255f));
        }
    }

    private void flow() {
        for (int c = 0; c < 3; c++) {
            byte[] light = levels[c];
            for (int i = 0; i < light.length; i++) if (light[i] > 1) push(light[i], i);
            // Brightest first: every cell gets its final level the first time it is reached at that level.
            for (int level = MAX; level > 1; level--) {
                for (int n = 0; n < queued[level]; n++) {
                    int i = queue[level][n];
                    if (light[i] != level) continue;
                    int x = i % sx, z = i / sx % sz, y = i / sx / sz;
                    if (x > 0) reach(light, i - 1, level);
                    if (x < sx - 1) reach(light, i + 1, level);
                    if (z > 0) reach(light, i - sx, level);
                    if (z < sz - 1) reach(light, i + sx, level);
                    if (y > 0) reach(light, i - sx * sz, level);
                    if (y < sy - 1) reach(light, i + sx * sz, level);
                }
                queued[level] = 0;
            }
        }
    }

    private void reach(byte[] light, int i, int from) {
        if (kind[i] != OPEN) return;
        int level = from - 1;
        if (level <= light[i]) return;
        light[i] = (byte) level;
        if (level > 1) push(level, i);
    }

    /** Level of a channel; a solid cell answers with the mean of the open cells it touches, which hides it when blending cells. */
    public float level(int c, int x, int y, int z) {
        int i = index(x, y, z);
        byte[] light = levels[c];
        if (kind[i] != SOLID || light[i] > 0) return light[i];
        int sum = 0, count = 0;
        for (int n = 0; n < 6; n++) {
            int nx = x + (n == 0 ? -1 : n == 1 ? 1 : 0), ny = y + (n == 2 ? -1 : n == 3 ? 1 : 0), nz = z + (n == 4 ? -1 : n == 5 ? 1 : 0);
            if (nx < 0 || ny < 0 || nz < 0 || nx >= sx || ny >= sy || nz >= sz) continue;
            int j = index(nx, ny, nz);
            if (kind[j] == SOLID) continue;
            sum += light[j];
            count++;
        }
        return count == 0 ? 0 : (float) sum / count;
    }
}
