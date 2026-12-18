package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class LitterBlocks {
    private LitterBlocks() {
    }

    public enum Entry implements BlockDefinition {
        PEBBLE("pebble", null),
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
            if (base == null) {
                return BlockEntry.builder(id).factory("iaf:ground_litter").onStones().template("iaf:pebble").itemTag("iaf:pebbles")
                        .strength(0, 0).creativeTab(CatalogTabs.MATERIALS_IAF).build();
            }
            return BlockEntry.builder(id).factory("iaf:ground_litter").ownModel().baseBlock(base)
                    .strength(0, 0).dropSelf().creativeTab(CatalogTabs.MATERIALS_IAF).build();
        }
    }
}
