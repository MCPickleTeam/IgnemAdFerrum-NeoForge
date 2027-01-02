package net.picklejar.epos.combat;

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
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.Tags;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.HeadKinds;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.Quality;
import net.picklejar.epos.smithing.Smithing;
import net.picklejar.epos.smithing.Upgrades;

public final class CombatData {
    private record Entry(String key, JsonObject json) {}

    private record WeaponKey(Item item, Tool tool, String head, boolean pole) {}

    private record Weapon(WeaponStats stats, WeaponStats heavy, double heavyFrom) {
        private static final Weapon NONE = new Weapon(WeaponStats.UNARMED, null, 0);
    }

    private record Cache(Map<WeaponKey, Weapon> weapons, Map<Item, ArmorStats> armor, Map<Item, ShieldStats> shields) {
        private Cache() {
            this(new ConcurrentHashMap<>(), new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
        }
    }

    private static volatile List<Entry> weapons = List.of();
    private static volatile List<Entry> armor = List.of();
    private static volatile List<Entry> shields = List.of();
    private static final int CACHE_LIMIT = 4096;
    private static volatile Cache cache = new Cache();
    private static volatile String serialized = "{}";

    private CombatData() {
    }

    public static void forget() {
        cache = new Cache();
    }

    public static WeaponStats weapon(LivingEntity fighter) {
        ItemStack held = fighter.getMainHandItem();
        return held.isEmpty() && fighter.typeHolder().is(CombatDamage.CLAWED) ? WeaponStats.CLAWS : weapon(held);
    }

