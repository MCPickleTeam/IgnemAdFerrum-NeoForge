package dev.theroer.datacraft.common.spec;

/**
 * Represents a pair of smelting/blasting recipes for a raw material.
 */
public record CookingRecipeSpec(String name, String input, String result, float experience, int smeltTime,
        int blastTime) {
}
