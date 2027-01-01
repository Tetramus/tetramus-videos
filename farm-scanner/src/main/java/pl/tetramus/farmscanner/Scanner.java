package pl.tetramus.farmscanner;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * Czyta chunki i moby, które serwer i tak przysłał klientowi. Niczego nie wysyła do serwera
 * i nie steruje postacią.
 */
public final class Scanner {
    private static final Logger LOG = LogUtils.getLogger();
    /** Pierwszy blok nad górnym bedrockiem Netheru. */
    static final int ROOF_Y = 128;
    private static final long TICK_BUDGET_NANOS = 2_000_000;
    private static final int ROUTE_REACHED = 24;

    public boolean enabled = true;
    /** Skanuj tylko dach Netheru. Wyłączone: cała wysokość, ale liczone są same maszyny. */
    public boolean roofOnly = true;
    public List<Farm> farms = List.of();
    public List<Route.Point> route = List.of();
    public int routeIndex;

    private ScanData data;
    private Path dataDir;
    private ClientLevel level;
    private int cursor;
    private int ticks;
    private final Map<Long, Integer> machineHashes = new HashMap<>();

    public ScanData data() {
        return data;
    }

    public boolean onRoofMode() {
        return roofOnly && level != null && level.dimension() == Level.NETHER;
    }

    /** W trybie dachu inne wymiary są pomijane, żeby mapa nie mieszała się z bazami graczy. */
    public boolean active() {
        return enabled && data != null && (!roofOnly || onRoofMode());
    }

    public void tick(Minecraft mc) {
        if (mc.level != level) switchLevel(mc);
        if (level == null || mc.player == null) return;
        ticks++;
        if (active()) {
            scanChunks(mc.player, Math.max(2, mc.options.getEffectiveRenderDistance()));
            if (ticks % 20 == 0) scanEntities(mc.player);
            if (ticks % 40 == 0) farms = FarmFinder.find(data.records.values());
            if (ticks % 1200 == 0) save();
        }
        if (routeIndex < route.size()) {
            Route.Point p = route.get(routeIndex);
            if (Math.hypot(mc.player.getX() - p.x(), mc.player.getZ() - p.z()) < ROUTE_REACHED) routeIndex++;
        }
    }

    private void switchLevel(Minecraft mc) {
        save();
        level = mc.level;
        data = null;
        farms = List.of();
        machineHashes.clear();
        cursor = 0;
        if (level == null) return;
        String server = mc.getCurrentServer() != null ? mc.getCurrentServer().ip
                : mc.getSingleplayerServer() != null
                        ? "sp_" + mc.getSingleplayerServer().getWorldData().getLevelName() : "unknown";
        dataDir = FMLPaths.CONFIGDIR.get().resolve("farmscanner").resolve(safe(server))
                .resolve(safe(level.dimension().identifier().toString()));
        try {
            data = ScanData.load(dataDir);
            farms = FarmFinder.find(data.records.values());
        } catch (IOException | RuntimeException e) {
            // Nie zaczynamy od pustych danych, bo następny zapis nadpisałby stare wyniki.
            LOG.error("Nie można wczytać skanu z {}; skanowanie wyłączone", dataDir, e);
        }
    }

