package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.ConfigManager;
import lombok.Getter;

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
        configManager.save(timing);
        gameplay = configManager.register(GameplayConfig.class);
        configManager.save(gameplay);
        startupWarnings = validate();
    }

    @Getter
    private static java.util.List<String> startupWarnings = java.util.List.of();

    public static java.util.List<String> reload() {
        java.util.List<String> warnings = new java.util.ArrayList<>();
        if (manager == null) {
            return warnings;
        }
        for (Object config : new Object[] {timing, gameplay}) {
            try {
                manager.reload(config);
            } catch (RuntimeException exception) {
                warnings.add(config.getClass().getSimpleName() + ": couldnt read the file, kept the old values (" + exception.getMessage() + ")");
            }
        }
        warnings.addAll(validate());
        return warnings;
    }

    public static boolean validMultiplier(double multiplier) {
        return multiplier >= 0 && multiplier <= 20;
    }

    private static java.util.List<String> validate() {
        java.util.List<String> warnings = new java.util.ArrayList<>();
        if (gameplay != null && !java.util.Set.of("hard", "standard", "casual").contains(gameplay.getInventory())) {
            String fallback = new GameplayConfig().getInventory();
            warnings.add("gameplay.yml inventory: '" + gameplay.getInventory() + "' is not hard/standard/casual, using " + fallback);
            gameplay.setInventory(fallback);
        }
        if (timing != null) {
            double m = timing.getGlobalMultiplier();
            if (!validMultiplier(m)) {
                warnings.add("timing.yml globalMultiplier: " + m + " is out of 0..20, using 1.0");
                timing.setGlobalMultiplier(1.0);
            }
        }
        return warnings;
    }

    public static void saveGameplay() {
        if (manager != null && gameplay != null) {
            manager.save(gameplay);
        }
    }

    public static void saveTiming() {
        if (manager != null && timing != null) {
            manager.save(timing);
        }
    }
}
