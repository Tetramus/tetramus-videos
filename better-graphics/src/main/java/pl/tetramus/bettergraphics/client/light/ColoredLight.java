package pl.tetramus.bettergraphics.client.light;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.core.LightGrid;

/** Coloured light of the blocks around the camera, worked out on a second thread from copied chunk sections. */
public final class ColoredLight {
    static final int SIZE = 96, HEIGHT = 64, TILES = 8;
    static final int MAX_LAMPS = 16;
    private static final int STEP = 8, REFRESH_TICKS = 40, SOON_TICKS = 2;

    /** A finished picture of the grid: horizontal slices side by side, light in RGB and daylight in alpha. */
    record Result(NativeImage image, int x, int y, int z, int round) {}

    /** Light of something that moves. */
    record Lamp(Entity entity, float up, float reach, int rgb) {}

    private record Section(PalettedContainer<BlockState> blocks, DataLayer sky, int plainSky) {}

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task, "Better Graphics light");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final LightGrid GRID = new LightGrid(SIZE, HEIGHT, SIZE);
    private static final AtomicReference<Result> READY = new AtomicReference<>();
    private static volatile boolean busy;
    private static volatile int round;
    private static boolean dirty = true;
    private static int age, originX, originY, originZ;
    private static List<Lamp> lamps = List.of();

    private ColoredLight() {}

    static List<Lamp> lamps() { return lamps; }

    static int round() { return round; }

    /** The newest finished grid, once. */
    static Result take() { return READY.getAndSet(null); }

    public static void reset() {
        round++;
        dirty = true;
        lamps = List.of();
    }

    public static void changed(BlockPos pos) {
        int x = pos.getX() - originX, y = pos.getY() - originY, z = pos.getZ() - originZ;
        if (x >= 0 && y >= 0 && z >= 0 && x < SIZE && y < HEIGHT && z < SIZE) dirty = true;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        Vec3 eye = mc.gameRenderer.mainCamera().position();
        lamps = findLamps(level, eye);
        int x = snap(eye.x, SIZE), y = snap(eye.y, HEIGHT), z = snap(eye.z, SIZE);
        age++;
        boolean moved = x != originX || y != originY || z != originZ;
        if (busy || !(moved || age >= REFRESH_TICKS || dirty && age >= SOON_TICKS)) return;
        originX = x;
        originY = y;
        originZ = z;
        age = 0;
        dirty = false;
        Section[] sections = copy(level, x, y, z);
        int now = round;
        busy = true;
        WORKER.execute(() -> {
            try {
                Result old = READY.getAndSet(new Result(build(sections, x, y, z), x, y, z, now));
                if (old != null) old.image.close();
            } catch (RuntimeException e) {
                LogUtils.getLogger().warn("Better Graphics: coloured light failed", e);
            } finally {
                busy = false;
            }
        });
    }

    private static int snap(double eye, int size) { return Math.floorDiv((int) Math.floor(eye) + STEP / 2, STEP) * STEP - size / 2; }

    private static int sections(int from, int size) { return (from + size - 1 >> 4) - (from >> 4) + 1; }

    private static Section[] copy(ClientLevel level, int x, int y, int z) {
        int nx = sections(x, SIZE), ny = sections(y, HEIGHT), nz = sections(z, SIZE);
        Section[] out = new Section[nx * ny * nz];
        boolean hasSky = level.dimensionType().hasSkyLight();
        for (int i = 0; i < nx; i++) for (int k = 0; k < nz; k++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow((x >> 4) + i, (z >> 4) + k);
            if (chunk == null) continue;
            for (int j = 0; j < ny; j++) {
                int sy = (y >> 4) + j, index = level.getSectionIndexFromSectionY(sy);
                LevelChunkSection section = index >= 0 && index < chunk.getSectionsCount() ? chunk.getSection(index) : null;
                SectionPos pos = SectionPos.of((x >> 4) + i, sy, (z >> 4) + k);
                DataLayer sky = hasSky ? level.getLightEngine().getLayerListener(LightLayer.SKY).getDataLayerData(pos) : null;
                out[(j * nz + k) * nx + i] = new Section(section == null || section.hasOnlyAir() ? null : section.getStates().copy(),
                        sky == null ? null : sky.copy(), hasSky && sky == null ? level.getBrightness(LightLayer.SKY, pos.center()) : 0);
            }
        }
        return out;
    }

    private static NativeImage build(Section[] sections, int x0, int y0, int z0) {
        int nx = sections(x0, SIZE), nz = sections(z0, SIZE);
        GRID.clear();
        byte[] sky = new byte[SIZE * HEIGHT * SIZE];
        for (int y = 0; y < HEIGHT; y++) for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) {
            int wx = x0 + x, wy = y0 + y, wz = z0 + z;
            Section s = sections[(((wy >> 4) - (y0 >> 4)) * nz + (wz >> 4) - (z0 >> 4)) * nx + (wx >> 4) - (x0 >> 4)];
            if (s == null) continue;
            sky[(y * SIZE + z) * SIZE + x] = (byte) (s.sky == null ? s.plainSky : s.sky.get(wx & 15, wy & 15, wz & 15));
            if (s.blocks == null) continue;
            BlockState state = s.blocks.get(wx & 15, wy & 15, wz & 15);
            if (state.isAir()) continue;
            int level = state.getLightEmission();
            if (level > 0) GRID.source(x, y, z, level, LightColors.of(state));
            if (state.isSolidRender()) {
                GRID.solid(x, y, z);
            } else {
                int glass = LightColors.glass(state);
                if (glass != 0) GRID.glass(x, y, z, glass);
            }
        }
        GRID.spread();
        NativeImage image = new NativeImage(SIZE * TILES, HEIGHT / TILES * SIZE, false);
        for (int y = 0; y < HEIGHT; y++) for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) {
            int r = Math.round(GRID.level(0, x, y, z) * 17), g = Math.round(GRID.level(1, x, y, z) * 17), b = Math.round(GRID.level(2, x, y, z) * 17);
            image.setPixelABGR(y % TILES * SIZE + x, y / TILES * SIZE + z, sky[(y * SIZE + z) * SIZE + x] * 17 << 24 | b << 16 | g << 8 | r);
        }
        return image;
    }

    private static List<Lamp> findLamps(ClientLevel level, Vec3 eye) {
        List<Lamp> found = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            if (e.distanceToSqr(eye) > 48 * 48 || e.isSpectator()) continue;
            int light = LightColors.of(e);
            float up = e.getBbHeight() * 0.5f;
            if (light == 0 && e instanceof LivingEntity living) {
                int main = LightColors.of(living.getMainHandItem()), off = LightColors.of(living.getOffhandItem());
                light = main >>> 24 >= off >>> 24 ? main : off;
                up = e.getBbHeight() * 0.7f;
            } else if (light == 0 && e instanceof ItemEntity item) {
                light = LightColors.of(item.getItem());
            }
            if (light != 0) found.add(new Lamp(e, up, 2 + 0.6f * (light >>> 24), light & 0xFFFFFF));
        }
        found.sort(Comparator.comparingDouble(l -> l.entity.distanceToSqr(eye)));
        return List.copyOf(found.subList(0, Math.min(MAX_LAMPS, found.size())));
    }
}
