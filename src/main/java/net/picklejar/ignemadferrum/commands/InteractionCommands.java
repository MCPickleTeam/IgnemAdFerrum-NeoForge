package net.picklejar.ignemadferrum.commands;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;

/**
 * /iaf interaction status, /iaf interaction reload n /iaf config reload (ops) - reads timing.yml n gameplay.yml again.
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
                                        .executes(context -> showStatus(context.getSource())))
                                .then(Commands.literal("reload")
                                        .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                                        .executes(context -> reload(context.getSource()))))
                        .then(Commands.literal("config")
                                .then(Commands.literal("reload")
                                        .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                                        .executes(context -> reload(context.getSource())))));
    }

    // reads the settings files again (timing, gameplay) n sends them to everyone. ops only
    private int reload(CommandSourceStack source) {
        ModConfigs.reload();
        IgnemAdFerrum.applyTimingChange(source.getServer());
        source.sendSuccess(() -> Component.literal("[IAF] settings reloaded (timing, gameplay). vanilla_changes needs a world restart"), true);
        return 1;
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
