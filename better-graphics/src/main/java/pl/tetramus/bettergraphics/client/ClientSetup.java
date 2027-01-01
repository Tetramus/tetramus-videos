package pl.tetramus.bettergraphics.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.client.hands.Hands;
import pl.tetramus.bettergraphics.client.light.ColoredLight;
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
        RenderHandEvent.BUS.addListener(event -> PictureMode.active() || Hands.screen() != null || CinematicController.active() || SleepController.holdingCamera());
        ScreenEvent.Opening.BUS.addListener(event -> { event.setNewScreen(Hands.replace(event.getNewScreen())); });
        PlaySoundEvent.BUS.addListener(event -> {
            if (Hands.mutes(event.getOriginalSound())) event.setSound(null);
        });
        RenderHighlightEvent.Block.BUS.addListener(event -> Hands.screen() != null);
        ViewportEvent.ComputeFov.BUS.addListener(event -> {
            if (event.usedConfiguredFov()) event.setFOV(CinematicController.fov(event.getFOV()));
        });
        AddGuiOverlayLayersEvent.BUS.addListener(event -> {
            ForgeLayeredDraw layers = event.getLayeredDraw();
            BooleanSupplier free = () -> Hands.screen() == null;
            layers.addConditionTo(ForgeLayeredDraw.PRE_SLEEP_STACK, ForgeLayeredDraw.CROSSHAIR, free);
            for (Identifier layer : List.of(ForgeLayeredDraw.ITEM_HOTBAR, ForgeLayeredDraw.HEALTH_BAR, ForgeLayeredDraw.VEHICLE_HEALTH, ForgeLayeredDraw.BACKGROUND,
                    ForgeLayeredDraw.EXPERIENCE_LEVEL, ForgeLayeredDraw.CONTEXTUAL_INFO, ForgeLayeredDraw.SELECTED_ITEM_NAME)) {
                layers.addConditionTo(ForgeLayeredDraw.HOTBAR_AND_DECOS, layer, free);
            }
        });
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
            ColoredLight.reset();
        });
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        Hands.afterTick();
        if (Settings.get().coloredLight) ColoredLight.tick(mc);
        SleepController.tick(mc.player);
        CinematicController.tick(mc, mc.player);
        while (SETTINGS.consumeClick()) mc.gui.setScreen(new SettingsScreen());
        while (PICTURE.consumeClick()) mc.gui.setScreen(new PictureScreen());
    }
}
