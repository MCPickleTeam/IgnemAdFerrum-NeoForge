package dev.theroer.datacraft.common.spec;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Abstraction for shaped/shapeless recipes (crafting table or any custom grid),
 * making it easy to express them in the DSL and serialize to JSON.
 */
public record CraftingRecipeSpec(
        RecipeFormat format,
        Optional<ShapedData> shaped,
        Optional<ShapelessData> shapeless,
        ItemStackSpec result) {

    public static CraftingRecipeSpec shaped(List<String> pattern, Map<Character, IngredientSpec> key,
            ItemStackSpec result) {
        return new CraftingRecipeSpec(RecipeFormat.SHAPED, Optional.of(new ShapedData(pattern, key)), Optional.empty(),
                result);
    }

    public static CraftingRecipeSpec shapeless(List<IngredientSpec> ingredients, ItemStackSpec result) {
        return new CraftingRecipeSpec(RecipeFormat.SHAPELESS, Optional.empty(), Optional.of(new ShapelessData(ingredients)),
                result);
    }

    public enum RecipeFormat {
        SHAPED,
        SHAPELESS
    }

    public record IngredientSpec(Optional<String> item, Optional<String> tag) {
        public static IngredientSpec item(String itemId) {
            return new IngredientSpec(Optional.of(itemId), Optional.empty());
        }

        public static IngredientSpec tag(String tagId) {
            return new IngredientSpec(Optional.empty(), Optional.of(tagId));
        }
    }

    public record ItemStackSpec(String item, int count) {
        public ItemStackSpec {
            count = Math.max(1, count);
        }

        public static ItemStackSpec of(String item) {
            return new ItemStackSpec(item, 1);
        }
    }

    public record ShapedData(List<String> pattern, Map<Character, IngredientSpec> key) {
    }

    public record ShapelessData(List<IngredientSpec> ingredients) {
    }
}
