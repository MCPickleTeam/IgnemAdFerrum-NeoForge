package net.picklejar.ignemadferrum.smithing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.knowledge.ItemRules;
import net.picklejar.ignemadferrum.knowledge.Knowledge;

public final class Making {
    private Making() {
    }

    public static boolean canMake(Player player, ItemStack stack) {
        return stack.isEmpty() || ModularTools.knows(player, stack) && ItemRules.canMake(player, stack);
    }

    public static List<String> taught(ItemStack stack) {
        return taught(stack, false);
    }

    public static List<String> taught(ItemStack stack, boolean onClient) {
        List<String> found = new ArrayList<>(ItemRules.knowledgeFor(stack, onClient));
        ModularTools.Module module = ModularTools.of(stack);
        if (module != null && !ModularTools.knowledge(module).isEmpty()) {
            found.add(ModularTools.knowledge(module));
        }
        return found;
    }

    public static void teach(ServerPlayer player, Collection<ItemStack> parts) {
        List<String> ids = new ArrayList<>();
        parts.forEach(part -> ids.addAll(taught(part)));
        if (!ids.isEmpty()) {
            Knowledge.grant(player, ids, "iaf:disassemble");
        }
    }
}
