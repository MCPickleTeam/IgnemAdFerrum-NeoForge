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
        double share = KnowledgeSources.number(player, KnowledgeSources.DISASSEMBLE, piece, "share", 0.6);
        return part -> {
            if (part.isEmpty()) {
                return;
            }
            boolean known = Making.taught(part).stream()
                    .allMatch(id -> net.picklejar.ignemadferrum.knowledge.Knowledge.knows(player, id));
            Making.teach(player, List.of(part));
            if (known || player.getRandom().nextDouble() < share) {
                player.getInventory().placeItemBackInInventory(part);
            }
        };
    }

    public static void takeApart(ServerPlayer player, ItemStack piece) {
        double share = KnowledgeSources.number(player, KnowledgeSources.DISASSEMBLE, piece, "share", 0.6);
        KnowledgeSources.fire(player, KnowledgeSources.DISASSEMBLE, piece.copy());
        List<ItemStack> parts = new ArrayList<>();
        ItemStack tool = ModularTools.asTool(piece.copy());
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
        Making.teach(player, parts);
        for (ItemStack part : parts) {
            if (!part.isEmpty() && player.getRandom().nextDouble() < share) {
                player.getInventory().placeItemBackInInventory(part);
            }
        }
    }
}
