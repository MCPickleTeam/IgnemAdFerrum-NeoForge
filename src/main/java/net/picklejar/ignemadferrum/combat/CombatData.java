package net.picklejar.ignemadferrum.combat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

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
        return json == null ? WeaponStats.UNARMED : WeaponStats.read(json);
    }

    /** Combat values of a worn piece; {@link ArmorStats#NONE} if it has none. */
    public static ArmorStats armor(ItemStack stack) {
        if (stack.isEmpty()) {
            return ArmorStats.NONE;
        }
        JsonObject json = find(armor, stack);
        return json == null ? ArmorStats.NONE : ArmorStats.read(json);
    }

    /** Whether the item has weapon values of its own (not the bare-hand default). */
    public static boolean isWeapon(ItemStack stack) {
        return !stack.isEmpty() && find(weapons, stack) != null;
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

    /** The set as sent to clients. */
    public static String serialized() {
        return serialized;
    }

    /** Takes the set sent by the server (client side). */
    public static void accept(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        set(entries(root.getAsJsonObject("weapons")), entries(root.getAsJsonObject("armor")));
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

    private static void set(List<Entry> newWeapons, List<Entry> newArmor) {
        weapons = List.copyOf(newWeapons);
        armor = List.copyOf(newArmor);
        weaponCache.clear();
        armorCache.clear();
        JsonObject root = new JsonObject();
        root.add("weapons", toJson(newWeapons));
        root.add("armor", toJson(newArmor));
        serialized = root.toString();
    }

    private static JsonObject toJson(List<Entry> entries) {
        JsonObject items = new JsonObject();
        for (Entry entry : entries) {
            items.add(entry.key(), entry.json());
        }
        return items;
    }

    /** Reads the combat data of all data packs (server side). */
    public static final class Loader extends SimplePreparableReloadListener<List<List<Entry>>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "combat_data");

        @Override
        protected List<List<Entry>> prepare(ResourceManager resources, ProfilerFiller profiler) {
            return List.of(read(resources, "combat/weapons"), read(resources, "combat/armor"));
        }

        @Override
        protected void apply(List<List<Entry>> loaded, ResourceManager resources, ProfilerFiller profiler) {
            set(loaded.get(0), loaded.get(1));
            IgnemAdFerrum.LOGGER.info("Combat data: " + loaded.get(0).size() + " weapon and "
                    + loaded.get(1).size() + " armour entries");
        }

        private static List<Entry> read(ResourceManager resources, String folder) {
            // later files override earlier ones for the same key
            Map<String, JsonObject> merged = new LinkedHashMap<>();
            var found = new java.util.TreeMap<>(resources.listResources(folder, path -> path.getPath().endsWith(".json")));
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
