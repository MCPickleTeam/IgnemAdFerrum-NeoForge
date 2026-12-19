package net.picklejar.ignemadferrum.knowledge;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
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

final class KnowledgeCommands {
    private KnowledgeCommands() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("iaf").then(Commands.literal("knowledge")
                .requires(source -> IafPermissions.has(source, IafPermissions.KNOWLEDGE))
                .then(Commands.literal("list").then(Commands.argument("player", EntityArgument.player())
                        .executes(KnowledgeCommands::list)))
                .then(Commands.literal("grant").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.literal("all").executes(context -> grantWhere(context, id -> true)))
                        .then(Commands.literal("category").then(category()
                                .executes(context -> grantWhere(context, inCategory(context)))))
                        .then(Commands.argument("id", IdentifierArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                        Knowledge.ids().stream().map(Identifier::parse), builder))
                                .executes(KnowledgeCommands::grant))))
                .then(Commands.literal("revoke").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.literal("all").executes(context -> revokeWhere(context, id -> true)))
                        .then(Commands.literal("category").then(category()
                                .executes(context -> revokeWhere(context, inCategory(context)))))
                        .then(Commands.argument("id", IdentifierArgument.id())
                                .executes(KnowledgeCommands::revoke))))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Identifier> category() {
        return Commands.argument("category", IdentifierArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                        Knowledge.categories().stream().map(Identifier::parse), builder));
    }

    private static java.util.function.Predicate<String> inCategory(CommandContext<CommandSourceStack> context) {
        String category = IdentifierArgument.getId(context, "category").toString();
        return id -> Knowledge.category(id).equals(category);
    }

    private static int grantWhere(CommandContext<CommandSourceStack> context, java.util.function.Predicate<String> which)
            throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        List<String> fresh = Knowledge.grant(player, Knowledge.ids().stream().filter(which).toList(), "command");
        context.getSource().sendSuccess(() -> Component.literal(fresh.isEmpty() ? "-" : String.join(", ", fresh)), true);
        return fresh.size();
    }

    private static int revokeWhere(CommandContext<CommandSourceStack> context, java.util.function.Predicate<String> which)
            throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        List<String> gone = Knowledge.revoke(player, which);
        context.getSource().sendSuccess(() -> Component.literal(gone.isEmpty() ? "-" : String.join(", ", gone)), true);
        return gone.size();
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        String known = String.join(", ", Knowledge.known(player).stream().sorted().toList());
        context.getSource().sendSuccess(() -> Component.literal(known.isEmpty() ? "-" : known), false);
        return 1;
    }

    private static int grant(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        List<String> fresh = Knowledge.grant(player, List.of(IdentifierArgument.getId(context, "id").toString()), "command");
        context.getSource().sendSuccess(() -> Component.literal(fresh.isEmpty() ? "-" : String.join(", ", fresh)), true);
        return fresh.size();
    }

    private static int revoke(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        boolean done = Knowledge.revoke(player, IdentifierArgument.getId(context, "id").toString());
        context.getSource().sendSuccess(() -> Component.literal(done ? "ok" : "-"), true);
        return done ? 1 : 0;
    }
}
