package dev.theroer.datacraft.common.catalog.items;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import dev.theroer.datacraft.common.spec.CompressionRecipeSpec;
import dev.theroer.datacraft.common.spec.CookingRecipeSpec;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec.IngredientSpec;
import dev.theroer.datacraft.common.spec.CraftingRecipeSpec.ItemStackSpec;

/**
 * Common recipe shapes/presets to avoid boilerplate.
 */
public final class RecipePresets {
    private RecipePresets() {
    }

    /**
     * Shapeless nugget -> ingot (9 nuggets) and ingot -> nugget (1 -> 9).
     */
    public static List<CraftingRecipeSpec> nuggetIngot(String nuggetId, String ingotId) {
        CraftingRecipeSpec toIngot = CraftingRecipeSpec.shapeless(
                IntStream.range(0, 9)
                        .mapToObj(i -> IngredientSpec.item(nuggetId))
                        .toList(),
                ItemStackSpec.of(ingotId));

        CraftingRecipeSpec toNuggets = CraftingRecipeSpec.shaped(
                List.of("i"),
                Map.of('i', IngredientSpec.item(ingotId)),
                new ItemStackSpec(nuggetId, 9));
        return List.of(toIngot, toNuggets);
    }

    /**
     * Compression/decompression between ingot and block.
     */
    public static CompressionRecipeSpec ingotBlock(String blockId, String ingotId) {
        return new CompressionRecipeSpec(blockId, ingotId);
    }

    /**
     * Simple smelting+blasting pair (same exp/times) for a single input -> result.
     */
    public static List<CookingRecipeSpec> smeltAndBlast(String recipeName, String inputId, String resultId,
            float xp, int cookTime, int blastTime) {
        return List.of(new CookingRecipeSpec(recipeName, inputId, resultId, xp, cookTime, blastTime));
    }
}
