package com.kolodkingal.enhanced.upgrade;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;

/**
 * {@code /enhanced upgrades unlock|reset <players>} (3.39, operators): opens everything of the hero each of them is, or
 * starts that hero from the beginning.
 */
public final class UpgradeCommand {
    private UpgradeCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("upgrades")
                .then(Commands.literal("unlock").then(Commands.argument("players", EntityArgument.players())
                        .executes(ctx -> run(ctx, true))))
                .then(Commands.literal("reset").then(Commands.argument("players", EntityArgument.players())
                        .executes(ctx -> run(ctx, false))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, boolean unlock) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
        for (ServerPlayer player : players) {
            if (unlock) {
                Upgrades.unlockAll(player);
            } else {
                Upgrades.restart(player);
            }
        }
        int n = players.size();
        ctx.getSource().sendSuccess(() -> Component.translatable(unlock ? "commands.enhanced.upgrades.unlock"
                : "commands.enhanced.upgrades.reset", n), true);
        return n;
    }
}
