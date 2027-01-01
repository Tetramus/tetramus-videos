package pl.tetramus.bettergraphics.client.hands;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;
import pl.tetramus.bettergraphics.client.Settings;
import pl.tetramus.bettergraphics.core.CameraPose;
import pl.tetramus.bettergraphics.core.Lens;

/** Decides which menus are used by hand, and draws them. */
public final class Hands {
    private static @Nullable Screen ordinary;

    private Hands() {}

    public static @Nullable HandScreen<?> screen() { return Minecraft.getInstance().gui.screen() instanceof HandScreen<?> s ? s : null; }

    /** Camera for the open block, or null if there is none. */
    public static @Nullable CameraPose shot(LocalPlayer player) {
        HandScreen<?> s = screen();
        return s == null || s.scene() == null ? null : s.scene().shot(player);
    }

    public static void afterTick() {
        HandScreen<?> s = screen();
        if (s != null && s.scene() != null && Minecraft.getInstance().level != null) s.scene().afterTick();
    }

    static void openOrdinary(Screen screen) {
        ordinary = screen;
        Minecraft.getInstance().gui.setScreen(screen);
        ordinary = null;
    }

    /** The screen to open in place of the given one. Only the game's own screens are replaced, never those of other mods. */
    public static Screen replace(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Settings s = Settings.get();
        if (player == null || screen == ordinary || !(screen instanceof AbstractContainerScreen<?> menu)) return screen;
        Scene scene = s.cinematic && s.hands && mc.options.getCameraType().isFirstPerson() ? scene(mc, player, screen.getClass()) : null;
        Class<?> c = screen.getClass();
        boolean simple = c == InventoryScreen.class && !player.hasInfiniteMaterials() || c == ContainerScreen.class || c == ShulkerBoxScreen.class
                || c == HopperScreen.class || c == DispenserScreen.class;
        if (scene == null && !(simple && s.backpack)) return screen;
        return new HandScreen<>(menu.getMenu(), player.getInventory(), screen.getTitle(), screen, scene);
    }

    private static @Nullable Scene scene(Minecraft mc, LocalPlayer player, Class<?> screen) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = player.level().getBlockState(pos);
        Scene scene = null;
        if (screen == CraftingScreen.class && state.getBlock() instanceof CraftingTableBlock) scene = new CraftingScene(player, pos);
        else if (screen == EnchantmentScreen.class && state.getBlock() instanceof EnchantingTableBlock) scene = new EnchantingScene(player, pos);
        else if (screen == AnvilScreen.class && state.getBlock() instanceof AnvilBlock) scene = new AnvilScene(player, pos, state.getValue(AnvilBlock.FACING));
        else if (screen == StonecutterScreen.class && state.getBlock() instanceof StonecutterBlock) scene = new StonecutterScene(player, pos, state.getValue(StonecutterBlock.FACING));
        else if ((screen == FurnaceScreen.class || screen == BlastFurnaceScreen.class || screen == SmokerScreen.class) && state.getBlock() instanceof AbstractFurnaceBlock) {
            scene = new FurnaceScene(pos, state.getValue(AbstractFurnaceBlock.FACING));
        }
        return scene == null || scene.shot(player) == null ? null : scene;
    }

    public static void submit(SubmitNodeCollector out, CameraRenderState view) {
        HandScreen<?> screen = screen();
        Minecraft mc = Minecraft.getInstance();
        if (screen == null || mc.level == null || mc.player == null) return;
        Camera camera = mc.gameRenderer.mainCamera();
        Lens lens = new Lens(view.yRot, view.xRot, camera.getFov(), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        int light = LightCoordsUtil.getLightCoords(mc.level, BlockPos.containing(view.pos));
        light = LightCoordsUtil.withBlock(light, Math.max(9, LightCoordsUtil.block(light)));
        screen.draw(new Brush(out, lens, view.pos, light, Util.getNanos() / 1e9));
    }

    /** Whether a sound of the game would double one of the mod's own. */
    public static boolean mutes(net.minecraft.client.resources.sounds.SoundInstance sound) { return AnvilScene.replaces(sound); }
}
