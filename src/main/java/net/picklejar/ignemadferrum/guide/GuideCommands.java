package net.picklejar.ignemadferrum.guide;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.ignemadferrum.commands.IafPermissions;

final class GuideCommands {
    private GuideCommands() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("iaf").then(Commands.literal("guide")
                .then(action("skip", player -> Guide.skip(player, true)))
                .then(action("resume", player -> Guide.skip(player, false)))
                .then(action("reset", Guide::reset))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> action(String name, Consumer<ServerPlayer> does) {
        return Commands.literal(name)
                .executes(context -> run(context.getSource(), name, context.getSource().getPlayerOrException(), does))
                .then(Commands.argument("player", EntityArgument.player())
                        .requires(source -> IafPermissions.has(source, IafPermissions.GUIDE))
                        .executes(context -> run(context.getSource(), name, EntityArgument.getPlayer(context, "player"), does)));
    }

    private static int run(CommandSourceStack source, String name, ServerPlayer player, Consumer<ServerPlayer> does) {
        does.accept(player);
        source.sendSuccess(() -> Component.translatable("commands.iaf.guide." + name, player.getDisplayName()), false);
        return 1;
    }
}
