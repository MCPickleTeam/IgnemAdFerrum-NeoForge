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

    public record Action(String id, int order, Map<String, float[]> changes, Target.Spec target) {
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

    private static final Map<Identifier, List<AnvilWork.Work>> FORMS = new java.util.concurrent.ConcurrentHashMap<>();

    static void forget() {
        FORMS.clear();
    }

    public static List<AnvilWork.Work> forms(ItemStack piece) {
        Metals.Metal metal = Metals.of(piece);
        return metal == null ? List.of() : FORMS.computeIfAbsent(metal.id(), Shaping::formsOf);
    }

    private static List<AnvilWork.Work> formsOf(Identifier metal) {
        Map<String, AnvilWork.Work> found = new LinkedHashMap<>();
        for (AnvilWork.Work work : AnvilWork.works()) {
            if (work.cold() || work.input().startsWith("#") || !shapes.containsKey(work.form())) {
                continue;
            }
            Metals.Metal from = Metals.of(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(work.input()))));
            if (from != null && from.id().equals(metal)) {
                found.merge(work.form() + "|" + work.result(), work, (one, two) -> Amounts.spent(two) > Amounts.spent(one) ? two : one);
            }
        }
        return List.copyOf(found.values());
    }

    public static int most(ItemStack piece) {
        return forms(piece).stream().mapToInt(work -> Amounts.base(work.make())).reduce(3 * Amounts.INGOT, Math::max);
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

    public static String forging(String form) {
        return "iaf:forging/" + form;
    }

    private static ModularTools.Module headOf(AnvilWork.Work work) {
        ModularTools.Module made = ModularTools.of(work.make());
        return made != null && made.slot().equals(ToolSlots.HEAD) ? made : null;
    }

    public static int tier(String form) {
        Integer own = tiers.get(form);
        if (own != null) {
            return own;
        }
        for (AnvilWork.Work work : AnvilWork.works()) {
            ModularTools.Module head = work.form().equals(form) ? headOf(work) : null;
            if (head != null && !head.knowledge().isEmpty()) {
                return 3;
            }
        }
        return 2;
    }

    public static boolean recognized(net.minecraft.world.entity.player.Player player, AnvilWork.Work work) {
        if (net.picklejar.ignemadferrum.knowledge.Knowledge.off()) {
            return true;
        }
        ModularTools.Module head = headOf(work);
        if (head != null && !head.knowledge().isEmpty()) {
            return ModularTools.knowsPart(player, head);
        }
        int tier = tier(work.form());
        return tier <= 1 || tier == 2 && Forging.guesses(player, work.form()) >= Forging.needed();
    }

    public static String formOf(ItemStack stack) {
        AnvilWork.Work made = madeBy(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return made == null ? null : made.form();
    }

    public static boolean forgeable(net.minecraft.world.entity.player.Player player, AnvilWork.Work work) {
        if (!recognized(player, work)) {
            return false;
        }
        ModularTools.Module head = headOf(work);
        if (head == null) {
            return Making.canMake(player, work.make());
        }
        return head.knowledge().isEmpty() ? net.picklejar.ignemadferrum.knowledge.Knowledge.knows(player, forging(work.form()))
                : ModularTools.knowsPart(player, head);
    }

    public static Map<String, String> forgingIds() {
        Map<String, String> found = new java.util.HashMap<>();
        for (AnvilWork.Work work : AnvilWork.works()) {
            ModularTools.Module head = shapes.containsKey(work.form()) ? headOf(work) : null;
            if (head != null && head.knowledge().isEmpty()) {
                found.put(forging(work.form()), "iaf:smithing");
            }
        }
        return found;
    }

    public static String kindOf(String form) {
        for (AnvilWork.Work work : AnvilWork.works()) {
            ModularTools.Module head = work.form().equals(form) ? headOf(work) : null;
            if (head != null) {
                return head.kind();
            }
        }
        return form;
    }

    public static AnvilWork.Work matching(ServerPlayer player, ItemStack piece, boolean horn) {
        Map<String, Float> shape = shape(piece);
        if (shape == null) {
            return null;
        }
        int metal = Amounts.total(piece);
        String chosen = piece.get(Smithing.FORM.get());
        boolean led = chosen != null && !piece.has(Smithing.ACTION.get()) && shapes.containsKey(chosen);
        Comparator<AnvilWork.Work> aimed = Comparator.comparing(work -> !work.form().equals(chosen));
        return forms(piece).stream()
                .filter(work -> !led || work.form().equals(chosen))
                .filter(work -> Amounts.units(work, metal) > 0)
                .filter(work -> onHorn.contains(work.form()) == horn)
                .filter(work -> fits(shape, shapes.get(work.form())))
                .filter(work -> recognized(player, work))
                .min(aimed.thenComparingDouble(work -> span(shapes.get(work.form())))).orElse(null);
    }

    private static int single(ItemStack piece) {
        int metal = Amounts.total(piece);
        if (piece.getCount() > 1) {
            piece.setCount(1);
            Amounts.set(piece, metal);
        }
        return metal;
    }

    public static AnvilWork.Work guide(net.minecraft.world.entity.player.Player player, ItemStack piece) {
        String form = piece.get(Smithing.FORM.get());
        if (form == null || piece.has(Smithing.ACTION.get()) || !shapes.containsKey(form)) {
            return null;
        }
        return forms(piece).stream().filter(work -> work.form().equals(form) && forgeable(player, work)).findFirst().orElse(null);
    }

    static float off(Map<String, Float> shape, Map<String, float[]> target) {
        float sum = 0;
        for (var range : target.entrySet()) {
            sum += Math.abs((range.getValue()[0] + range.getValue()[1]) / 2 - shape.getOrDefault(range.getKey(), 0F));
        }
        return sum;
    }

    static Map<String, Float> toward(Map<String, Float> shape, Map<String, float[]> target, float step) {
        float off = off(shape, target);
        float share = off <= step ? 1 : step / off;
        Map<String, Float> found = new LinkedHashMap<>(shape);
        for (var range : target.entrySet()) {
            float now = shape.getOrDefault(range.getKey(), 0F);
            found.put(range.getKey(), now + ((range.getValue()[0] + range.getValue()[1]) / 2 - now) * share);
        }
        return found;
    }

    private static void stray(Map<String, Float> shape, float aim, RandomSource random) {
        if (aim < 0.3F) {
            shape.merge(VALUES.get(random.nextInt(VALUES.size())), (random.nextFloat() - 0.5F) * 6, Float::sum);
        }
        shape.replaceAll((key, value) -> Math.clamp(value, 0, 100));
    }

    public static void follow(ServerPlayer player, boolean horn, ItemStack piece, AnvilWork.Work work, float aim, float heat, float skill,
            float hardness, RandomSource random) {
        int metal = single(piece);
        Map<String, float[]> target = shapes.get(work.form());
        Map<String, Float> from = shape(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(work.input()))));
        float way = Math.max(30, from == null ? 0 : off(from, target));
        float blows = work.strikes() * (1.5F - 0.6F * skill) * Math.max(1, metal / (float) Math.max(1, Amounts.spent(work)));
        float force = (0.9F + random.nextFloat() * 0.2F) * (0.45F + 0.75F * aim) * (0.8F + 0.5F * skill) * heat / Math.max(0.2F, hardness);
        Map<String, Float> shape = toward(shape(piece), target, way / blows * force);
        float wander = Forging.wander(skill);
        for (var range : target.entrySet()) {
            float half = (range.getValue()[1] - range.getValue()[0]) / 2;
            shape.merge(range.getKey(), (random.nextFloat() * 2 - 1) * wander * half, Float::sum);
        }
        stray(shape, aim, random);
        piece.set(Smithing.SHAPE.get(), Map.copyOf(shape));
        look(player, horn, piece, shape);
    }

    public static void strike(ServerPlayer player, boolean horn, ItemStack piece, Action action, float aim, float heat, float skill, float hardness, RandomSource random) {
        int metal = single(piece);
        Map<String, Float> shape = new LinkedHashMap<>(shape(piece));
        float spread = Math.clamp(1.2F - aim, 0.15F, 1.0F);
        float power = heat * (0.85F + 0.3F * skill) / Math.clamp(hardness, 0.5F, 2.0F) / Math.max(1, metal / (float) Amounts.INGOT);
        for (var change : action.changes().entrySet()) {
            float[] range = change.getValue();
            float u = Math.clamp(0.5F + (random.nextFloat() - 0.5F) * 2 * spread, 0, 1);
            float delta = (range[0] + (range[1] - range[0]) * u) * power;
            shape.merge(change.getKey(), delta, Float::sum);
        }
        stray(shape, aim, random);
        piece.set(Smithing.SHAPE.get(), Map.copyOf(shape));
        look(player, horn, piece, shape);
    }

    public static ItemStack finish(ServerPlayer player, ItemStack piece, boolean horn, java.util.function.Consumer<ItemStack> rest) {
        Map<String, Float> shape = piece.get(Smithing.SHAPE.get());
        if (shape == null) {
            if (!piece.has(Smithing.WORK.get())) {
                piece.remove(Smithing.FORM.get());
                piece.remove(Smithing.ACTION.get());
            }
            return piece;
        }
        AnvilWork.Work work = matching(player, piece, horn);
        if (work == null) {
            return blank(piece, shape);
        }
        int metal = Amounts.total(piece);
        int made = Amounts.units(work, metal);
        ItemStack result = work.make().copyWithCount(made);
        Making.teach(player, List.of(result));
        Map<String, float[]> target = shapes.get(work.form());
        Quality.set(result, Forging.quality(player, piece, work.form(), shape, target, player.getRandom()));
        Forging.learn(player, work.form(), shape, target);
        if (piece.has(Smithing.PURITY.get())) {
            result.set(Smithing.PURITY.get(), piece.get(Smithing.PURITY.get()));
        }
        result.set(Smithing.CRAFT.get(), Forging.craft(piece));
        if (piece.has(Smithing.DICE.get())) {
            result.set(Smithing.DICE.get(), piece.get(Smithing.DICE.get()));
        }
        result.set(Smithing.FORMED.get(), Map.copyOf(shape));
        int used = Amounts.base(result) * made;
        if (metal < used) {
            Amounts.set(result, metal);
        }
        ModularTools.counted(piece, result);
        long now = player.level().getGameTime();
        Heat.set(result, Heat.of(piece, now), now);
        ItemStack left = Amounts.pieces(piece, Amounts.rest(work, metal, made));
        if (!left.isEmpty()) {
            Heat.set(left, Heat.of(piece, now), now);
            rest.accept(left);
        }
        reward(player, piece, result);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.picklejar.ignemadferrum.api.IafEvents.Forged(player, result, work.form()));
        return result;
    }

    static void reward(ServerPlayer player, ItemStack piece, ItemStack result) {
        int quality = Quality.of(result);
        Integer paid = piece.get(Smithing.PAID.get());
        double gain = Quality.xp(quality) - (paid == null ? 0 : Quality.xp(paid));
        if (gain > 0) {
            net.picklejar.ignemadferrum.skills.Skills.gain(player, net.picklejar.ignemadferrum.skills.Skill.SMITHING, gain);
        }
        result.set(Smithing.PAID.get(), paid == null ? quality : Math.max(paid, quality));
    }

    private static ItemStack blank(ItemStack piece, Map<String, Float> shape) {
        if (!piece.has(Smithing.AMOUNT.get()) && shape.equals(startOf(piece))) {
            ItemStack plain = piece.copy();
            plain.remove(Smithing.SHAPE.get());
            plain.remove(Smithing.SHOWN.get());
            ownModel(plain);
            return plain;
        }
        if (BuiltInRegistries.ITEM.getKey(piece.getItem()).getPath().equals("forged_blank")) {
            return piece;
        }
        Metals.Metal metal = Metals.of(piece);
        int amount = Amounts.total(piece);
        ItemStack blank = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "forged_blank")));
        blank.applyComponents(piece.getComponentsPatch());
        blank.remove(Smithing.FORMED.get());
        blank.set(Smithing.ORIGIN.get(), input(piece));
        Amounts.set(blank, amount);
        if (metal != null) {
            blank.set(Smithing.METAL.get(), metal.id().getPath());
        }
        var model = piece.get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
        if (model != null) {
            blank.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, model);
        }
        return blank;
    }

    public static void weld(ServerPlayer player, boolean horn, ItemStack piece, int added) {
        int metal = Amounts.total(piece) + added;
        boolean formed = piece.has(Smithing.SHAPE.get()) || piece.has(Smithing.FORMED.get()) || Amounts.wears(piece);
        Map<String, Float> shape = new LinkedHashMap<>(shape(piece));
        if (formed) {
            float share = added / (float) metal;
            var random = player.getRandom();
            shape.replaceAll((key, value) -> Math.clamp(value + (random.nextFloat() * 2 - 1) * 30F * share, 0F, 100F));
        }
        if (added >= Amounts.INGOT) {
            shape.merge("thickness", 20F * added / metal, (a, b) -> Math.min(100, a + b));
        }
        piece.setCount(1);
        piece.set(Smithing.SHAPE.get(), Map.copyOf(shape));
        Amounts.set(piece, metal);
        if (piece.has(Smithing.SHOWN.get())) {
            look(player, horn, piece, shape);
        }
    }

    public static float shown(ItemStack piece) {
        int own = piece.getOrDefault(Smithing.SHOWN.get(), Amounts.base(piece));
        int metal = Amounts.total(piece);
        return own <= 0 || metal <= 0 ? piece.getCount() : metal / (float) own;
    }

    private static void ownModel(ItemStack stack) {
        stack.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, stack.getItem().components().get(net.minecraft.core.component.DataComponents.ITEM_MODEL));
    }

    private static void look(ServerPlayer player, boolean horn, ItemStack blank, Map<String, Float> shape) {
        guess(player, horn, blank, shape);
        AnvilWork.Work reached = matching(player, blank, horn);
        if (reached != null) {
            Making.teach(player, List.of(reached.make()));
            AssemblyGuess.made(player, reached.make());
            ModularTools.Module head = headOf(reached);
            if (head != null && head.knowledge().isEmpty()) {
                net.picklejar.ignemadferrum.knowledge.Knowledge.grant(player, List.of(forging(reached.form())), "iaf:forging");
            }
        }
        AnvilWork.Work led = guide(player, blank);
        AnvilWork.Work nearest = led != null ? led : reached;
        boolean ready = nearest != null;
        float best = Float.MAX_VALUE;
        for (AnvilWork.Work work : forms(blank)) {
            if (ready || !recognized(player, work)) {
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
            blank.set(Smithing.SHOWN.get(), Amounts.base(nearest.make()));
            var model = nearest.make().get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
            if (model != null) {
                blank.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, model);
            }
        } else {
            blank.remove(Smithing.SHOWN.get());
            ownModel(blank);
        }
    }

    private static void guess(ServerPlayer player, boolean horn, ItemStack blank, Map<String, Float> shape) {
        int metal = Amounts.total(blank);
        List<String> guessed = blank.getOrDefault(Smithing.GUESSED.get(), List.of());
        for (AnvilWork.Work work : forms(blank)) {
            String form = work.form();
            if (tier(form) != 2 || guessed.contains(form) || recognized(player, work) || onHorn.contains(form) != horn
                    || Amounts.units(work, metal) <= 0 || !fits(shape, shapes.get(form))) {
                continue;
            }
            List<String> now = new java.util.ArrayList<>(guessed);
            now.add(form);
            guessed = List.copyOf(now);
            blank.set(Smithing.GUESSED.get(), guessed);
            Forging.guess(player, form, 1, Forging.needed(), BuiltInRegistries.ITEM.getKey(work.make().getItem()).toString());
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
                    json.has("order") ? json.get("order").getAsInt() : 100, ranges(json.getAsJsonObject("changes")),
                    Target.Spec.read(json.getAsJsonObject("target")))));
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
            forget();
        }
    }
}
