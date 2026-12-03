package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@ConfigFile("ignemadferrum/timing.yml")
public final class TimingConfig {

    @ConfigValue("enabled")
    @Comment("Enable the interaction timing system. When false, all interactions are instant.")
    @Setter
    private boolean enabled = true;

    @ConfigValue("holdToUse")
    @Comment("Require holding right-click to progress. If false, progress starts on click and continues without holding.")
    @Setter
    private boolean holdToUse = true;

    @ConfigValue("skipInCreative")
    @Comment("Skip timing for players in creative mode.")
    @Setter
    private boolean skipInCreative = true;

    @ConfigValue("globalMultiplier")
    @Comment("Global multiplier for all interaction times (1.0 = normal, 0.5 = half time, 2.0 = double time)")
    @Setter
    private double globalMultiplier = 1.0;

    @ConfigValue("timedItems")
    @Comment("""
            Items without a universal interface that should be timed on any useOn interaction.
            Key = item ID (e.g. "minecraft:armor_stand"), Value = timer class ID (e.g. "iaf:hang").
            This allows timing items from any mod that don't have a detectable interface.
            Example:
              minecraft:armor_stand: iaf:hang
              some_mod:custom_item: iaf:place_block
            """)
    private Map<String, String> timedItems = Map.of(
            "minecraft:armor_stand", "iaf:hang",
            "minecraft:bone_meal", "iaf:bone_meal"
    );
}
