package pl.tetramus.farmscanner;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.lwjgl.glfw.GLFW;

@Mod(FarmScannerMod.ID)
public final class FarmScannerMod {
    public static final String ID = "farmscanner";

    public FarmScannerMod(FMLJavaModLoadingContext context) {
        if (FMLEnvironment.dist.isClient()) Client.init(context);
    }

    public static final KeyMapping MAP_KEY = new KeyMapping("key.farmscanner.map",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.farmscanner");

    /** Osobna klasa, żeby serwer dedykowany nie ładował klas klienta. */
    static final class Client {
        static final Scanner SCANNER = new Scanner();
        static boolean hud = true;

        static void init(FMLJavaModLoadingContext context) {
            context.getModEventBus().addListener((RegisterKeyMappingsEvent e) -> e.register(MAP_KEY));
            context.getModEventBus().addListener((AddGuiOverlayLayersEvent e) -> e.getLayeredDraw().add(
                    ResourceLocation.fromNamespaceAndPath(ID, "hud"), (g, delta) -> drawHud(g)));
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Post e) -> tick());
            MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> SCANNER.save());
            MinecraftForge.EVENT_BUS.addListener(Client::commands);
        }

        private static void tick() {
            Minecraft mc = Minecraft.getInstance();
            SCANNER.tick(mc);
            while (MAP_KEY.consumeClick()) {
                if (mc.player != null) mc.setScreen(new MapScreen(SCANNER, mc.player.getX(), mc.player.getZ()));
            }
        }

        private static void drawHud(GuiGraphics g) {
            Minecraft mc = Minecraft.getInstance();
            if (!hud || mc.player == null || mc.options.hideGui || !SCANNER.active()) return;
            Font font = mc.font;
            double x = mc.player.getX(), z = mc.player.getZ();
            int y = 4;
            g.drawString(font, "Skaner: " + SCANNER.data().coverage.count() + " chunków, farmy: "
                    + SCANNER.farms.size(), 4, y, 0xFFFFFFFF);
            for (Farm f : SCANNER.nearest(x, z).stream().limit(3).toList()) {
                y += 11;
                g.drawString(font, Text.arrow(f.x() - x, f.z() - z, mc.player.getYRot()) + " "
                        + Text.name(f.type()) + "  " + Text.distance(f.distanceTo(x, z)) + (f.active() ? " §a●" : ""),
                        4, y, Text.color(f.type()));
            }
            if (SCANNER.routeIndex < SCANNER.route.size()) {
                Route.Point p = SCANNER.route.get(SCANNER.routeIndex);
                y += 13;
                g.drawString(font, Text.arrow(p.x() - x, p.z() - z, mc.player.getYRot()) + " Trasa "
                        + (SCANNER.routeIndex + 1) + "/" + SCANNER.route.size() + ": " + p.x() + " " + p.z() + "  "
                        + Text.distance(Math.hypot(p.x() - x, p.z() - z)), 4, y, 0xFF4DA6FF);
            }
        }

        private static void commands(RegisterClientCommandsEvent event) {
            event.getDispatcher().register(Commands.literal("farmscan")
                    .then(Commands.literal("lista").executes(Client::list))
                    .then(Commands.literal("hud").executes(c -> {
                        hud = !hud;
                        return say(c, hud ? "HUD włączony" : "HUD wyłączony");
                    }))
                    .then(Commands.literal("dach").then(Commands.argument("wlaczony", BoolArgumentType.bool())
                            .executes(c -> {
                                SCANNER.roofOnly = BoolArgumentType.getBool(c, "wlaczony");
                                return say(c, SCANNER.roofOnly ? "Skanuję tylko dach Netheru"
                                        : "Skanuję całą wysokość w każdym wymiarze");
                            })))
                    .then(Commands.literal("trasa")
                            .then(Commands.literal("stop").executes(c -> {
                                SCANNER.route = List.of();
                                return say(c, "Trasa usunięta");
                            }))
                            .then(coord("x1").then(coord("z1").then(coord("x2").then(coord("z2")
                                    .executes(Client::route))))))
                    .then(Commands.literal("wyczysc").then(Commands.literal("potwierdzam").executes(c -> {
                        SCANNER.clear();
                        return say(c, "Usunięto wyniki skanu tego wymiaru");
                    }))));
        }

        private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> coord(String n) {
            return Commands.argument(n, IntegerArgumentType.integer(-30_000_000, 30_000_000));
        }

        private static int route(CommandContext<CommandSourceStack> c) {
            // Mały zapas, żeby sąsiednie pasy na siebie zachodziły.
            int width = Math.max(32, (Minecraft.getInstance().options.getEffectiveRenderDistance() * 2 - 2) * 16);
            SCANNER.route = Route.lanes(IntegerArgumentType.getInteger(c, "x1"), IntegerArgumentType.getInteger(c, "z1"),
                    IntegerArgumentType.getInteger(c, "x2"), IntegerArgumentType.getInteger(c, "z2"), width);
            SCANNER.routeIndex = 0;
            return say(c, "Trasa: " + SCANNER.route.size() / 2 + " pasów co najwyżej " + width + " kratek");
        }

        private static int list(CommandContext<CommandSourceStack> c) {
            if (SCANNER.farms.isEmpty()) return say(c, "Nic jeszcze nie znaleziono");
            for (Farm f : SCANNER.farms.stream().limit(10).toList()) {
                say(c, Text.name(f.type()) + " [" + f.score() + "] " + f.x() + " " + f.y() + " " + f.z()
                        + (f.active() ? " - działa" : ""));
            }
            return 1;
        }

        private static int say(CommandContext<CommandSourceStack> c, String text) {
            c.getSource().sendSystemMessage(Component.literal(text));
            return 1;
        }
    }
}
