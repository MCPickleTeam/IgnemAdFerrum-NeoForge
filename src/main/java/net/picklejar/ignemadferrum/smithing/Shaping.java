package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.knowledge.ItemRules;

public final class Shaping {
    public static final List<String> VALUES = List.of("length", "width", "thickness", "edge", "point");

    public record Action(String id, int order, Map<String, float[]> changes) {
    }

    private record Stock(ItemRules.Rule rule, Map<String, Float> shape) {
    }

    private static volatile List<Stock> stocks = List.of();
    private static volatile List<Action> actions = List.of();
    private static volatile Map<String, Map<String, float[]>> shapes = Map.of();
    private static volatile Map<String, Integer> tiers = Map.of();
    private static volatile java.util.Set<String> onHorn = java.util.Set.of();

    public static boolean horn(String form) {
        return onHorn.contains(form);
    }

    private Shaping() {
    }

    public static List<Action> actions() {
        return actions;
    }

    public static Action action(String id) {
        return actions.stream().filter(action -> action.id().equals(id)).findFirst().orElse(null);
    }

    public static Map<String, float[]> target(String form) {
        return shapes.get(form);
    }

    public static String input(ItemStack piece) {
        String origin = piece.get(Smithing.ORIGIN.get());
        if (origin != null) {
            return origin;
        }
        String id = BuiltInRegistries.ITEM.getKey(piece.getItem()).toString();
        if (stock(piece, id) != null) {
            return id;
        }
        AnvilWork.Work made = madeBy(id);
        return made == null ? id : made.input();
    }

    private static AnvilWork.Work madeBy(String id) {
        return AnvilWork.works().stream().filter(work -> work.result().equals(id) && shapes.containsKey(work.form())).findFirst().orElse(null);
    }

    private static Stock stock(ItemStack stack, String id) {
        Stock best = null;
        for (Stock stock : stocks) {
            if (stock.rule().matches(stack, id) && (best == null || weight(stock) > weight(best))) {
                best = stock;
            }
        }
        return best;
    }

    private static Map<String, Float> middle(Map<String, float[]> target) {
        Map<String, Float> found = new LinkedHashMap<>();
        for (String value : VALUES) {
            float[] range = target.get(value);
            found.put(value, range == null ? 0F : (range[0] + range[1]) / 2);
        }
        return Map.copyOf(found);
    }

