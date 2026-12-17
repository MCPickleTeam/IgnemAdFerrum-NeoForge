package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.picklejar.ignemadferrum.smithing.FiberRackBlockEntity;

final class DryCraft extends Craft<DryCraft.Dry> {
    record Dry(String input, String result) {
    }

    DryCraft(IGuiHelper gui) {
        super(gui, IafJei.DRYING, "iaf:fiber_rack", 60);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Dry dry, IFocusGroup focuses) {
        in(builder, 8, 22, stacks(dry.input(), 1));
        out(builder, 122, 22, stack(dry.result(), 1));
    }

    @Override
    public void draw(Dry dry, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        graphics.fill(38, 10, 110, 14, 0xFF6B4A2C);
        graphics.fill(38, 10, 110, 11, 0xFF8C6640);
        int dried = (int) (cycle(6000) * 4);
        for (int i = 0; i < FiberRackBlockEntity.PEGS; i++) {
            int x = 50 + i * 24;
            graphics.fill(x - 1, 12, x + 1, 18, 0xFF4A3018);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, 16);
            graphics.pose().rotate(Mth.sin(cycle(3000) * Mth.TWO_PI + i) * 5 * Mth.DEG_TO_RAD);
            graphics.pose().scale(1.4F);
            graphics.item(stack(i < dried ? dry.result() : dry.input(), 1), -8, 0);
            graphics.pose().popMatrix();
        }
        centered(graphics, time(FiberRackBlockEntity.DRY_TICKS), 74, 48);
    }
}
