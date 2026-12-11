package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.ConfigManager;
import lombok.Getter;

/**
 * Static holder for MagicUtils-managed configs.
 */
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

    /** Writes the gameplay settings back to their file (after they were changed in game). */
    public static void saveGameplay() {
        if (manager != null && gameplay != null) {
            manager.save(gameplay);
        }
    }

    /** Writes the timing settings back to their file (after they were changed in game). */
    public static void saveTiming() {
        if (manager != null && timing != null) {
            manager.save(timing);
        }
    }
}
