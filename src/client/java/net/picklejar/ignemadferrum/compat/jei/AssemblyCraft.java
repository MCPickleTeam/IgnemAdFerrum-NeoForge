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
import net.picklejar.ignemadferrum.smithing.ToolSlots;

final class AssemblyCraft extends Craft<AssemblyCraft.Tool> {
    private static final int[][] FREE = {{8, 3}, {8, 23}, {8, 43}, {90, 66}, {90, 3}, {70, 66}};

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
            if (head.retired()) {
                continue;
            }
            boolean blade = ModularTools.isBlade(head.kind());
            String length = blade ? "short" : head.kind().equals("spear") || head.kind().equals("broad_axe") ? "long" : "normal";
            Map<String, List<ItemStack>> parts = new LinkedHashMap<>();
            ItemStack tool = ModularTools.asTool(stack(head.item(), 1));
            parts.put("head", List.of(stack(head.item(), 1)));
            for (ToolSlots.Slot rules : ToolSlots.all()) {
                String slot = rules.id();
                if (slot.equals("head")) {
                    continue;
                }
                List<ItemStack> fitting = new ArrayList<>();
                for (ModularTools.Module part : ModularTools.modules(slot)) {
                    ItemStack stack = stack(part.item(), 1);
                    if (!ModularTools.fits(tool, slot, stack) || slot.equals("handle") && blade && !part.length().equals(length)) {
                        continue;
                    }
                    if (slot.equals("handle") ? part.length().equals(length) && part.material().isEmpty() && !part.item().startsWith("minecraft:")
                            : part.material().equals(head.material()) || head.madeWith().contains(part.item())) {
                        fitting.addFirst(stack);
                    } else {
                        fitting.add(stack);
                    }
                }
                if (fitting.isEmpty()) {
                    continue;
                }
                parts.put(slot, fitting);
                if (rules.required()) {
                    tool = ModularTools.install(tool, slot, fitting.getFirst(), old -> { });
                }
            }
            tools.add(new Tool(parts, tool));
        }
        for (ModularTools.Module half : ModularTools.modules("handle")) {
            if (half.pair() == null) {
                continue;
            }
            ItemStack one = stack(half.item(), 1);
            ItemStack halves = ModularTools.install(ModularTools.asTool(one.copy()), ToolSlots.PAIR, one, old -> { });
            List<ItemStack> binding = new ArrayList<>();
            for (ModularTools.Module part : ModularTools.modules(ToolSlots.BINDING)) {
                ItemStack stack = stack(part.item(), 1);
                if (ModularTools.fits(halves, ToolSlots.BINDING, stack)) {
                    if (part.item().equals(half.pair().with())) {
                        binding.addFirst(stack);
                    } else {
                        binding.add(stack);
                    }
                }
            }
            if (!binding.isEmpty()) {
                Map<String, List<ItemStack>> parts = new LinkedHashMap<>();
                parts.put(ToolSlots.HANDLE, List.of(one));
                parts.put(ToolSlots.PAIR, List.of(one));
                parts.put(ToolSlots.BINDING, binding);
                tools.add(new Tool(parts, ModularTools.install(halves, ToolSlots.BINDING, binding.getFirst(), old -> { })));
            }
        }
        return tools;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Tool tool, IFocusGroup focuses) {
        int free = 0;
        for (var part : tool.parts().entrySet()) {
            ToolSlots.Slot slot = ToolSlots.of(part.getKey());
            if (slot != null && slot.place() != null) {
                in(builder, slot.place().get(0), slot.place().get(1), part.getValue());
            } else if (free < FREE.length) {
                in(builder, FREE[free][0], FREE[free][1], part.getValue());
                free++;
            }
        }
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
