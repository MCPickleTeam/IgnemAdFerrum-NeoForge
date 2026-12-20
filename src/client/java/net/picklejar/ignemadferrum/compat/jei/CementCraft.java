package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.picklejar.ignemadferrum.smithing.Crucibles;

final class CementCraft extends Craft<Crucibles.Cement> {
    CementCraft(IGuiHelper gui) {
        super(gui, IafJei.CEMENTATION, "iaf:cementation_crucible", 72);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Crucibles.Cement cement, IFocusGroup focuses) {
        in(builder, 10, 8, stacks(cement.input(), 1));
        in(builder, 10, 32, stacks("iaf:charcoal_dust", cement.dust()));
        out(builder, 122, 20, stack(cement.result(), cement.made()));
    }

    @Override
    public void draw(Crucibles.Cement cement, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        fire(graphics, 52, 94, 58);
        item(graphics, station, 73, 30, 2.6F, 0);
        centered(graphics, Math.round(Crucibles.CEMENT_HEAT) + " °C   " + time(cement.ticks()), 73, 62);
    }
}
