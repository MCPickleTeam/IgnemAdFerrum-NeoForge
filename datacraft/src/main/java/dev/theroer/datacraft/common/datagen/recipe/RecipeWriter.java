package dev.theroer.datacraft.common.datagen.recipe;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.CompressionRecipeSpec;
import dev.theroer.datacraft.common.spec.CookingRecipeSpec;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;

import static dev.theroer.datacraft.common.datagen.util.JsonWriters.writeJson;

public final class RecipeWriter {
    private final Path dataDir;
    private final Function<String, String> namespaced;

    public RecipeWriter(Path dataDir, Function<String, String> namespaced) {
        this.dataDir = dataDir;
        this.namespaced = namespaced;
    }

    public void write(List<BlockEntry> blocks) throws IOException {
        for (BlockEntry block : blocks) {
            for (CompressionRecipeSpec compression : block.compressionRecipes()) {
                writeCompression(compression);
            }
            for (CookingRecipeSpec recipe : block.cookingRecipes()) {
                writeCooking(recipe);
            }
            writeCrafting(block);
        }
    }

    private void writeCompression(CompressionRecipeSpec recipe) throws IOException {
        String name = recipe.blockId();
        String ingredientItem = namespaced.apply(recipe.ingredientItem());
        Map<String, Object> shaped = Map.of(
                "type", "minecraft:crafting_shaped",
                "category", "building",
                "pattern", List.of("RRR", "RRR", "RRR"),
                "key", Map.of("R", ingredientItem),
                "result", Map.of("id", namespaced.apply(name), "count", 1));
        writeJson(dataDir.resolve("recipe").resolve(name + ".json"), shaped);

        Map<String, Object> shapeless = Map.of(
                "type", "minecraft:crafting_shapeless",
                "ingredients", List.of(namespaced.apply(name)),
                "result", resultRef(recipe.ingredientItem(), 9));
        writeJson(dataDir.resolve("recipe").resolve(name + "_uncompress.json"), shapeless);
    }

    private void writeCooking(CookingRecipeSpec recipe) throws IOException {
        Map<String, Object> smelting = Map.of(
                "type", "minecraft:smelting",
                "category", "misc",
                "ingredient", ingredientId(recipe.input()),
                "result", resultRef(recipe.result(), 1),
                "experience", recipe.experience(),
                "cookingtime", recipe.smeltTime());
        Map<String, Object> blasting = Map.of(
                "type", "minecraft:blasting",
                "category", "misc",
                "ingredient", ingredientId(recipe.input()),
                "result", resultRef(recipe.result(), 1),
                "experience", recipe.experience(),
                "cookingtime", recipe.blastTime());
        writeJson(dataDir.resolve("recipe").resolve(recipe.name() + "_smelting.json"), smelting);
        writeJson(dataDir.resolve("recipe").resolve(recipe.name() + "_from_blasting.json"), blasting);
    }

    private Map<String, Object> resultRef(String itemId, int count) {
        String id = itemId.contains(":") ? itemId : namespaced.apply(itemId);
        if (count <= 1) {
            return Map.of("id", id);
        }
        return Map.of("id", id, "count", count);
    }

    private String ingredientId(String itemId) {
        return itemId.contains(":") ? itemId : namespaced.apply(itemId);
    }

    private void writeCrafting(BlockEntry block) throws IOException {
        List<CraftingRecipeSpec> recipes = block.getCraftingRecipes();
        if (recipes.isEmpty()) {
            return;
        }
        for (int i = 0; i < recipes.size(); i++) {
            CraftingRecipeSpec recipe = recipes.get(i);
            String name = block.id() + (i == 0 ? "" : "_alt" + i);
            switch (recipe.format()) {
                case SHAPED -> writeShaped(name, recipe);
                case SHAPELESS -> writeShapeless(name, recipe);
            }
        }
    }

    private void writeShaped(String name, CraftingRecipeSpec recipe) throws IOException {
        CraftingRecipeSpec.ShapedData data = recipe.shaped().orElseThrow();
        Map<String, Object> payload = Map.of(
                "type", "minecraft:crafting_shaped",
                "category", "building",
                "pattern", data.pattern(),
                "key", convertKey(data.key()),
                "result", resultRef(recipe.result().item(), recipe.result().count()));
        writeJson(dataDir.resolve("recipe").resolve(name + ".json"), payload);
    }

    private void writeShapeless(String name, CraftingRecipeSpec recipe) throws IOException {
        CraftingRecipeSpec.ShapelessData data = recipe.shapeless().orElseThrow();
        List<Object> ingredients = data.ingredients().stream().map(this::ingredient).toList();
        Map<String, Object> payload = Map.of(
                "type", "minecraft:crafting_shapeless",
                "category", "building",
                "ingredients", ingredients,
                "result", resultRef(recipe.result().item(), recipe.result().count()));
        writeJson(dataDir.resolve("recipe").resolve(name + ".json"), payload);
    }

    private Map<String, Object> convertKey(Map<Character, CraftingRecipeSpec.IngredientSpec> key) {
        return key.entrySet().stream()
                .collect(Collectors.toMap(
                        e -> String.valueOf(e.getKey()),
                        e -> ingredient(e.getValue()),
                        (a, b) -> a,
                        LinkedHashMap::new));
    }

    private Object ingredient(CraftingRecipeSpec.IngredientSpec spec) {
        if (spec.item().isPresent()) {
            // NeoForge 26.x: vanilla item ingredients are plain strings
            return ingredientId(spec.item().get());
        }
        // NeoForge 26.x: vanilla tag ingredients are strings prefixed with '#'
        return "#" + namespacedTag(spec.tag().orElseThrow());
    }

    private String namespacedTag(String tag) {
        if (tag.contains(":")) {
            return tag;
        }
        return namespaced.apply(tag);
    }
}
