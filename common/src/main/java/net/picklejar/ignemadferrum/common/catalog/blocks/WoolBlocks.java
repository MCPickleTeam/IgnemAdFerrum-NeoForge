package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

public final class WoolBlocks {
    static final List<String> COLORS = List.of("white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow",
            "lime", "green", "cyan", "light_blue", "blue", "purple", "magenta", "pink");
    private static final String[] FACINGS = {"east", "south", "west", "north"};

    private WoolBlocks() {
    }

    private static BlockDefinition definition(String color, String shape, int count, List<String> pattern) {
        String wool = "minecraft:" + color + "_wool";
        String id = color + "_wool_" + shape;
        String tag = shape.equals("slab") ? "minecraft:slabs" : "minecraft:stairs";
        BlockEntry entry = BlockEntry.builder(id).factory("iaf:" + shape).ownModel().baseBlock(wool).strength(0.8F, 0.8F)
                .flammable(30, 60).blockTag(tag).blockTag("minecraft:wool").itemTag(tag).creativeTab(CatalogTabs.STONE_IAF)
                .craftingRecipe(CraftingRecipeSpec.shaped(pattern, Map.of('W', CraftingRecipeSpec.IngredientSpec.item(wool)),
                        new CraftingRecipeSpec.ItemStackSpec("iaf:" + id, count))).build();
        return new BlockDefinition() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public BlockEntry toEntry() {
                return entry;
            }
        };
    }

    public static BlockDefinition[] definitions() {
        List<BlockDefinition> blocks = new ArrayList<>();
        for (String color : COLORS) {
            blocks.add(definition(color, "slab", 6, List.of("WWW")));
            blocks.add(definition(color, "stairs", 4, List.of("W  ", "WW ", "WWW")));
        }
        return blocks.toArray(BlockDefinition[]::new);
    }

    public static void generate(Path resources) throws IOException {
        for (String color : COLORS) {
            slab(resources, color + "_wool_slab", "minecraft:block/" + color + "_wool");
            stairs(resources, color);
        }
    }

    private static void model(Path resources, String id, String parent, String texture) throws IOException {
        String wool = "\"" + texture + "\"";
        write(resources.resolve("assets/iaf/models/block/" + id + ".json"), "{ \"parent\": \"minecraft:block/" + parent
                + "\", \"textures\": { \"bottom\": " + wool + ", \"top\": " + wool + ", \"side\": " + wool + " } }");
    }

    static void slab(Path resources, String id, String texture) throws IOException {
        model(resources, id, "slab", texture);
        model(resources, id + "_top", "slab_top", texture);
        slabStates(resources, id, texture);
        slabLoot(resources, id, id);
    }

    static void slabStates(Path resources, String id, String full) throws IOException {
        write(resources.resolve("assets/iaf/blockstates/" + id + ".json"), "{ \"variants\": {\n  \"type=bottom\": { \"model\": \"iaf:block/"
                + id + "\" },\n  \"type=top\": { \"model\": \"iaf:block/" + id + "_top\" },\n  \"type=double\": { \"model\": \"" + full
                + "\" }\n} }");
    }

    static void slabLoot(Path resources, String id, String drop) throws IOException {
        loot(resources, id, drop, "{ \"function\": \"minecraft:set_count\", \"count\": 2, \"conditions\": [{ \"condition\": "
                + "\"minecraft:block_state_property\", \"block\": \"iaf:" + id + "\", \"properties\": { \"type\": \"double\" } }] }, ");
    }

    private static void stairs(Path resources, String color) throws IOException {
        String id = color + "_wool_stairs";
        model(resources, id, "stairs", "minecraft:block/" + color + "_wool");
        model(resources, id + "_inner", "inner_stairs", "minecraft:block/" + color + "_wool");
        model(resources, id + "_outer", "outer_stairs", "minecraft:block/" + color + "_wool");
        List<String> states = new ArrayList<>();
        for (int i = 0; i < FACINGS.length; i++) {
            for (String half : List.of("bottom", "top")) {
                for (String shape : List.of("straight", "inner_left", "inner_right", "outer_left", "outer_right")) {
                    boolean top = half.equals("top");
                    int turn = i * 90 + (shape.endsWith("left") && !top ? 270 : shape.endsWith("right") && top ? 90 : 0);
                    String part = shape.equals("straight") ? "" : "_" + shape.substring(0, 5);
                    states.add(String.format("  \"facing=%s,half=%s,shape=%s\": { \"model\": \"iaf:block/%s%s\"%s, \"y\": %d, \"uvlock\": true }",
                            FACINGS[i], half, shape, id, part, top ? ", \"x\": 180" : "", turn % 360));
                }
            }
        }
        write(resources.resolve("assets/iaf/blockstates/" + id + ".json"), "{ \"variants\": {\n" + String.join(",\n", states) + "\n} }");
        loot(resources, id, id, "");
    }

    private static void loot(Path resources, String id, String drop, String functions) throws IOException {
        write(resources.resolve("data/iaf/loot_table/blocks/" + id + ".json"), "{ \"type\": \"minecraft:block\", \"pools\": [{ \"rolls\": 1, "
                + "\"entries\": [{ \"type\": \"minecraft:item\", \"name\": \"iaf:" + drop + "\", \"functions\": [" + functions
                + "{ \"function\": \"minecraft:explosion_decay\" }] }] }] }");
    }

    private static void write(Path file, String json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, json + "\n", StandardCharsets.UTF_8);
    }
}
