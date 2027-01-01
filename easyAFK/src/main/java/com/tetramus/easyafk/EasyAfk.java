package com.tetramus.easyafk;

import java.util.List;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("easyafk")
public class EasyAfk {
    static final ForgeConfigSpec.IntValue MAX_PER_PLAYER;
    static final ForgeConfigSpec.BooleanValue OPS_ONLY;
    private static final ForgeConfigSpec CONFIG;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        MAX_PER_PLAYER = builder.comment("How many fake players one player may have at a time.")
                .defineInRange("maxPerPlayer", 3, 1, 100);
        OPS_ONLY = builder.comment("Whether only operators may use /easyafk.").define("opsOnly", false);
        CONFIG = builder.build();
    }

    public EasyAfk(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.COMMON, CONFIG);
        RegisterCommandsEvent.BUS.addListener(event -> AfkCommand.register(event.getDispatcher()));
        ServerStartedEvent.BUS.addListener(EasyAfk::onServerStarted);
        LevelEvent.Load.BUS.addListener(EasyAfk::onLevelLoad);
        PlayerInteractEvent.EntityInteractSpecific.BUS.addListener(EasyAfk::onInteract);
    }

    /** Translated by clients that have the mod; the others get the server's English text. */
    static Component text(String key, Object... args) {
        String id = "easyafk." + key;
        return Component.translatableWithFallback(id, Language.getInstance().getOrDefault(id), args);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        for (AfkEntry entry : AfkData.get(event.getServer()).entries()) {
            ServerLevel level = event.getServer().getLevel(entry.dimension);
            if (level != null) {
                AfkPlayer.join(event.getServer(), level, entry);
            }
        }
    }

    /** Leaves fake players out of the count, so that they don't stop real ones from skipping the night. */
    private static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            level.sleepStatus = new SleepStatus() {
                @Override
                public boolean update(List<ServerPlayer> players) {
                    return super.update(players.stream().filter(player -> !(player instanceof AfkPlayer)).toList());
                }
            };
        }
    }

    /** Right-clicking a fake player opens its inventory. The first slot is the item in its hand. */
    private static boolean onInteract(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!(event.getTarget() instanceof AfkPlayer bot) || !(event.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return true;
        }
        if (!AfkCommand.canManage(player, bot)) {
            player.sendOverlayMessage(text("error.not_yours"));
            return true;
        }
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new ChestMenu(MenuType.GENERIC_9x4, id, inventory, bot.getInventory(), 4),
                text("inventory", bot.entry().name)));
        return true;
    }
}