    private static String safe(String s) {
        return s.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    public void save() {
        if (data == null) return;
        try {
            data.save();
        } catch (IOException e) {
            LOG.error("Nie można zapisać skanu do {}", dataDir, e);
        }
    }

    public void clear() {
        if (data == null) return;
        data.clear();
        machineHashes.clear();
        farms = List.of();
        save();
    }

    private void scanChunks(LocalPlayer player, int radius) {
        long deadline = System.nanoTime() + TICK_BUDGET_NANOS;
        int px = player.chunkPosition().x(), pz = player.chunkPosition().z();
        // Najpierw nowe chunki: przy szybkim locie mogą zaraz zniknąć z zasięgu.
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (data.coverage.contains(px + dx, pz + dz)) continue;
                LevelChunk chunk = chunk(px + dx, pz + dz);
                if (chunk == null) continue;
                scanChunk(chunk, player);
                if (System.nanoTime() > deadline) return;
            }
        }
        int side = radius * 2 + 1;
        for (int i = 0; i < side * side && System.nanoTime() < deadline; i++) {
            cursor = (cursor + 1) % (side * side);
            LevelChunk chunk = chunk(px + cursor % side - radius, pz + cursor / side - radius);
            if (chunk != null) scanChunk(chunk, player);
        }
    }

    private LevelChunk chunk(int x, int z) {
        return level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
    }

    private void scanChunk(LevelChunk chunk, LocalPlayer player) {
        boolean roof = onRoofMode();
        ChunkRecord found = new ChunkRecord(chunk.getPos().x(), chunk.getPos().z());
        found.minY = Integer.MAX_VALUE;
        found.maxY = Integer.MIN_VALUE;
        int hash = 1;
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            if (roof && baseY < ROOF_Y) continue;
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir()) continue;
            // Paleta sekcji pozwala pominąć naturalny teren bez czytania 4096 bloków.
            if (!roof && !section.maybeHas(Scanner::isMachine)) continue;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (state.isAir() || (roof ? isNaturalOnRoof(state) : !isMachine(state))) continue;
                        found.blocks++;
                        found.minY = Math.min(found.minY, baseY + y);
                        found.maxY = Math.max(found.maxY, baseY + y);
                        if (count(state, found)) {
                            hash = 31 * hash + Block.getId(state);
                            hash = 31 * hash + ((baseY + y) << 8 | z << 4 | x);
                        }
                    }
                }
            }
        }
        store(found, hash, player);
    }

    private void store(ChunkRecord found, int hash, LocalPlayer player) {
        long key = FarmFinder.key(found.x, found.z);
        data.coverage.add(found.x, found.z);
        ChunkRecord r = data.records.get(key);
        if (found.blocks == 0) {
            // Zachowujemy chunk tylko wtedy, gdy coś w nim jeszcze może być (np. moby bez bloków).
            if (r != null && r.mobs() + r.minecarts == 0) data.records.remove(key);
            else if (r != null) copyBlocks(found, r);
            machineHashes.remove(key);
            return;
        }
        if (r == null) data.records.put(key, r = new ChunkRecord(found.x, found.z));
        copyBlocks(found, r);
        r.lastSeen = System.currentTimeMillis();
        Integer before = machineHashes.put(key, hash);
        // Zmiany obok gracza pomijamy, bo mógł je spowodować sam, np. klikając dźwignię.
        boolean mine = Math.abs(player.chunkPosition().x() - r.x) <= 1 && Math.abs(player.chunkPosition().z() - r.z) <= 1;
        if (before != null && before != hash && !mine) markActive(r);
    }

    private static void copyBlocks(ChunkRecord from, ChunkRecord to) {
        to.blocks = from.blocks;
        to.hoppers = from.hoppers;
        to.containers = from.containers;
        to.redstone = from.redstone;
        to.portals = from.portals;
        to.froglights = from.froglights;
        to.minY = from.minY;
        to.maxY = from.maxY;
    }

    private static void markActive(ChunkRecord r) {
        r.activity = Math.min(1000, r.activity + 1);
        r.lastActive = System.currentTimeMillis();
    }

    /** Zlicza blok. Zwraca true, gdy zmiana jego stanu oznacza pracującą maszynę. */
    private static boolean count(BlockState s, ChunkRecord r) {
        if (s.is(Blocks.NETHER_PORTAL)) {
            r.portals++;
        } else if (isFroglight(s)) {
            r.froglights++;
        } else if (s.is(Blocks.HOPPER)) {
            r.hoppers++;
            return true;
        } else if (isContainer(s)) {
            r.containers++;
        } else if (isRedstone(s)) {
            r.redstone++;
            return true;
        }
        return false;
    }

    private static boolean isMachine(BlockState s) {
        return s.is(Blocks.HOPPER) || isFroglight(s) || isContainer(s) || isRedstone(s);
    }

    private static boolean isFroglight(BlockState s) {
        return s.is(Blocks.OCHRE_FROGLIGHT) || s.is(Blocks.PEARLESCENT_FROGLIGHT) || s.is(Blocks.VERDANT_FROGLIGHT);
    }

    private static boolean isContainer(BlockState s) {
        return s.getBlock() instanceof ChestBlock || s.is(Blocks.BARREL)
                || s.is(net.minecraft.tags.BlockTags.SHULKER_BOXES);
    }

    private static boolean isRedstone(BlockState s) {
        return s.is(Blocks.MOVING_PISTON) || s.is(Blocks.PISTON) || s.is(Blocks.STICKY_PISTON)
                || s.is(Blocks.PISTON_HEAD) || s.is(Blocks.OBSERVER) || s.is(Blocks.REPEATER)
                || s.is(Blocks.COMPARATOR) || s.is(Blocks.REDSTONE_WIRE) || s.is(Blocks.REDSTONE_TORCH)
                || s.is(Blocks.REDSTONE_WALL_TORCH) || s.is(Blocks.DROPPER) || s.is(Blocks.DISPENSER)
                || s.is(Blocks.CRAFTER) || s.getBlock() instanceof BaseRailBlock
                || (s.hasProperty(BlockStateProperties.POWERED) && s.is(Blocks.LEVER));
    }

    private static boolean isNaturalOnRoof(BlockState s) {
        return s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM);
    }

    private void scanEntities(LocalPlayer self) {
        boolean roof = onRoofMode();
        Map<Long, ChunkRecord> seen = new HashMap<>();
        for (Entity e : level.entitiesForRendering()) {
            if (e == self || (roof && e.getY() < ROOF_Y - 1)) continue;
            boolean player = e instanceof Player;
            boolean cart = e instanceof AbstractMinecart;
            if (!player && !cart && !(e instanceof Mob)) continue;
            int cx = e.chunkPosition().x(), cz = e.chunkPosition().z();
            ChunkRecord s = seen.computeIfAbsent(FarmFinder.key(cx, cz), k -> new ChunkRecord(cx, cz));
            EntityType<?> t = e.getType();
            if (player) s.player = e.getName().getString();
            else if (cart) {
                s.minecarts++;
                if (Math.hypot(e.getX() - e.xOld, e.getZ() - e.zOld) > 0.02) s.activity = 1;
            } else if (t == EntityTypes.MAGMA_CUBE) s.magmaCubes++;
            else if (t == EntityTypes.FROG) s.frogs++;
            else if (t == EntityTypes.HOGLIN) s.hoglins++;
            else if (t == EntityTypes.ZOMBIFIED_PIGLIN || t == EntityTypes.PIGLIN) s.piglins++;
            else if (t == EntityTypes.GHAST) s.ghasts++;
            else s.otherMobs++;
        }
        for (ChunkRecord s : seen.values()) {
            long key = FarmFinder.key(s.x, s.z);
            ChunkRecord r = data.records.get(key);
            if (r == null) data.records.put(key, r = new ChunkRecord(s.x, s.z));
            // Maksimum, bo serwer pokazuje moby tylko z bliska i po odejściu licznik spadłby do zera.
            r.magmaCubes = Math.max(r.magmaCubes, s.magmaCubes);
            r.frogs = Math.max(r.frogs, s.frogs);
            r.hoglins = Math.max(r.hoglins, s.hoglins);
            r.piglins = Math.max(r.piglins, s.piglins);
            r.ghasts = Math.max(r.ghasts, s.ghasts);
            r.otherMobs = Math.max(r.otherMobs, s.otherMobs);
            r.minecarts = Math.max(r.minecarts, s.minecarts);
            if (!s.player.isEmpty()) r.player = s.player;
            r.lastSeen = System.currentTimeMillis();
            if (s.activity > 0) markActive(r);
        }
    }

    public List<Farm> nearest(double x, double z) {
        List<Farm> list = new ArrayList<>(farms);
        list.sort(java.util.Comparator.comparingDouble(f -> f.distanceTo(x, z)));
        return list;
    }
}
