package com.tetramus.easyafk;

import com.mojang.authlib.properties.PropertyMap;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

class AfkCommand {
    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("easyafk")
                .requires(source -> !EasyAfk.OPS_ONLY.get() || isOp(source.permissions()))
                .then(Commands.literal("spawn")
                        .executes(c -> spawn(c.getSource(), defaultName(c.getSource())))
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(c -> spawn(c.getSource(), name(c)))))
                .then(Commands.literal("remove")
                        .executes(c -> remove(c.getSource(), defaultName(c.getSource())))
                        .then(existing().executes(c -> remove(c.getSource(), name(c)))))
                .then(Commands.literal("attack")
                        .executes(c -> attack(c.getSource(), defaultName(c.getSource())))
                        .then(existing().executes(c -> attack(c.getSource(), name(c)))))
                .then(Commands.literal("list").executes(c -> list(c.getSource()))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> existing() {
        return Commands.argument("name", StringArgumentType.word()).suggests((c, builder) ->
                SharedSuggestionProvider.suggest(visible(c.getSource()).stream().map(bot -> bot.entry().name), builder));
    }

    private static String name(CommandContext<CommandSourceStack> context) {
        return StringArgumentType.getString(context, "name");
    }

    private static String defaultName(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            throw error("name_needed");
        }
        String name = player.getGameProfile().name();
        return name.substring(0, Math.min(name.length(), 12)) + "_AFK";
    }

    private static int spawn(CommandSourceStack source, String name) throws CommandSyntaxException {
        MinecraftServer server = source.getServer();
        AfkData data = AfkData.get(server);
        ServerPlayer player = source.getPlayer();
        UUID owner = player == null ? Util.NIL_UUID : player.getUUID();

        if (!name.matches("\\w{3,16}")) {
            throw error("name");
        }
        if (server.getPlayerList().getPlayerByName(name) != null
                || data.entries().stream().anyMatch(entry -> entry.name.equalsIgnoreCase(name))) {
            throw error("taken", name);
        }
        int limit = EasyAfk.MAX_PER_PLAYER.get();
        if (player != null && data.entries().stream().filter(entry -> entry.owner.equals(owner)).count() >= limit) {
            throw error("limit", limit);
        }

        AfkEntry entry = new AfkEntry(name, owner, source.getLevel().dimension(), source.getPosition(),
                source.getRotation().y, source.getRotation().x,
                player == null ? PropertyMap.EMPTY : player.getGameProfile().properties(), false);
        data.add(entry);
        AfkPlayer.join(server, source.getLevel(), entry);
        source.sendSuccess(() -> EasyAfk.text("spawned", name), true);
        return 1;
    }

    private static int remove(CommandSourceStack source, String name) throws CommandSyntaxException {
        AfkPlayer bot = find(source, name);
        bot.leave();
        source.sendSuccess(() -> EasyAfk.text("removed", bot.entry().name), true);
        return 1;
    }

    private static int attack(CommandSourceStack source, String name) throws CommandSyntaxException {
        AfkEntry entry = find(source, name).entry();
        entry.attacking = !entry.attacking;
        AfkData.get(source.getServer()).setDirty();
        source.sendSuccess(() -> EasyAfk.text(entry.attacking ? "attack_on" : "attack_off", entry.name), true);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        List<AfkPlayer> bots = visible(source);
        if (bots.isEmpty()) {
            source.sendSuccess(() -> EasyAfk.text("list_empty"), false);
        }
        for (AfkPlayer bot : bots) {
            source.sendSuccess(() -> EasyAfk.text("list_entry", bot.entry().name, bot.getBlockX(), bot.getBlockY(),
                    bot.getBlockZ(), bot.level().dimension().identifier().toString()), false);
        }
        return bots.size();
    }

    private static AfkPlayer find(CommandSourceStack source, String name) throws CommandSyntaxException {
        return visible(source).stream().filter(bot -> bot.entry().name.equalsIgnoreCase(name)).findFirst()
                .orElseThrow(() -> error("not_found", name));
    }

    /** Your own fake players, or all of them for operators and the console. */
    private static List<AfkPlayer> visible(CommandSourceStack source) {
        return source.getServer().getPlayerList().getPlayers().stream()
                .filter(AfkPlayer.class::isInstance).map(AfkPlayer.class::cast)
                .filter(bot -> isOp(source.permissions()) || canManage(source.getPlayer(), bot))
                .toList();
    }

    private static boolean isOp(PermissionSet permissions) {
        return Commands.LEVEL_GAMEMASTERS.check(permissions);
    }

    static boolean canManage(@Nullable ServerPlayer player, AfkPlayer bot) {
        return player != null && (isOp(player.permissions()) || player.getUUID().equals(bot.entry().owner));
    }

    private static CommandSyntaxException error(String key, Object... args) {
        return new SimpleCommandExceptionType(EasyAfk.text("error." + key, args)).create();
    }
}
