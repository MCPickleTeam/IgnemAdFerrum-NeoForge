package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class LitterBlocks {
    private LitterBlocks() {
    }

    public enum Entry implements BlockDefinition {
        PEBBLE("pebble", null, true),
        LOOSE_FLINT("loose_flint", "minecraft:stone", true),
        LOOSE_STICKS("loose_sticks", "minecraft:oak_planks", false);

        private final String id;
        private final String base;
        private final boolean shown;

        Entry(String id, String base, boolean shown) {
            this.id = id;
            this.base = base;
            this.shown = shown;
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
            BlockEntry.Builder builder = BlockEntry.builder(id).factory("iaf:ground_litter").ownModel().baseBlock(base).strength(0, 0).dropSelf();
            return (shown ? builder.creativeTab(CatalogTabs.MATERIALS_IAF) : builder).build();
        }
    }
}
