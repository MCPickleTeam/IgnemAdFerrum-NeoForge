package net.picklejar.epos.entity;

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
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.behavior.Behavior;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.equipment.Layering;
import net.picklejar.epos.skills.Build;
import org.jspecify.annotations.Nullable;

public final class NpcRecipes {
    private static final Map<Identifier, Recipe> RECIPES = new HashMap<>();
    private static volatile Set<Identifier> lands = Set.of();

    private NpcRecipes() {
    }

    public static Recipe get(Identifier id) {
        return RECIPES.get(id);
    }

    public static boolean land(Identifier land) {
        return lands.contains(land);
    }

    public static @Nullable Identifier local(Identifier land, Identifier profession) {
        Identifier id = NpcParents.id(land, profession);
        return RECIPES.containsKey(id) ? id : null;
    }

    public static Identifier graded(Identifier kind, RandomSource random) {
        Recipe recipe = RECIPES.get(kind);
        if (recipe == null || recipe.mastery().others().isEmpty()) {
            return kind;
        }
        int roll = random.nextInt(recipe.mastery().weight() + recipe.mastery().others().values().stream().mapToInt(Integer::intValue).sum());
        for (Map.Entry<Identifier, Integer> other : recipe.mastery().others().entrySet()) {
            roll -= other.getValue();
            if (roll < 0 && RECIPES.containsKey(other.getKey())) {
                return other.getKey();
            }
        }
        return kind;
    }

    public static Map<Identifier, Recipe> all() {
        return Map.copyOf(RECIPES);
    }

    public record Spawn(net.minecraft.tags.TagKey<net.minecraft.world.level.biome.Biome> biomes, boolean sky, int maxNearby, int radius, int weight) {
    }

    public record Fear(List<String> whom, double within) {
        private static Fear parse(JsonObject json) {
            List<String> whom = new ArrayList<>();
            json.getAsJsonArray("entities").forEach(one -> whom.add(one.getAsString()));
            return new Fear(List.copyOf(whom), json.has("within") ? json.get("within").getAsDouble() : 14.0);
        }

        boolean of(LivingEntity who) {
            return whom.stream().anyMatch(name -> name.startsWith("#")
                    ? who.typeHolder().is(TagKey.create(Registries.ENTITY_TYPE, Identifier.parse(name.substring(1))))
                    : who.typeHolder().is(Identifier.parse(name)));
        }
    }

    public record Mastery(int rank, float purse, int weight, Map<Identifier, Integer> others) {
        private static Mastery parse(JsonObject json) {
            Map<Identifier, Integer> others = new java.util.TreeMap<>();
            if (json.has("others")) {
                json.getAsJsonObject("others").entrySet().forEach(one -> others.put(Identifier.parse(one.getKey()), one.getValue().getAsInt()));
            }
            return new Mastery(json.has("rank") ? json.get("rank").getAsInt() : 1, json.has("purse") ? json.get("purse").getAsFloat() : 1,
                    json.has("weight") ? json.get("weight").getAsInt() : 1, java.util.Collections.unmodifiableMap(others));
        }
    }

    record Option(String item, String arms, int weight, String palette, float wornMin, float wornMax, List<String> parts) {
    }

    record Slot(EquipmentSlotKind kind, float chance, List<Option> options) {
    }

