package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import lombok.Getter;

@Getter
@ConfigFile("ignemadferrum/timing.yml")
public final class TimingConfig {

    @ConfigValue("enabled")
    @Comment("Enable the interaction timing system. When false, all interactions are instant.")
    private boolean enabled = true;

    @ConfigValue("holdToUse")
    @Comment("Require holding right-click to progress. If false, progress starts on click and continues without holding.")
    private boolean holdToUse = true;

    @ConfigValue("skipInCreative")
    @Comment("Skip timing for players in creative mode.")
    private boolean skipInCreative = true;

    @ConfigValue("globalMultiplier")
    @Comment("Global multiplier for all interaction times (1.0 = normal, 0.5 = half time, 2.0 = double time)")
    private double globalMultiplier = 1.0;
}
