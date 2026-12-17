package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.picklejar.ignemadferrum.smithing.Crushing;

final class CrushCraft extends Craft<Crushing.Crush> {
    CrushCraft(IGuiHelper gui) {
        super(gui, IafJei.CRUSHING, "iaf:stony_iron_ore_block", 68);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Crushing.Crush crush, IFocusGroup focuses) {
        in(builder, 8, 44, stacks(crush.block(), 1));
        for (int i = 0; i < crush.drops().size(); i++) {
            Crushing.Drop drop = crush.drops().get(i);
            out(builder, 92, 2 + i * 22, stack(drop.item(), drop.count()));
        }
    }

    @Override
    public void draw(Crushing.Crush crush, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        float hit = hammer(graphics, 54, 14);
        float shake = Mth.sin(hit * 20) * hit * 1.5F;
        item(graphics, stack(crush.block(), 1), 54 + shake, 42, 2.2F, 0);
        text(graphics, "×" + Mth.ceil(crush.strikes()), 8, 6);
        for (int i = 0; i < crush.drops().size(); i++) {
            if (crush.drops().get(i).chance() < 1) {
                text(graphics, percent(crush.drops().get(i).chance()), 113, 7 + i * 22);
            }
        }
    }
}
