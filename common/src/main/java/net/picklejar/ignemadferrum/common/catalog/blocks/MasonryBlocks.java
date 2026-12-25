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
import java.util.stream.Stream;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class MasonryBlocks {
    private static final List<String> VANILLA = List.of("bricks", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "mud_bricks",
            "deepslate_bricks", "cracked_deepslate_bricks", "tuff_bricks", "nether_bricks", "cracked_nether_bricks", "red_nether_bricks",
            "end_stone_bricks", "quartz_bricks", "prismarine_bricks", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks",
            "resin_bricks");

    private record Masonry(String brick) implements BlockDefinition {
        private String name() {
            return brick.substring(brick.indexOf(':') + 1);
        }

        @Override
        public String id() {
            return name() + "_masonry";
        }

        @Override
        public BlockEntry toEntry() {
            return BlockEntry.builder(id()).factory("iaf:masonry").ownModel().baseBlock(brick.startsWith("iaf:") ? "minecraft:stone_bricks" : brick)
                    .strength(2.0F, 6.0F).mineableWith(MineableTool.PICKAXE).dropSelf().creativeTab(CatalogTabs.STONE_IAF)
                    .craftingRecipe(CraftingRecipeSpec.shapeless(List.of(CraftingRecipeSpec.IngredientSpec.item(brick)),
                            CraftingRecipeSpec.ItemStackSpec.of("iaf:" + id()))).build();
        }
    }

    private MasonryBlocks() {
    }

    private static List<Masonry> all() {
        return Stream.concat(VANILLA.stream().map(id -> "minecraft:" + id),
                Stream.of(BuildingBlocks.Entry.values()).map(BuildingBlocks.Entry::id).filter(id -> id.contains("_bricks")).map(id -> "iaf:" + id))
                .map(Masonry::new).toList();
    }

    public static BlockDefinition[] definitions() {
        return all().toArray(BlockDefinition[]::new);
    }

    public static void generate(Path resources) throws IOException {
        for (Masonry masonry : all()) {
            String field = masonry.brick().replace(":", ":block/");
            write(resources.resolve("assets/iaf/blockstates/" + masonry.id() + ".json"),
                    "{ \"variants\": { \"\": { \"type\": \"iaf:masonry\", \"field\": \"" + field + "\", \"texture\": \"iaf:block/" + masonry.id() + "\" } } }");
            write(resources.resolve("assets/iaf/models/block/" + masonry.id() + ".json"),
                    "{ \"parent\": \"minecraft:block/cube_bottom_top\", \"textures\": { \"top\": \"" + field + "\", \"bottom\": \"" + field
                            + "\", \"side\": \"iaf:block/" + masonry.id() + "_belt\" } }");
        }
    }

    private static void write(Path file, String json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
