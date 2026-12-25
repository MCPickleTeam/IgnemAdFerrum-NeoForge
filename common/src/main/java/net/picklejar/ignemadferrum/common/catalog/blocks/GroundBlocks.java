package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;
import dev.theroer.datacraft.common.spec.MineableTool;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class GroundBlocks {
    public enum Entry implements BlockDefinition {
        DIRT_SLAB("dirt_slab", "iaf:dirt_slab", "minecraft:dirt", true),
        DIRT_PATH_SLAB("dirt_path_slab", "iaf:dirt_path_slab", "minecraft:dirt_path", false),
        GRAVEL_SLAB("gravel_slab", "iaf:slab", "minecraft:gravel", true);

        private final BlockEntry entry;

        Entry(String id, String factory, String base, boolean crafted) {
            BlockEntry.Builder builder = BlockEntry.builder(id).factory(factory).ownModel().baseBlock(base).strength(0.5F, 0.5F)
                    .mineableWith(MineableTool.SHOVEL).blockTag("minecraft:slabs").itemTag("minecraft:slabs")
                    .creativeTab(CatalogTabs.NATURE_IAF);
            if (crafted) {
                builder.craftingRecipe(CraftingRecipeSpec.shaped(List.of("GGG"), Map.of('G', CraftingRecipeSpec.IngredientSpec.item(base)),
                        new CraftingRecipeSpec.ItemStackSpec("iaf:" + id, 6)));
            }
            entry = builder.build();
        }

        @Override
        public String id() {
            return entry.id();
        }

        @Override
        public BlockEntry toEntry() {
            return entry;
        }
    }

    private GroundBlocks() {
    }

    public static void generate(Path resources) throws IOException {
        WoolBlocks.slab(resources, "dirt_slab", "minecraft:block/dirt");
        WoolBlocks.slab(resources, "gravel_slab", "minecraft:block/gravel");
        WoolBlocks.slabStates(resources, "dirt_path_slab", "minecraft:block/dirt_path");
        WoolBlocks.slabLoot(resources, "dirt_path_slab", "dirt_slab");
    }
}
