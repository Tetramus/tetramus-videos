package pl.tetramus.farmscanner;

import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Mapa przeskanowanego terenu z listą farm. */
public final class MapScreen extends Screen {
    private static final int LIST_WIDTH = 170;
    private static final int ROW = 24;
    private static final int TOP = 20;
    private final Scanner scanner;
    /** Środek mapy w blokach. */
    private double centerX;
    private double centerZ;
    /** Piksele GUI na blok. */
    private double scale = 0.25;
    private int scroll;
    private Farm selected;
    private String message = "";

    public MapScreen(Scanner scanner, double x, double z) {
        super(Component.literal("Skaner farm"));
        this.scanner = scanner;
        this.centerX = x;
        this.centerZ = z;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Lista farm powstaje od nowa co 2 s, więc zaznaczenie przenosimy na nową wersję tej samej farmy. */
    private void refreshSelected() {
        if (selected == null) return;
        Farm old = selected;
        selected = scanner.farms.stream().filter(f -> f.distanceTo(old.x(), old.z()) < 32)
                .min(java.util.Comparator.comparingDouble(f -> f.distanceTo(old.x(), old.z()))).orElse(null);
    }

    private int mapWidth() {
        return width - LIST_WIDTH;
    }

    private int sx(double x) {
        return (int) Math.floor((x - centerX) * scale + mapWidth() / 2.0);
    }

    private int sy(double z) {
        return (int) Math.floor((z - centerZ) * scale + height / 2.0);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0xFF14100F);
        refreshSelected();
        ScanData data = scanner.data();
        g.enableScissor(0, 0, mapWidth(), height);
        if (data != null) {
            drawCoverage(g, data.coverage);
            for (ChunkRecord r : data.records.values()) {
                if (r.interesting()) rect(g, r.x * 16, r.z * 16, 16, r.activity > 2 ? 0xFF3E8E5A : 0xFF8A6A3A);
            }
        }
        drawRoute(g);
        for (Farm f : scanner.farms) {
            int x = sx(f.x()), y = sy(f.z()), s = f.equals(selected) ? 4 : 3;
            g.fill(x - s - 1, y - s - 1, x + s + 1, y + s + 1, f.active() ? 0xFF4DFF88 : 0xFF000000);
            g.fill(x - s, y - s, x + s, y + s, Text.color(f.type()));
        }
        if (minecraft.player != null) {
            int x = sx(minecraft.player.getX()), y = sy(minecraft.player.getZ());
            g.fill(x - 3, y - 1, x + 3, y + 1, 0xFFFF4040);
            g.fill(x - 1, y - 3, x + 1, y + 3, 0xFFFF4040);
        }
        g.fill(0, 0, mapWidth(), 14, 0xC0000000);
        int bx = (int) Math.round(centerX + (mouseX - mapWidth() / 2.0) / scale);
        int bz = (int) Math.round(centerZ + (mouseY - height / 2.0) / scale);
        g.text(font, "X " + bx + "  Z " + bz + "   Przeskanowano: "
                + (data == null ? 0 : data.coverage.count()) + " chunków", 4, 3, 0xFFFFFFFF);
        g.disableScissor();
        drawList(g, mouseX, mouseY);
    }

    private void rect(GuiGraphicsExtractor g, int x, int z, int size, int color) {
        int x1 = sx(x), y1 = sy(z), x2 = Math.max(x1 + 1, sx(x + size)), y2 = Math.max(y1 + 1, sy(z + size));
        if (x2 > 0 && y2 > 0 && x1 < mapWidth() && y1 < height) g.fill(x1, y1, x2, y2, color);
    }

    private void drawCoverage(GuiGraphicsExtractor g, Coverage coverage) {
        int region = Coverage.REGION * 16;
        for (Map.Entry<Long, long[]> e : coverage.regions().entrySet()) {
            int rx = (int) (e.getKey() >> 32), rz = e.getKey().intValue();
            int x = sx(rx * (double) region), y = sy(rz * (double) region);
            if (x > mapWidth() || y > height || x + region * scale < 0 || y + region * scale < 0) continue;
            int count = 0;
            for (long l : e.getValue()) count += Long.bitCount(l);
            if (count == 1024 || scale * 16 < 1) {
                // Przy dużym oddaleniu jasność regionu pokazuje, jaka jego część jest sprawdzona.
                int shade = 0x22 + count * 0x28 / 1024;
                rect(g, rx * region, rz * region, region, 0xFF000000 | shade << 16 | shade / 2 << 8 | shade / 2);
                continue;
            }
            for (int cz = 0; cz < 32; cz++) {
                // Poziome ciągi chunków łączymy w jeden prostokąt.
                for (int cx = 0; cx < 32; cx++) {
                    if (!coverage.contains(rx * 32 + cx, rz * 32 + cz)) continue;
                    int start = cx;
                    while (cx + 1 < 32 && coverage.contains(rx * 32 + cx + 1, rz * 32 + cz)) cx++;
                    int z0 = (rz * 32 + cz) * 16;
                    g.fill(sx((rx * 32 + start) * 16), sy(z0), sx((rx * 32 + cx + 1) * 16), sy(z0 + 16), 0xFF4A2525);
                }
            }
        }
    }

