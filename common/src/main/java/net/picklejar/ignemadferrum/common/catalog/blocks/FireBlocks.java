package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.MineableTool;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class FireBlocks {
    private FireBlocks() {
    }

    public enum Entry implements BlockDefinition {
        BRUSHWOOD("brushwood", "iaf:hearth", 0.3F, MineableTool.AXE),
        ASH_LAYER("ash_layer", "iaf:ash_layer", 0.2F, MineableTool.SHOVEL);

        private final String id;
        private final String factory;
        private final float hardness;
        private final MineableTool tool;

        Entry(String id, String factory, float hardness, MineableTool tool) {
            this.id = id;
            this.factory = factory;
            this.hardness = hardness;
            this.tool = tool;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public BlockEntry toEntry() {
            return BlockEntry.builder(id).factory(factory).ownModel().baseBlock("minecraft:oak_planks").strength(hardness, hardness)
                    .mineableWith(tool).creativeTab(CatalogTabs.MATERIALS_IAF).build();
        }
    }
}