    public static Map<String, Float> shape(ItemStack piece) {
        Map<String, Float> stored = piece.get(Smithing.SHAPE.get());
        if (stored == null) {
            stored = piece.get(Smithing.FORMED.get());
        }
        if (stored != null) {
            return stored;
        }
        String own = BuiltInRegistries.ITEM.getKey(piece.getItem()).toString();
        Stock mine = piece.has(Smithing.ORIGIN.get()) ? null : stock(piece, own);
        if (mine != null) {
            return mine.shape();
        }
        AnvilWork.Work made = madeBy(own);
        if (made != null) {
            return middle(shapes.get(made.form()));
        }
        String id = input(piece);
        Stock best = stock(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))), id);
        return best == null ? null : best.shape();
    }

    private static int weight(Stock stock) {
        return stock.rule().item().replace("*", "").length();
    }

    public static List<AnvilWork.Work> forms(ItemStack piece) {
        String input = input(piece);
        return AnvilWork.works().stream().filter(work -> work.input().equals(input) && shapes.containsKey(work.form())).toList();
    }

    public static boolean shapes(ItemStack piece) {
        return shape(piece) != null && !forms(piece).isEmpty();
    }

    public static boolean fits(Map<String, Float> shape, Map<String, float[]> target) {
        for (var entry : target.entrySet()) {
            float value = shape.getOrDefault(entry.getKey(), 0F);
            if (value < entry.getValue()[0] || value > entry.getValue()[1]) {
                return false;
            }
        }
        return true;
    }

    public static float closeness(Map<String, Float> shape, Map<String, float[]> target) {
        float sum = 0;
        for (var entry : target.entrySet()) {
            float mid = (entry.getValue()[0] + entry.getValue()[1]) / 2;
            float half = Math.max(1, (entry.getValue()[1] - entry.getValue()[0]) / 2);
            sum += Math.min(1, Math.abs(shape.getOrDefault(entry.getKey(), 0F) - mid) / half);
        }
        return target.isEmpty() ? 1 : 1 - sum / target.size();
    }

    private static float span(Map<String, float[]> target) {
        float sum = 0;
        for (String value : VALUES) {
            float[] range = target.get(value);
            sum += range == null ? 100 : range[1] - range[0];
        }
        return sum;
    }

    private static boolean secret(ServerPlayer player, AnvilWork.Work work) {
        ModularTools.Module made = ModularTools.of(work.make());
        return made != null && made.slot().equals(ToolSlots.HEAD) && !ModularTools.knowsPart(player, made);
    }

    public static AnvilWork.Work matching(ServerPlayer player, ItemStack piece, int laid, boolean horn) {
        Map<String, Float> shape = shape(piece);
        if (shape == null) {
            return null;
        }
        return forms(piece).stream()
                .filter(work -> piece.getCount() >= work.inputCount() && (work.with() == null || laid >= work.withCount()))
                .filter(work -> onHorn.contains(work.form()) == horn)
                .filter(work -> fits(shape, shapes.get(work.form())))
                .filter(work -> !secret(player, work))
                .min(Comparator.comparingDouble(work -> span(shapes.get(work.form())))).orElse(null);
    }

    public static void strike(ItemStack piece, Action action, float aim, float heat, float skill, float hardness, RandomSource random) {
        Map<String, Float> shape = new LinkedHashMap<>(shape(piece));
        float spread = Math.clamp(1.2F - aim, 0.15F, 1.0F);
        float power = heat * (0.85F + 0.3F * skill) / Math.clamp(hardness, 0.5F, 2.0F);
        for (var change : action.changes().entrySet()) {
            float[] range = change.getValue();
            float u = Math.clamp(0.5F + (random.nextFloat() - 0.5F) * 2 * spread, 0, 1);
            float delta = (range[0] + (range[1] - range[0]) * u) * power;
            shape.merge(change.getKey(), delta, Float::sum);
        }
        if (aim < 0.3F) {
            String stray = VALUES.get(random.nextInt(VALUES.size()));
            shape.merge(stray, (random.nextFloat() - 0.5F) * 6, Float::sum);
        }
        shape.replaceAll((key, value) -> Math.clamp(value, 0, 100));
        piece.set(Smithing.SHAPE.get(), Map.copyOf(shape));
        look(piece, shape);
    }

    public static ItemStack finish(ServerPlayer player, ItemStack piece, int laid, boolean horn, Runnable takeWith) {
        Map<String, Float> shape = piece.get(Smithing.SHAPE.get());
        if (shape == null) {
            return piece;
        }
        AnvilWork.Work work = matching(player, piece, laid, horn);
        if (work == null) {
            return blank(piece, shape);
        }
        if (work.with() != null) {
            takeWith.run();
        }
        RandomSource random = player.getRandom();
        ItemStack result = work.make(random);
        Making.teach(player, List.of(result));
        float close = closeness(shape, shapes.get(work.form()));
        Quality.set(result, Math.min(Quality.of(piece), Math.round(70 + 30 * close)));
        result.set(Smithing.FORMED.get(), Map.copyOf(shape));
        if (piece.has(Smithing.WEAR.get())) {
            result.set(Smithing.WEAR.get(), piece.get(Smithing.WEAR.get()));
        }
        ModularTools.counted(piece, result);
        Heat.set(result, Heat.of(piece, player.level().getGameTime()), player.level().getGameTime());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.picklejar.ignemadferrum.api.IafEvents.Forged(player, result, work.form()));
        return result;
    }

    private static ItemStack blank(ItemStack piece, Map<String, Float> shape) {
        if (shape.equals(startOf(piece))) {
            ItemStack plain = piece.copy();
            plain.remove(Smithing.SHAPE.get());
            ownModel(plain);
            return plain;
        }
        if (BuiltInRegistries.ITEM.getKey(piece.getItem()).getPath().equals("forged_blank")) {
            look(piece, shape);
            return piece;
        }
        Metals.Metal metal = Metals.of(piece);
        ItemStack blank = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "forged_blank")), piece.getCount());
        blank.applyComponents(piece.getComponentsPatch());
        blank.remove(Smithing.FORMED.get());
        blank.set(Smithing.ORIGIN.get(), input(piece));
        if (metal != null) {
            blank.set(Smithing.METAL.get(), metal.id().getPath());
        }
        look(blank, shape);
        return blank;
    }

    private static void ownModel(ItemStack stack) {
        stack.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, stack.getItem().components().get(net.minecraft.core.component.DataComponents.ITEM_MODEL));
    }

    private static void look(ItemStack blank, Map<String, Float> shape) {
        AnvilWork.Work nearest = null;
        float best = Float.MAX_VALUE;
        for (AnvilWork.Work work : forms(blank)) {
            if (tiers.getOrDefault(work.form(), 0) != 1) {
                continue;
            }
            float off = 0;
            for (var range : shapes.get(work.form()).entrySet()) {
                float value = shape.getOrDefault(range.getKey(), 0F);
                off += Math.max(0, range.getValue()[0] - value) + Math.max(0, value - range.getValue()[1]);
            }
            if (off < best) {
                best = off;
                nearest = work;
            }
        }
        if (nearest != null) {
            var model = nearest.make().get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
            if (model != null) {
                blank.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, model);
            }
        } else {
            ownModel(blank);
        }
    }

    private static Map<String, Float> startOf(ItemStack piece) {
        ItemStack plain = piece.copy();
        plain.remove(Smithing.SHAPE.get());
        if (!plain.has(Smithing.FORMED.get()) && !plain.has(Smithing.ORIGIN.get()) && stock(plain, BuiltInRegistries.ITEM.getKey(plain.getItem()).toString()) == null) {
            return null;
        }
        return shape(plain);
    }

    private static Map<String, Float> values(JsonObject json) {
        Map<String, Float> found = new LinkedHashMap<>();
        for (String value : VALUES) {
            found.put(value, json.has(value) ? json.get(value).getAsFloat() : 0F);
        }
        return Map.copyOf(found);
    }

    private static Map<String, float[]> ranges(JsonObject json) {
        Map<String, float[]> found = new LinkedHashMap<>();
        for (String key : json.keySet()) {
            if (json.get(key).isJsonArray()) {
                var array = json.getAsJsonArray(key);
                found.put(key, new float[] {array.get(0).getAsFloat(), array.get(1).getAsFloat()});
            }
        }
        return found;
    }

    public static final class Loader extends SimplePreparableReloadListener<Object[]> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_shaping");

        @Override
        protected Object[] prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Stock> stock = new ArrayList<>();
            List<Action> action = new ArrayList<>();
            Map<String, Map<String, float[]>> shape = new HashMap<>();
            read(resources, "smithing/stock", (id, json) -> json.getAsJsonArray("items")
                    .forEach(item -> stock.add(new Stock(new ItemRules.Rule(item.getAsString(), id), values(json.getAsJsonObject("shape"))))));
            read(resources, "smithing/actions", (id, json) -> action.add(new Action(id,
                    json.has("order") ? json.get("order").getAsInt() : 100, ranges(json.getAsJsonObject("changes")))));
            Map<String, Integer> tier = new HashMap<>();
            java.util.Set<String> horn = new java.util.HashSet<>();
            read(resources, "smithing/shapes", (id, json) -> {
                shape.put(id, ranges(json));
                if (json.has("tier")) {
                    tier.put(id, json.get("tier").getAsInt());
                }
                if (json.has("on") && json.get("on").getAsString().equals("horn")) {
                    horn.add(id);
                }
            });
            action.sort(Comparator.comparingInt(Action::order).thenComparing(Action::id));
            return new Object[] {stock, action, shape, tier, horn};
        }

        private static void read(ResourceManager resources, String folder, java.util.function.BiConsumer<String, JsonObject> into) {
            resources.listResources(folder, path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    String path = file.getPath();
                    into.accept(path.substring(folder.length() + 1, path.length() - 5), JsonParser.parseReader(reader).getAsJsonObject());
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad shaping data " + file + ": " + exception.getMessage());
                }
            });
        }

        @Override
        @SuppressWarnings("unchecked")
        protected void apply(Object[] loaded, ResourceManager resources, ProfilerFiller profiler) {
            stocks = List.copyOf((List<Stock>) loaded[0]);
            actions = List.copyOf((List<Action>) loaded[1]);
            shapes = Map.copyOf((Map<String, Map<String, float[]>>) loaded[2]);
            tiers = Map.copyOf((Map<String, Integer>) loaded[3]);
            onHorn = java.util.Set.copyOf((java.util.Set<String>) loaded[4]);
        }
    }
}
