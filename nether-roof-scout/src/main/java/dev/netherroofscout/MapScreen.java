package dev.netherroofscout;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** Mapa sprawdzonego terenu i znalezisk. Kółko: przybliżenie, przeciąganie: przesuwanie. */
public final class MapScreen extends Screen {
    private static final double MIN_SCALE = 0.125, MAX_SCALE = 16;
    /** Piksele GUI na chunk; zapamiętane między otwarciami. */
    private static double scale = 4;

    private final ClientHandler handler;
    /** Środek widoku w chunkach. */
    private double centerX, centerZ;
    private boolean follow = true;
    private Button autopilotButton;

    MapScreen(ClientHandler handler) {
        super(Component.translatable("netherroofscout.map.title"));
        this.handler = handler;
    }

    @Override
    protected void init() {
        int y = height - 24;
        int w = Math.min(150, (width - 20) / 3);
        autopilotButton = addRenderableWidget(Button.builder(autopilotLabel(), b -> handler.autopilot.toggle())
                .bounds(5, y, w, 20).build());
        addRenderableWidget(Button.builder(reactionLabel(), b -> {
            boolean logout = Config.REACTION.get() == Config.Reaction.LOGOUT;
            Config.REACTION.set(logout ? Config.Reaction.TURN_BACK : Config.Reaction.LOGOUT);
            Config.REACTION.save();
            b.setMessage(reactionLabel());
        }).bounds(10 + w, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("netherroofscout.map.center"), b -> follow = true)
                .bounds(15 + 2 * w, y, w, 20).build());
    }

    private Component autopilotLabel() {
        return Component.translatable(handler.autopilot.isActive() ? "netherroofscout.map.stop" : "netherroofscout.map.start");
    }

    private static Component reactionLabel() {
        return Component.translatable("netherroofscout.map.reaction."
                + (Config.REACTION.get() == Config.Reaction.LOGOUT ? "logout" : "turn_back"));
    }

    private double screenX(double chunkX) {
        return width / 2.0 + (chunkX - centerX) * scale;
    }

    private double screenY(double chunkZ) {
        return height / 2.0 + (chunkZ - centerZ) * scale;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, width, height, 0xF0101014);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        LocalPlayer player = minecraft.player;
        MapStore map = handler.map();
        if (player == null || map == null) return;
        boolean inNether = player.level().dimension() == Level.NETHER;
        if (follow && inNether) {
            centerX = player.getX() / 16;
            centerZ = player.getZ() / 16;
        }

        if (scale >= 1) drawExplored(g, map.explored, 1);
        else drawExplored(g, map.exploredCoarse, MapStore.COARSE);

        Finding hovered = null;
        int size = Math.max(3, Mth.ceil(scale));
        // Drogi pod spodem, żeby nie zasłaniały baz.
        for (int pass = 0; pass < 2; pass++)
            for (var entry : map.findings.long2ObjectEntrySet()) {
                Finding f = entry.getValue();
                if ((f.type().isBase() ? 1 : 0) != pass) continue;
                int x = Mth.floor(screenX(MapStore.keyX(entry.getLongKey())));
                int y = Mth.floor(screenY(MapStore.keyZ(entry.getLongKey())));
                if (x < -size || y < -size || x > width || y > height) continue;
                g.fill(x, y, x + size, y + size, f.type().color);
                if (mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size) hovered = f;
            }

        if (inNether) drawPlayer(g, player);
        drawLegend(g);
        int blockX = Mth.floor((centerX + (mouseX - width / 2.0) / scale) * 16);
        int blockZ = Mth.floor((centerZ + (mouseY - height / 2.0) / scale) * 16);
        g.centeredText(font, "X " + blockX + "  Z " + blockZ, width / 2, 6, 0xFFFFFFFF);
        autopilotButton.setMessage(autopilotLabel());
        super.extractRenderState(g, mouseX, mouseY, a);
        if (hovered != null)
            g.setTooltipForNextFrame(Component.translatable("netherroofscout.map.tooltip", typeName(hovered.type()),
                    hovered.x(), hovered.y(), hovered.z(), hovered.blocks()), mouseX, mouseY);
    }

    /** Rysuje poziomymi paskami, żeby duża mapa nie była tysiącami kwadracików. */
    private void drawExplored(GuiGraphicsExtractor g, LongOpenHashSet cells, int cellChunks) {
        double px = scale * cellChunks;
        int minX = Mth.floor((centerX - width / 2.0 / scale) / cellChunks), maxX = minX + Mth.ceil(width / px) + 1;
        int minZ = Mth.floor((centerZ - height / 2.0 / scale) / cellChunks), maxZ = minZ + Mth.ceil(height / px) + 1;
        for (int z = minZ; z <= maxZ; z++) {
            int runStart = Integer.MIN_VALUE;
            for (int x = minX; x <= maxX + 1; x++) {
                boolean on = x <= maxX && cells.contains(MapStore.key(x, z));
                if (on && runStart == Integer.MIN_VALUE) runStart = x;
                if (!on && runStart != Integer.MIN_VALUE) {
                    g.fill(Mth.floor(screenX(runStart * cellChunks)), Mth.floor(screenY(z * cellChunks)),
                            Mth.floor(screenX(x * cellChunks)), Mth.floor(screenY((z + 1) * cellChunks)), 0xFF3A2424);
                    runStart = Integer.MIN_VALUE;
                }
            }
        }
    }

    private void drawPlayer(GuiGraphicsExtractor g, LocalPlayer player) {
        int x = Mth.floor(screenX(player.getX() / 16)), y = Mth.floor(screenY(player.getZ() / 16));
        double yaw = Math.toRadians(player.getYRot());
        double dx = -Math.sin(yaw), dz = Math.cos(yaw);
        if (handler.autopilot.isActive()) {
            dx = handler.autopilot.dirX();
            dz = handler.autopilot.dirZ();
        }
        for (int i = 3; i < (handler.autopilot.isActive() ? 40 : 9); i += 2) {
            int lx = x + (int) Math.round(dx * i), ly = y + (int) Math.round(dz * i);
            g.fill(lx, ly, lx + 1, ly + 1, 0xFF40FF70);
        }
        g.fill(x - 2, y - 2, x + 3, y + 3, 0xFF000000);
        g.fill(x - 1, y - 1, x + 2, y + 2, 0xFF40FF70);
    }

    private void drawLegend(GuiGraphicsExtractor g) {
        int y = 8;
        for (Finding.Type type : Finding.Type.values()) {
            g.fill(6, y, 13, y + 7, type.color);
            g.text(font, typeName(type), 17, y, 0xFFE0E0E0);
            y += 11;
        }
    }

    static Component typeName(Finding.Type type) {
        return Component.translatable("netherroofscout.type." + type.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0) return false;
        double old = scale;
        scale = Mth.clamp(scale * (scrollY > 0 ? 2 : 0.5), MIN_SCALE, MAX_SCALE);
        if (!follow) { // punkt pod kursorem zostaje w miejscu
            centerX += (x - width / 2.0) * (1 / old - 1 / scale);
            centerZ += (y - height / 2.0) * (1 / old - 1 / scale);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (super.mouseDragged(event, dx, dy)) return true;
        follow = false;
        centerX -= dx / scale;
        centerZ -= dy / scale;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ClientHandler.MAP_KEY.matches(event)) {
            onClose();
            return true;
        }
        if (ClientHandler.AUTOPILOT_KEY.matches(event)) {
            handler.autopilot.toggle();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false; // autopilot ma iść dalej także w grze jednoosobowej
    }
}
