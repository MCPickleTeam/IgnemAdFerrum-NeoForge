package net.picklejar.ignemadferrum.commands;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;

/**
 * Registers /iaf interaction status command.
 * Shows timer classes and their base ticks if the module is on.
 */
public class InteractionCommands {

    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.literal("iaf")
                        .then(Commands.literal("interaction")
                                .then(Commands.literal("status")
                                        .executes(context -> showStatus(context.getSource())))));
    }

    private int showStatus(CommandSourceStack source) {
        var timing = ModConfigs.getTiming();

        if (!timing.isEnabled()) {
            source.sendSuccess(() -> Component.literal("[IAF] Interaction timing module is disabled"), false);
            return 1;
        }

        source.sendSuccess(() -> Component.literal("[IAF] Interaction timing: enabled, globalMultiplier=" + timing.getGlobalMultiplier()), false);

        var resolver = TimerResolver.instance();
        source.sendSuccess(() -> Component.literal("[IAF] Timer classes:"), false);
        for (TimerClass tc : TimerClass.values()) {
            source.sendSuccess(() -> Component.literal("  • " + tc.getId() + " (baseTicks=" + tc.getBaseTicks() + ")"), false);
        }

        return 1;
    }
}
