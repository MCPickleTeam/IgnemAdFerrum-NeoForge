package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigSection;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@ConfigFile("ignemadferrum/ores.yml")
public final class OreConfig {
    @ConfigSection("tin_ore")
    private final OreSettings tinOre = OreSettings.defaults(true, 20, 9, -32, 64);

    @ConfigSection("poor_tin_ore")
    private final OreSettings poorTinOre = OreSettings.defaults(true, 12, 8, -16, 32);

    @ConfigSection("silver_ore")
    private final OreSettings silverOre = OreSettings.defaults(true, 12, 7, -48, 16);

    @ConfigSection("poor_silver_ore")
    private final OreSettings poorSilverOre = OreSettings.defaults(true, 10, 6, -32, 32);

    @ConfigSection("poor_iron_ore")
    private final OreSettings poorIronOre = OreSettings.defaults(true, 15, 9, -16, 64);

    @ConfigSection("poor_copper_ore")
    private final OreSettings poorCopperOre = OreSettings.defaults(true, 12, 11, -16, 128);

    @ConfigSection("poor_gold_ore")
    private final OreSettings poorGoldOre = OreSettings.defaults(true, 8, 7, -48, 32);

    @Getter
    @NoArgsConstructor
    public static final class OreSettings {
        @ConfigValue("enabled")
        @Comment("Enable generation for this ore")
        private boolean enabled;

        @ConfigValue("veinsPerChunk")
        @Comment("Veins per chunk")
        private int veinsPerChunk;

        @ConfigValue("veinSize")
        @Comment("Vein size")
        private int veinSize;

        @ConfigValue("minY")
        @Comment("Minimum Y level")
        private int minY;

        @ConfigValue("maxY")
        @Comment("Maximum Y level")
        private int maxY;

        private OreSettings(boolean enabled, int veinsPerChunk, int veinSize, int minY, int maxY) {
            this.enabled = enabled;
            this.veinsPerChunk = veinsPerChunk;
            this.veinSize = veinSize;
            this.minY = minY;
            this.maxY = maxY;
        }

        static OreSettings defaults(boolean enabled, int veinsPerChunk, int veinSize, int minY, int maxY) {
            return new OreSettings(enabled, veinsPerChunk, veinSize, minY, maxY);
        }
    }

    public OreSettings getOreSettings(String id) {
        return switch (id) {
            case "tin_ore" -> getTinOre();
            case "poor_tin_ore" -> getPoorTinOre();
            case "silver_ore" -> getSilverOre();
            case "poor_silver_ore" -> getPoorSilverOre();
            case "poor_iron_ore" -> getPoorIronOre();
            case "poor_copper_ore" -> getPoorCopperOre();
            case "poor_gold_ore" -> getPoorGoldOre();
            default -> null;
        };
    }
}
