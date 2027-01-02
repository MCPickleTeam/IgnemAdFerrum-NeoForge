package net.picklejar.epos.smithing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.catalog.items.MetalCatalog;

public final class ArmorRecipes {
    static final String METAL = "{metal}";

    public record Recipe(String kind, String from, int count, List<MailWork.Need> needs, String binding, String knowledge, int salvage) {
        static boolean ofMetal(MailWork.Need need) {
            return need.item().contains(METAL);
        }

        static String memory(MailWork.Need need) {
            return "body:" + need.item().substring(need.item().indexOf(METAL) + METAL.length() + 1);
        }
    }

    private static volatile Map<String, Recipe> recipes = Map.of();

    private ArmorRecipes() {
    }

    static void use(Map<String, Recipe> loaded) {
        recipes = Map.copyOf(loaded);
    }

    static Map<String, Recipe> all() {
        return recipes;
    }

    public static Recipe of(String kind) {
        return kind == null ? null : recipes.get(kind);
    }

    static List<Recipe> from(ItemStack part) {
        MetalCatalog metal = MailWork.metalOf(part);
        if (metal == null || !metal.kind.armour) {
            return List.of();
        }
        String suffix = MailWork.suffix(part);
        return recipes.values().stream().filter(recipe -> recipe.from().equals(suffix))
                .sorted(java.util.Comparator.comparingInt((Recipe recipe) -> MailWork.order(recipe.kind())).thenComparing(Recipe::kind)).toList();
    }

    static Recipe parse(String kind, JsonObject json) {
        List<MailWork.Need> needs = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray("needs")) {
            JsonObject need = element.getAsJsonObject();
            String item = need.get("item").getAsString();
            needs.add(new MailWork.Need(item, need.has("count") ? need.get("count").getAsInt() : 1, item.contains(METAL)));
        }
        return new Recipe(kind, json.get("from").getAsString(), json.has("count") ? json.get("count").getAsInt() : 1, List.copyOf(needs),
                json.has("binding") ? json.get("binding").getAsString() : "",
                json.has("knowledge") ? Identifier.parse(json.get("knowledge").getAsString()).toString() : MailWork.ARMOR + kind,
                json.has("salvage") ? json.get("salvage").getAsInt() : 0);
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, Recipe>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_armor");
        private static final String FOLDER = "smithing/armor";

        @Override
        protected Map<String, Recipe> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, Recipe> found = new TreeMap<>();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                String kind = path.substring(FOLDER.length() + 1, path.length() - 5);
                try (Reader reader = file.getValue().openAsReader()) {
                    found.put(kind, parse(kind, JsonParser.parseReader(reader).getAsJsonObject()));
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad armour recipe " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, Recipe> loaded, ResourceManager resources, ProfilerFiller profiler) {
            use(loaded);
        }
    }
}
