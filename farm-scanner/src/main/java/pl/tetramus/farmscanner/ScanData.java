package pl.tetramus.farmscanner;

import com.google.gson.Gson;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Wyniki skanu jednego wymiaru na jednym serwerze. */
public final class ScanData {
    private static final Gson GSON = new Gson();
    public final Map<Long, ChunkRecord> records = new HashMap<>();
    public Coverage coverage = new Coverage();
    private final Path dir;

    private ScanData(Path dir) {
        this.dir = dir;
    }

    public static ScanData load(Path dir) throws IOException {
        ScanData data = new ScanData(dir);
        Path chunks = dir.resolve("chunks.json");
        if (Files.exists(chunks)) {
            try (Reader r = Files.newBufferedReader(chunks)) {
                ChunkRecord[] list = GSON.fromJson(r, ChunkRecord[].class);
                if (list != null) for (ChunkRecord c : list) data.records.put(FarmFinder.key(c.x, c.z), c);
            }
        }
        Path coverage = dir.resolve("coverage.bin");
        if (Files.exists(coverage)) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(coverage)))) {
                data.coverage = Coverage.read(in);
            }
        }
        return data;
    }

    /** Zapis przez plik tymczasowy, żeby awaria gry nie zniszczyła poprzednich wyników. */
    public void save() throws IOException {
        Files.createDirectories(dir);
        Path tmp = dir.resolve("chunks.json.tmp");
        try (Writer w = Files.newBufferedWriter(tmp)) {
            GSON.toJson(List.copyOf(records.values()), w);
        }
        Files.move(tmp, dir.resolve("chunks.json"), StandardCopyOption.REPLACE_EXISTING);
        tmp = dir.resolve("coverage.bin.tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
            coverage.write(out);
        }
        Files.move(tmp, dir.resolve("coverage.bin"), StandardCopyOption.REPLACE_EXISTING);
    }

    public void clear() {
        records.clear();
        coverage = new Coverage();
    }
}
