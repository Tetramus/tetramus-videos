package dev.netherroofscout;

import dev.netherroofscout.PathFinder.Node;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Prowadzi postać po dachu Netheru, dopóki gracz sam się nie poruszy. */
public final class Autopilot {
    private static final int LOOKAHEAD = 40;
    private static final int SEARCH_RADIUS = 48;
    private static final int REPLAN_TICKS = 10;
    private static final int LANE_SHIFT = 24;
    private static final int MAX_LANE_SHIFTS = 10;
    private static final int STUCK_TICKS = 100;
    private static final int TURN_BACK_COOLDOWN = 40;
    private static final float MAX_TURN = 25;
    /** Obrót myszą o tyle stopni w jednym ticku oznacza, że gracz przejmuje stery. */
    private static final float MOUSE_TAKEOVER = 10;

    private final Minecraft mc = Minecraft.getInstance();

    private boolean active;
    private double dirX, dirZ;
    /** Punkt, przez który przechodzi linia marszu. */
    private double laneX, laneZ;
    private double bestProgress;
    private int laneShifts;

    private List<Node> path = List.of();
    private int pathIndex;
    private PathFinder finder;
    private int replanIn;

    private float yaw;
    private boolean forward, jump, sprint;
    private boolean keysHeld;
    private Vec3 lastPos = Vec3.ZERO;
    private Vec3 stuckPos = Vec3.ZERO;
    private int stuckTicks;
    private int turnCooldown;

    public boolean isActive() {
        return active;
    }

    public double dirX() {
        return dirX;
    }

    public double dirZ() {
        return dirZ;
    }

    public void toggle() {
        if (active) stop("stopped");
        else start();
    }

    private void start() {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        if (mc.level.dimension() != Level.NETHER || player.getY() < RoofScanner.ROOF_Y - 0.1) {
            say("not_on_roof");
            return;
        }
        if (player.isPassenger() || player.getAbilities().flying || player.isFallFlying()) {
            say("must_walk");
            return;
        }
        // Kierunek patrzenia zaokrąglony do jednego z ośmiu kierunków świata.
        double angle = Math.toRadians(Math.round(player.getYRot() / 45f) * 45.0);
        active = true;
        keysHeld = true; // klawisz trzymany w chwili startu nie przerywa; dopiero nowe wciśnięcie
        yaw = player.getYRot();
        lastPos = stuckPos = player.position();
        stuckTicks = 0;
        turnCooldown = 0;
        setDirection(player, -Math.sin(angle), Math.cos(angle));
        say("started");
    }

    public void stop(String reason) {
        if (!active) return;
        active = false;
        path = List.of();
        forward = jump = sprint = false;
        say(reason);
    }

    /** Zatrzymanie bez komunikatu, np. po opuszczeniu świata. */
    public void reset() {
        active = false;
        path = List.of();
    }

    private void setDirection(LocalPlayer player, double x, double z) {
        dirX = x;
        dirZ = z;
        laneX = player.getX();
        laneZ = player.getZ();
        bestProgress = 0;
        laneShifts = 0;
        path = List.of();
        replanIn = 0;
    }

