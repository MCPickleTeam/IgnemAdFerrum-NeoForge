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

    private ModConfigs() {}

    public static void init(ConfigManager manager) {
        ores = manager.register(OreConfig.class);
        timing = manager.register(TimingConfig.class);
        // Recompute blockDurations map from nested config sections
        timing.recomputeDurations();
    }
}
