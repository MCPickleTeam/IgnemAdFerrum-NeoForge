package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.picklejar.ignemadferrum.smithing.BloomeryBlockEntity;

final class BloomeryCraft extends Craft<BloomeryBlockEntity.Yield> {
    private static final int LEFT = 52;
    private static final int RIGHT = 88;
    private static final int TOP = 6;
    private static final int BOTTOM = 70;
    private static final int LAYER = 11;

    BloomeryCraft(IGuiHelper gui) {
        super(gui, IafJei.BLOOMERY, "iaf:bloomery", 84);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BloomeryBlockEntity.Yield yield, IFocusGroup focuses) {
        in(builder, 14, 14, stacks(yield.input(), 1));
        in(builder, 14, 40, stacks("minecraft:charcoal", 1));
        out(builder, 124, 14, stack(yield.bloom(), yield.blooms()));
        out(builder, 124, 48, stack(yield.slag(), 1));
    }

    @Override
    public void draw(BloomeryBlockEntity.Yield yield, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        // the shaft cut open: clay walls, charcoal and ore in layers sinking to the fire
        graphics.fill(LEFT - 7, TOP + 4, RIGHT + 7, BOTTOM, 0xFF6B4632);
        graphics.fill(LEFT - 5, TOP, RIGHT + 5, BOTTOM - 1, 0xFFA5765A);
        for (int y = TOP + 7; y < BOTTOM; y += 8) {
            graphics.fill(LEFT - 5, y, RIGHT + 5, y + 1, 0xFF8C5F46);
        }
        graphics.fill(LEFT, TOP, RIGHT, BOTTOM - 3, 0xFF2A1A14);
        ItemStack ore = stack(yield.input(), 1);
        ItemStack coal = new ItemStack(Items.CHARCOAL);
        graphics.enableScissor(LEFT, TOP, RIGHT, BOTTOM - 3);
        float moved = cycle(6000) * LAYER * 2;
        for (int row = -2; row < 6; row++) {
            for (int column = 0; column < 3; column++) {
                item(graphics, row % 2 == 0 ? coal : ore, LEFT + 6 + column * 12, TOP + 8 + row * LAYER + moved, 0.75F, row * 40 + column * 70);
            }
        }
        graphics.fillGradient(LEFT, BOTTOM - 34, RIGHT, BOTTOM - 3, 0x00E05010, 0xE0FFA030);
        graphics.disableScissor();
        fire(graphics, LEFT + 2, RIGHT - 2, BOTTOM - 3);
        graphics.fill(LEFT - 7, BOTTOM - 3, RIGHT + 7, BOTTOM, 0xFF7A7A7A);
        hammer(graphics, RIGHT + 8, 60);
        centered(graphics, time(BloomeryBlockEntity.ticks(1)), (LEFT + RIGHT) / 2, BOTTOM + 4);
        if (yield.extra() > 0) {
            centered(graphics, "+" + percent(yield.extra()), 132, 34);
        }
    }
}
