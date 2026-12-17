package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.picklejar.ignemadferrum.smithing.MailWork;

final class BenchCraft extends Craft<MailWork.Job> {
    BenchCraft(IGuiHelper gui) {
        super(gui, IafJei.BENCH, "iaf:assembly_bench", 72);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, MailWork.Job job, IFocusGroup focuses) {
        builder.addInputSlot(68, 10).addItemStacks(stacks(job.piece()));
        for (int i = 0; i < job.needs().size(); i++) {
            in(builder, 6 + i % 2 * 18, 14 + i / 2 * 18, stacks(job.needs().get(i)));
        }
        out(builder, 124, 28, job.result());
    }

    @Override
    public void draw(MailWork.Job job, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        item(graphics, station, 76, 42, 2.8F, 0);
    }
}
