package net.picklejar.epos.smithing;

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
import net.picklejar.epos.Epos;

public final class AnvilWork {
    private static final Map<String, List<Work>> WORKS = new LinkedHashMap<>();

    public static List<Work> works() {
        return WORKS.values().stream().flatMap(List::stream).toList();
    }

    private AnvilWork() {
    }

    public record Work(String input, String form, int inputCount, String result, int count, int countMax, float strikes, boolean cold,
            String with, int withCount, int scrap, int burnt, String refine) {
        public float strikes() {
            return SimpleSmithing.blows(strikes);
        }

        public ItemStack make() {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(result)), count);
        }

        public ItemStack make(RandomSource random) {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(result)), count + random.nextInt(countMax - count + 1));
        }
    }

    public static List<Work> all(ItemStack stack) {
        List<Work> all = new ArrayList<>(data(stack));
        if (Shaping.shapes(stack)) {
            for (Work work : Shaping.forms(stack)) {
                if (all.stream().noneMatch(own -> own.form().equals(work.form()))) {
                    all.add(work);
                }
            }
        }
        Work reforge = reforge(stack);
        if (reforge != null) {
            all.add(reforge);
        }
        return all;
    }

    private static Work reforge(ItemStack stack) {
        var metal = MailWork.metalOf(stack);
        if (metal == null || !metal.kind.forge) {
            return null;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String suffix = id.substring(id.indexOf(':') + 1 + metal.id.length() + 1);
        ModularTools.Module module = ModularTools.of(stack);
        boolean head = module != null && (module.slot().equals("head") || Amounts.base(id) > 0 && !module.slot().equals(ToolSlots.HANDLE));
        boolean part = suffix.equals("plate") || suffix.equals("rod") || MailWork.isShapedPart(stack);
        if (!head && !part) {
            return null;
        }
        float wear = stack.getOrDefault(Smithing.WEAR.get(), 0.0F);
        if (metal.rustedFrom == null && (!head || wear <= 0)) {
            return null;
        }
        String result = metal.rustedFrom == null ? id : "epos:" + metal.rustedFrom + "_" + suffix;
        if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse(result))) {
            result = id;
        }
        int nuggets = 2 + (int) Math.ceil(wear * Math.max(1, Amounts.base(result)));
        return new Work(id, "reforge", 1, result, 1, 1, Math.max(4, metal.strikes * (0.3F + 0.6F * Math.max(wear, 0.5F))), false, metal.nugget(), nuggets, 0, 0, null);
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

    public static List<Work> all(ItemStack stack, net.minecraft.world.entity.player.Player player) {
        return all(stack).stream().filter(work -> work.form().equals("reforge") || Shaping.forgeable(player, work)).toList();
    }

    public static Work of(ItemStack stack, net.minecraft.world.entity.player.Player player) {
        List<Work> works = all(stack, player);
        String form = stack.get(Smithing.FORM.get());
        for (Work work : works) {
            if (work.form().equals(form)) {
                return work;
            }
        }
        return works.isEmpty() ? null : works.get(0);
    }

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
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_anvil");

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
                            json.has("with") ? json.get("with").getAsString() : null, json.has("with_count") ? json.get("with_count").getAsInt() : 1,
                            json.has("scrap") ? json.get("scrap").getAsInt() : 0, json.has("burnt") ? json.get("burnt").getAsInt() : 0,
                            json.has("refine") ? json.get("refine").getAsString() : null);
                    found.computeIfAbsent(work.input(), k -> new ArrayList<>()).add(work);
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad anvil work " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, List<Work>> loaded, ResourceManager resources, ProfilerFiller profiler) {
            WORKS.clear();
            WORKS.putAll(loaded);
            Amounts.forget();
            Shaping.forget();
        }
    }
}
