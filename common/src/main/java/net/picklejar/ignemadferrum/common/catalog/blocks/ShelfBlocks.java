package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;
import dev.theroer.datacraft.common.spec.MineableTool;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class ShelfBlocks {
    public record Wood(String id, String planks, String log, String logTop, String rail, String slab) {
    }

    private static final List<String> VANILLA = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove",
            "cherry", "pale_oak");
    private static final List<String> OWN = List.of("aspen", "baobab", "cedar", "cypress", "fir", "larch", "mahogany", "mangrove",
            "maple", "pine", "redwood", "willow", "olive", "palm");

    private ShelfBlocks() {
    }

    public static List<Wood> woods() {
        List<Wood> woods = new ArrayList<>();
        for (String wood : VANILLA) {
            String block = "minecraft:block/" + wood;
            woods.add(new Wood(wood + "_shelf", block + "_planks", block + "_log", block + "_log_top",
                    "minecraft:block/stripped_" + wood + "_log", "minecraft:" + wood + "_slab"));
        }
        for (String wood : OWN) {
            String block = "iaf:block/" + wood;
            String id = VANILLA.contains(wood) ? "iaf_" + wood + "_shelf" : wood + "_shelf";
            woods.add(new Wood(id, block + "_planks", block + "_log_side", block + "_log_top", block + "_log_side",
                    "iaf:" + wood + "_planks_slab"));
        }
        return woods;
    }

    public static BlockDefinition[] definitions() {
        return woods().stream().map(wood -> (BlockDefinition) new BlockDefinition() {
            @Override
            public String id() {
                return wood.id();
            }

            @Override
            public BlockEntry toEntry() {
                CraftingRecipeSpec recipe = CraftingRecipeSpec.shaped(List.of("F#F", "SSS", "F#F"), Map.of(
                        'F', CraftingRecipeSpec.IngredientSpec.item("iaf:firewood"),
                        '#', CraftingRecipeSpec.IngredientSpec.item("minecraft:string"),
                        'S', CraftingRecipeSpec.IngredientSpec.item(wood.slab())),
                        CraftingRecipeSpec.ItemStackSpec.of("iaf:" + wood.id()));
                return BlockEntry.builder(wood.id()).factory("iaf:shelf").ownModel().baseBlock("minecraft:oak_planks")
                        .strength(1.5F, 3.0F).mineableWith(MineableTool.AXE).dropSelf().flammable(5, 20)
                        .creativeTab(CatalogTabs.WOOD_IAF).craftingRecipe(recipe).build();
            }
        }).toArray(BlockDefinition[]::new);
    }

    public static void generate(Path resources) throws IOException {
        Path assets = resources.resolve("assets/iaf");
        for (Wood wood : woods()) {
            String textures = String.format("\"particle\": \"%s\", \"top\": \"%s\", \"leg\": \"%s\", \"leg_end\": \"%s\", \"rail\": \"%s\"",
                    wood.planks(), wood.planks(), wood.log(), wood.logTop(), wood.rail());
            write(assets.resolve("models/block/" + wood.id() + ".json"),
                    "{ \"parent\": \"iaf:block/template_shelf\", \"textures\": { " + textures + " } }");
            write(assets.resolve("models/block/" + wood.id() + "_foot.json"),
                    "{ \"parent\": \"iaf:block/template_shelf_foot\", \"textures\": { " + textures + " } }");
            StringBuilder states = new StringBuilder("{ \"variants\": {\n");
            String[] facings = {"north", "east", "south", "west"};
            for (int i = 0; i < facings.length; i++) {
                for (String part : new String[] {"head", "foot"}) {
                    states.append(String.format("  \"facing=%s,part=%s\": { \"model\": \"iaf:block/%s%s\", \"y\": %d }%s%n",
                            facings[i], part, wood.id(), part.equals("head") ? "" : "_foot", i * 90,
                            i == facings.length - 1 && part.equals("foot") ? "" : ","));
                }
            }
            write(assets.resolve("blockstates/" + wood.id() + ".json"), states.append("} }").toString());
        }
    }

    private static void write(Path file, String json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
