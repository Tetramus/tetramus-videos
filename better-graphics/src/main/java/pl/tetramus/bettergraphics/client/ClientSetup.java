package pl.tetramus.bettergraphics.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.client.ui.FlatButton;

public final class ClientSetup {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(BetterGraphics.ID, "main"));
    private static final KeyMapping SETTINGS = new KeyMapping("key.bettergraphics.settings", InputConstants.KEY_B, CATEGORY);
    private static final KeyMapping PICTURE = new KeyMapping("key.bettergraphics.picture", InputConstants.KEY_H, CATEGORY);

    private ClientSetup() {}

    public static void init() {
        RegisterKeyMappingsEvent.BUS.addListener(event -> {
            event.register(SETTINGS);
            event.register(PICTURE);
        });
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> tick(Minecraft.getInstance()));
        TickEvent.RenderTickEvent.Post.BUS.addListener(event -> {
            if (Minecraft.getInstance().gui.screen() instanceof PictureScreen screen) screen.afterFrame();
        });
        RenderHandEvent.BUS.addListener(event -> PictureMode.active() || CinematicController.active() || SleepController.holdingCamera());
        ScreenEvent.Init.Post.BUS.addListener(event -> {
            if (event.getScreen() instanceof PauseScreen pause && pause.showsPauseMenu()) {
                event.addListener(new FlatButton(pause.width - 114, 8, 106, 20,
                        Component.translatable("bettergraphics.settings"), true, () -> Minecraft.getInstance().gui.setScreen(new SettingsScreen())));
            }
        });
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> {
            SleepController.reset();
            CinematicController.reset();
            Contrails.reset();
            EnchantEffects.reset();
            Blasts.reset();
        });
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        SleepController.tick(mc.player);
        CinematicController.tick(mc, mc.player);
        while (SETTINGS.consumeClick()) mc.gui.setScreen(new SettingsScreen());
        while (PICTURE.consumeClick()) mc.gui.setScreen(new PictureScreen());
    }
}
