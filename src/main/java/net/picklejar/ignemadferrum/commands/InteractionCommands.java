package net.picklejar.ignemadferrum.commands;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;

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
                                        .requires(source -> IafPermissions.has(source, IafPermissions.INTERACTION_RELOAD))
                                        .executes(context -> reload(context.getSource()))))
                        .then(Commands.literal("config")
                                .then(Commands.literal("reload")
                                        .requires(source -> IafPermissions.has(source, IafPermissions.CONFIG_RELOAD))
                                        .executes(context -> reload(context.getSource())))));
    }

    private int reload(CommandSourceStack source) {
        for (String warning : ModConfigs.reload()) {
            IgnemAdFerrum.LOGGER.warn("[IAF config] " + warning);
            source.sendFailure(Component.literal("[IAF] " + warning));
        }
        IgnemAdFerrum.applySettings();
        IgnemAdFerrum.applyTimingChange(source.getServer());
        source.sendSuccess(() -> Component.literal("[IAF] this world's settings reloaded (serverconfig/ignemadferrum: timing, gameplay). vanilla_changes is in config/ignemadferrum and needs a world restart"), true);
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
