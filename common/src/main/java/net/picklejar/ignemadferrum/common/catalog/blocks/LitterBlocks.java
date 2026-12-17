package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class LitterBlocks {
    private LitterBlocks() {
    }

    public enum Entry implements BlockDefinition {
        STONE_PEBBLE("stone_pebble", "minecraft:cobblestone"),
        DEEPSLATE_PEBBLE("deepslate_pebble", "minecraft:cobbled_deepslate"),
        GRANITE_PEBBLE("granite_pebble", "minecraft:granite"),
        DIORITE_PEBBLE("diorite_pebble", "minecraft:diorite"),
        ANDESITE_PEBBLE("andesite_pebble", "minecraft:andesite"),
        TUFF_PEBBLE("tuff_pebble", "minecraft:tuff"),
        CALCITE_PEBBLE("calcite_pebble", "minecraft:calcite"),
        SANDSTONE_PEBBLE("sandstone_pebble", "minecraft:sandstone"),
        RED_SANDSTONE_PEBBLE("red_sandstone_pebble", "minecraft:red_sandstone"),
        BASALT_PEBBLE("basalt_pebble", "minecraft:basalt"),
        BLACKSTONE_PEBBLE("blackstone_pebble", "minecraft:blackstone"),
        RED_SLATE_PEBBLE("red_slate_pebble", "iaf:red_slate"),
        ALABASTER_PEBBLE("alabaster_pebble", "iaf:alabaster_block"),
        GREY_GRANITE_PEBBLE("grey_granite_pebble", "iaf:grey_granite"),
        AUTUMN_SLATE_PEBBLE("autumn_slate_pebble", "iaf:autumn_slate"),
        LIMESTONE_PEBBLE("limestone_pebble", "iaf:limestone"),
        SALT_SANDSTONE_PEBBLE("salt_sandstone_pebble", "iaf:salt_sandstone"),
        LOOSE_FLINT("loose_flint", "minecraft:stone"),
        LOOSE_STICKS("loose_sticks", "minecraft:oak_planks");

        private final String id;
        private final String base;

        Entry(String id, String base) {
            this.id = id;
            this.base = base;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public BlockEntry toEntry() {
            return BlockEntry.builder(id).factory("iaf:ground_litter").ownModel().baseBlock(base)
                    .strength(0, 0).dropSelf().creativeTab(CatalogTabs.MATERIALS_IAF).build();
        }
    }
}
