package net.picklejar.ignemadferrum.compat.jei;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.smithing.ModularTools;

final class AssemblyCraft extends Craft<AssemblyCraft.Tool> {
    // the tool pulled apart along its length
    private static final Map<String, int[]> PLACES = Map.of("head", new int[] {66, 3}, "binding", new int[] {70, 32},
            "guard", new int[] {44, 20}, "handle", new int[] {34, 44}, "wrap", new int[] {8, 66});

    record Tool(Map<String, List<ItemStack>> parts, ItemStack result) {
    }

    AssemblyCraft(IGuiHelper gui) {
        super(gui, IafJei.ASSEMBLY, "iaf:assembly_bench", 86);
    }

    static List<Tool> tools() {
        List<Tool> tools = new ArrayList<>();
        var heads = new ArrayList<>(ModularTools.modules("head"));
        heads.sort(Comparator.comparing(ModularTools.Module::kind).thenComparing(ModularTools.Module::item));
        for (ModularTools.Module head : heads) {
            boolean blade = ModularTools.isBlade(head.kind());
            String length = blade ? "short" : head.kind().equals("spear") || head.kind().equals("broad_axe") ? "long" : "normal";
            Map<String, List<ItemStack>> parts = new LinkedHashMap<>();
            ItemStack tool = ModularTools.asTool(stack(head.item(), 1));
            parts.put("head", List.of(stack(head.item(), 1)));
            for (String slot : List.of("handle", "guard", "binding", "wrap")) {
                List<ItemStack> fitting = new ArrayList<>();
                for (ModularTools.Module part : ModularTools.modules(slot)) {
                    ItemStack stack = stack(part.item(), 1);
                    if (!ModularTools.fits(tool, slot, stack) || slot.equals("handle") && blade && !part.length().equals(length)) {
                        continue;
                    }
                    if (slot.equals("handle") ? part.length().equals(length) && part.material().isEmpty() && !part.item().startsWith("minecraft:")
                            : part.material().equals(head.material())) {
                        fitting.addFirst(stack);
                    } else {
                        fitting.add(stack);
                    }
                }
                if (fitting.isEmpty()) {
                    continue;
                }
                parts.put(slot, fitting);
                if (!slot.equals("wrap")) {
                    tool = ModularTools.install(tool, slot, fitting.getFirst(), old -> { });
                }
            }
            tools.add(new Tool(parts, tool));
        }
        return tools;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Tool tool, IFocusGroup focuses) {
        tool.parts().forEach((slot, stacks) -> in(builder, PLACES.get(slot)[0], PLACES.get(slot)[1], stacks));
        builder.addOutputSlot(114, 30).add(tool.result());
    }

    @Override
    public void draw(Tool tool, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        for (int i = 0; i < 14; i++) {
            int x = 16 + i * 4;
            int y = 74 - Math.round(i * 62 / 13.0F);
            graphics.fill(x, y, x + 2, y + 2, 0xFF8A7A66);
        }
        item(graphics, station, 122, 58, 2.2F, 0);
    }
}
