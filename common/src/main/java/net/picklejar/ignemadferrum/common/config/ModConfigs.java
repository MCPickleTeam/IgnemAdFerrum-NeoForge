package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.ConfigManager;
import dev.ua.theroer.magicutils.platform.Audience;
import dev.ua.theroer.magicutils.platform.Platform;
import dev.ua.theroer.magicutils.platform.PlatformLogger;
import dev.ua.theroer.magicutils.platform.TaskScheduler;
import dev.ua.theroer.magicutils.platform.ThreadContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import lombok.Getter;

public final class ModConfigs {
    private static final List<String> WORLD_FILES = List.of("ignemadferrum/gameplay.yml", "ignemadferrum/timing.yml");

    @Getter
    private static OreConfig ores;

    @Getter
    private static GameplayConfig install;

    @Getter
    private static List<String> startupWarnings = List.of();

    private static TimingConfig installTiming;
    private static ConfigManager manager;
    private static Platform platform;

    private static volatile World world;
    private static Path worldDir;

    private record World(ConfigManager manager, WorldGameplayConfig gameplay, TimingConfig timing) {}

    private ModConfigs() {}

    public static void init(ConfigManager configManager, Platform configPlatform) {
        manager = configManager;
        platform = configPlatform;
        ores = configManager.register(OreConfig.class);
        installTiming = configManager.register(TimingConfig.class);
        configManager.save(installTiming);
        install = configManager.register(GameplayConfig.class);
        configManager.save(install);
        startupWarnings = validate(install, installTiming);
    }

    public static WorldGameplayConfig getGameplay() {
        World open = world;
        return open == null ? install : open.gameplay();
    }

    public static TimingConfig getTiming() {
        World open = world;
        return open == null ? installTiming : open.timing();
    }

    public static List<String> openWorld(Path dir) {
        closeWorld();
        worldDir = dir;
        List<String> warnings = new ArrayList<>();
        for (String name : WORLD_FILES) {
            Path from = platform.configDir().resolve(name);
            Path to = dir.resolve(name);
            if (Files.exists(to) || !Files.exists(from)) {
                continue;
            }
            try {
                Files.createDirectories(to.getParent());
                Files.copy(from, to);
            } catch (IOException exception) {
                warnings.add(to + ": couldnt copy the defaults (" + exception.getMessage() + ")");
            }
        }
        ConfigManager opened = new ConfigManager(new WorldPlatform(platform, dir));
        try {
            WorldGameplayConfig gameplay = opened.register(WorldGameplayConfig.class);
            TimingConfig timing = opened.register(TimingConfig.class);
            warnings.addAll(validate(gameplay, timing));
            opened.save(gameplay);
            opened.save(timing);
            world = new World(opened, gameplay, timing);
        } catch (RuntimeException exception) {
            opened.shutdown();
            Throwable cause = exception.getCause() == null ? exception : exception.getCause();
            warnings.add(dir + ": couldnt read the world's settings, using config/ignemadferrum; changes wont be saved ("
                    + cause.getMessage() + ")");
        }
        return warnings;
    }

    public static void closeWorld() {
        World open = world;
        world = null;
        if (open != null) {
            open.manager().shutdown();
        } else if (worldDir != null) {
            manager.reload(install);
            manager.reload(installTiming);
        }
        worldDir = null;
    }

    public static List<String> reload() {
        World open = world;
        if (open == null) {
            return worldDir == null ? List.of() : openWorld(worldDir);
        }
        open.manager().reload(open.gameplay());
        open.manager().reload(open.timing());
        return validate(open.gameplay(), open.timing());
    }

    public static boolean validMultiplier(double multiplier) {
        return multiplier >= 0 && multiplier <= 20;
    }

    private static List<String> validate(WorldGameplayConfig gameplay, TimingConfig timing) {
        List<String> warnings = new ArrayList<>();
        if (!Set.of("hard", "standard", "casual").contains(gameplay.getInventory())) {
            String fallback = new WorldGameplayConfig().getInventory();
            warnings.add("gameplay.yml inventory: '" + gameplay.getInventory() + "' is not hard/standard/casual, using " + fallback);
            gameplay.setInventory(fallback);
        }
        int enterTicks = gameplay.getStationEnterTicks();
        if (enterTicks < 0 || enterTicks > 100) {
            int fallback = new WorldGameplayConfig().getStationEnterTicks();
            warnings.add("gameplay.yml station_enter_ticks: " + enterTicks + " is out of 0..100, using " + fallback);
            gameplay.setStationEnterTicks(fallback);
        }
        double multiplier = timing.getGlobalMultiplier();
        if (!validMultiplier(multiplier)) {
            warnings.add("timing.yml globalMultiplier: " + multiplier + " is out of 0..20, using 1.0");
            timing.setGlobalMultiplier(1.0);
        }
        return warnings;
    }

    public static void saveGameplay() {
        World open = world;
        if (open != null) {
            open.manager().save(open.gameplay());
        }
    }

    public static void saveTiming() {
        World open = world;
        if (open != null) {
            open.manager().save(open.timing());
        }
    }

    private record WorldPlatform(Platform parent, Path configDir) implements Platform {
        @Override
        public PlatformLogger logger() {
            return parent.logger();
        }

        @Override
        public Audience console() {
            return parent.console();
        }

        @Override
        public Collection<Audience> onlinePlayers() {
            return parent.onlinePlayers();
        }

        @Override
        public void runOnMain(Runnable task) {
            parent.runOnMain(task);
        }

        @Override
        public boolean isMainThread() {
            return parent.isMainThread();
        }

        @Override
        public ThreadContext threadContext() {
            return parent.threadContext();
        }

        @Override
        public TaskScheduler scheduler() {
            return parent.scheduler();
        }
    }
}
