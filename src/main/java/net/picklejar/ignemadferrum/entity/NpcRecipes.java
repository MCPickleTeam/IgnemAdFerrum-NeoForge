package net.picklejar.ignemadferrum.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.equipment.Layering;

/**
 * Recipes for human-shaped folk: every such creature (a bandit now; leaders, soldiers, villagers to come, and an
 * addon's own) is the same body put together by a recipe, {@code data/<namespace>/npc/<id>.json}: which faces it may
 * have, how tall it may be, what it may wear place by place (each place a chance and weighted choices, cloth in the
 * colours of a palette, worn things more or less worn), what it may carry, and what it may drop. So no two come out
 * alike, and a new kind of folk is a new file.
 * <pre>
 * {
 *   "faces": { "prefix": "iaf:textures/entity/npc/face_", "count": 16 },
 *   "height": [0.93, 1.04],
 *   "palettes": { "drab": ["#6B4A2B", "#4E5A3A"] },
 *   "outfit": [
 *     { "slot": "shirt", "options": [ { "item": "iaf:linen_shirt", "weight": 3, "palette": "drab" } ] },
 *   ],
 *   "offhand": { "chance": 0.25, "options": [ { "item": "iaf:wooden_round_shield" } ] },
 *   "drops": { "layers": [0.22, 0.16, 0.12, 0.2], "weapon": 0.3 }
 * }
 * </pre>
 * Things that cannot be worn without their base (a helmet without a coif, mail without a shirt) are left off.
 */
public final class NpcRecipes {
    private static final Map<Identifier, Recipe> RECIPES = new HashMap<>();

    private NpcRecipes() {
    }

    public static Recipe get(Identifier id) {
        return RECIPES.get(id);
    }

    public static Map<Identifier, Recipe> all() {
        return Map.copyOf(RECIPES);
    }

    public record Spawn(net.minecraft.tags.TagKey<net.minecraft.world.level.biome.Biome> biomes, boolean sky, int maxNearby, int radius, int weight) {
    }

    // one choice for a place: a thing, how likely against the others, its colours, how worn
    record Option(String item, String arms, int weight, String palette, float wornMin, float wornMax) {
    }

    // a place: how likely it is filled at all, and the choices
    record Slot(EquipmentSlotKind kind, float chance, List<Option> options) {
    }

    // a recipe: faces, height, colours, the outfit place by place, weapons, drops
    public record Recipe(List<Identifier> faces, float heightMin, float heightMax, Map<String, List<Integer>> palettes,
            List<Slot> outfit, List<Option> weapons, float offhandChance, List<Option> offhand, float[] layerDrops,
            float weaponDrop, boolean hostile, boolean novice, double health, double speed, Spawn spawn) {

        // who comes out of it this time
        public Person roll(RandomSource random) {
            Identifier face = faces.isEmpty() ? null : faces.get(random.nextInt(faces.size()));
            float height = heightMin + random.nextFloat() * (heightMax - heightMin);
            Map<EquipmentSlotKind, ItemStack> worn = new EnumMap<>(EquipmentSlotKind.class);
            for (Slot slot : outfit) {
                if (random.nextFloat() < slot.chance()) {
                    Option option = pick(slot.options(), random);
                    if (option != null) {
                        worn.put(slot.kind(), make(option, random));
                    }
                }
            }
            // nothing without its base, from the skin out (a helmet with no coif under it is left off)
            for (int layer = 0; layer <= 3; layer++) {
                for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
                    ItemStack stack = worn.get(kind);
                    if (kind.layer != layer || stack == null) {
                        continue;
                    }
                    List<EquipmentSlotKind> bases = Layering.basesFor(kind, stack);
                    if (!bases.isEmpty() && bases.stream().noneMatch(worn::containsKey)) {
                        worn.remove(kind);
                    }
                }
            }
            Option weapon = pick(weapons, random);
            Option held = random.nextFloat() < offhandChance ? pick(offhand, random) : null;
            return new Person(face, height, worn, weapon == null ? ItemStack.EMPTY : make(weapon, random),
                    held == null ? ItemStack.EMPTY : make(held, random));
        }

