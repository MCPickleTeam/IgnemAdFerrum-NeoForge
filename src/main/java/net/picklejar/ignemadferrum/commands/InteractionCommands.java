package net.picklejar.ignemadferrum.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import net.picklejar.ignemadferrum.common.config.ModConfigs;

import java.util.ArrayList;
import java.util.List;

/**
 * Registers /iaf interaction status command.
 * Shows which blocks have timers enabled if the module is on.
 * If the module is disabled, prints a message saying so.
 */
public class InteractionCommands {

    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.literal("iaf")
                        .then(Commands.literal("interaction")
                                .then(Commands.literal("status")
                                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                                .executes(context -> showStatus(context.getSource(), IntegerArgumentType.getInteger(context, "page"))))
                                        .executes(context -> showStatus(context.getSource(), 1)))));
    }

    private int showStatus(CommandSourceStack source, int page) {
        var timing = ModConfigs.getTiming();

        if (!timing.isEnabled()) {
            source.sendSuccess(() -> Component.literal("[IAF] Interaction timing module is disabled"), false);
            return 1;
        }

        var durations = timing.getBlockDurations();
        List<String> timedBlocks = new ArrayList<>();
        for (var entry : durations.entrySet()) {
            if (entry.getValue() > 0) {
                timedBlocks.add(entry.getKey() + " (" + entry.getValue() + " ticks)");
            }
        }

        if (timedBlocks.isEmpty()) {
            source.sendSuccess(() -> Component.literal("[IAF] No blocks have interaction timers configured."), false);
            return 1;
        }

        int perPage = 12;
        int totalPages = (int) Math.ceil((double) timedBlocks.size() / perPage);
        final int currentPage = page > totalPages ? totalPages : page;

        final int from = (currentPage - 1) * perPage;
        final int to = Math.min(from + perPage, timedBlocks.size());

        source.sendSuccess(() -> Component.literal("[IAF] Timed blocks (page " + currentPage + "/" + totalPages + "):"), false);
        for (int i = from; i < to; i++) {
            final int idx = i;
            source.sendSuccess(() -> Component.literal("  • " + timedBlocks.get(idx)), false);
        }

        return to - from;
    }
}
