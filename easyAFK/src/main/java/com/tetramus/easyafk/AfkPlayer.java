package com.tetramus.easyafk;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** A real ServerPlayer without a client, so chunk loading and mob spawning treat it like anyone else. */
public class AfkPlayer extends ServerPlayer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int ALL_SKIN_LAYERS = 0x7f;

    private final AfkEntry entry;

    private AfkPlayer(MinecraftServer server, ServerLevel level, CommonListenerCookie cookie, AfkEntry entry) {
        super(server, level, cookie.gameProfile(), cookie.clientInformation());
        this.entry = entry;
    }

    static AfkPlayer join(MinecraftServer server, ServerLevel level, AfkEntry entry) {
        ClientInformation info = new ClientInformation("en_us", 2, ChatVisiblity.FULL, true, ALL_SKIN_LAYERS,
                HumanoidArm.RIGHT, false, true, ParticleStatus.MINIMAL);
        CommonListenerCookie cookie = new CommonListenerCookie(entry.createProfile(), 0, info, false);
        AfkPlayer bot = new AfkPlayer(server, level, cookie, entry);
        try (var reporter = new ProblemReporter.ScopedCollector(bot.problemPath(), LOGGER)) {
            server.getPlayerList().loadPlayerData(bot.nameAndId())
                    .ifPresent(tag -> bot.load(TagValueInput.create(reporter, server.registryAccess(), tag)));
        }
        // The saved data may be from elsewhere or from a dead body.
        bot.setHealth(bot.getMaxHealth());
        bot.deathTime = 0;
        bot.setDeltaMovement(Vec3.ZERO);
        bot.snapTo(entry.pos, entry.yaw, entry.pitch);
        bot.setYHeadRot(entry.yaw);
        bot.getInventory().setSelectedSlot(0);
        server.getPlayerList().placeNewPlayer(new FakeConnection(), bot, cookie);
        bot.setGameMode(GameType.SURVIVAL);
        return bot;
    }

    AfkEntry entry() {
        return entry;
    }

    /** Takes the same path as a kick. */
    void leave() {
        connection.disconnect(Component.literal("easyAFK"));
    }

    @Override
    public void tick() {
        super.tick();
        // The next two normally happen when the client's packets are handled.
        doTick();
        if (tickCount % 10 == 0) {
            level().getChunkSource().move(this);
        }
        foodData.setFoodLevel(20);
        if (entry.attacking && isAlive() && getAttackStrengthScale(0) >= 1) {
            attackTarget();
        }
    }

    private void attackTarget() {
        Vec3 eyes = getEyePosition();
        HitResult block = level().clip(new ClipContext(eyes, eyes.add(getLookAngle().scale(entityInteractionRange())),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this));
        Vec3 end = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level(), this, eyes, end,
                getBoundingBox().expandTowards(end.subtract(eyes)).inflate(1),
                e -> e instanceof LivingEntity && e.isAlive() && e.isAttackable()
                        && !e.isSpectator() && !(e instanceof AfkPlayer), 0);
        if (hit != null) {
            attack(hit.getEntity());
            swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }
    }

    /** Immune here rather than through the Invulnerable flag, because mobs ignore flagged players. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** There is no client to move this player, so the server has to apply gravity and water. */
    @Override
    public boolean isClientAuthoritative() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        MinecraftServer server = level().getServer();
        ServerPlayer owner = server.getPlayerList().getPlayer(entry.owner);
        if (owner != null) {
            owner.sendSystemMessage(EasyAfk.text("died", entry.name));
        }
        // Not now: this runs while the level is ticking its entities.
        server.schedule(server.wrapRunnable(this::leave));
    }

    /** Called when the connection closes. A server shutdown keeps the entry, so the player returns on start. */
    @Override
    public void disconnect() {
        super.disconnect();
        MinecraftServer server = level().getServer();
        if (server.isRunning()) {
            AfkData.get(server).remove(entry);
        }
    }
}
