package pl.tetramus.bettergraphics.client;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends Screen {
    public SettingsScreen() { super(Component.translatable("bettergraphics.settings")); }

    private int row;

    @Override
    protected void init() {
        Settings s = Settings.get();
        row = 0;
        addRenderableWidget(new StringWidget((width - font.width(title)) / 2, 16, font.width(title), 9, title, font));
        toggle("sleep", () -> s.sleep, () -> s.sleep = !s.sleep);
        toggle("atmosphere", () -> s.atmosphere, () -> s.atmosphere = !s.atmosphere);
        toggle("cinematic", () -> s.cinematic, () -> s.cinematic = !s.cinematic);
        toggle("contrails", () -> s.contrails, () -> s.contrails = !s.contrails);
        toggle("enchants", () -> s.enchants, () -> s.enchants = !s.enchants);
        if (minecraft.level != null) {
            button(Component.translatable("bettergraphics.edit"), b -> minecraft.gui.setScreen(new AtmosphereScreen()));
            button(Component.translatable("bettergraphics.picture"), b -> minecraft.gui.setScreen(new PictureScreen()));
        }
        button(CommonComponents.GUI_DONE, b -> onClose());
    }

    private void toggle(String name, BooleanSupplier value, Runnable flip) {
        button(label(name, value), b -> {
            flip.run();
            b.setMessage(label(name, value));
        });
    }

    private static Component label(String name, BooleanSupplier value) {
        return CommonComponents.optionStatus(Component.translatable("bettergraphics." + name), value.getAsBoolean());
    }

    private void button(Component text, Button.OnPress press) {
        addRenderableWidget(Button.builder(text, press).bounds(width / 2 - 100, 34 + 22 * row++, 200, 20).build());
    }

    @Override
    public void removed() { Settings.get().save(); }
}