        private ItemStack make(Option option, RandomSource random) {
            if (option.arms() != null) {
                return net.picklejar.ignemadferrum.smithing.Arms.make(Identifier.parse(option.arms()), random);
            }
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(option.item())));
            if (stack.isDamageableItem()) {
                float worn = option.wornMin() + random.nextFloat() * (option.wornMax() - option.wornMin());
                stack.setDamageValue((int) (stack.getMaxDamage() * worn));
            }
            List<Integer> colours = option.palette() == null ? null : palettes.get(option.palette());
            if (colours != null && !colours.isEmpty()) {
                stack.set(DataComponents.DYED_COLOR, new DyedItemColor(colours.get(random.nextInt(colours.size()))));
            }
            return stack;
        }

        private static Option pick(List<Option> options, RandomSource random) {
            int total = options.stream().mapToInt(Option::weight).sum();
            if (total <= 0) {
                return null;
            }
            int roll = random.nextInt(total);
            for (Option option : options) {
                roll -= option.weight();
                if (roll < 0) {
                    return option;
                }
            }
            return null;
        }
    }

    // one person as rolled: face, height (1 = a player's), what is worn where, the weapon
    public record Person(Identifier face, float height, Map<EquipmentSlotKind, ItemStack> worn, ItemStack weapon,
            ItemStack offhand) {
    }

    private static Recipe parse(JsonObject json) {
        List<Identifier> faces = new ArrayList<>();
        JsonElement facesJson = json.get("faces");
        if (facesJson != null && facesJson.isJsonObject()) {
            String prefix = facesJson.getAsJsonObject().get("prefix").getAsString();
            int count = facesJson.getAsJsonObject().get("count").getAsInt();
            for (int i = 0; i < count; i++) {
                faces.add(Identifier.parse(prefix + String.format(Locale.ROOT, "%02d", i) + ".png"));
            }
        } else if (facesJson != null && facesJson.isJsonArray()) {
            facesJson.getAsJsonArray().forEach(face -> faces.add(Identifier.parse(face.getAsString())));
        }
        float[] height = {1.0F, 1.0F};
        if (json.has("height")) {
            JsonArray h = json.getAsJsonArray("height");
            height = new float[] {h.get(0).getAsFloat(), h.get(1).getAsFloat()};
        }
        Map<String, List<Integer>> palettes = new HashMap<>();
        if (json.has("palettes")) {
            for (Map.Entry<String, JsonElement> palette : json.getAsJsonObject("palettes").entrySet()) {
                List<Integer> colours = new ArrayList<>();
                palette.getValue().getAsJsonArray().forEach(c -> colours.add(Integer.parseInt(c.getAsString().replace("#", ""), 16)));
                palettes.put(palette.getKey(), colours);
            }
        }
        List<Slot> outfit = new ArrayList<>();
        if (json.has("outfit")) {
            for (JsonElement element : json.getAsJsonArray("outfit")) {
                JsonObject slot = element.getAsJsonObject();
                EquipmentSlotKind kind = EquipmentSlotKind.valueOf(slot.get("slot").getAsString().toUpperCase(Locale.ROOT));
                float chance = slot.has("chance") ? slot.get("chance").getAsFloat() : 1.0F;
                outfit.add(new Slot(kind, chance, options(slot.getAsJsonArray("options"))));
            }
        }
        List<Option> weapons = json.has("weapons") ? options(json.getAsJsonArray("weapons")) : List.of();
        // the other hand (a shield): a chance, and the choices
        float offhandChance = 0;
        List<Option> offhand = List.of();
        if (json.has("offhand")) {
            JsonObject held = json.getAsJsonObject("offhand");
            offhandChance = held.has("chance") ? held.get("chance").getAsFloat() : 1.0F;
            offhand = options(held.getAsJsonArray("options"));
        }
        float[] layerDrops = {0, 0, 0, 0};
        float weaponDrop = 0;
        if (json.has("drops")) {
            JsonObject drops = json.getAsJsonObject("drops");
            if (drops.has("layers")) {
                JsonArray l = drops.getAsJsonArray("layers");
                for (int i = 0; i < Math.min(4, l.size()); i++) {
                    layerDrops[i] = l.get(i).getAsFloat();
                }
            }
            weaponDrop = drops.has("weapon") ? drops.get("weapon").getAsFloat() : 0;
        }
        Spawn spawn = null;
        if (json.has("spawn")) {
            JsonObject s = json.getAsJsonObject("spawn");
            spawn = new Spawn(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME, Identifier.parse(s.get("biomes").getAsString().replace("#", ""))),
                    s.has("sky") && s.get("sky").getAsBoolean(), s.has("max_nearby") ? s.get("max_nearby").getAsInt() : 4,
                    s.has("radius") ? s.get("radius").getAsInt() : 48, s.has("weight") ? s.get("weight").getAsInt() : 1);
        }
        return new Recipe(faces, height[0], height[1], palettes, outfit, weapons, offhandChance, offhand, layerDrops, weaponDrop,
                !json.has("attitude") || json.get("attitude").getAsString().equals("hostile"),
                json.has("skill") && json.get("skill").getAsString().equals("novice"),
                json.has("health") ? json.get("health").getAsDouble() : 20.0, json.has("speed") ? json.get("speed").getAsDouble() : 0.3, spawn);
    }

    private static List<Option> options(JsonArray array) {
        List<Option> options = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject option = element.getAsJsonObject();
            float min = 0.2F;
            float max = 0.65F;
            if (option.has("worn")) {
                JsonArray worn = option.getAsJsonArray("worn");
                min = worn.get(0).getAsFloat();
                max = worn.get(1).getAsFloat();
            }
            options.add(new Option(option.has("item") ? option.get("item").getAsString() : null,
                    option.has("arms") ? option.get("arms").getAsString() : null, option.has("weight") ? option.get("weight").getAsInt() : 1,
                    option.has("palette") ? option.get("palette").getAsString() : null, min, max));
        }
        return options;
    }

    // reads every recipe from the data packs (data/<namespace>/npc/<id>.json)
    public static final class Loader extends SimplePreparableReloadListener<Map<Identifier, Recipe>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "npc_recipes");

        @Override
        protected Map<Identifier, Recipe> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<Identifier, Recipe> found = new HashMap<>();
            for (var file : resources.listResources("npc", path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                Identifier id = Identifier.fromNamespaceAndPath(file.getKey().getNamespace(),
                        path.substring("npc/".length(), path.length() - ".json".length()));
                try (Reader reader = file.getValue().openAsReader()) {
                    found.put(id, parse(JsonParser.parseReader(reader).getAsJsonObject()));
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad npc recipe " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<Identifier, Recipe> loaded, ResourceManager resources, ProfilerFiller profiler) {
            RECIPES.clear();
            RECIPES.putAll(loaded);
            IgnemAdFerrum.LOGGER.info("NPC recipes: " + loaded.keySet());
        }
    }
}
