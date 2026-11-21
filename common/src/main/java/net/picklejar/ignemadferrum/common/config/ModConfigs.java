package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.ConfigManager;
import lombok.Getter;

/**
 * Static holder for MagicUtils-managed configs.
 */
public final class ModConfigs {
    @Getter
    private static OreConfig ores;

    private ModConfigs() {}

    public static void init(ConfigManager manager) {
        ores = manager.register(OreConfig.class);
    }
}
