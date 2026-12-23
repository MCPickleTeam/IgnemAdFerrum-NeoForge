package net.picklejar.ignemadferrum.smithing;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.knowledge.KnowledgeSources;

public final class Disassembly {
    private Disassembly() {
    }

    public static java.util.function.Consumer<ItemStack> handOff(ServerPlayer player, ItemStack piece) {
        ItemStack whole = ModularTools.asTool(piece.copy());
        if (ModularTools.isPair(whole)) {
            return player.getInventory()::placeItemBackInInventory;
        }
        String combo = ModularTools.comboOf(whole);
        double share = KnowledgeSources.number(player, KnowledgeSources.DISASSEMBLE, piece, "share", 0.6);
        return part -> {
            if (part.isEmpty()) {
                return;
            }
            ModularTools.Module module = ModularTools.of(part);
            boolean joint = combo != null && module != null
                    && (module.slot().equals(ToolSlots.HEAD) || module.slot().equals(ToolSlots.HANDLE));
            boolean known = Making.fromPart(part).stream()
                    .allMatch(id -> net.picklejar.ignemadferrum.knowledge.Knowledge.knows(player, id)
                            || module != null && id.equals(module.knowledge()) && ModularTools.knowsPart(player, module))
                    && (!joint || ModularTools.knowsCombo(player, whole));
            Making.teachParts(player, List.of(part));
            if (joint) {
                net.picklejar.ignemadferrum.knowledge.Knowledge.grant(player, List.of(combo), KnowledgeSources.DISASSEMBLE);
            }
            if (known || player.getRandom().nextDouble() < share) {
                player.getInventory().placeItemBackInInventory(part);
            }
        };
    }

    public static void takeApart(ServerPlayer player, ItemStack piece, java.util.function.UnaryOperator<ItemStack> harm) {
        double share = KnowledgeSources.number(player, KnowledgeSources.DISASSEMBLE, piece, "share", 0.6);
        KnowledgeSources.fire(player, KnowledgeSources.DISASSEMBLE, piece.copy());
        List<ItemStack> parts = new ArrayList<>();
        ItemStack tool = ModularTools.asTool(piece.copy());
        String combo = ModularTools.comboOf(tool);
        if (combo != null) {
            net.picklejar.ignemadferrum.knowledge.Knowledge.grant(player, List.of(combo), KnowledgeSources.DISASSEMBLE);
        }
        List<ToolSlots.Slot> slots = new ArrayList<>(ToolSlots.all());
        java.util.Collections.reverse(slots);
        for (ToolSlots.Slot slot : slots) {
            if (ModularTools.in(tool, slot.id()) != null) {
                tool = ModularTools.remove(tool, slot.id(), parts::add);
            }
        }
        if (!tool.isEmpty() && ModularTools.isTool(tool) && ModularTools.headKind(tool) != null) {
            parts.add(ModularTools.collapse(tool));
        }
        Making.teachParts(player, parts);
        for (ItemStack part : parts) {
            if (!part.isEmpty() && player.getRandom().nextDouble() < share) {
                player.getInventory().placeItemBackInInventory(harm.apply(part));
            }
        }
    }
}
