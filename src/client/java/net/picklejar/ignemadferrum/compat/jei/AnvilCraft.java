package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.picklejar.ignemadferrum.smithing.AnvilWork;
import net.picklejar.ignemadferrum.smithing.Metals;

final class AnvilCraft extends Craft<AnvilWork.Work> {
    private static final int BAR_LEFT = 8;
    private static final int BAR_RIGHT = WIDTH - 8;
    private static final int BAR_TOP = 68;

    AnvilCraft(IGuiHelper gui) {
        super(gui, IafJei.ANVIL, "iaf:smithing_anvil", 86);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, AnvilWork.Work work, IFocusGroup focuses) {
        builder.addInputSlot(62, 14).addItemStacks(stacks(work.input(), work.inputCount()));
        if (work.with() != null) {
            in(builder, 8, 30, stacks(work.with(), work.withCount()));
        }
        out(builder, 124, 30, stack(work.result(), work.count()));
    }

    @Override
    public void draw(AnvilWork.Work work, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        item(graphics, station, 70, 42, 2.75F, 0);
        float hit = hammer(graphics, 70, 14);
        ring(graphics, 70, 24, hit);
        text(graphics, "×" + Mth.ceil(work.strikes()), 92, 6);
        if (work.with() != null) {
            text(graphics, "+", 30, 34);
        }
        if (work.countMax() > work.count()) {
            centered(graphics, work.count() + "–" + work.countMax(), 132, 49);
        }
        if (work.skill() > 0) {
            text(graphics, "★" + work.skill(), 8, 6);
        }
        Metals.Metal metal = Metals.of(stacks(work.input(), 1).getFirst());
        if (work.cold() || metal == null) {
            return;
        }
        // the working heat on a scale from cold to burning
        graphics.fill(BAR_LEFT - 1, BAR_TOP - 1, BAR_RIGHT + 1, BAR_TOP + 5, 0xFF2A2420);
        int width = BAR_RIGHT - BAR_LEFT;
        float top = metal.burns() * 1.1F;
        for (int x = 0; x < width; x++) {
            float heat = x / (float) width * top;
            boolean works = heat >= metal.workMin() && heat <= metal.workMax();
            graphics.fill(BAR_LEFT + x, BAR_TOP, BAR_LEFT + x + 1, BAR_TOP + 4,
                    heat > metal.burns() ? 0xFFFFF2D0 : works ? glow(heat / top) : 0xFF5A4A44);
        }
        centered(graphics, Math.round(metal.workMin()) + "–" + Math.round(metal.workMax()) + " °C", WIDTH / 2, BAR_TOP + 8);
    }

    private static int glow(float share) {
        return 0xFF000000 | Mth.lerpInt(share, 150, 255) << 16 | Mth.lerpInt(share * share, 20, 190) << 8 | Mth.lerpInt(share * share * share, 10, 70);
    }

    private static void ring(GuiGraphicsExtractor graphics, int x, int y, float hit) {
        int colour = Mth.lerpInt(hit, 130, 255) << 24 | 0xFFD860;
        graphics.fill(x - 2, y - 3, x + 2, y - 2, colour);
        graphics.fill(x - 2, y + 2, x + 2, y + 3, colour);
        graphics.fill(x - 3, y - 2, x - 2, y + 2, colour);
        graphics.fill(x + 2, y - 2, x + 3, y + 2, colour);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, AnvilWork.Work work, IRecipeSlotsView slots, double mouseX, double mouseY) {
        if (work.skill() > 0 && mouseX >= 8 && mouseX < 28 && mouseY >= 4 && mouseY < 16) {
            tooltip.add(Component.translatable("smithing.iaf.need_skill", work.skill()));
        }
    }
}
