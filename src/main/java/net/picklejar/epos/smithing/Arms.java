package net.picklejar.epos.smithing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.Epos;
import org.jspecify.annotations.Nullable;
public final class Arms {
    record Choice(float chance, Map<String, Integer> items) {
    }

    record Kind(String id, int weight, Map<String, Choice> parts) {
    }

    record Own(Identifier arms, float chance) {
    }

    record Set(List<Kind> kinds, Map<String, Integer> metals, Map<String, Choice> parts, int qualityMin, int qualityMax,
            float wornMin, float wornMax, Map<String, Float> mobs, float drop, @Nullable Own own) {
    }

    private static final Map<Identifier, Set> SETS = new LinkedHashMap<>();

    private Arms() {
    }
    public static ItemStack make(Identifier id, RandomSource random) {
        return make(id, random, null);
    }

    public static ItemStack make(Identifier id, RandomSource random, @Nullable Identifier faction) {
        Set set = SETS.get(id);
        if (set == null) {
            return ItemStack.EMPTY;
        }
        Set own = faction == null || set.own() == null ? null : SETS.get(set.own().arms());
        if (own != null && random.nextFloat() < set.own().chance()) {
            ItemStack weapon = make(new Set(own.kinds(), set.metals(), own.parts(), set.qualityMin(), set.qualityMax(),
                    set.wornMin(), set.wornMax(), Map.of(), set.drop(), null), random, faction.getPath());
            if (!weapon.isEmpty()) {
                return weapon;
            }
        }
        return make(set, random, "common");
    }
    public static boolean arm(Mob mob) {
        Identifier type = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        for (Set set : SETS.values()) {
            Float chance = chanceFor(set, mob.getType(), type);
            if (chance == null) {
                continue;
            }
            if (mob.getRandom().nextFloat() >= chance) {
                return false;
            }
            ItemStack weapon = make(set, mob.getRandom(), "common");
            if (weapon.isEmpty()) {
                return false;
            }
            mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, weapon);
            mob.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, set.drop());
            return true;
        }
        return false;
    }

    private static Float chanceFor(Set set, EntityType<?> type, Identifier id) {
        Float chance = set.mobs().get(id.toString());
        if (chance != null) {
            return chance;
        }
        for (var entry : set.mobs().entrySet()) {
            if (entry.getKey().startsWith("#")
                    && type.builtInRegistryHolder().is(TagKey.create(Registries.ENTITY_TYPE, Identifier.parse(entry.getKey().substring(1))))) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static ItemStack make(Set set, RandomSource random, String style) {
        List<Kind> kinds = new ArrayList<>(set.kinds());
        while (!kinds.isEmpty()) {
            Kind kind = pickKind(kinds, random);
            kinds.remove(kind);
            Map<String, Integer> heads = new HashMap<>();
            for (ModularTools.Module module : ModularTools.heads(kind.id(), style)) {
                Integer weight = set.metals().get(module.material());
                if (weight != null && weight > 0) {
                    heads.put(module.item(), weight);
                }
            }
            String headId = pick(heads, random);
            if (headId == null) {
                continue;
            }
            ItemStack tool = ModularTools.asTool(part(headId, set, random));
            java.util.Set<String> tried = new java.util.HashSet<>();
            boolean again = true;
            while (again) {
                again = false;
                for (ToolSlots.Slot slot : ToolSlots.all()) {
                    Choice choice = kind.parts().getOrDefault(slot.id(), set.parts().get(slot.id()));
                    if (choice == null || tried.contains(slot.id()) || !ModularTools.open(tool, slot.id())) {
                        continue;
                    }
                    tried.add(slot.id());
                    again = true;
                    ItemStack part = fitting(tool, slot.id(), choice, set, random);
                    if (part != null) {
                        tool = ModularTools.install(tool, slot.id(), part, old -> { });
                    }
                }
            }
            if (tool.isDamageableItem()) {
                float worn = set.wornMin() + random.nextFloat() * (set.wornMax() - set.wornMin());
                tool.setDamageValue(Math.min(tool.getMaxDamage() - 1, Math.round(tool.getMaxDamage() * worn)));
            }
            return tool;
        }
        return ItemStack.EMPTY;
    }
    private static ItemStack fitting(ItemStack tool, String slot, Choice choice, Set set, RandomSource random) {
        if (random.nextFloat() >= choice.chance()) {
            return null;
        }
        Map<String, Integer> fit = new HashMap<>();
        for (var entry : choice.items().entrySet()) {
            Identifier id = Identifier.tryParse(entry.getKey());
            if (id != null && BuiltInRegistries.ITEM.containsKey(id)
                    && ModularTools.fits(tool, slot, new ItemStack(BuiltInRegistries.ITEM.getValue(id)))) {
                fit.put(entry.getKey(), entry.getValue());
            }
        }
        String id = pick(fit, random);
        return id == null ? null : part(id, set, random);
    }

    private static ItemStack part(String id, Set set, RandomSource random) {
        ItemStack part = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
        Quality.set(part, set.qualityMin() + random.nextInt(Math.max(1, set.qualityMax() - set.qualityMin() + 1)));
        return part;
    }

    private static Kind pickKind(List<Kind> kinds, RandomSource random) {
        int total = 0;
        for (Kind kind : kinds) {
            total += kind.weight();
        }
        int roll = random.nextInt(Math.max(1, total));
        for (Kind kind : kinds) {
            roll -= kind.weight();
            if (roll < 0) {
                return kind;
            }
        }
        return kinds.get(0);
    }

    private static String pick(Map<String, Integer> weights, RandomSource random) {
        int total = 0;
        for (int weight : weights.values()) {
            total += weight;
        }
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (var entry : weights.entrySet()) {
            roll -= entry.getValue();
            if (roll < 0) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static Map<String, Integer> weights(JsonObject json) {
        Map<String, Integer> weights = new LinkedHashMap<>();
        for (var entry : json.entrySet()) {
            weights.put(entry.getKey(), entry.getValue().getAsInt());
        }
        return weights;
    }

    private static Map<String, Choice> choices(JsonObject json) {
        Map<String, Choice> choices = new HashMap<>();
        if (json == null) {
            return choices;
        }
        for (var entry : json.entrySet()) {
            JsonObject choice = entry.getValue().getAsJsonObject();
            choices.put(entry.getKey(), new Choice(choice.has("chance") ? choice.get("chance").getAsFloat() : 1.0F,
                    weights(choice.getAsJsonObject("items"))));
        }
        return choices;
    }

    static Set parse(JsonObject json) {
        List<Kind> kinds = new ArrayList<>();
        for (var entry : json.getAsJsonObject("kinds").entrySet()) {
            JsonElement value = entry.getValue();
            if (value.isJsonObject()) {
                JsonObject kind = value.getAsJsonObject();
                kinds.add(new Kind(entry.getKey(), kind.has("weight") ? kind.get("weight").getAsInt() : 1,
                        choices(kind.getAsJsonObject("parts"))));
            } else {
                kinds.add(new Kind(entry.getKey(), value.getAsInt(), Map.of()));
            }
        }
        int[] quality = {10, 40};
        if (json.has("quality")) {
            quality[0] = json.getAsJsonArray("quality").get(0).getAsInt();
            quality[1] = json.getAsJsonArray("quality").get(1).getAsInt();
        }
        float[] worn = {0.2F, 0.6F};
        if (json.has("worn")) {
            worn[0] = json.getAsJsonArray("worn").get(0).getAsFloat();
            worn[1] = json.getAsJsonArray("worn").get(1).getAsFloat();
        }
        Map<String, Float> mobs = new HashMap<>();
        if (json.has("mobs")) {
            for (var entry : json.getAsJsonObject("mobs").entrySet()) {
                mobs.put(entry.getKey(), entry.getValue().getAsFloat());
            }
        }
        return new Set(kinds, weights(json.getAsJsonObject("metals")), choices(json.getAsJsonObject("parts")),
                quality[0], quality[1], worn[0], worn[1], mobs, json.has("drop") ? json.get("drop").getAsFloat() : 0.1F,
                json.has("own") ? new Own(Identifier.parse(json.getAsJsonObject("own").get("arms").getAsString()),
                        json.getAsJsonObject("own").get("chance").getAsFloat()) : null);
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<Identifier, Set>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "arms");

        @Override
        protected Map<Identifier, Set> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<Identifier, Set> found = new LinkedHashMap<>();
            for (var file : resources.listResources("arms", path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                Identifier id = Identifier.fromNamespaceAndPath(file.getKey().getNamespace(),
                        path.substring("arms/".length(), path.length() - ".json".length()));
                try (Reader reader = file.getValue().openAsReader()) {
                    found.put(id, parse(JsonParser.parseReader(reader).getAsJsonObject()));
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad arms " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<Identifier, Set> loaded, ResourceManager resources, ProfilerFiller profiler) {
            SETS.clear();
            SETS.putAll(loaded);
        }
    }
}
