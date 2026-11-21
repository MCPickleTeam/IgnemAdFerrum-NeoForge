package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigSection;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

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

    @ConfigSection("block_interaction")
    private final BlockInteractionSettings blockInteraction = BlockInteractionSettings.defaults();

    /**
     * Computed block durations map. Not serialized by MagicUtils — computed at runtime from defaults.
     * Users can modify this via the YAML config file directly (block_durations section).
     */
    private Map<String, Integer> blockDurations;

    /**
     * Recompute blockDurations from defaults.
     * Called after MagicUtils finishes loading the config.
     * MagicUtils will merge any user-edited values from the YAML file.
     */
    public void recomputeDurations() {
        blockDurations = new HashMap<>();
        int defaultTicks = blockInteraction.chestOpenTicks;
        // Chests, barrels, shulkers
        putIfAbsent("minecraft:chest", defaultTicks);
        putIfAbsent("minecraft:trapped_chest", defaultTicks);
        putIfAbsent("minecraft:ender_chest", defaultTicks);
        putIfAbsent("minecraft:barrel", defaultTicks);
        int shulkerTicks = 10;
        putIfAbsent("minecraft:shulker_box", shulkerTicks);
        putIfAbsent("minecraft:white_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:orange_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:magenta_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:light_blue_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:yellow_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:lime_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:pink_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:gray_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:light_gray_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:cyan_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:purple_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:blue_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:brown_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:green_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:red_shulker_box", shulkerTicks);
        putIfAbsent("minecraft:black_shulker_box", shulkerTicks);
        // Copper chests (if present, from addons or vanilla future)
        putIfAbsent("minecraft:copper_chest", defaultTicks);
        putIfAbsent("minecraft:exposed_copper_chest", defaultTicks);
        putIfAbsent("minecraft:weathered_copper_chest", defaultTicks);
        putIfAbsent("minecraft:oxidized_copper_chest", defaultTicks);
        // Crafting stations
        putIfAbsent("minecraft:crafting_table", defaultTicks);
        putIfAbsent("minecraft:stonecutter", defaultTicks);
        putIfAbsent("minecraft:smithing_table", defaultTicks);
        putIfAbsent("minecraft:smithing_table", defaultTicks);
        // Furnaces
        putIfAbsent("minecraft:furnace", defaultTicks);
        putIfAbsent("minecraft:blast_furnace", defaultTicks);
        putIfAbsent("minecraft:smoker", defaultTicks);
        putIfAbsent("minecraft:anvil", defaultTicks);
        putIfAbsent("minecraft:grindstone", defaultTicks);
        // Beds
        putIfAbsent("minecraft:bed", defaultTicks);
        putIfAbsent("minecraft:white_bed", defaultTicks);
        putIfAbsent("minecraft:orange_bed", defaultTicks);
        putIfAbsent("minecraft:magenta_bed", defaultTicks);
        putIfAbsent("minecraft:light_blue_bed", defaultTicks);
        putIfAbsent("minecraft:yellow_bed", defaultTicks);
        putIfAbsent("minecraft:lime_bed", defaultTicks);
        putIfAbsent("minecraft:pink_bed", defaultTicks);
        putIfAbsent("minecraft:gray_bed", defaultTicks);
        putIfAbsent("minecraft:light_gray_bed", defaultTicks);
        putIfAbsent("minecraft:cyan_bed", defaultTicks);
        putIfAbsent("minecraft:purple_bed", defaultTicks);
        putIfAbsent("minecraft:blue_bed", defaultTicks);
        putIfAbsent("minecraft:brown_bed", defaultTicks);
        putIfAbsent("minecraft:green_bed", defaultTicks);
        putIfAbsent("minecraft:red_bed", defaultTicks);
        putIfAbsent("minecraft:black_bed", defaultTicks);
        // Exempt items with their own hold mechanics
        putIfAbsent("minecraft:shield", -1);
        putIfAbsent("minecraft:bow", -1);
        putIfAbsent("minecraft:crossbow", -1);
        putIfAbsent("minecraft:trident", -1);
        putIfAbsent("minecraft:spyglass", -1);
    }

    private void putIfAbsent(String key, int value) {
        blockDurations.putIfAbsent(key, value);
    }

    @Getter
    @NoArgsConstructor
    public static final class BlockInteractionSettings {
        @ConfigValue("chestOpenTicks")
        @Comment("Default ticks to hold right-click to open a timed block (default: 25, ~1.25 seconds)")
        private int chestOpenTicks = 25;

        private BlockInteractionSettings(int chestOpenTicks) {
            this.chestOpenTicks = chestOpenTicks;
        }

        static BlockInteractionSettings defaults() {
            return new BlockInteractionSettings(25);
        }
    }

    /**
     * Check if a block has timing enabled.
     * Returns true if the block is in blockDurations with value > 0.
     * Returns false if not listed, value = 0, or value = -1 (exempt).
     */
    public boolean isTimedBlock(String blockId) {
        if (blockDurations == null) return false;
        Integer duration = blockDurations.get(blockId);
        return duration != null && duration > 0;
    }

    /**
     * Check if a block is explicitly exempt (vanilla behavior, not processed at all).
     * Returns true if value = -1 in blockDurations.
     */
    public boolean isExemptBlock(String blockId) {
        if (blockDurations == null) return false;
        Integer duration = blockDurations.get(blockId);
        return duration != null && duration == -1;
    }

    /**
     * Get the interaction duration for a block, reading config at call time.
     * Returns the raw duration from blockDurations multiplied by globalMultiplier.
     * Returns 0 if the block is not timed or is exempt.
     */
    public int getBlockDuration(String blockId) {
        if (blockDurations == null) return 0;
        Integer raw = blockDurations.get(blockId);
        if (raw == null || raw <= 0) {
            return 0;
        }
        return (int) (raw * globalMultiplier);
    }
}
