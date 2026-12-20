package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.knowledge.ItemRules;

public final class Amounts {
    public static final int INGOT = 9;
    private static final float ENOUGH = 0.75F;

    private record Amount(ItemRules.Rule rule, int metal) {
        int weight() {
            return rule.item().startsWith("#") ? 0 : rule.item().replace("*", "").length();
        }
    }

    private static volatile List<Amount> rules = List.of();
    private static final Map<Item, Integer> KNOWN = new ConcurrentHashMap<>();

    private Amounts() {
    }

    static void forget() {
        KNOWN.clear();
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    public static int base(String id) {
        return id.startsWith("#") ? 0 : base(item(id), 0);
    }

    public static int base(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        String origin = stack.get(Smithing.ORIGIN.get());
        return origin != null ? base(origin) : base(stack.getItem(), 0);
    }

    private static int base(Item item, int depth) {
        Integer known = KNOWN.get(item);
        if (known != null) {
            return known;
        }
        ItemStack stack = new ItemStack(item);
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        Amount best = null;
        for (Amount rule : rules) {
            if (rule.rule().matches(stack, id) && (best == null || rule.weight() > best.weight())) {
                best = rule;
            }
        }
        int found = best != null ? best.metal() : 0;
        if (found == 0 && depth < 5) {
            for (AnvilWork.Work work : AnvilWork.works()) {
                if (!work.result().equals(id) || work.cold() || work.input().startsWith("#")) {
                    continue;
                }
                int from = base(item(work.input()), depth + 1);
                if (from == 0) {
                    continue;
                }
                int metal = from * work.inputCount() + (work.with() == null ? 0 : base(item(work.with()), depth + 1) * work.withCount());
                found = each(metal, work.count(), work.scrap() + work.burnt());
                break;
            }
        }
        if (depth == 0) {
            KNOWN.put(item, found);
        }
        return found;
    }

    static int spent(AnvilWork.Work work) {
        return base(work.input()) * work.inputCount() + (work.with() == null ? 0 : base(work.with()) * work.withCount());
    }

    static int each(int metal, int count, int waste) {
        return Math.max(1, (metal - waste) / Math.max(1, count));
    }

    public static int one(ItemStack stack) {
        Integer own = stack.get(Smithing.AMOUNT.get());
        if (own != null) {
            return own;
        }
        int base = base(stack);
        return base == 0 ? 0 : left(base, stack.getOrDefault(Smithing.WEAR.get(), 0F));
    }

    static int left(int base, float wear) {
        return Math.max(1, Math.round(base * (1 - wear)));
    }

    public static int total(ItemStack stack) {
        return one(stack) * stack.getCount();
    }

    public static float missing(List<ItemStack> stacks) {
        float whole = 0;
        float lacking = 0;
        for (ItemStack stack : stacks) {
            int base = base(stack);
            if (base > 0 && !wears(stack)) {
                whole += base * stack.getCount();
                lacking += Math.max(0, base - one(stack)) * stack.getCount();
            }
        }
        return whole <= 0 ? 0 : lacking / whole;
    }

    public static boolean wears(ItemStack stack) {
        ModularTools.Module module = ModularTools.of(stack);
        return module != null && module.slot().equals(ToolSlots.HEAD) || MailWork.isShapedPart(stack);
    }

    public static void set(ItemStack stack, int metal) {
        stack.remove(Smithing.AMOUNT.get());
        stack.remove(Smithing.WEAR.get());
        int base = stack.has(Smithing.ORIGIN.get()) ? 0 : base(stack);
        if (metal < base && wears(stack)) {
            stack.set(Smithing.WEAR.get(), 1 - metal / (float) base);
        } else if (metal != base) {
            stack.set(Smithing.AMOUNT.get(), metal);
        }
    }

    public static void lose(ItemStack stack) {
        int one = one(stack);
        if (one > 1) {
            set(stack, one - 1);
        } else if (one == 1 && stack.getCount() > 1) {
            stack.shrink(1);
        }
    }

    static int units(int metal, int base, int count, int waste, boolean wears) {
        if (base <= 0) {
            return 0;
        }
        int whole = (int) Math.floor(metal / (base + waste / (float) Math.max(1, count)) + 1.0E-3F);
        return whole == 0 && wears && metal >= Math.ceil(base * ENOUGH) ? 1 : whole;
    }

    public static int units(AnvilWork.Work work, int metal) {
        ItemStack made = work.make();
        return Math.min(made.getMaxStackSize(), units(metal, base(made), work.count(), work.scrap() + work.burnt(), wears(made)));
    }

    public static int rest(AnvilWork.Work work, int metal, int made) {
        return Math.max(0, metal - base(work.make()) * made - Math.round(work.burnt() * made / (float) Math.max(1, work.count())));
    }

    public static ItemStack pieces(ItemStack from, int metal) {
        Metals.Metal kind = Metals.of(from);
        if (metal <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack nugget = nugget(kind);
        if (!nugget.isEmpty()) {
            nugget.setCount(Math.clamp(metal / Math.max(1, base(nugget)), 1, nugget.getMaxStackSize()));
            return nugget;
        }
        String origin = from.get(Smithing.ORIGIN.get());
        ItemStack rest = new ItemStack(origin != null ? item(origin) : from.getItem());
        set(rest, metal);
        return rest;
    }

    private static ItemStack nugget(Metals.Metal kind) {
        if (kind == null) {
            return ItemStack.EMPTY;
        }
        if (kind.nugget() != null) {
            return new ItemStack(item(kind.nugget()));
        }
        for (String id : kind.items()) {
            if (!id.startsWith("#") && base(id) == 1) {
                return new ItemStack(item(id));
            }
        }
        for (AnvilWork.Work work : AnvilWork.works()) {
            ItemStack made = work.make();
            if (!work.cold() && base(made) == 1 && work.count() == base(work.input()) && kind.equals(Metals.of(made))
                    && kind.equals(Metals.of(new ItemStack(item(work.input())))) && Shaping.target(work.form()) == null) {
                return made.copyWithCount(1);
            }
        }
        return ItemStack.EMPTY;
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Amount>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_amounts");

        @Override
        protected List<Amount> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Amount> found = new ArrayList<>();
            for (var file : resources.listResources("smithing/amounts", path -> path.getPath().endsWith(".json")).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    int metal = json.get("metal").getAsInt();
                    json.getAsJsonArray("items").forEach(item -> found.add(new Amount(new ItemRules.Rule(item.getAsString(), ""), metal)));
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad metal amount " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(List<Amount> loaded, ResourceManager resources, ProfilerFiller profiler) {
            rules = List.copyOf(loaded);
            forget();
        }
    }
}
