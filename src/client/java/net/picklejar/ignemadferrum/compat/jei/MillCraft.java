package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.picklejar.ignemadferrum.smithing.Milling;

final class MillCraft extends Craft<Milling.Grind> {
    MillCraft(IGuiHelper gui) {
        super(gui, IafJei.MILLING, "iaf:millstone", 60);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Milling.Grind grind, IFocusGroup focuses) {
        in(builder, 8, 20, stacks(grind.input(), 1));
        for (int i = 0; i < grind.results().size(); i++) {
            Milling.Result result = grind.results().get(i);
            out(builder, 98, 10 + i * 22, stack(result.item(), result.count()));
        }
    }

    @Override
    public void draw(Milling.Grind grind, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        item(graphics, station, 60, 30, 2.4F, 0);
        // dust thrown off around the turning stone
        var dust = stack(grind.results().getFirst().item(), 1);
        for (int i = 0; i < 4; i++) {
            float angle = (cycle(2400) + i / 4.0F) * Mth.TWO_PI;
            if (Mth.sin(angle) > -0.2F) {
                item(graphics, dust, 60 + Mth.cos(angle) * 23, 34 + Mth.sin(angle) * 11, 0.45F, angle * Mth.RAD_TO_DEG);
            }
        }
        for (int i = 0; i < grind.results().size(); i++) {
            if (grind.results().get(i).chance() < 1) {
                text(graphics, percent(grind.results().get(i).chance()), 119, 15 + i * 22);
            }
        }
    }
}
