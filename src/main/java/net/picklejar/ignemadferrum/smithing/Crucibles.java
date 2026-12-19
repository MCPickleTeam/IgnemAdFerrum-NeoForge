package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class Crucibles {
    public static final int PER_INGOT = 3;
    public static final int CAPACITY = 9;
    public static final int CEMENT_PIECES = 4;
    public static final float CEMENT_HEAT = 900.0F;
    private static final String DUST = "iaf:charcoal_dust";
    private static final Map<String, Melt> MELTS = new HashMap<>();
    private static final Map<String, Cement> CEMENTS = new HashMap<>();

    public record Melt(String input, int units, float melts, String result) {
    }

    public record Cement(String input, String result, int ticks) {
    }

    public record Alloy(String id, String result, float melts, Map<String, float[]> parts) {
    }

    private static final Map<String, Alloy> ALLOYS = new HashMap<>();

    public static List<Melt> melts() {
        return List.copyOf(MELTS.values());
    }

    public static List<Cement> cements() {
        return List.copyOf(CEMENTS.values());
    }

    public static List<Alloy> alloys() {
        return List.copyOf(ALLOYS.values());
    }

    public static java.util.List<net.picklejar.ignemadferrum.api.IafSmithing.Alloy> alloysForApi() {
        java.util.List<net.picklejar.ignemadferrum.api.IafSmithing.Alloy> out = new java.util.ArrayList<>();
        for (Alloy alloy : ALLOYS.values()) {
            Map<String, net.picklejar.ignemadferrum.api.IafSmithing.Share> parts = new java.util.LinkedHashMap<>();
            alloy.parts().forEach((metal, share) -> parts.put(metal, new net.picklejar.ignemadferrum.api.IafSmithing.Share(share[0], share[1])));
            out.add(new net.picklejar.ignemadferrum.api.IafSmithing.Alloy(alloy.id(), alloy.result(), alloy.melts(), Map.copyOf(parts)));
        }
        return java.util.List.copyOf(out);
    }

    private Crucibles() {
    }

    public static class CrucibleItem extends Item {
        public final boolean cementation;
        public final boolean brittle;

        public CrucibleItem(Item.Properties properties, boolean cementation, boolean brittle) {
            super(properties);
            this.cementation = cementation;
            this.brittle = brittle;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
                TooltipFlag flag) {
            List<ItemStack> charge = charge(stack);
            for (ItemStack piece : charge) {
                tooltip.accept(Component.literal(" " + piece.getCount() + " × ").append(piece.getHoverName()).withColor(0xA0A0A0));
            }
            describe(stack, tooltip);
            if (Boolean.TRUE.equals(stack.get(Smithing.MOLTEN.get()))) {
                tooltip.accept(Component.translatable("smithing.iaf.crucible_molten").withColor(0xFF9A3A));
            }
            Smithing.describe(stack, tooltip, flag.isAdvanced());
        }
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof CrucibleItem;
    }

    public static List<ItemStack> charge(ItemStack crucible) {
        ItemContainerContents contents = crucible.get(Smithing.CHARGE.get());
        List<ItemStack> list = new ArrayList<>();
        if (contents != null) {
            contents.nonEmptyItemCopyStream().forEach(list::add);
        }
        return list;
    }

    private static void setCharge(ItemStack crucible, List<ItemStack> charge) {
        if (charge.isEmpty()) {
            crucible.remove(Smithing.CHARGE.get());
            crucible.remove(Smithing.MOLTEN.get());
            crucible.remove(Smithing.CEMENTED.get());
        } else {
            crucible.set(Smithing.CHARGE.get(), ItemContainerContents.fromItems(charge));
        }
    }

    private static Melt melt(ItemStack stack) {
        return melt(id(stack), 0);
    }

    private static Melt melt(String id, int depth) {
        Melt own = MELTS.get(id);
        if (own != null || depth > 4) {
            return own;
        }
        for (AnvilWork.Work work : AnvilWork.works()) {
            if (!work.result().equals(id) || work.cold()) {
                continue;
            }
            Melt from = melt(work.input(), depth + 1);
            if (from == null) {
                continue;
            }
            int units = from.units() * work.inputCount();
            Melt with = work.with() == null ? null : melt(work.with(), depth + 1);
            if (with != null) {
                units += with.units() * work.withCount();
            }
            return new Melt(id, Math.max(1, units / Math.max(1, work.count())), from.melts(), from.result());
        }
        return null;
    }

    private static String id(ItemStack stack) {
        String origin = stack.get(Smithing.ORIGIN.get());
        if (origin != null) {
            return origin;
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static int units(List<ItemStack> charge) {
        int units = 0;
        for (ItemStack piece : charge) {
            Melt melt = melt(piece);
            units += melt == null ? 0 : melt.units() * piece.getCount();
        }
        return units;
    }

    private static Map<String, Integer> metals(List<ItemStack> charge) {
        Map<String, Integer> metals = new LinkedHashMap<>();
        for (ItemStack piece : charge) {
            Melt melt = melt(piece);
            if (melt != null) {
                metals.merge(melt.result(), melt.units() * piece.getCount(), Integer::sum);
            }
        }
        return metals;
    }

    private static float melts(List<ItemStack> charge) {
        float melts = 0;
        for (ItemStack piece : charge) {
            Melt melt = melt(piece);
            melts = melt == null ? melts : Math.max(melts, melt.melts());
        }
        return melts;
    }

    private static Alloy alloy(Map<String, Integer> metals) {
        int total = metals.values().stream().mapToInt(Integer::intValue).sum();
        for (Alloy alloy : ALLOYS.values()) {
            if (!alloy.parts().keySet().equals(metals.keySet())) {
                continue;
            }
            boolean fits = true;
            for (var part : alloy.parts().entrySet()) {
                float share = metals.get(part.getKey()) / (float) total;
                fits &= share >= part.getValue()[0] - 1e-4F && share <= part.getValue()[1] + 1e-4F;
            }
            if (fits) {
                return alloy;
            }
        }
        return null;
    }

    private static Melt metal(List<ItemStack> charge) {
        Map<String, Integer> metals = metals(charge);
        if (metals.isEmpty()) {
            return null;
        }
        if (metals.size() == 1) {
            String result = metals.keySet().iterator().next();
            return new Melt(result, 3, melts(charge), result);
        }
        Alloy alloy = alloy(metals);
        return alloy == null ? null : new Melt(alloy.result(), 3, alloy.melts(), alloy.result());
    }

    public static void describe(ItemStack crucible, Consumer<Component> tooltip) {
        Map<String, Integer> metals = metals(charge(crucible));
        if (metals.size() < 2) {
            return;
        }
        int total = metals.values().stream().mapToInt(Integer::intValue).sum();
        for (var metal : metals.entrySet()) {
            ItemStack ingot = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(metal.getKey())));
            tooltip.accept(Component.literal(" " + Math.round(100.0F * metal.getValue() / total) + "% ").append(ingot.getHoverName()).withColor(0xC0B090));
        }
        Alloy alloy = alloy(metals);
        tooltip.accept(alloy != null
                ? Component.translatable("smithing.iaf.alloy_makes", new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(alloy.result()))).getHoverName())
                        .withColor(0x9AD07A)
                : Component.translatable("smithing.iaf.alloy_none").withColor(0xD07A6A));
    }

    public static boolean add(ItemStack crucible, ItemStack item) {
        if (!(crucible.getItem() instanceof CrucibleItem kind) || Boolean.TRUE.equals(crucible.get(Smithing.MOLTEN.get()))) {
            return false;
        }
        List<ItemStack> charge = charge(crucible);
        String what = id(item);
        if (kind.cementation) {
            int iron = 0;
            int dust = 0;
            for (ItemStack piece : charge) {
                if (id(piece).equals(DUST)) {
                    dust += piece.getCount();
                } else {
                    iron += piece.getCount();
                }
            }
            boolean ok = what.equals(DUST) ? dust < CEMENT_PIECES : CEMENTS.containsKey(what) && iron < CEMENT_PIECES;
            if (!ok) {
                return false;
            }
        } else {
            Melt melt = melt(item);
            if (melt == null || units(charge) + melt.units() > CAPACITY) {
                return false;
            }
        }
        merge(charge, item.copyWithCount(1));
        setCharge(crucible, charge);
        return true;
    }

    private static void merge(List<ItemStack> charge, ItemStack one) {
        for (ItemStack piece : charge) {
            if (piece.getItem() == one.getItem()) {
                piece.grow(1);
                return;
            }
        }
        charge.add(one);
    }

    public static void heat(ItemStack crucible, float temperature, int ticks) {
        if (!(crucible.getItem() instanceof CrucibleItem kind)) {
            return;
        }
        List<ItemStack> charge = charge(crucible);
        if (charge.isEmpty()) {
            return;
        }
        if (!kind.cementation) {
            Melt metal = metal(charge);
            float point = metal != null ? metal.melts() : melts(charge);
            boolean molten = Boolean.TRUE.equals(crucible.get(Smithing.MOLTEN.get()));
            if (!molten && point > 0 && temperature >= point) {
                crucible.set(Smithing.MOLTEN.get(), true);
                if (metal != null && metals(charge).size() > 1) {
                    int ingots = units(charge) / PER_INGOT;
                    setCharge(crucible, ingots == 0 ? List.of() : new ArrayList<>(List.of(
                            new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(metal.result())), ingots))));
                    if (ingots > 0) {
                        crucible.set(Smithing.MOLTEN.get(), true);
                    }
                }
            } else if (molten && temperature < point - 80) {
                crucible.remove(Smithing.MOLTEN.get());
            }
            return;
        }
        if (temperature < CEMENT_HEAT) {
            return;
        }
        float done = crucible.getOrDefault(Smithing.CEMENTED.get(), 0.0F) + ticks;
        int needed = 0;
        for (ItemStack piece : charge) {
            Cement cement = CEMENTS.get(id(piece));
            needed = Math.max(needed, cement == null ? 0 : cement.ticks());
        }
        int dust = 0;
        int iron = 0;
        for (ItemStack piece : charge) {
            if (id(piece).equals(DUST)) {
                dust += piece.getCount();
            } else if (CEMENTS.containsKey(id(piece))) {
                iron += piece.getCount();
            }
        }
        if (iron == 0 || dust < iron) {
            return;
        }
        if (done < needed) {
            crucible.set(Smithing.CEMENTED.get(), done);
            return;
        }
        List<ItemStack> steel = new ArrayList<>();
        for (ItemStack piece : charge) {
            Cement cement = CEMENTS.get(id(piece));
            if (cement != null) {
                steel.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(cement.result())), piece.getCount()));
            }
        }
        crucible.remove(Smithing.CEMENTED.get());
        setCharge(crucible, steel);
    }

    public static ItemStack pour(ItemStack crucible, long now) {
        if (!Boolean.TRUE.equals(crucible.get(Smithing.MOLTEN.get()))) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> charge = charge(crucible);
        Melt metal = metal(charge);
        if (metal == null || units(charge) < PER_INGOT) {
            return ItemStack.EMPTY;
        }
        int left = PER_INGOT;
        charge.sort((a, b) -> Integer.compare(melt(a).units(), melt(b).units()));
        for (ItemStack piece : charge) {
            int units = melt(piece).units();
            while (left > 0 && !piece.isEmpty()) {
                piece.shrink(1);
                left -= units;
            }
        }
        charge.removeIf(ItemStack::isEmpty);
        setCharge(crucible, charge);
        ItemStack ingot = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(metal.result())));
        Heat.set(ingot, metal.melts() - 50, now);
        return ingot;
    }

    public static List<ItemStack> empty(ItemStack crucible) {
        List<ItemStack> charge = charge(crucible);
        setCharge(crucible, List.of());
        return charge;
    }

    abstract static class Loader<T> extends SimplePreparableReloadListener<Map<String, T>> {
        private final String folder;
        private final Map<String, T> target;

        Loader(String folder, Map<String, T> target) {
            this.folder = folder;
            this.target = target;
        }

        abstract T parse(JsonObject json);

        abstract String key(T value);

        @Override
        protected Map<String, T> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, T> found = new HashMap<>();
            for (var file : resources.listResources(folder, path -> path.getPath().endsWith(".json")).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    T value = parse(JsonParser.parseReader(reader).getAsJsonObject());
                    found.put(key(value), value);
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad " + folder + " " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, T> loaded, ResourceManager resources, ProfilerFiller profiler) {
            target.clear();
            target.putAll(loaded);
        }
    }

    public static final class MeltLoader extends Loader<Melt> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_melting");

        public MeltLoader() {
            super("smithing/melting", MELTS);
        }

        @Override
        Melt parse(JsonObject json) {
            return new Melt(json.get("input").getAsString(), json.has("units") ? json.get("units").getAsInt() : 1,
                    json.get("melts").getAsFloat(), json.get("result").getAsString());
        }

        @Override
        String key(Melt value) {
            return value.input();
        }
    }

    public static final class AlloyLoader extends Loader<Alloy> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_alloys");

        public AlloyLoader() {
            super("smithing/alloys", ALLOYS);
        }

        @Override
        Alloy parse(JsonObject json) {
            Map<String, float[]> parts = new HashMap<>();
            for (var part : json.getAsJsonObject("parts").entrySet()) {
                var range = part.getValue().getAsJsonArray();
                parts.put(part.getKey(), new float[] {range.get(0).getAsFloat(), range.get(1).getAsFloat()});
            }
            String result = json.get("result").getAsString();
            return new Alloy(result, result, json.get("melts").getAsFloat(), Map.copyOf(parts));
        }

        @Override
        String key(Alloy value) {
            return value.id();
        }
    }

    public static final class CementLoader extends Loader<Cement> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_cementation");

        public CementLoader() {
            super("smithing/cementation", CEMENTS);
        }

        @Override
        Cement parse(JsonObject json) {
            return new Cement(json.get("input").getAsString(), json.get("result").getAsString(),
                    json.has("ticks") ? json.get("ticks").getAsInt() : 3600);
        }

        @Override
        String key(Cement value) {
            return value.input();
        }
    }
}
