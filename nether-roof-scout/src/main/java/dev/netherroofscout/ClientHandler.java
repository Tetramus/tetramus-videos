package dev.netherroofscout;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;

import java.util.Locale;

/** Spina zdarzenia Forge z mapą i autopilotem. */
public final class ClientHandler {
    private static final int SAVE_TICKS = 20 * 60;

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(NetherRoofScout.MODID, "main"));
    static final KeyMapping MAP_KEY =
            new KeyMapping("key.netherroofscout.map", InputConstants.KEY_LBRACKET, CATEGORY);
    static final KeyMapping AUTOPILOT_KEY =
            new KeyMapping("key.netherroofscout.autopilot", InputConstants.KEY_RBRACKET, CATEGORY);

    private final Minecraft mc = Minecraft.getInstance();
    final Autopilot autopilot = new Autopilot();
    private MapStore map;
    private int ticks;

    void register() {
        TickEvent.ClientTickEvent.Pre.BUS.addListener(event -> tick());
        MovementInputUpdateEvent.BUS.addListener(event -> {
            if (event.getEntity() == mc.player) autopilot.onInput(event.getInput());
        });
        ChunkEvent.Load.BUS.addListener(this::onChunkLoad);
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> closeMap());
    }

    static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(MAP_KEY);
        event.register(AUTOPILOT_KEY);
    }

    /** @return mapa bieżącego świata albo null poza grą */
    MapStore map() {
        if (map == null && mc.level != null) map = new MapStore(mc.gameDirectory.toPath()
                .resolve("netherroofscout").resolve(worldId() + ".dat"));
        return map;
    }

    private void closeMap() {
        autopilot.reset();
        if (map != null) map.save();
        map = null;
    }

    private String worldId() {
        var local = mc.getSingleplayerServer();
        ServerData server = mc.getCurrentServer();
        String id = local != null ? "sp_" + local.getWorldPath(LevelResource.ROOT).normalize().getFileName()
                : "mp_" + (server != null ? server.ip : "unknown");
        // Skrót rozróżnia nazwy, które po usunięciu znaków specjalnych wyglądałyby tak samo.
        return id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_") + "_" + Integer.toHexString(id.hashCode());
    }

    private void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ClientLevel level) || level.dimension() != Level.NETHER) return;
        MapStore store = map();
        if (store == null) return;
        var pos = event.getChunk().getPos();
        Finding finding = RoofScanner.scan(event.getChunk(), Config.MIN_BLOCKS.get());
        if (store.record(pos.x(), pos.z(), finding) && Config.CHAT_ALERTS.get() && mc.player != null)
            mc.player.sendSystemMessage(Component.translatable("netherroofscout.found",
                    MapScreen.typeName(finding.type()), finding.x(), finding.y(), finding.z()));
    }

    private void tick() {
        while (AUTOPILOT_KEY.consumeClick()) autopilot.toggle();
        while (MAP_KEY.consumeClick()) if (mc.player != null && mc.gui.screen() == null) mc.gui.setScreen(new MapScreen(this));
        autopilot.tick();
        if (autopilot.isActive() && mc.player != null && ticks % 20 == 0)
            mc.player.sendOverlayMessage(Component.translatable("netherroofscout.hud"));
        if (++ticks % SAVE_TICKS == 0 && map != null) map.save();
    }
}
