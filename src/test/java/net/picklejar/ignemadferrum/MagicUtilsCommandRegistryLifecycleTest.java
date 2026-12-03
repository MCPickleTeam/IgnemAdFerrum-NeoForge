package net.picklejar.ignemadferrum;

import dev.ua.theroer.magicutils.commands.CommandManager;
import dev.ua.theroer.magicutils.commands.CommandRegistry;
import dev.ua.theroer.magicutils.diagnostics.DiagnosticsCommandSupport;
import dev.ua.theroer.magicutils.logger.LoggerCore;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

class MagicUtilsCommandRegistryLifecycleTest {
    @Test
    void restoresMagicUtilsRegistryAfterItWasClosed() {
        LoggerCore loggerCore = mock(LoggerCore.class);
        CommandRegistry registryInstance = mock(CommandRegistry.class);
        CommandManager<CommandSourceStack> commandManager = mock(CommandManager.class);
        when(registryInstance.commandManager()).thenReturn(commandManager);

        try (MockedStatic<CommandRegistry> registries = mockStatic(CommandRegistry.class);
             MockedStatic<DiagnosticsCommandSupport> diagnostics = mockStatic(DiagnosticsCommandSupport.class)) {
            registries.when(() -> CommandRegistry.isInitialized("MagicUtils")).thenReturn(false);
            registries.when(() -> CommandRegistry.create("MagicUtils", "MagicUtils", loggerCore))
                    .thenReturn(registryInstance);

            assertTrue(IgnemAdFerrum.ensureMagicUtilsCommandRegistry(loggerCore));

            registries.verify(() -> CommandRegistry.create("MagicUtils", "MagicUtils", loggerCore));
            diagnostics.verify(() -> DiagnosticsCommandSupport.registerTypeParsers(commandManager));
        }
    }

    @Test
    void doesNotReplaceAnInitializedMagicUtilsRegistry() {
        LoggerCore loggerCore = mock(LoggerCore.class);

        try (MockedStatic<CommandRegistry> registries = mockStatic(CommandRegistry.class)) {
            registries.when(() -> CommandRegistry.isInitialized("MagicUtils")).thenReturn(true);

            assertFalse(IgnemAdFerrum.ensureMagicUtilsCommandRegistry(loggerCore));

            registries.verify(() -> CommandRegistry.create("MagicUtils", "MagicUtils", loggerCore), never());
        }
    }
}