package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;
import dev.theroer.datacraft.common.spec.MineableTool;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class ColumnBlocks {
    private static final int MADE = 2;

    public enum Entry implements BlockDefinition {
        ALABASTER_COLUMN("alabaster_column", "alabaster_polished"),
        RED_SLATE_COLUMN("red_slate_column", "red_slate_polished"),
        GREY_GRANITE_COLUMN("grey_granite_column", "grey_granite_polished"),
        AUTUMN_SLATE_COLUMN("autumn_slate_column", "autumn_slate_polished"),
        LIMESTONE_COLUMN("limestone_column", "limestone_polished");

        private final BlockEntry entry;

        Entry(String id, String stone) {
            entry = BlockEntry.builder(id).factory("iaf:column").ownModel().baseBlock("minecraft:stone").strength(2.0F, 6.0F)
                    .mineableWith(MineableTool.PICKAXE).dropSelf().creativeTab(CatalogTabs.STONE_IAF)
                    .craftingRecipe(CraftingRecipeSpec.shaped(List.of("S", "S"), Map.of('S', CraftingRecipeSpec.IngredientSpec.item("iaf:" + stone)),
                            new CraftingRecipeSpec.ItemStackSpec("iaf:" + id, MADE))).build();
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

    private ColumnBlocks() {
    }

    public static void generate(Path resources) throws IOException {
        for (Entry entry : Entry.values()) {
            String texture = "iaf:block/" + entry.id();
            write(resources.resolve("assets/iaf/blockstates/" + entry.id() + ".json"),
                    "{ \"variants\": { \"\": { \"type\": \"iaf:framed\", \"texture\": \"" + texture + "\", \"single\": true } } }");
            write(resources.resolve("assets/iaf/models/block/" + entry.id() + ".json"),
                    "{ \"parent\": \"minecraft:block/cube_all\", \"textures\": { \"all\": \"" + texture + "_frame\" } }");
        }
    }

    private static void write(Path file, String json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
