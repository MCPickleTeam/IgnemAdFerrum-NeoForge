package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * What the millstone grinds, in the very form of Create's milling recipes, so a modpack with Create works both ways:
 * our recipes are {@code data/<namespace>/smithing/milling/<id>.json}, and any {@code create:milling} recipe in the
 * data packs is read too (as plain data: Create need not be there). Create's own millstone grinds our things by the
 * {@code create:milling} recipes we give (loaded only when Create is).
 * <pre>
 * { "type": "create:milling", "ingredients": [ { "tag": "minecraft:coals" } ], "processing_time": 100,
 *   "results": [ { "id": "iaf:charcoal_dust", "count": 2 }, { "id": "iaf:charcoal_dust", "chance": 0.5 } ] }
 * </pre>
 */
public final class Milling {
    private static final List<Grind> GRINDS = new ArrayList<>();

    public static List<Grind> all() {
        return List.copyOf(GRINDS);
    }

    private Milling() {
    }

    public record Result(String item, int count, float chance) {
    }

    // one grinding: what goes in (an item or a #tag), how long it takes (ticks), what comes out
    public record Grind(String input, int time, List<Result> results) {
        boolean takes(ItemStack stack) {
            return input.startsWith("#") ? stack.is(ItemTags.create(Identifier.parse(input.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(input);
        }

        // what one ground piece gives (by chance for the chancy ones)
        public List<ItemStack> roll(RandomSource random) {
            List<ItemStack> out = new ArrayList<>();
            for (Result result : results) {
                if (random.nextFloat() < result.chance()) {
                    out.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(result.item())), result.count()));
                }
            }
            return out;
        }
    }

    // how a stack is ground, or null
    public static Grind of(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (Grind grind : GRINDS) {
            if (grind.takes(stack)) {
                return grind;
            }
        }
        return null;
    }

    // a milling recipe in Create's form; null if its items are not in the game (Create absent)
    static Grind parse(JsonObject json) {
        JsonObject ingredient = json.getAsJsonArray("ingredients").get(0).getAsJsonObject();
        String input = ingredient.has("tag") ? "#" + ingredient.get("tag").getAsString() : ingredient.get("item").getAsString();
        if (!input.startsWith("#") && !BuiltInRegistries.ITEM.containsKey(Identifier.parse(input))) {
            return null;
        }
        List<Result> results = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray("results")) {
            JsonObject r = element.getAsJsonObject();
            String item = r.has("id") ? r.get("id").getAsString() : r.get("item").getAsString();
            if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse(item))) {
                return null;
            }
            results.add(new Result(item, r.has("count") ? r.get("count").getAsInt() : 1, r.has("chance") ? r.get("chance").getAsFloat() : 1.0F));
        }
        int time = json.has("processing_time") ? json.get("processing_time").getAsInt()
                : json.has("processingTime") ? json.get("processingTime").getAsInt() : 100;
        return new Grind(input, time, results);
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Grind>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_milling");

        @Override
        protected List<Grind> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Grind> found = new ArrayList<>();
            for (String folder : new String[] {"smithing/milling", "recipe"}) {
                for (var file : resources.listResources(folder, path -> path.getPath().endsWith(".json")).entrySet()) {
                    try (Reader reader = file.getValue().openAsReader()) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        if (folder.equals("recipe") && !(json.has("type") && json.get("type").getAsString().equals("create:milling"))) {
                            continue;
                        }
                        Grind grind = parse(json);
                        if (grind != null && found.stream().noneMatch(g -> g.input().equals(grind.input()))) {
                            found.add(grind);
                        }
                    } catch (Exception exception) {
                        if (folder.equals("smithing/milling")) {
                            IgnemAdFerrum.LOGGER.warn("Bad milling " + file.getKey() + ": " + exception.getMessage());
                        }
                    }
                }
            }
            return found;
        }

        @Override
        protected void apply(List<Grind> loaded, ResourceManager resources, ProfilerFiller profiler) {
            GRINDS.clear();
            GRINDS.addAll(loaded);
        }
    }
}
