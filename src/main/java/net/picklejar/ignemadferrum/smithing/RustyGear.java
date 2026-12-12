package net.picklejar.ignemadferrum.smithing;

import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * rusty weapons are just modular ones that saw better days: an iron blade/head gone rusty, an old grip, a rusty guard,
 * whatever held it together, sometimes a ragged wrap. bandits and mobs carry these; take one apart on the bench and you get
 * the rusty blade, the guard etc as parts. re-forge the blade on the anvil (+ a couple nuggets) and the rust's gone.
 * the old iaf:rusty_* weapon items still exist (old saves, creative tab) but turn into these as soon as someone holds one.
 */
public final class RustyGear {
    // what each old rusty weapon is made of: head, handle, binding, guard (or null), wrap chance
    private record Kit(String head, String handle, String binding, String guard, float wrap, boolean rusty) {
        Kit(String head, String handle, String binding, String guard, float wrap) {
            this(head, handle, binding, guard, wrap, true);
        }
    }

    private static final Map<String, Kit> KITS = Map.of(
            // the old fixed hammers (not rusty: they just became modular)
            "iaf:smith_hammer", new Kit("iaf:iron_hammer_head", "iaf:tool_handle", "iaf:wedge", null, 0.0F, false),
            "iaf:war_hammer", new Kit("iaf:steel_war_hammer_head", "iaf:tool_handle", "iaf:wedge", null, 0.6F, false),
            "iaf:rusty_hunting_sword", new Kit("iaf:iron_hunting_sword_blade", "iaf:short_handle", "iaf:iron_nails", "iaf:iron_guard", 0.5F),
            "iaf:rusty_short_sword", new Kit("iaf:iron_short_sword_blade", "iaf:short_handle", "iaf:iron_nails", "iaf:iron_guard", 0.35F),
            "iaf:rusty_longsword", new Kit("iaf:iron_long_sword_blade", "iaf:short_handle", "iaf:iron_nails", "iaf:iron_guard", 0.6F),
            "iaf:rusty_mace", new Kit("iaf:iron_mace_head", "iaf:tool_handle", "iaf:iron_nails", null, 0.3F),
            "iaf:rusty_axe", new Kit("iaf:iron_axe_half", "iaf:tool_handle", "iaf:wedge", null, 0.1F),
            "iaf:rusty_spear", new Kit("iaf:iron_spear_head", "iaf:haft", "iaf:iron_nails", null, 0.2F),
            "iaf:rusty_halberd", new Kit("iaf:iron_broad_axe_blade", "iaf:haft", "iaf:wedge", null, 0.2F));

    private RustyGear() {
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
    }

