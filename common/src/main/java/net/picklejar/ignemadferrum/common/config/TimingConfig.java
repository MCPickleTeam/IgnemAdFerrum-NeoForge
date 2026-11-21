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

    @ConfigSection("entity_interaction")
    private final EntityInteractionSettings entityInteraction = EntityInteractionSettings.defaults();

    /**
     * Computed block durations map. Not serialized by MagicUtils — computed at runtime from defaults.
     * Users can modify this via the YAML config file directly (block_durations section).
     */
    private Map<String, Integer> blockDurations;

    /**
     * Computed entity durations map. Not serialized by MagicUtils — computed at runtime from defaults.
     */
    private Map<String, Integer> entityDurations;

    /**
     * Recompute blockDurations from defaults.
     * Called after MagicUtils finishes loading the config.
     * MagicUtils will merge any user-edited values from the YAML file.
     */
    public void recomputeDurations() {
        blockDurations = new HashMap<>();
        int defaultTicks = blockInteraction.chestOpenTicks;
        // Chests, barrels, shulkers
        putIfAbsentBlock("minecraft:chest", defaultTicks);
        putIfAbsentBlock("minecraft:trapped_chest", defaultTicks);
        putIfAbsentBlock("minecraft:ender_chest", defaultTicks);
        putIfAbsentBlock("minecraft:barrel", defaultTicks);
        int shulkerTicks = 10;
        putIfAbsentBlock("minecraft:shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:white_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:orange_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:magenta_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:light_blue_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:yellow_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:lime_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:pink_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:gray_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:light_gray_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:cyan_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:purple_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:blue_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:brown_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:green_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:red_shulker_box", shulkerTicks);
        putIfAbsentBlock("minecraft:black_shulker_box", shulkerTicks);
        // Copper chests (if present, from addons or vanilla future)
        putIfAbsentBlock("minecraft:copper_chest", defaultTicks);
        putIfAbsentBlock("minecraft:exposed_copper_chest", defaultTicks);
        putIfAbsentBlock("minecraft:weathered_copper_chest", defaultTicks);
        putIfAbsentBlock("minecraft:oxidized_copper_chest", defaultTicks);
        // Crafting stations
        putIfAbsentBlock("minecraft:crafting_table", defaultTicks);
        putIfAbsentBlock("minecraft:stonecutter", defaultTicks);
        putIfAbsentBlock("minecraft:smithing_table", defaultTicks);
        putIfAbsentBlock("minecraft:smithing_table", defaultTicks);
        // Furnaces
        putIfAbsentBlock("minecraft:furnace", defaultTicks);
        putIfAbsentBlock("minecraft:blast_furnace", defaultTicks);
        putIfAbsentBlock("minecraft:smoker", defaultTicks);
        putIfAbsentBlock("minecraft:anvil", defaultTicks);
        putIfAbsentBlock("minecraft:grindstone", defaultTicks);
        // Beds
        putIfAbsentBlock("minecraft:bed", defaultTicks);
        putIfAbsentBlock("minecraft:white_bed", defaultTicks);
        putIfAbsentBlock("minecraft:orange_bed", defaultTicks);
        putIfAbsentBlock("minecraft:magenta_bed", defaultTicks);
        putIfAbsentBlock("minecraft:light_blue_bed", defaultTicks);
        putIfAbsentBlock("minecraft:yellow_bed", defaultTicks);
        putIfAbsentBlock("minecraft:lime_bed", defaultTicks);
        putIfAbsentBlock("minecraft:pink_bed", defaultTicks);
        putIfAbsentBlock("minecraft:gray_bed", defaultTicks);
        putIfAbsentBlock("minecraft:light_gray_bed", defaultTicks);
        putIfAbsentBlock("minecraft:cyan_bed", defaultTicks);
        putIfAbsentBlock("minecraft:purple_bed", defaultTicks);
        putIfAbsentBlock("minecraft:blue_bed", defaultTicks);
        putIfAbsentBlock("minecraft:brown_bed", defaultTicks);
        putIfAbsentBlock("minecraft:green_bed", defaultTicks);
        putIfAbsentBlock("minecraft:red_bed", defaultTicks);
        putIfAbsentBlock("minecraft:black_bed", defaultTicks);
        // Exempt items with their own hold mechanics
        putIfAbsentBlock("minecraft:shield", -1);
        putIfAbsentBlock("minecraft:bow", -1);
        putIfAbsentBlock("minecraft:crossbow", -1);
        putIfAbsentBlock("minecraft:trident", -1);
        putIfAbsentBlock("minecraft:spyglass", -1);

        // Entity durations
        recomputeEntityDurations();
    }

    private void putIfAbsentBlock(String key, int value) {
        blockDurations.putIfAbsent(key, value);
    }

    /**
     * Recompute entityDurations from defaults.
     */
    public void recomputeEntityDurations() {
        entityDurations = new HashMap<>();
        int mountTicks = entityInteraction.mountTicks;
        // Mountable entities
        putIfAbsentEntity("minecraft:horse", mountTicks);
        putIfAbsentEntity("minecraft:donkey", mountTicks);
        putIfAbsentEntity("minecraft:mule", mountTicks);
        putIfAbsentEntity("minecraft:skeleton_horse", mountTicks);
        putIfAbsentEntity("minecraft:zombie_horse", mountTicks);
        putIfAbsentEntity("minecraft:llama", mountTicks);
        putIfAbsentEntity("minecraft:camel", mountTicks);
        putIfAbsentEntity("minecraft:strider", mountTicks);
        putIfAbsentEntity("minecraft:pig", mountTicks);
        // Boats
        int boatTicks = entityInteraction.boatTicks;
        putIfAbsentEntity("minecraft:oak_boat", boatTicks);
        putIfAbsentEntity("minecraft:spruce_boat", boatTicks);
        putIfAbsentEntity("minecraft:birch_boat", boatTicks);
        putIfAbsentEntity("minecraft:jungle_boat", boatTicks);
        putIfAbsentEntity("minecraft:acacia_boat", boatTicks);
        putIfAbsentEntity("minecraft:dark_oak_boat", boatTicks);
        putIfAbsentEntity("minecraft:mangrove_boat", boatTicks);
        putIfAbsentEntity("minecraft:cherry_boat", boatTicks);
        putIfAbsentEntity("minecraft:bamboo_raft", boatTicks);
        putIfAbsentEntity("minecraft:crimson_boat", boatTicks);
        putIfAbsentEntity("minecraft:warped_boat", boatTicks);
        // Chest boats
        putIfAbsentEntity("minecraft:oak_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:spruce_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:birch_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:jungle_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:acacia_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:dark_oak_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:mangrove_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:cherry_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:bamboo_chest_raft", boatTicks);
        putIfAbsentEntity("minecraft:crimson_chest_boat", boatTicks);
        putIfAbsentEntity("minecraft:warped_chest_boat", boatTicks);
    }

    private void putIfAbsentEntity(String key, int value) {
        entityDurations.putIfAbsent(key, value);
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

    @Getter
    @NoArgsConstructor
    public static final class EntityInteractionSettings {
        @ConfigValue("mountTicks")
        @Comment("Default ticks to hold right-click to mount an entity (default: 20, ~1 second)")
        private int mountTicks = 20;

        @ConfigValue("boatTicks")
        @Comment("Default ticks to hold right-click to enter a boat (default: 20, ~1 second)")
        private int boatTicks = 20;

        private EntityInteractionSettings(int mountTicks, int boatTicks) {
            this.mountTicks = mountTicks;
            this.boatTicks = boatTicks;
        }

        static EntityInteractionSettings defaults() {
            return new EntityInteractionSettings(20, 20);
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

    /**
     * Check if an entity has timing enabled.
     * Returns true if the entity type is in entityDurations with value > 0.
     */
    public boolean isTimedEntity(String entityType) {
        if (entityDurations == null) return false;
        Integer duration = entityDurations.get(entityType);
        return duration != null && duration > 0;
    }

    /**
     * Get the interaction duration for an entity, reading config at call time.
     * Returns the raw duration from entityDurations multiplied by globalMultiplier.
     * Returns 0 if the entity is not timed.
     */
    public int getEntityDuration(String entityType) {
        if (entityDurations == null) return 0;
        Integer raw = entityDurations.get(entityType);
        if (raw == null || raw <= 0) {
            return 0;
        }
        return (int) (raw * globalMultiplier);
    }

    /**
     * Get the entity durations map for config sync.
     */
    public Map<String, Integer> getEntityDurations() {
        return entityDurations;
    }
}
