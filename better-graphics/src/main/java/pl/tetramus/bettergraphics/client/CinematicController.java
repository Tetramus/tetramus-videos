package pl.tetramus.bettergraphics.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pl.tetramus.bettergraphics.client.hands.Hands;
import pl.tetramus.bettergraphics.core.CameraPose;
import pl.tetramus.bettergraphics.core.Maths;

/** Glides the first-person camera to the block whose screen is open. */
public final class CinematicController {
    private static Screen seen;
    private static CameraPose shot;
    private static BlockPos block;
    private static boolean open, wasEnchanted, byHand;
    private static double progress;
    private static long last;

    private CinematicController() {}

    public static boolean active() { return progress > 0; }

    public static boolean open() { return open; }

    public static void reset() {
        open = false;
        progress = 0;
        seen = null;
    }

    public static void tick(Minecraft mc, LocalPlayer player) {
        Screen screen = mc.gui.screen();
        if (screen != seen) {
            seen = screen;
            boolean container = screen instanceof AbstractContainerScreen<?>
                    && !(screen instanceof InventoryScreen) && player.containerMenu != player.inventoryMenu && !(screen instanceof CreativeModeInventoryScreen);
            open = container && Settings.get().cinematic && mc.options.getCameraType().isFirstPerson()
                    && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && (byHand(player, hit.getBlockPos()) || frame(player, hit.getBlockPos()));
            wasEnchanted = true;
        }
        if (open && player.containerMenu instanceof EnchantmentMenu menu) {
            boolean enchanted = !menu.getSlot(0).hasItem() || EnchantmentHelper.hasAnyEnchantments(menu.getSlot(0).getItem());
            if (Settings.get().burst && !byHand && enchanted && !wasEnchanted && menu.getSlot(0).hasItem()) burst(player);
            wasEnchanted = enchanted;
        }
    }

    /** Close view of a block that is used by hand. */
    private static boolean byHand(LocalPlayer player, BlockPos pos) {
        CameraPose close = Hands.shot(player);
        byHand = close != null;
        if (!byHand) return false;
        shot = close;
        block = pos;
        return true;
    }

    /** Hands need the same view for every player, so the field of view glides along with the camera. */
    public static float fov(float vanilla) { return byHand && active() ? (float) Maths.lerp(vanilla, 60, Maths.smoothstep(progress)) : vanilla; }

    /** Picks a spot in front of the block, turned so the block sits left of the menu. */
    private static boolean frame(LocalPlayer player, BlockPos pos) {
        Vec3 centre = Vec3.atCenterOf(pos), eye = player.getEyePosition();
        Vec3 side = new Vec3(eye.x - centre.x, 0, eye.z - centre.z);
        if (side.lengthSqr() < 0.01) side = Vec3.directionFromRotation(0, player.getYRot()).scale(-1);
        Vec3 from = centre.add(0, 0.8, 0), to = centre.add(side.normalize().scale(2.5)).add(0, 1.2, 0);
        HitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.MISS) to = from.add(hit.getLocation().subtract(from).scale(0.8));
        if (to.distanceTo(from) < 0.6) return false;
        CameraPose p = CameraPose.lookAt(to.x, to.y, to.z, centre.x, centre.y + 0.4, centre.z);
        shot = new CameraPose(p.x(), p.y(), p.z(), p.yaw() + turn(), p.pitch());
        block = pos;
        return true;
    }

    /** Angle that puts the block in the middle of the free space left of a standard menu. */
    private static double turn() {
        Minecraft mc = Minecraft.getInstance();
        double halfWidth = mc.getWindow().getGuiScaledWidth() / 2.0, halfHeight = mc.getWindow().getGuiScaledHeight() / 2.0;
        double focal = halfHeight / Math.tan(Math.toRadians(mc.options.fov().get() / 2.0));
        return Math.toDegrees(Math.atan((halfWidth + 88) / 2 / focal));
    }

    private static void burst(LocalPlayer player) {
        var r = player.getRandom();
        for (int i = 0; i < 60; i++) {
            player.level().addParticle(i % 2 == 0 ? ParticleTypes.WITCH : ParticleTypes.END_ROD,
                    block.getX() + 0.5, block.getY() + 1.1, block.getZ() + 0.5,
                    r.nextGaussian() * 0.08, 0.05 + r.nextDouble() * 0.12, r.nextGaussian() * 0.08);
        }
    }

    public static void frame() {
        long now = net.minecraft.util.Util.getNanos();
        double step = Math.min(0.1, (now - last) / 1e9) / Settings.get().glideSeconds;
        last = now;
        progress = Maths.clamp01(progress + (open ? step : -step * 1.6));
    }

    public static CameraPose camera(CameraPose vanilla) {
        return active() ? vanilla.blend(shot, progress) : vanilla;
    }
}
