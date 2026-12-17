package net.picklejar.ignemadferrum.compat.jei;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.picklejar.ignemadferrum.common.catalog.items.MetalCatalog;
import net.picklejar.ignemadferrum.smithing.Crucibles;

final class CrucibleCraft extends Craft<CrucibleCraft.Pour> {
    private static final int INGOT = 3;
    private static final Map<String, Integer> COLOURS = Map.of("copper", 0xC8703C, "gold", 0xE8B830, "silver", 0xC8D2DA,
            "tin", 0xA9B0A4, "iron", 0xD8D8D8, "steel", 0x8A929C);

    // share: the least and the most of the metal in the alloy, null for a plain melt
    record Part(String item, int count, float[] share) {
    }

    record Pour(List<Part> parts, String result, float melts) {
        static Pour of(Crucibles.Melt melt) {
            return new Pour(List.of(new Part(melt.input(), Math.ceilDiv(INGOT, melt.units()), null)), melt.result(), melt.melts());
        }

        static Pour of(Crucibles.Alloy alloy) {
            return new Pour(alloy.parts().entrySet().stream().map(part -> new Part(part.getKey(), 1, part.getValue()))
                    .sorted(Comparator.comparing((Part part) -> -part.share()[1])).toList(), alloy.result(), alloy.melts());
        }
    }

    CrucibleCraft(IGuiHelper gui) {
        super(gui, IafJei.CRUCIBLE, "iaf:ceramic_crucible", 94);
    }

    private static int middle(Pour pour, int index) {
        return 49 - (pour.parts().size() - 1) * 22 + index * 44;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Pour pour, IFocusGroup focuses) {
        for (int i = 0; i < pour.parts().size(); i++) {
            Part part = pour.parts().get(i);
            in(builder, middle(pour, i) - 8, 2, stacks(part.item(), part.count()));
        }
        out(builder, 124, 46, stack(pour.result(), 1));
    }

    @Override
    public void draw(Pour pour, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        float fall = cycle(1600);
        for (int i = 0; i < pour.parts().size(); i++) {
            Part part = pour.parts().get(i);
            int x = middle(pour, i);
            if (part.share() != null) {
                centered(graphics, Math.round(part.share()[0] * 100) + "–" + percent(part.share()[1]), x, 21);
            } else if (fall < 0.7F) {
                item(graphics, stack(part.item(), 1), x, 24 + fall / 0.7F * 24, 0.6F, fall * 200);
            }
        }
        fire(graphics, 35, 63, 74);
        item(graphics, station, 49, 52, 2, 0);
        item(graphics, stack("iaf:ingot_mould", 1), 98, 56, 1.6F, 0);
        centered(graphics, Math.round(pour.melts()) + " °C", 49, 77);
        if (pour.parts().size() < 2) {
            return;
        }
        float total = 0;
        for (Part part : pour.parts()) {
            total += part.share()[0] + part.share()[1];
        }
        float from = 6;
        graphics.fill(5, 88, WIDTH - 5, 93, 0xFF2A2420);
        for (Part part : pour.parts()) {
            float to = from + (part.share()[0] + part.share()[1]) / total * (WIDTH - 12);
            graphics.fill(Math.round(from), 89, Math.round(to), 92, 0xFF000000 | colour(part.item()));
            from = to;
        }
    }

    private static int colour(String ingot) {
        String metal = ingot.substring(ingot.indexOf(':') + 1).replace("_ingot", "");
        MetalCatalog known = MetalCatalog.byId(metal);
        return COLOURS.getOrDefault(metal, known != null && known.tint != null ? Integer.parseInt(known.tint.substring(1), 16) : 0xA0A0A0);
    }
}