    /** Wołane na początku każdego ticku gry. */
    public void tick() {
        if (!active) return;
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            reset();
            return;
        }
        if (mc.isPaused()) return;
        if (!player.isAlive()) {
            stop("died");
            return;
        }
        if (level.dimension() != Level.NETHER || player.isPassenger() || player.getY() < RoofScanner.ROOF_Y - 1.5) {
            stop("left_roof");
            return;
        }
        if (player.position().distanceToSqr(lastPos) > 64) {
            stop("teleported");
            return;
        }
        lastPos = player.position();
        if (Math.abs(Mth.wrapDegrees(player.getYRot() - yaw)) > MOUSE_TAKEOVER) {
            stop("taken_over");
            return;
        }
        if (reactToPlayers(player, level)) return;
        steer(player, level);
    }

    /** @return true, jeśli nastąpiło wylogowanie */
    private boolean reactToPlayers(LocalPlayer self, ClientLevel level) {
        if (turnCooldown > 0) turnCooldown--;
        Player nearest = null;
        for (Player other : level.players()) {
            if (other == self || Config.isIgnored(other.getGameProfile().name())) continue;
            // Liczone w poziomie: gracz pod bedrockiem też się liczy.
            if (self.chunkPosition().getChessboardDistance(other.chunkPosition()) > Config.DETECTION_CHUNKS.get()) continue;
            if (nearest == null || self.distanceToSqr(other) < self.distanceToSqr(nearest)) nearest = other;
        }
        if (nearest == null) return false;

        String name = nearest.getGameProfile().name();
        if (Config.REACTION.get() == Config.Reaction.LOGOUT) {
            Component reason = Component.translatable("netherroofscout.logout.reason", name,
                    nearest.getBlockX(), nearest.getBlockY(), nearest.getBlockZ(), self.getBlockX(), self.getBlockZ());
            reset();
            mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
            mc.gui.setScreen(new DisconnectedScreen(new TitleScreen(), Component.translatable("netherroofscout.logout.title"), reason));
            return true;
        }
        // Zawracamy tylko, gdy gracz jest przed nami; jeśli jest z tyłu, już się oddalamy.
        double toward = (nearest.getX() - self.getX()) * dirX + (nearest.getZ() - self.getZ()) * dirZ;
        if (toward > 0 && turnCooldown == 0) {
            turnCooldown = TURN_BACK_COOLDOWN;
            setDirection(self, -dirX, -dirZ);
            self.sendSystemMessage(Component.translatable("netherroofscout.turned_back", name,
                    nearest.getBlockX(), nearest.getBlockY(), nearest.getBlockZ()));
        }
        return false;
    }

    private void steer(LocalPlayer player, ClientLevel level) {
        forward = jump = sprint = false;
        if (player.onGround() && --replanIn <= 0) replan(player, level);

        while (pathIndex < path.size() && reached(player, path.get(pathIndex))) pathIndex++;
        if (pathIndex >= path.size()) {
            if (player.onGround()) replanIn = Math.min(replanIn, 2);
            return;
        }

        Node next = path.get(pathIndex);
        Node target = next;
        int feet = Mth.floor(player.getY() + 0.01);
        for (int i = Math.min(path.size() - 1, pathIndex + 14); i > pathIndex; i--) {
            Node n = path.get(i);
            if (n.y() == feet && finder.clearLine(player.getX(), player.getZ(), n.x() + 0.5, n.z() + 0.5, feet)) {
                target = n;
                pathIndex = i;
                break;
            }
        }

        double dx = target.x() + 0.5 - player.getX(), dz = target.z() + 0.5 - player.getZ();
        float wanted = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float diff = Mth.wrapDegrees(wanted - yaw);
        yaw += Mth.clamp(diff, -MAX_TURN, MAX_TURN);
        player.setYRot(yaw);
        player.setXRot(player.getXRot() * 0.8f);

        double distance = Math.hypot(dx, dz);
        forward = Math.abs(diff) < 35;
        jump = forward && target.y() > player.getY() + 0.6 && distance < 1.4 && player.onGround();
        sprint = forward && Config.SPRINT.get() && distance > 4;

        // Zablokowanie przez byty, lagi itp.: podskocz, a gdy to nie pomaga, oddaj stery.
        if (player.position().distanceToSqr(stuckPos) > 1) {
            stuckPos = player.position();
            stuckTicks = 0;
        } else if (++stuckTicks > STUCK_TICKS) {
            stop("stuck");
        } else if (stuckTicks > 30 && stuckTicks % 20 == 0) {
            jump = player.onGround();
        }
    }

    private static boolean reached(LocalPlayer p, Node n) {
        return Math.hypot(n.x() + 0.5 - p.getX(), n.z() + 0.5 - p.getZ()) < 0.35 && p.getY() > n.y() - 0.1;
    }

    private double progress(double x, double z) {
        return (x - laneX) * dirX + (z - laneZ) * dirZ;
    }

    private void replan(LocalPlayer player, ClientLevel level) {
        replanIn = REPLAN_TICKS;
        finder = new PathFinder(new LevelTerrain(level), SEARCH_RADIUS);
        pathIndex = 0;
        double progress = progress(player.getX(), player.getZ());
        if (progress > bestProgress + 4) {
            bestProgress = progress;
            laneShifts = 0;
        }

        Node start = startNode(player);
        if (start == null) {
            path = List.of();
            return;
        }
        double goal = progress + LOOKAHEAD;
        PathFinder.Result result = finder.find(start, laneX + dirX * goal, laneZ + dirZ * goal);
        path = result.path();
        Node end = path.getLast();
        boolean arrivedNowhere = Math.hypot(end.x() - start.x(), end.z() - start.z()) < 3;
        if (!arrivedNowhere) return;
        if (result.sawUnknown()) return; // teren jeszcze się ładuje: czekamy
        // Przeszkoda szersza niż pole widzenia: przesuń linię marszu w bok i obejdź ją.
        if (++laneShifts > MAX_LANE_SHIFTS) {
            stop("blocked");
            return;
        }
        laneX -= dirZ * LANE_SHIFT;
        laneZ += dirX * LANE_SHIFT;
    }

    private Node startNode(LocalPlayer player) {
        int x = player.getBlockX(), y = Mth.floor(player.getY() + 0.01), z = player.getBlockZ();
        Node best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int ox = -1; ox <= 1; ox++)
            for (int oz = -1; oz <= 1; oz++) {
                double d = Math.hypot(x + ox + 0.5 - player.getX(), z + oz + 0.5 - player.getZ());
                if (d < bestDistance && finder.standable(x + ox, y, z + oz)) {
                    best = new Node(x + ox, y, z + oz);
                    bestDistance = d;
                }
            }
        return best;
    }

    /** Wołane tuż po odczytaniu klawiatury; tu albo oddajemy stery, albo podstawiamy własny ruch. */
    public void onInput(ClientInput input) {
        Input keys = input.keyPresses;
        boolean held = keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump() || keys.shift();
        boolean pressed = held && !keysHeld;
        keysHeld = held;
        if (!active) return;
        if (pressed) {
            stop("taken_over"); // wejście zostaje nietknięte, więc ruch gracza działa od tego samego ticku
            return;
        }
        input.keyPresses = new Input(forward, false, false, false, jump, false, sprint);
        input.moveVector = forward ? new Vec2(0, 1) : Vec2.ZERO;
    }

    private void say(String key) {
        if (mc.player != null) mc.player.sendSystemMessage(Component.translatable("netherroofscout." + key));
    }
}
