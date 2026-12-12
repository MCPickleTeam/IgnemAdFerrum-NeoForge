package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.ConfigManager;
import lombok.Getter;

/**
 * Static holder for MagicUtils-managed configs.
 */
// TODO конфіг один на всю інсталяцію а треба на світ. серверконфіг чи шось таке
public final class ModConfigs {
    @Getter
    private static OreConfig ores;

    @Getter
    private static TimingConfig timing;

    @Getter
    private static GameplayConfig gameplay;

    private static ConfigManager manager;

    private ModConfigs() {}

    public static void init(ConfigManager configManager) {
        manager = configManager;
        ores = configManager.register(OreConfig.class);
        timing = configManager.register(TimingConfig.class);
        gameplay = configManager.register(GameplayConfig.class);
    }

    // reads every IAF settings file again (after it was edited by hand)
    public static void reload() {
        if (manager != null) {
            manager.reload(timing);
            manager.reload(gameplay);
        }
    }

    // writes the gameplay settings back to their file (after they were changed in game)
    public static void saveGameplay() {
        if (manager != null && gameplay != null) {
            manager.save(gameplay);
        }
    }

    // writes the timing settings back to their file (after they were changed in game)
    public static void saveTiming() {
        if (manager != null && timing != null) {
            manager.save(timing);
        }
    }
}
