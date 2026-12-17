package net.picklejar.ignemadferrum.combat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.HeadKinds;
import net.picklejar.ignemadferrum.smithing.ModularTools;
import net.picklejar.ignemadferrum.smithing.Quality;
import net.picklejar.ignemadferrum.smithing.Smithing;

/**
 * The combat values of weapons and worn pieces, from data packs: every {@code data/<namespace>/combat/weapons/*.json}
 * and {@code combat/armor/*.json} holds {@code "items": { "<item id>" or "#<item tag>": {...} }} (the format of
 * Kingdom Come Combat's weapon and armour files). An exact item beats a tag; among tags, later files win. The
 * server sends the whole set to its clients (for tooltips and the inventory screen).
 */
public final class CombatData {
    private record Entry(String key, JsonObject json) {}

    private static volatile List<Entry> weapons = List.of();
    private static volatile List<Entry> armor = List.of();
    private static volatile List<Entry> shields = List.of();
    private static final Map<Item, WeaponStats> weaponCache = new ConcurrentHashMap<>();
    private static final Map<Item, ArmorStats> armorCache = new ConcurrentHashMap<>();
    private static volatile String serialized = "{}";

    private CombatData() {
    }

    public static WeaponStats weapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return WeaponStats.UNARMED;
        }
        JsonObject json = find(weapons, stack);
        if (json == null) {
            json = byTool(stack);
        }
        if (json == null) {
            json = byTag(stack);
        }
        return json == null ? WeaponStats.UNARMED : WeaponStats.read(json);
    }

    private static TagKey<Item> itemTag(String id) {
        return TagKey.create(Registries.ITEM, Identifier.parse(id));
    }

    // common weapon tags other mods put their stuff in, and the template each fights as (swords pick by how hard they hit)
    private static final List<Map.Entry<TagKey<Item>, String>> TAG_KINDS = List.of(
            Map.entry(itemTag("c:tools/spear"), "iaf:rusty_spear"),
            Map.entry(itemTag("minecraft:spears"), "iaf:rusty_spear"),
            Map.entry(itemTag("c:tools/mace"), "iaf:rusty_mace"),
            Map.entry(itemTag("c:tools/dagger"), "iaf:rusty_hunting_sword"),
            Map.entry(itemTag("minecraft:swords"), "sword"),
            Map.entry(itemTag("c:tools/melee_weapon"), "sword"));

    // a weapon from another mod we know nothing about: if it's tagged as a sword, a spear, a mace etc (the vanilla and
    // common tags), it fights as ours of that kind - so a Simply Swords blade doesn't hit like a bare fist. how hard
    // it hits still comes from its own attack damage; only the kind of blow and the reach come from the template
    private static JsonObject byTag(ItemStack stack) {
        for (var kind : TAG_KINDS) {
            if (!stack.is(kind.getKey())) {
                continue;
            }
            String template = kind.getValue();
            if (template.equals("sword")) {
                double damage = stack.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 1.0,
                        EquipmentSlot.MAINHAND);
                template = damage >= 7 ? "iaf:rusty_longsword" : "iaf:rusty_short_sword";  // a big one swings like a long sword
            }
            for (Entry entry : weapons) {
                if (entry.key().equals(template)) {
                    return entry.json();
                }
            }
        }
        return null;
    }

    // the kinds of tool, by what they mine, and the entry each fights as
    private static final Map<TagKey<Block>, String> TOOL_KINDS = Map.of(
            BlockTags.MINEABLE_WITH_PICKAXE, "#iaf:vanilla_pickaxes",
            BlockTags.MINEABLE_WITH_AXE, "#iaf:vanilla_axes",
            BlockTags.MINEABLE_WITH_SHOVEL, "#iaf:vanilla_shovels",
            BlockTags.MINEABLE_WITH_HOE, "#iaf:vanilla_hoes");

    // a tool with no combat values of its own (a modular tool, a tool from another mod) fights as what it is: by what
    // it mines, as the vanilla pickaxes, axes, shovels or hoes do. One that is several (a pick and an axe on one haft)
    // fights as both: the best of each blow, the middle of the rest
    private static JsonObject byTool(ItemStack stack) {
        var tool = stack.get(DataComponents.TOOL);
        if (tool == null) {
            return null;
        }
        List<JsonObject> kinds = new ArrayList<>();
        // heads that fight their own way: a hammer as a war hammer, a broad axe as a heavy axe
        String head = ModularTools.isTool(stack)
                ? ModularTools.in(stack, "head") : null;
        var module = head == null ? null : ModularTools.module(head);
        // what entry the head fights as, and what changes in it: from its kind's data (smithing/kinds/<kind>.json)
        var headKind = module == null ? null : HeadKinds.of(module.kind());
        String template = headKind == null ? null : headKind.combat();
        if (template != null) {
            for (Entry entry : weapons) {
                if (entry.key().equals(template)) {
                    JsonObject json = entry.json().deepCopy();
                    if (headKind.combatSet() != null) {
                        headKind.combatSet().entrySet().forEach(e -> json.add(e.getKey(), e.getValue()));
                    }
                    if (headKind.combatShort() != null && !ModularTools.isPole(stack)) {
                        headKind.combatShort().entrySet().forEach(e -> json.add(e.getKey(), e.getValue()));  // not on a haft
                    }
                    if (ModularTools.training(module) >= 0) {
                        json.addProperty("training", ModularTools.training(module));
                    }
                    return polearm(stack, json);
                }
            }
        }
        for (var rule : tool.rules()) {
            if (rule.correctForDrops().orElse(false)) {
                rule.blocks().unwrapKey().map(TOOL_KINDS::get).ifPresent(key -> {
                    for (Entry entry : weapons) {
                        if (entry.key().equals(key) && !kinds.contains(entry.json())) {
                            kinds.add(entry.json());
                        }
                    }
                });
            }
        }
        if (kinds.isEmpty()) {
            return null;
        }
        JsonObject merged = kinds.get(0).deepCopy();
        if (ModularTools.isPole(stack)) {
            // on a long haft: a polearm, in both hands, reaching further, swung heavier and slower
            merged.addProperty("style", "polearm");
            merged.addProperty("reach", 3.0);
        }
        if (kinds.size() == 1) {
            return polearm(stack, merged);
        }
        for (String field : List.of("base_impact", "block_impact_mitigation", "armor_break_multiplier", "attack_speed_multiplier")) {
            double sum = 0;
            for (JsonObject kind : kinds) {
                sum += kind.has(field) ? kind.get(field).getAsDouble() : 1.0;
            }
            merged.addProperty(field, sum / kinds.size());
        }
        JsonObject panel = new JsonObject();
        for (String blow : List.of("thrust", "strike", "slash")) {
            double best = 0;
            for (JsonObject kind : kinds) {
                JsonObject own = kind.getAsJsonObject("damage_panel");
                if (own != null && own.has(blow)) {
                    best = Math.max(best, own.get(blow).getAsDouble());
                }
            }
            panel.addProperty(blow, best);
        }
        merged.add("damage_panel", panel);
        return polearm(stack, merged);
    }

    // a tool on a haft hits harder (the long lever) and swings slower
    private static JsonObject polearm(ItemStack stack, JsonObject json) {
        if (ModularTools.isPole(stack)) {
            json.addProperty("base_impact", WeaponStats.number(json, "base_impact", 25) * 1.25);
            json.addProperty("attack_speed_multiplier", WeaponStats.number(json, "attack_speed_multiplier", 1.0) * 0.85);
        }
        return json;
    }

    // combat values of a worn piece; ArmorStats.NONE if it has none
    public static ArmorStats armor(ItemStack stack) {
        if (stack.isEmpty()) {
            return ArmorStats.NONE;
        }
        JsonObject json = find(armor, stack);
        if (json == null) {
            return ArmorStats.NONE;
        }
        ArmorStats stats = ArmorStats.read(json);
        // as it was made at the bench: a wool lining softens blunt blows; plate with mail at its joints covers more
        boolean lined = stack.has(Smithing.LINING.get());
        boolean chained = Boolean.TRUE.equals(stack.get(Smithing.CHAINED.get()));
        // armour plates riveted on leather (a coat of plates, splints) guard less than parts shaped on the anvil
        String construction = stack.get(Smithing.CONSTRUCTION.get());
        boolean riveted = "riveted".equals(construction) || "moremian".equals(construction);
        // its grade (how well it was made): 0.6 Terrible .. 1.6 Legendary of its defense, softened (armour is armour)
        boolean graded = stack.has(Smithing.QUALITY.get());
        if (lined || chained || riveted || graded) {
            DamageProfile defense = lined ? stats.defense().plus(new DamageProfile(2, 7, 2)) : stats.defense();
            defense = riveted ? defense.scale("moremian".equals(construction) ? 0.95 : 0.8) : defense;  // cloth-covered, close-riveted plates
            defense = graded ? defense.scale(0.7 + 0.3 * Quality.factor(stack)) : defense;
            Map<BodyPart, ArmorStats.Cover> parts = new EnumMap<>(BodyPart.class);
            parts.putAll(stats.parts());
            if (chained) {
                String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
                String joint = id.endsWith("_helmet") ? "neck" : id.endsWith("_cuirass") ? "thigh" : id.endsWith("_vambraces") ? "hand"
                        : id.endsWith("_greaves") ? "foot" : null;
                BodyPart part = joint == null ? null : BodyPart.byId(joint);
                if (part != null) {
                    parts.merge(part, new ArmorStats.Cover(0.85, 0.14), (a, b) -> a.protection() >= b.protection() ? a : b);
                }
            }
            stats = new ArmorStats(defense, Map.copyOf(parts), stats.staminaCostIncrease(), stats.attackSpeedPenalty(),
                    stats.movementSpeedPenalty());
        }
        return stats;
    }

    // what a shield does; ShieldStats.NONE if the item is no shield
    public static ShieldStats shield(ItemStack stack) {
        if (stack.isEmpty()) {
            return ShieldStats.NONE;
        }
        JsonObject json = find(shields, stack);
        return json == null ? ShieldStats.NONE : ShieldStats.read(json);
    }

    public static boolean isShield(ItemStack stack) {
        return !stack.isEmpty() && find(shields, stack) != null;
    }

    // whether the item has weapon values of its own (not the bare-hand default)
    public static boolean isWeapon(ItemStack stack) {
        return !stack.isEmpty() && (find(weapons, stack) != null || byTool(stack) != null || byTag(stack) != null);
    }

    private static JsonObject find(List<Entry> entries, ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        JsonObject byTag = null;
        for (Entry entry : entries) {
            if (entry.key().equals(id)) {
                return entry.json();
            }
            if (entry.key().startsWith("#")) {
                Identifier tag = Identifier.tryParse(entry.key().substring(1));
                if (tag != null && stack.is(TagKey.create(Registries.ITEM, tag))) {
                    byTag = entry.json();
                }
            }
        }
        return byTag;
    }

    // the set as sent to clients
    public static String serialized() {
        return serialized;
    }

    // takes the set sent by the server (client side)
    public static void accept(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        set(entries(root.getAsJsonObject("weapons")), entries(root.getAsJsonObject("armor")), entries(root.getAsJsonObject("shields")));
    }

    private static List<Entry> entries(JsonObject items) {
        List<Entry> list = new ArrayList<>();
        if (items != null) {
            for (Map.Entry<String, JsonElement> entry : items.entrySet()) {
                if (entry.getValue().isJsonObject()) {
                    list.add(new Entry(entry.getKey(), entry.getValue().getAsJsonObject()));
                }
            }
        }
        return list;
    }

    private static void set(List<Entry> newWeapons, List<Entry> newArmor, List<Entry> newShields) {
        weapons = List.copyOf(newWeapons);
        armor = List.copyOf(newArmor);
        shields = List.copyOf(newShields);
        weaponCache.clear();
        armorCache.clear();
        JsonObject root = new JsonObject();
        root.add("weapons", toJson(newWeapons));
        root.add("armor", toJson(newArmor));
        root.add("shields", toJson(newShields));
        serialized = root.toString();
    }

    private static JsonObject toJson(List<Entry> entries) {
        JsonObject items = new JsonObject();
        for (Entry entry : entries) {
            items.add(entry.key(), entry.json());
        }
        return items;
    }

    // reads the combat data of all data packs (server side)
    public static final class Loader extends SimplePreparableReloadListener<List<List<Entry>>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "combat_data");

        @Override
        protected List<List<Entry>> prepare(ResourceManager resources, ProfilerFiller profiler) {
            return List.of(read(resources, "combat/weapons"), read(resources, "combat/armor"), read(resources, "combat/shields"));
        }

        @Override
        protected void apply(List<List<Entry>> loaded, ResourceManager resources, ProfilerFiller profiler) {
            set(loaded.get(0), loaded.get(1), loaded.get(2));
            IgnemAdFerrum.LOGGER.info("Combat data: " + loaded.get(0).size() + " weapon and "
                    + loaded.get(1).size() + " armour entries");
        }

        private static List<Entry> read(ResourceManager resources, String folder) {
            // later files override earlier ones for the same key
            Map<String, JsonObject> merged = new LinkedHashMap<>();
            var found = new TreeMap<>(resources.listResources(folder, path -> path.getPath().endsWith(".json")));
            for (var file : found.entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    JsonObject items = root.getAsJsonObject("items");
                    if (items == null) {
                        continue;
                    }
                    for (Map.Entry<String, JsonElement> entry : items.entrySet()) {
                        if (entry.getValue().isJsonObject()) {
                            merged.remove(entry.getKey());
                            merged.put(entry.getKey(), entry.getValue().getAsJsonObject());
                        }
                    }
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad combat data file " + file.getKey() + ": " + exception.getMessage());
                }
            }
            List<Entry> list = new ArrayList<>();
            merged.forEach((key, json) -> list.add(new Entry(key, json)));
            return list;
        }
    }
}
