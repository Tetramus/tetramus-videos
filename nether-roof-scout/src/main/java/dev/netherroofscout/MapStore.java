package dev.netherroofscout;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.slf4j.Logger;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Mapa jednego serwera/świata: sprawdzone chunki i znaleziska. */
public final class MapStore {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int VERSION = 1;
    /** Bok komórki zbiorczej (w chunkach) używanej przy dużym oddaleniu mapy. */
    public static final int COARSE = 8;

    private final Path file;
    public final LongOpenHashSet explored = new LongOpenHashSet();
    public final LongOpenHashSet exploredCoarse = new LongOpenHashSet();
    public final Long2ObjectOpenHashMap<Finding> findings = new Long2ObjectOpenHashMap<>();
    private boolean dirty;

    public MapStore(Path file) {
        this.file = file;
        if (Files.exists(file)) load();
    }

    public static long key(int x, int z) {
        return (x & 0xFFFFFFFFL) | ((long) z << 32);
    }

    public static int keyX(long key) {
        return (int) key;
    }

    public static int keyZ(long key) {
        return (int) (key >> 32);
    }

    private void addExplored(long key) {
        explored.add(key);
        exploredCoarse.add(key(Math.floorDiv(keyX(key), COARSE), Math.floorDiv(keyZ(key), COARSE)));
    }

    /** @return true, jeśli to nowa baza z dala od wcześniej znanych */
    public boolean record(int chunkX, int chunkZ, Finding finding) {
        long key = key(chunkX, chunkZ);
        boolean fresh = finding != null && finding.type().isBase() && !baseNearby(chunkX, chunkZ, 4);
        if (!explored.contains(key)) {
            addExplored(key);
            dirty = true;
        }
        Finding old = finding == null ? findings.remove(key) : findings.put(key, finding);
        if (finding == null ? old != null : !finding.equals(old)) dirty = true;
        return fresh;
    }

    private boolean baseNearby(int chunkX, int chunkZ, int range) {
        for (int x = -range; x <= range; x++)
            for (int z = -range; z <= range; z++) {
                Finding f = findings.get(key(chunkX + x, chunkZ + z));
                if (f != null && f.type().isBase()) return true;
            }
        return false;
    }

    private void load() {
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
            int version = in.readInt();
            if (version != VERSION) throw new IOException("Nieznana wersja pliku: " + version);
            for (int n = in.readInt(); n > 0; n--) addExplored(in.readLong());
            Finding.Type[] types = Finding.Type.values();
            for (int n = in.readInt(); n > 0; n--) {
                long key = in.readLong();
                findings.put(key, new Finding(types[in.readByte()], in.readInt(), in.readInt(), in.readInt(), in.readInt()));
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Nie udało się wczytać mapy {}", file, e);
            explored.clear();
            exploredCoarse.clear();
            findings.clear();
            try { // nie nadpisuj uszkodzonego pliku
                Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveError) {
                LOGGER.error("Nie udało się odłożyć uszkodzonej mapy", moveError);
            }
        }
    }

    public void save() {
        if (!dirty) return;
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            try (var out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(temp))))) {
                out.writeInt(VERSION);
                out.writeInt(explored.size());
                for (long key : explored) out.writeLong(key);
                out.writeInt(findings.size());
                for (var entry : findings.long2ObjectEntrySet()) {
                    Finding f = entry.getValue();
                    out.writeLong(entry.getLongKey());
                    out.writeByte(f.type().ordinal());
                    out.writeInt(f.x());
                    out.writeInt(f.y());
                    out.writeInt(f.z());
                    out.writeInt(f.blocks());
                }
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            LOGGER.error("Nie udało się zapisać mapy {}", file, e);
        }
    }
}