    public static WeaponStats weapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return WeaponStats.UNARMED;
        }
        Weapon weapon = cached(stack);
        if (weapon.heavy() == null) {
            return weapon.stats();
        }
        double damage = stack.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
        return damage >= weapon.heavyFrom() ? weapon.heavy() : weapon.stats();
    }

    private static Weapon cached(ItemStack stack) {
        Cache current = cache;
        Tool tool = stack.get(DataComponents.TOOL);
        String head = tool != null && ModularTools.isTool(stack) ? ModularTools.in(stack, "head") : null;
        WeaponKey key = new WeaponKey(stack.getItem(), tool, head, tool != null && ModularTools.isPole(stack));
        Weapon weapon = current.weapons().get(key);
        if (weapon == null) {
            weapon = resolve(stack, key);
            if (current.weapons().size() >= CACHE_LIMIT) {
                current.weapons().clear();
            }
            current.weapons().put(key, weapon);
        }
        return weapon;
    }

    private static Weapon resolve(ItemStack stack, WeaponKey key) {
        JsonObject json = find(weapons, stack);
        if (json == null) {
            json = byTool(key);
        }
        return json == null ? byTag(stack) : new Weapon(WeaponStats.read(json), null, 0);
    }

    private static TagKey<Item> itemTag(String id) {
        return TagKey.create(Registries.ITEM, Identifier.parse(id));
    }

    private static JsonObject template(String key) {
        for (Entry entry : weapons) {
            if (entry.key().equals(key)) {
                return entry.json();
            }
        }
        return null;
    }

    private static Weapon byTag(ItemStack stack) {
        for (Entry alias : weapons) {
            if (!alias.json().has("as") || !alias.key().startsWith("#")) {
                continue;
            }
            Identifier tag = Identifier.tryParse(alias.key().substring(1));
            if (tag == null || !stack.is(TagKey.create(Registries.ITEM, tag))) {
                continue;
            }
            JsonObject json = template(alias.json().get("as").getAsString());
            if (json == null) {
                continue;
            }
            JsonObject heavy = alias.json().has("heavy") ? template(alias.json().get("heavy").getAsString()) : null;
            return new Weapon(WeaponStats.read(json), heavy == null ? null : WeaponStats.read(heavy),
                    heavy == null ? 0 : alias.json().get("heavy_from").getAsDouble());
        }
        return Weapon.NONE;
    }

    private static final Map<TagKey<Block>, String> TOOL_KINDS = Map.of(
            BlockTags.MINEABLE_WITH_PICKAXE, "#epos:vanilla_pickaxes",
            BlockTags.MINEABLE_WITH_AXE, "#epos:vanilla_axes",
            BlockTags.MINEABLE_WITH_SHOVEL, "#epos:vanilla_shovels",
            BlockTags.MINEABLE_WITH_HOE, "#epos:vanilla_hoes");

    private static JsonObject byTool(WeaponKey weapon) {
        if (weapon.tool() == null) {
            return null;
        }
        List<JsonObject> kinds = new ArrayList<>();
        var module = weapon.head() == null ? null : ModularTools.module(weapon.head());
        var headKind = module == null ? null : HeadKinds.of(module.kind());
        String template = headKind == null ? null : headKind.combat();
        if (template != null) {
            for (Entry entry : weapons) {
                if (entry.key().equals(template)) {
                    JsonObject json = entry.json().deepCopy();
                    if (headKind.combatSet() != null) {
                        headKind.combatSet().entrySet().forEach(e -> json.add(e.getKey(), e.getValue()));
                    }
                    if (headKind.combatShort() != null && !weapon.pole()) {
                        headKind.combatShort().entrySet().forEach(e -> json.add(e.getKey(), e.getValue()));
                    }
                    if (ModularTools.training(module) >= 0) {
                        json.addProperty("training", ModularTools.training(module));
                    }
                    return polearm(weapon.pole(), json);
                }
            }
        }
        for (var rule : weapon.tool().rules()) {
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
        if (weapon.pole()) {
            merged.addProperty("style", "polearm");
            merged.addProperty("reach", 3.0);
        }
        if (kinds.size() == 1) {
            return polearm(weapon.pole(), merged);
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
        return polearm(weapon.pole(), merged);
    }

    private static JsonObject polearm(boolean pole, JsonObject json) {
        if (pole) {
            json.addProperty("base_impact", WeaponStats.number(json, "base_impact", 25) * 1.25);
            json.addProperty("attack_speed_multiplier", WeaponStats.number(json, "attack_speed_multiplier", 1.0) * 0.85);
        }
        return json;
    }

    public static ArmorStats armor(ItemStack stack) {
        if (stack.isEmpty()) {
            return ArmorStats.NONE;
        }
        ArmorStats stats = cache.armor().computeIfAbsent(stack.getItem(), item -> {
            JsonObject json = find(armor, stack);
            return json == null ? ArmorStats.NONE : ArmorStats.read(json, material(stack, json));
        });
        if (stats == ArmorStats.NONE) {
            return stats;
        }
        boolean lined = stack.has(Smithing.LINING.get());
        var added = Upgrades.guarding(stack);
        boolean graded = stack.has(Smithing.QUALITY.get());
        double mixed = Upgrades.mixed(stack, metal -> metal.mail);
        if (lined || mixed != 1 || graded || !added.isEmpty()) {
            double burden = stats.staminaCostIncrease();
            DamageProfile defense = lined ? stats.defense().plus(new DamageProfile(2, 7, 2)) : stats.defense();
            for (var upgrade : added) {
                burden += WeaponStats.number(upgrade.armorOn(stack), "stamina_cost_increase", 0);
            }
            defense = mixed == 1 ? defense : defense.scale(mixed);
            defense = graded ? defense.scale(0.7 + 0.3 * Quality.factor(stack)) : defense;
            double thrust = stats.defense().thrust();
            for (var upgrade : added) {
                defense = defense.plus(ArmorStats.read(upgrade.armorOn(stack), stats.material()).defense().scale(Upgrades.strength(upgrade, stack)));
            }
            Map<BodyPart, ArmorStats.Cover> parts = new EnumMap<>(BodyPart.class);
            parts.putAll(stats.parts());
            for (var upgrade : added) {
                double share = Upgrades.against(upgrade, stack, thrust);
                ArmorStats.read(upgrade.armorOn(stack), stats.material()).parts().forEach((part, cover) ->
                        parts.merge(part, new ArmorStats.Cover(cover.protection() * share, Math.min(0.6, cover.impactMitigation() * share)), (a, b) -> a.protection() >= b.protection() ? a : b));
            }
            stats = new ArmorStats(defense, Map.copyOf(parts), burden, stats.attackSpeedPenalty(),
                    stats.movementSpeedPenalty(), stats.floor(), stats.material());
        }
        return stats;
    }

    private static ArmorStats.Material material(ItemStack stack, JsonObject json) {
        if (json.has("material")) {
            String id = json.get("material").getAsString();
            ArmorStats.Material material = ArmorStats.Material.byId(id);
            if (material != null) {
                return material;
            }
            Epos.LOGGER.warn("Unknown armour material " + id + " of " + BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }
        return repairMaterial(stack);
    }

    static ArmorStats.Material repairMaterial(ItemStack stack) {
        Repairable repairable = stack.get(DataComponents.REPAIRABLE);
        boolean hard = repairable != null && repairable.items().stream()
                .anyMatch(item -> item.is(Tags.Items.INGOTS) || item.is(Tags.Items.GEMS));
        return hard ? ArmorStats.Material.PLATE : ArmorStats.Material.SOFT;
    }

    public static ShieldStats shield(ItemStack stack) {
        if (stack.isEmpty()) {
            return ShieldStats.NONE;
        }
        return cache.shields().computeIfAbsent(stack.getItem(), item -> {
            JsonObject json = find(shields, stack);
            return json == null ? ShieldStats.NONE : ShieldStats.read(json);
        });
    }

    public static boolean isShield(ItemStack stack) {
        return shield(stack) != ShieldStats.NONE;
    }

    public static boolean isWeapon(ItemStack stack) {
        return !stack.isEmpty() && cached(stack) != Weapon.NONE;
    }

    private static JsonObject find(List<Entry> entries, ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        JsonObject byTag = null;
        for (Entry entry : entries) {
            if (entry.json().has("as")) {
                continue;
            }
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

    public static String serialized() {
        return serialized;
    }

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
        forget();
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

    public static final class Loader extends SimplePreparableReloadListener<List<List<Entry>>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "combat_data");

        @Override
        protected List<List<Entry>> prepare(ResourceManager resources, ProfilerFiller profiler) {
            return List.of(read(resources, "combat/weapons"), read(resources, "combat/armor"), read(resources, "combat/shields"));
        }

        @Override
        protected void apply(List<List<Entry>> loaded, ResourceManager resources, ProfilerFiller profiler) {
            set(loaded.get(0), loaded.get(1), loaded.get(2));
            WeaponWear.load(resources);
            Epos.LOGGER.info("Combat data: " + loaded.get(0).size() + " weapon and "
                    + loaded.get(1).size() + " armour entries");
        }

        private static List<Entry> read(ResourceManager resources, String folder) {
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
                            String problem = WeaponStats.styleProblem(entry.getValue().getAsJsonObject(), file.getKey() + " (" + entry.getKey() + ")");
                            if (problem != null) {
                                Epos.LOGGER.warn(problem);
                            }
                            merged.remove(entry.getKey());
                            merged.put(entry.getKey(), entry.getValue().getAsJsonObject());
                        }
                    }
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad combat data file " + file.getKey() + ": " + exception.getMessage());
                }
            }
            List<Entry> list = new ArrayList<>();
            merged.forEach((key, json) -> list.add(new Entry(key, json)));
            return list;
        }
    }
}
