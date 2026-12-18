package net.picklejar.ignemadferrum.fire;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

public final class Doneness {
    public static final int RAW = 0;
    public static final int COOKED = 1;
    public static final int BURNT = 2;

    private Doneness() {
    }

    public static int of(ItemStack stack) {
        return stack.getOrDefault(Hearths.DONENESS.get(), RAW);
    }

    public static boolean cookedResult(ServerLevel level, ItemStack stack) {
        SingleRecipeInput empty = new SingleRecipeInput(ItemStack.EMPTY);
        return level.recipeAccess().recipeMap().byType(RecipeType.CAMPFIRE_COOKING).stream()
                .anyMatch(holder -> ItemStack.isSameItem(holder.value().assemble(empty), stack));
    }

    public static ItemStack cook(ItemStack stack) {
        ItemStack out = stack.copy();
        FoodProperties food = out.get(DataComponents.FOOD);
        if (food != null) {
            float bonus = (float) (1 + ModConfigs.getGameplay().getHearthCookedBonus());
            out.set(DataComponents.FOOD, new FoodProperties(food.nutrition(), food.saturation() * bonus, food.canAlwaysEat()));
        }
        out.set(Hearths.DONENESS.get(), COOKED);
        return out;
    }

    public static int tint(int doneness) {
        var config = ModConfigs.getGameplay();
        String hex = doneness >= BURNT ? config.getHearthBurntTint() : config.getHearthCookedTint();
        try {
            return 0xFF000000 | Integer.parseInt(hex.replace("#", ""), 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static ItemStack burn(ItemStack stack) {
        ItemStack out = stack.copy();
        FoodProperties food = out.get(DataComponents.FOOD);
        if (food != null) {
            double left = ModConfigs.getGameplay().getHearthBurntLeft();
            out.set(DataComponents.FOOD, new FoodProperties((int) Math.round(food.nutrition() * left),
                    (float) (food.saturation() * left), food.canAlwaysEat()));
        }
        out.set(Hearths.DONENESS.get(), BURNT);
        return out;
    }
}