    public record Recipe(List<Identifier> faces, float heightMin, float heightMax, Map<String, List<Integer>> palettes,
            List<Slot> outfit, List<Option> weapons, float offhandChance, List<Option> offhand, float[] layerDrops,
            float weaponDrop, Identifier behavior, boolean novice, double health, double speed, Spawn spawn, @Nullable Fear fear,
            @Nullable Identifier faction, float worth, Map<Identifier, Double> attributes, boolean outlaw, Identifier dialogue, @Nullable Identifier trade,
            Build.Ranges levels, @Nullable String title, Mastery mastery) {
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
                    held == null ? ItemStack.EMPTY : make(held, random), levels.roll(random));
        }

        public ItemStack piece(Set<String> places, RandomSource random) {
            List<Slot> fit = outfit.stream().filter(slot -> slot.chance() > 0 && places.contains(slot.kind().ghost())).toList();
            float roll = random.nextFloat() * (float) fit.stream().mapToDouble(Slot::chance).sum();
            for (Slot slot : fit) {
                roll -= slot.chance();
                if (roll < 0) {
                    Option option = pick(slot.options(), random);
                    return option == null ? ItemStack.EMPTY : make(option, random);
                }
            }
            return ItemStack.EMPTY;
        }

        private ItemStack make(Option option, RandomSource random) {
            if (option.arms() != null) {
                return net.picklejar.epos.smithing.Arms.make(Identifier.parse(option.arms()), random, faction);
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
            for (String part : option.parts()) {
                var upgrade = net.picklejar.epos.smithing.Upgrades.byId(part);
                if (upgrade != null) {
                    net.picklejar.epos.smithing.Upgrades.apply(upgrade, stack);
                }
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

    public record Person(Identifier face, float height, Map<EquipmentSlotKind, ItemStack> worn, ItemStack weapon,
            ItemStack offhand, Build build) {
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
        float[] height = {0.98F, 1.02F};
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
                behavior(json),
                json.has("skill") && json.get("skill").getAsString().equals("novice"),
                json.has("health") ? json.get("health").getAsDouble() : 20.0, json.has("speed") ? json.get("speed").getAsDouble() : 0.3, spawn,
                json.has("fears") ? Fear.parse(json.getAsJsonObject("fears")) : null,
                json.has("faction") ? Identifier.parse(json.get("faction").getAsString()) : null,
                json.has("worth") ? json.get("worth").getAsFloat() : 10.0F, attributes(json),
                json.has("outlaw") && json.get("outlaw").getAsBoolean(),
                json.has("dialogue") ? Identifier.parse(json.get("dialogue").getAsString()) : net.picklejar.epos.talk.Dialogue.COMMON,
                json.has("trade") ? Identifier.parse(json.get("trade").getAsString()) : null,
                Build.Ranges.parse(json.getAsJsonObject("levels")), json.has("title") ? json.get("title").getAsString() : null, Mastery.parse(json));
    }

    private static Identifier behavior(JsonObject json) {
        if (json.has("behavior")) {
            return Identifier.parse(json.get("behavior").getAsString());
        }
        return !json.has("attitude") || json.get("attitude").getAsString().equals("hostile") ? Behavior.BANDIT : Behavior.NEUTRAL;
    }

    private static Map<Identifier, Double> attributes(JsonObject json) {
        Map<Identifier, Double> attributes = new HashMap<>();
        if (json.has("attributes")) {
            json.getAsJsonObject("attributes").entrySet().forEach(entry -> attributes.put(Identifier.parse(entry.getKey()), entry.getValue().getAsDouble()));
        }
        return Map.copyOf(attributes);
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
                    option.has("palette") ? option.get("palette").getAsString() : null, min, max,
                    option.has("parts") ? option.getAsJsonArray("parts").asList().stream().map(one -> Identifier.parse(one.getAsString()).toString()).toList() : List.of()));
        }
        return options;
    }

    record Loaded(Map<Identifier, Recipe> recipes, Set<Identifier> lands) {
    }

    public static final class Loader extends SimplePreparableReloadListener<Loaded> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "npc_recipes");

        @Override
        protected Loaded prepare(ResourceManager resources, ProfilerFiller profiler) {
            NpcParents parts = new NpcParents(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
            Map<String, Map<Identifier, JsonObject>> folders = Map.of("land/", parts.lands(), "profession/", parts.professions(), "gear/", parts.gear());
            for (var file : resources.listResources("npc", path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                String name = path.substring("npc/".length(), path.length() - ".json".length());
                String folder = folders.keySet().stream().filter(name::startsWith).findFirst().orElse("");
                Identifier id = Identifier.fromNamespaceAndPath(file.getKey().getNamespace(), name.substring(folder.length()));
                try (Reader reader = file.getValue().openAsReader()) {
                    folders.getOrDefault(folder, parts.people()).put(id, JsonParser.parseReader(reader).getAsJsonObject());
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad npc recipe " + file.getKey() + ": " + exception.getMessage());
                }
            }
            Map<Identifier, Recipe> found = new HashMap<>();
            for (Map.Entry<Identifier, JsonObject> person : parts.all().entrySet()) {
                try {
                    found.put(person.getKey(), parse(person.getValue()));
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad npc recipe " + person.getKey() + ": " + exception.getMessage());
                }
            }
            return new Loaded(found, Set.copyOf(parts.lands().keySet()));
        }

        @Override
        protected void apply(Loaded loaded, ResourceManager resources, ProfilerFiller profiler) {
            RECIPES.clear();
            RECIPES.putAll(loaded.recipes());
            lands = loaded.lands();
            Epos.LOGGER.info("NPC recipes: " + loaded.recipes().size() + " people of " + loaded.lands().size() + " lands");
        }
    }
}