    private void drawRoute(GuiGraphicsExtractor g) {
        for (int i = scanner.routeIndex; i < scanner.route.size(); i++) {
            Route.Point p = scanner.route.get(i);
            if (i > scanner.routeIndex) {
                Route.Point o = scanner.route.get(i - 1);
                int x1 = sx(Math.min(o.x(), p.x())), x2 = sx(Math.max(o.x(), p.x())) + 1;
                int y1 = sy(Math.min(o.z(), p.z())), y2 = sy(Math.max(o.z(), p.z())) + 1;
                // Kolejne punkty zawsze dzieli linia pozioma albo pionowa.
                g.fill(x1, y1, x2, y2, 0xA04DA6FF);
            }
            int x = sx(p.x()), y = sy(p.z());
            g.fill(x - 2, y - 2, x + 2, y + 2, 0xFF4DA6FF);
        }
    }

    private void drawList(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int left = mapWidth();
        g.fill(left, 0, width, height, 0xFF1E1A19);
        List<Farm> farms = scanner.farms;
        g.text(font, "Farmy: " + farms.size(), left + 6, 6, 0xFFFFFFFF);
        g.enableScissor(left, TOP, width, height - 40);
        for (int i = scroll; i < farms.size(); i++) {
            int y = TOP + (i - scroll) * ROW;
            if (y > height - 40) break;
            Farm f = farms.get(i);
            boolean hover = mouseX >= left && mouseY >= y && mouseY < y + ROW;
            if (f.equals(selected) || hover) g.fill(left, y, width, y + ROW - 1, 0xFF3A3230);
            g.fill(left + 4, y + 3, left + 7, y + ROW - 5, Text.color(f.type()));
            g.text(font, Text.name(f.type()) + (f.active() ? " §a●" : ""), left + 11, y + 2, 0xFFFFFFFF);
            g.text(font, f.x() + " " + f.y() + " " + f.z(), left + 11, y + 12, 0xFFAAAAAA);
            String score = String.valueOf(f.score());
            g.text(font, score, width - 6 - font.width(score), y + 2, 0xFFFFD36A);
        }
        g.disableScissor();
        if (farms.isEmpty()) g.text(font, "Nic jeszcze nie znaleziono", left + 6, TOP + 4, 0xFFAAAAAA);
        int y = height - 36;
        if (selected != null) {
            g.text(font, "Hopery " + selected.hoppers() + "  skrzynie " + selected.containers()
                    + "  moby " + selected.mobs(), left + 6, y, 0xFFCCCCCC);
            g.text(font, selected.player().isEmpty() ? "Gracza nie widziano" : "Gracz: " + selected.player(),
                    left + 6, y + 11, 0xFFCCCCCC);
        }
        g.text(font, message.isEmpty() ? "PPM: kopiuj kordy" : message, left + 6, y + 23, 0xFF888888);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y();
        Farm hit = null;
        if (x >= mapWidth()) {
            int i = scroll + (int) ((y - TOP) / ROW);
            if (y >= TOP && y < height - 40 && i < scanner.farms.size()) hit = scanner.farms.get(i);
            if (hit != null) {
                centerX = hit.x();
                centerZ = hit.z();
            }
        } else {
            for (Farm f : scanner.farms) {
                if (Math.abs(sx(f.x()) - x) <= 5 && Math.abs(sy(f.z()) - y) <= 5) hit = f;
            }
        }
        if (hit == null) return super.mouseClicked(event, doubleClick);
        selected = hit;
        message = "";
        if (event.button() == 1) {
            minecraft.keyboardHandler.setClipboard(hit.x() + " " + hit.y() + " " + hit.z());
            message = "Skopiowano kordy";
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.x() >= mapWidth()) return false;
        centerX -= dx / scale;
        centerZ -= dy / scale;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        if (x >= mapWidth()) {
            scroll = Math.clamp(scroll - (int) Math.signum(v) * 2, 0, Math.max(0, scanner.farms.size() - 1));
            return true;
        }
        double before = scale;
        scale = Math.clamp(scale * Math.pow(1.25, v), 0.002, 8);
        // Punkt pod kursorem zostaje na miejscu.
        centerX += (x - mapWidth() / 2.0) * (1 / before - 1 / scale);
        centerZ += (y - height / 2.0) * (1 / before - 1 / scale);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (FarmScannerMod.MAP_KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
