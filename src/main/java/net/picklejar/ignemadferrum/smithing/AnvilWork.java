package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * What hammering a piece on the anvil makes of it, from the data packs
 * ({@code data/<namespace>/smithing/anvil/<id>.json}): the piece (an item, or a #tag), what it becomes, and how many
 * good blows it takes (for a metal of hardness 1, by a fair hand); "cold": true for work done without heat. One
 * piece may be made into several forms (an ingot into a pick half or an axe blade): the smith picks the form in the
 * anvil's book, and it is kept on the piece.
 * <pre>
 * { "input": "minecraft:iron_ingot", "form": "pick_half", "result": "iaf:iron_pick_half", "count": 1, "strikes": 10 }
 * { "input": "minecraft:iron_ingot", "with": "iaf:iron_plate", ... }   (a massive head: the plate is taken from the smith's things as it is done)
 * </pre>
 */
public final class AnvilWork {
    private static final Map<String, List<Work>> WORKS = new LinkedHashMap<>();

    public static List<Work> works() {
        return WORKS.values().stream().flatMap(List::stream).toList();
    }

    private AnvilWork() {
    }

    // what hammering makes of a piece: from inputCount of the input, count (to countMax) of the result
    public record Work(String input, String form, int inputCount, String result, int count, int countMax, float strikes, boolean cold,
            String with, int withCount) {
        public ItemStack make() {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(result)), count);
        }

        // the result, its count by chance between the least and the most
        public ItemStack make(RandomSource random) {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(result)), count + random.nextInt(countMax - count + 1));
        }
    }

    // every form a piece can be hammered into (by its own id, or by a tag it is in)
    public static List<Work> all(ItemStack stack) {
        List<Work> works = data(stack);
        Work reforge = reforge(stack);
        if (reforge == null) {
            return works;
        }
        List<Work> all = new ArrayList<>(works);
        all.add(reforge);
        return all;
    }

    // re-forging: a forged head (a blade, an axe or hammer head) heated and beaten again with two or three nuggets of
    // its metal worked in at the end: its wear is gone, its grade starts from its own and may fall, stay or rise
    private static Work reforge(ItemStack stack) {
        // any forged part: a plate, a rod, an armour part shaped on the anvil, a head or a blade (not an ingot, nuggets,
        // nails, wire or chains: those are forged anew from the ingot)
        var metal = MailWork.metalOf(stack);
        if (metal == null || !metal.kind.forge) {
            return null;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String suffix = id.substring(4 + metal.id.length() + 1);
        ModularTools.Module module = ModularTools.of(stack);
        boolean head = module != null && module.slot().equals("head");
        boolean part = suffix.equals("plate") || suffix.equals("rod") || MailWork.isShapedPart(stack);
        if (!head && !part) {
            return null;
        }
        int nuggets = suffix.equals("plate") || suffix.equals("rod") ? 2 : 3;
        String result = metal.rustedFrom == null ? id : "iaf:" + metal.rustedFrom + "_" + suffix;
        if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse(result))) {
            result = id;
        }
        return new Work(id, "reforge", 1, result, 1, 1, Math.max(4, metal.strikes * 0.6F), false, metal.nugget(), nuggets);
    }

    private static List<Work> data(ItemStack stack) {
        if (stack.isEmpty()) {
            return List.of();
        }
        List<Work> found = WORKS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (found != null) {
            return found;
        }
        for (var entry : WORKS.entrySet()) {
            if (entry.getKey().startsWith("#") && stack.is(ItemTags.create(Identifier.parse(entry.getKey().substring(1))))) {
                return entry.getValue();
            }
        }
        return List.of();
    }

    // what a piece will be hammered into: the form picked for it, or the first; null if nothing
    public static Work of(ItemStack stack) {
        List<Work> works = all(stack);
        if (works.isEmpty()) {
            return null;
        }
        String form = stack.get(Smithing.FORM.get());
        for (Work work : works) {
            if (work.form().equals(form)) {
                return work;
            }
        }
        return works.get(0);
    }

    private static int least(JsonObject json) {
        if (!json.has("count")) {
            return 1;
        }
        return json.get("count").isJsonArray() ? json.getAsJsonArray("count").get(0).getAsInt() : json.get("count").getAsInt();
    }

    private static int most(JsonObject json) {
        if (!json.has("count")) {
            return 1;
        }
        return json.get("count").isJsonArray() ? json.getAsJsonArray("count").get(1).getAsInt() : json.get("count").getAsInt();
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, List<Work>>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_anvil");

        @Override
        protected Map<String, List<Work>> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, List<Work>> found = new LinkedHashMap<>();
            for (var file : resources.listResources("smithing/anvil", path -> path.getPath().endsWith(".json")).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    String result = json.get("result").getAsString();
                    Work work = new Work(json.get("input").getAsString(), json.has("form") ? json.get("form").getAsString() : result,
                            json.has("input_count") ? json.get("input_count").getAsInt() : 1, result, least(json), most(json),
                            json.get("strikes").getAsFloat(), json.has("cold") && json.get("cold").getAsBoolean(),
                            json.has("with") ? json.get("with").getAsString() : null, json.has("with_count") ? json.get("with_count").getAsInt() : 1);
                    found.computeIfAbsent(work.input(), k -> new ArrayList<>()).add(work);
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad anvil work " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, List<Work>> loaded, ResourceManager resources, ProfilerFiller profiler) {
            WORKS.clear();
            WORKS.putAll(loaded);
        }
    }
}
