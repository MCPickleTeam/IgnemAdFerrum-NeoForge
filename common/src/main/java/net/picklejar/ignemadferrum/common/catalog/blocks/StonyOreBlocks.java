package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

/**
 * Blocks of stony ore: the large size of ore as it is mined, broken by hammer blows into stony ore (smithing/crush).
 * Textures by tools/texgen/ores.ps1.
 */
public final class StonyOreBlocks {
    private StonyOreBlocks() {
    }

    public enum Entry implements BlockDefinition {
        STONY_IRON_ORE_BLOCK("stony_iron_ore_block"),
        STONY_COPPER_ORE_BLOCK("stony_copper_ore_block"),
        STONY_GOLD_ORE_BLOCK("stony_gold_ore_block"),
        STONY_SILVER_ORE_BLOCK("stony_silver_ore_block"),
        STONY_TIN_ORE_BLOCK("stony_tin_ore_block");

        private final String id;

        Entry(String id) {
            this.id = id;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public BlockEntry toEntry() {
            return BlockEntry.builder(id).baseBlock("minecraft:cobblestone").strength(3.0F, 3.0F).needsTool(ToolTier.STONE)
                    .dropSelf().creativeTab(CatalogTabs.METALS_IAF).build();
        }
    }
}
