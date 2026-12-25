package net.picklejar.ignemadferrum.commands;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.map.KnownSettlements;
import net.picklejar.ignemadferrum.worldgen.settlement.Settlements;

import java.util.List;

public final class SettlementCommands {
    private static final int REACH = 4096;

    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("iaf")
                .then(Commands.literal("settlements")
                        .requires(source -> IafPermissions.has(source, IafPermissions.SETTLEMENTS))
                        .then(Commands.literal("locate").executes(context -> locate(context.getSource())))
                        .then(Commands.literal("reveal").executes(context -> reveal(context.getSource())))
                        .then(Commands.literal("conceal").executes(context -> conceal(context.getSource())))));
    }

    private static int reveal(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = IgnemAdFerrum.terrumbra(source.getServer());
        if (level == null || !KnownSettlements.survey(player, level, totals -> source.sendSuccess(() ->
                Component.translatable("commands.iaf.settlements.revealed", totals[0], totals[1]), false))) {
            source.sendFailure(Component.translatable("commands.iaf.settlements.busy"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.iaf.settlements.counting"), false);
        return 1;
    }

    private static int conceal(CommandSourceStack source) throws CommandSyntaxException {
        KnownSettlements.conceal(source.getPlayerOrException());
        source.sendSuccess(() -> Component.translatable("commands.iaf.settlements.concealed"), false);
        return 1;
    }

    private static int locate(CommandSourceStack source) {
        BlockPos from = BlockPos.containing(source.getPosition());
        Settlements settlements = Settlements.of(source.getLevel());
        List<Settlements.Site> found = settlements.near(from.getX(), from.getZ(), REACH);
        if (found.isEmpty()) {
            source.sendFailure(Component.translatable("commands.iaf.settlements.none", REACH));
            return 0;
        }
        Settlements.Site site = found.getFirst();
        BlockPos centre = site.centre();
        String place = centre.getX() + " " + (centre.getY() + 1) + " " + centre.getZ();
        int roads = settlements.roads(site).size();
        source.sendSuccess(() -> Component.translatable("commands.iaf.settlements.nearest",
                settlements.title(site).orElseGet(() -> Component.translatable(site.name().toLanguageKey("settlement"))),
                Component.literal(place).withStyle(style -> style.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + place))),
                (int) site.distance(from.getX(), from.getZ()), settlements.yards(site), roads), false);
        return 1;
    }
}
