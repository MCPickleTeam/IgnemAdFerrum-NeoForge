package net.picklejar.ignemadferrum.skills;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operators' commands for skills:
 * <ul>
 * <li>{@code /iaf skill set <players> <skill|all> <level>}: sets a skill (or every one) to the start of a level;</li>
 * <li>{@code /iaf skill add <players> <skill|all> <experience>}: adds experience, as if learned;</li>
 * <li>{@code /iaf skill perk give|take <players> <perk|all>}: gives or takes perks (no rules of level or points);</li>
 * <li>{@code /iaf skill get [player]}: tells every level and perk.</li>
 * </ul>
 */
final class SkillCommands {
    private static final SimpleCommandExceptionType UNKNOWN =
            new SimpleCommandExceptionType(Component.translatable("skills.iaf.command.unknown"));
    private static final SimpleCommandExceptionType UNKNOWN_PERK =
            new SimpleCommandExceptionType(Component.translatable("skills.iaf.command.unknown_perk"));

    private SkillCommands() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("iaf")
                .then(Commands.literal("skill")
                        .requires(source -> net.picklejar.ignemadferrum.commands.IafPermissions.has(source, net.picklejar.ignemadferrum.commands.IafPermissions.SKILL))
                        .then(Commands.literal("set")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("skill", StringArgumentType.word())
                                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(names(), builder))
                                                .then(Commands.argument("level", IntegerArgumentType.integer(1, Skills.MAX_LEVEL))
                                                        .executes(SkillCommands::set)))))
                        .then(Commands.literal("add")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("skill", StringArgumentType.word())
                                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(names(), builder))
                                                .then(Commands.argument("experience", IntegerArgumentType.integer(1))
                                                        .executes(SkillCommands::add)))))
                        .then(Commands.literal("perk")
                                .then(Commands.literal("give")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .then(Commands.argument("perk", StringArgumentType.string())
                                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(perkNames(), builder))
                                                        .executes(context -> perk(context, true)))))
                                .then(Commands.literal("take")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .then(Commands.argument("perk", StringArgumentType.string())
                                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(perkNames(), builder))
                                                        .executes(context -> perk(context, false))))))
                        .then(Commands.literal("get")
                                .executes(context -> get(context.getSource(), context.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> get(context.getSource(), EntityArgument.getPlayer(context, "player")))))));
    }

    private static List<String> names() {
        List<String> names = new ArrayList<>();
        names.add("all");
        for (Skill skill : Skill.values()) {
            if (skill.active) {
                names.add(skill.id());
            }
        }
        return names;
    }

    // the skills a name stands for: one, or every one that can be learned
    private static List<Skill> chosen(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String name = StringArgumentType.getString(context, "skill");
        if (name.equals("all")) {
            return Arrays.stream(Skill.values()).filter(skill -> skill.active).toList();
        }
        Skill skill = Skill.byId(name);
        if (skill == null || !skill.active) {
            throw UNKNOWN.create();
        }
        return List.of(skill);
    }

    private static Component what(List<Skill> skills) {
        return skills.size() == 1 ? Skills.name(skills.get(0)) : Component.translatable("skills.iaf.command.all");
    }

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        List<Skill> skills = chosen(context);
        int level = IntegerArgumentType.getInteger(context, "level");
        for (ServerPlayer player : players) {
            for (Skill skill : skills) {
                Skills.set(player, skill, level);
            }
        }
        context.getSource().sendSuccess(() -> Component.translatable("skills.iaf.command.set", what(skills), level,
                players.size()), true);
        return players.size();
    }

    private static int add(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        List<Skill> skills = chosen(context);
        int experience = IntegerArgumentType.getInteger(context, "experience");
        for (ServerPlayer player : players) {
            for (Skill skill : skills) {
                Skills.addRaw(player, skill, experience);
            }
        }
        context.getSource().sendSuccess(() -> Component.translatable("skills.iaf.command.add", experience, what(skills),
                players.size()), true);
        return players.size();
    }

    // perk ids for suggestions (quoted, for the dot), and "all"
    private static List<String> perkNames() {
        List<String> names = new ArrayList<>();
        names.add("all");
        for (Perk perk : Perk.all()) {
            names.add("\"" + perk.id() + "\"");
        }
        return names;
    }

    // gives or takes a perk (or every one), without the rules of level and points
    private static int perk(CommandContext<CommandSourceStack> context, boolean give) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        String id = StringArgumentType.getString(context, "perk");
        List<Perk> perks;
        if (id.equals("all")) {
            perks = Perk.all();
        } else {
            Perk perk = Perk.byId(id);
            if (perk == null) {
                throw UNKNOWN_PERK.create();
            }
            perks = List.of(perk);
        }
        for (ServerPlayer player : players) {
            for (Perk perk : perks) {
                Skills.setPerk(player, perk, give);
            }
        }
        Component what = perks.size() == 1 ? Skills.perkName(perks.get(0)) : Component.translatable("skills.iaf.command.all_perks");
        context.getSource().sendSuccess(() -> Component.translatable(give ? "skills.iaf.command.perk_give"
                : "skills.iaf.command.perk_take", what, players.size()), true);
        return players.size();
    }

    private static int get(CommandSourceStack source, ServerPlayer player) {
        MutableComponent text = Component.translatable("skills.iaf.command.get", player.getDisplayName());
        Skills.levels(player).forEach((skill, level) -> {
            if (skill.active) {
                text.append("\n  ").append(Skills.name(skill)).append(": " + level + " ("
                        + Math.round(Skills.xp(player, skill)) + ")");
                for (Perk perk : Perk.of(skill)) {
                    if (Skills.learned(player).contains(perk.id())) {
                        text.append("\n    + ").append(Skills.perkName(perk));
                    }
                }
            }
        });
        source.sendSuccess(() -> text, false);
        return 1;
    }
}