    // whether this is one of the old rusty weapon items
    public static boolean isOld(ItemStack stack) {
        return !stack.isEmpty() && KITS.containsKey(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    // what a bandit grabs, by weight: mostly short stuff, a long sword or a polearm now and then
    private static final String[][] BANDIT_KINDS = {
            {"hunting_sword", "3"}, {"short_sword", "3"}, {"dagger", "2"}, {"long_sword", "1"}, {"mace", "2"}, {"cudgel", "2"},
            {"axe", "3"}, {"hatchet", "2"}, {"spear", "2"}, {"broad_axe", "1"}};

    // a bandit's weapon: whatever he scraped together. any common (non-faction) head, mostly iron, bronze sometimes,
    // steel rarely; a grip/handle/haft that suits it, a guard on blades, something holding it, maybe a wrap. low
    // quality all over. ~80% of them have at least one rusty bit (the blade, or the guard) - some lucky guy has a
    // decent one. factions' own makes are for faction npcs, not bandits
    public static ItemStack bandit(RandomSource random) {
        int total = 0;
        for (String[] k : BANDIT_KINDS) {
            total += Integer.parseInt(k[1]);
        }
        int roll = random.nextInt(total);
        String kind = BANDIT_KINDS[0][0];
        for (String[] k : BANDIT_KINDS) {
            roll -= Integer.parseInt(k[1]);
            if (roll < 0) {
                kind = k[0];
                break;
            }
        }
        float m = random.nextFloat();
        String metal = m < 0.08F ? "steel" : m < 0.22F ? "bronze" : "iron";
        ModularTools.Module headModule = null;
        for (ModularTools.Module module : ModularTools.heads(kind)) {
            if (module.material().equals(metal) || headModule == null && module.material().equals("iron")) {
                headModule = module;
            }
        }
        if (headModule == null) {
            return make("iaf:rusty_short_sword", random);
        }
        metal = headModule.material();
        boolean blade = ModularTools.isBlade(kind);
        // FIXME спис і широка сокира захардкоджені. в kinds json додать pole і нахуй цей рядок
        boolean pole = kind.equals("spear") || kind.equals("broad_axe");
        // rust: bronze doesn't rust, so a bronze blade can only have a rusty iron guard
        boolean anyRust = random.nextFloat() < 0.8F;
        boolean headRust = anyRust && !metal.equals("bronze") && (!blade || random.nextFloat() < 0.7F);
        boolean guardRust = anyRust && blade && (!headRust || random.nextFloat() < 0.5F);

        ItemStack head = item(headModule.item());
        Quality.set(head, (headRust ? 3 : 12) + random.nextInt(22));
        if (headRust) {
            ModularTools.rustPart(head);
        }
        ItemStack tool = ModularTools.asTool(head);
        String handleId = pole ? "iaf:haft" : blade ? (random.nextFloat() < 0.15F ? "minecraft" + ":bone" : "iaf:short_handle") : "iaf:tool_handle";
        ItemStack handle = item(handleId);
        Quality.set(handle, 8 + random.nextInt(28));
        tool = ModularTools.install(tool, "handle", handle, part -> { });
        if (blade && random.nextFloat() < 0.9F) {
            ItemStack guard = item("iaf:" + (random.nextFloat() < 0.1F ? "steel" : "iron") + "_guard");
            Quality.set(guard, 8 + random.nextInt(25));
            if (guardRust || (anyRust && !headRust)) {
                ModularTools.rustPart(guard);
            }
            tool = ModularTools.install(tool, "guard", guard, part -> { });
        }
        // whatever holds it: a wedge in an eye, rivets through a tang/socket, or just twine
        String bindingId = random.nextFloat() < 0.2F ? "iaf:fiber_twine" : ModularTools.isEyed(kind) ? "iaf:wedge" : "iaf:iron_nails";
        ItemStack binding = item(bindingId);
        Quality.set(binding, 8 + random.nextInt(25));
        tool = ModularTools.install(tool, "binding", binding, part -> { });
        if (random.nextFloat() < 0.35F) {
            tool = ModularTools.install(tool, "wrap", item(random.nextBoolean() ? "minecraft" + ":leather" : "minecraft" + ":string"), part -> { });
        }
        if (tool.isDamageableItem()) {
            tool.setDamageValue(Math.min(tool.getMaxDamage() - 1, Math.round(tool.getMaxDamage() * (0.2F + random.nextFloat() * 0.5F))));
        }
        return tool;
    }

    // a rusty weapon of this kind (an old rusty item's id, or "iaf:bandit_weapon") as a modular tool; empty if no such kind
    public static ItemStack make(String id, RandomSource random) {
        if (id.equals("iaf:bandit_weapon")) {
            return bandit(random);
        }
        Kit kit = KITS.get(id);
        if (kit == null) {
            return ItemStack.EMPTY;
        }
        ItemStack head = item(kit.head());
        if (kit.rusty()) {
            ModularTools.rustPart(head);
            Quality.set(head, 3 + random.nextInt(16));  // rust ate it: terrible-ish, sometimes poor
        } else {
            Quality.set(head, 40 + random.nextInt(20));  // an old hammer made modular: a fair one
        }
        ItemStack tool = ModularTools.asTool(head);
        ItemStack handle = item(kit.handle());
        Quality.set(handle, 10 + random.nextInt(25));
        tool = ModularTools.install(tool, "handle", handle, part -> { });
        if (kit.guard() != null) {
            ItemStack guard = item(kit.guard());
            if (kit.rusty()) {
                ModularTools.rustPart(guard);
            }
            Quality.set(guard, 5 + random.nextInt(20));
            tool = ModularTools.install(tool, "guard", guard, part -> { });
        }
        ItemStack binding = item(kit.binding());
        Quality.set(binding, 10 + random.nextInt(20));
        tool = ModularTools.install(tool, "binding", binding, part -> { });
        if (random.nextFloat() < kit.wrap()) {
            tool = ModularTools.install(tool, "wrap", item("minecraft" + ":leather"), part -> { });
        }
        if (tool.isDamageableItem() && kit.rusty()) {
            tool.setDamageValue(Math.min(tool.getMaxDamage() - 1, Math.round(tool.getMaxDamage() * (0.3F + random.nextFloat() * 0.4F))));
        }
        return tool;
    }

    // an old rusty weapon item turned into its modular self (its wear kept, roughly); others as they are
    public static ItemStack convert(ItemStack stack, RandomSource random) {
        if (!isOld(stack)) {
            return stack;
        }
        ItemStack tool = make(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), random);
        if (stack.isDamageableItem() && tool.isDamageableItem()) {
            float worn = (float) stack.getDamageValue() / stack.getMaxDamage();
            tool.setDamageValue(Math.min(tool.getMaxDamage() - 1, Math.round(tool.getMaxDamage() * worn)));
        }
        return tool;
    }
}
