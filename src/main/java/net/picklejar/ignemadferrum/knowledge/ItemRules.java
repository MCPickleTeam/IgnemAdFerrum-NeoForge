package net.picklejar.ignemadferrum.knowledge;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ItemRules {
    public record Rule(String item, String knowledge) {
        int weight() {
            return item.replace("*", "").length();
        }

        public boolean matches(ItemStack stack, String id) {
            if (item.startsWith("#")) {
                return stack.is(TagKey.create(Registries.ITEM, Identifier.parse(item.substring(1))));
            }
            if (!item.contains("*")) {
                return item.equals(id);
            }
            return Pattern.matches(("\\Q" + item + "\\E").replace("*", "\\E.*\\Q"), id);
        }
    }

    private static volatile List<Rule> server = List.of();
    private static volatile List<Rule> client = List.of();

    private ItemRules() {
    }

    static void set(List<Rule> rules) {
        server = List.copyOf(rules);
    }

    public static List<Rule> all() {
        return server;
    }

    public static void receive(List<Rule> rules) {
        client = List.copyOf(rules);
    }

    public static List<String> knowledgeFor(ItemStack stack, boolean onClient) {
        if (stack.isEmpty()) {
            return List.of();
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        List<String> found = new ArrayList<>();
        int best = -1;
        for (Rule rule : onClient ? client : server) {
            if (!rule.matches(stack, id)) {
                continue;
            }
            if (rule.weight() > best) {
                best = rule.weight();
                found.clear();
            }
            if (rule.weight() == best) {
                found.add(rule.knowledge());
            }
        }
        return found;
    }

    public static boolean canMake(Player player, ItemStack stack) {
        List<String> needed = knowledgeFor(stack, player.level().isClientSide());
        return needed.isEmpty() || needed.stream().anyMatch(id -> Knowledge.knows(player, id));
    }
}
