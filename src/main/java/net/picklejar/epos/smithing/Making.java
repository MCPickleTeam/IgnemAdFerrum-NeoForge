package net.picklejar.epos.smithing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.knowledge.ItemRules;
import net.picklejar.epos.knowledge.Knowledge;

public final class Making {
    private Making() {
    }

    public static boolean canMake(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        var metal = MailWork.metalOf(stack);
        if (metal != null && !metal.knowledge.isEmpty() && !Knowledge.knows(player, metal.knowledge)) {
            return false;
        }
        return ItemRules.knowledgeFor(stack, player.level().isClientSide()).isEmpty()
                ? ModularTools.knows(player, stack) : ItemRules.canMake(player, stack);
    }

    public static List<String> taught(ItemStack stack) {
        return taught(stack, false);
    }

    public static List<String> taught(ItemStack stack, boolean onClient) {
        List<String> rules = ItemRules.knowledgeFor(stack, onClient);
        if (!rules.isEmpty()) {
            return rules;
        }
        ModularTools.Module module = ModularTools.of(stack);
        return module == null || module.knowledge().isEmpty() ? List.of() : List.of(module.knowledge());
    }

    public static List<String> fromPart(ItemStack stack) {
        List<String> found = new ArrayList<>(MailWork.telling(ItemRules.knowledgeFor(stack, false)));
        ModularTools.Module module = ModularTools.of(stack);
        if (module != null && !module.knowledge().isEmpty()) {
            found.add(module.knowledge());
        }
        return found;
    }

    public static void teach(ServerPlayer player, Collection<ItemStack> made) {
        List<String> ids = new ArrayList<>();
        made.forEach(stack -> ids.addAll(MailWork.telling(taught(stack))));
        if (!ids.isEmpty()) {
            Knowledge.grant(player, ids, "epos:making");
        }
    }

    public static void teachParts(ServerPlayer player, Collection<ItemStack> parts) {
        List<String> ids = new ArrayList<>();
        parts.forEach(part -> {
            ids.addAll(fromPart(part));
            String form = Shaping.formOf(part);
            if (form != null && Shaping.tier(form) == 2) {
                Forging.guess(player, form, Math.max(0, Forging.needed() - 1), Forging.needed(),
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(part.getItem()).toString());
            }
        });
        if (!ids.isEmpty()) {
            Knowledge.grant(player, ids, "epos:disassemble");
        }
    }
}
