package net.picklejar.ignemadferrum.guide;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
                .then(action("reset", Guide::reset))
                .then(Commands.literal("finish").requires(source -> IafPermissions.has(source, IafPermissions.GUIDE))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.literal("all").executes(context -> finish(context, null)))
                                .then(Commands.argument("quest", IdentifierArgument.id())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                                GuideQuest.all().stream().map(GuideQuest::id), builder))
                                        .executes(context -> finish(context, IdentifierArgument.getId(context, "quest"))))))));
        event.getDispatcher().register(Commands.literal("iaf").then(Commands.literal("hints")
                .requires(source -> IafPermissions.has(source, IafPermissions.GUIDE))
                .then(Commands.literal("reset").then(Commands.argument("players", EntityArgument.players())
                        .executes(context -> each(context, "reset", Hints::reset))))
                .then(Commands.literal("seen").then(Commands.argument("players", EntityArgument.players())
                        .executes(context -> each(context, "seen", Hints::markAll))))
                .then(Commands.literal("list").then(Commands.argument("players", EntityArgument.players())
                        .executes(GuideCommands::list)))
                .then(Commands.literal("show").then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("hint", IdentifierArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(Hints.ids(), builder))
                                .executes(GuideCommands::show))))));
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

    private static Component names(Collection<ServerPlayer> players) {
        return Component.literal(players.stream().map(player -> player.getName().getString()).collect(Collectors.joining(", ")));
    }

    private static int finish(CommandContext<CommandSourceStack> context, Identifier quest) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        boolean any = false;
        for (ServerPlayer player : players) {
            any |= Guide.finish(player, quest);
        }
        if (!any) {
            context.getSource().sendFailure(Component.translatable("commands.iaf.guide.no_quest"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable("commands.iaf.guide.finish",
                quest == null ? "*" : quest.toString(), names(players)), false);
        return players.size();
    }

    private static int each(CommandContext<CommandSourceStack> context, String name, Consumer<ServerPlayer> does) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        players.forEach(does);
        context.getSource().sendSuccess(() -> Component.translatable("commands.iaf.hints." + name, names(players)), false);
        return players.size();
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        for (ServerPlayer player : EntityArgument.getPlayers(context, "players")) {
            String seen = Hints.seenBy(player).stream().map(Identifier::toString).sorted().collect(Collectors.joining(", "));
            context.getSource().sendSuccess(() -> Component.translatable("commands.iaf.hints.list", player.getDisplayName(),
                    seen.isEmpty() ? "-" : seen), false);
        }
        return 1;
    }

    private static int show(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Identifier hint = IdentifierArgument.getId(context, "hint");
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        for (ServerPlayer player : players) {
            if (!Hints.force(player, hint)) {
                context.getSource().sendFailure(Component.translatable("commands.iaf.hints.unknown", hint.toString()));
                return 0;
            }
        }
        context.getSource().sendSuccess(() -> Component.translatable("commands.iaf.hints.show", hint.toString(), names(players)), false);
        return players.size();
    }
}
