package pl.tetramus.bettergraphics.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import pl.tetramus.bettergraphics.core.CameraPose;
import pl.tetramus.bettergraphics.core.Maths;
import pl.tetramus.bettergraphics.core.SleepTransition;

/** Replays the skipped night as a time-lapse. Purely visual: the server clock is untouched. */
public final class SleepController {
    private static SleepTransition sweep;
    private static CameraPose bed;
    private static long target, last, sleptAt = Long.MIN_VALUE / 2;
    private static double release;

    private SleepController() {}

    public static void tick(LocalPlayer player) {
        if (player.isSleeping()) sleptAt = net.minecraft.util.Util.getNanos();
    }

    /** Called when the server moves a clock. */
    public static void clockJumped(long from, long to) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!Settings.get().sleep || player == null || to - from < 1000 || to - from > 24000) return;
        if (!player.isSleeping() && net.minecraft.util.Util.getNanos() - sleptAt > 3_000_000_000L) return;
        sweep = new SleepTransition(from, to, Settings.get().sleepSeconds);
        target = to;
        last = net.minecraft.util.Util.getNanos();
        release = 0;
    }

    public static void frame() {
        if (sweep == null) return;
        long now = net.minecraft.util.Util.getNanos();
        if (!Minecraft.getInstance().isPaused()) sweep.advance((now - last) / 1e9);
        last = now;
        if (sweep.done()) reset();
    }

    public static void reset() {
        sweep = null;
        bed = null;
    }

    /** Ticks to add to a clock showing the given time. */
    public static long offset(long ticks) {
        // Only the clock that jumped is near the target; others keep running normally.
        if (sweep == null || Math.abs(ticks - target) > 1200) return 0;
        return Math.round(sweep.visualTime()) - target;
    }

    public static boolean holdingCamera() { return sweep != null && bed != null && release < 1; }

    /** Keeps the view in bed for most of the sweep, then stands up. */
    public static CameraPose camera(LocalPlayer player, CameraPose vanilla) {
        if (player.isSleeping()) return bed = vanilla;
        if (sweep == null || bed == null) return vanilla;
        double dx = player.getX() - player.xo, dz = player.getZ() - player.zo;
        if (dx * dx + dz * dz > 1e-4 || release > 0) release = Math.min(1, release + 0.04);
        return bed.blend(vanilla, Math.max(release, Maths.clamp01((sweep.progress() - 0.75) / 0.25)));
    }
}
