package net.picklejar.epos.smithing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.catalog.items.MetalCatalog;

public final class Upgrades {
    public record Need(String item, int count, Map<String, Integer> countBy) {
    }

    public record Upgrade(String id, String on, String action, String knowledge, String label, String line, List<Need> needs,
            Map<String, JsonElement> sets, int durability, String look, boolean comesOff, JsonObject armor, double weight, double warmth,
            List<String> notWith, String alsoOn, String widenedBy, String slot, Map<String, JsonObject> armorBy) {
        public JsonObject armorOn(ItemStack piece) {
            return armorBy.getOrDefault(MailWork.family(piece), armor);
        }
    }

    private static final Map<String, Upgrade> UPGRADES = new TreeMap<>();

    private static final double PLATE_THRUST = 54;

    private Upgrades() {
    }

    public static Upgrade byId(String id) {
        return UPGRADES.get(id);
    }

    public static Map<String, Upgrade> all() {
        return Map.copyOf(UPGRADES);
    }

    private static boolean fits(Upgrade upgrade, ItemStack piece) {
        return fitsAny(upgrade.on(), piece) || fitsAny(upgrade.alsoOn(), piece);
    }

    static boolean unusual(Upgrade upgrade, ItemStack piece) {
        return !fitsAny(upgrade.on(), piece) && fitsAny(upgrade.alsoOn(), piece);
    }

    private static boolean fitsAny(String list, ItemStack piece) {
        for (String on : list.split(",")) {
            if (!on.isBlank() && fits(on.trim(), piece)) {
                return true;
            }
        }
        return false;
    }

    private static boolean fits(String on, ItemStack piece) {
        if (on.startsWith("#")) {
            return piece.is(TagKey.create(Registries.ITEM, Identifier.parse(on.substring(1))));
        }
        return switch (on) {
            case "plate" -> MailWork.isPlateArmour(piece) && !MailWork.isChest(piece) && !MailWork.isFeet(piece);
            case "garment" -> MailWork.isGarment(piece);
            case "chest" -> MailWork.isChest(piece);
            default -> on.indexOf(':') < 0 ? MailWork.suffix(piece).equals(on)
                    : BuiltInRegistries.ITEM.getKey(piece.getItem()).equals(Identifier.parse(on));
        };
    }

    private static DataComponentType<?> type(String id) {
        return BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(Identifier.parse(id));
    }

    private static boolean present(Upgrade upgrade, ItemStack piece) {
        for (String id : upgrade.sets().keySet()) {
            DataComponentType<?> type = type(id);
            if (type != null && piece.has(type)) {
                return true;
            }
        }
        return false;
    }

    public static List<Upgrade> on(ItemStack piece) {
        return UPGRADES.values().stream().filter(upgrade -> matches(upgrade, piece) && fits(upgrade, piece)).toList();
    }

    public static List<Upgrade> guarding(ItemStack piece) {
        boolean raised = Visor.raised(piece);
        return on(piece).stream().filter(upgrade -> !upgrade.armorOn(piece).isEmpty() && !(raised && upgrade.look().equals(Visor.FACE))).toList();
    }

    private static Fitted fitted(Upgrade upgrade, ItemStack piece) {
        Map<String, Fitted> parts = piece.get(Smithing.FITTED.get());
        return parts == null ? null : parts.get(upgrade.id());
    }

    public static Upgrade in(ItemStack piece, String slot) {
        return on(piece).stream().filter(upgrade -> upgrade.slot().equals(slot)).findFirst().orElse(null);
    }

    public static String seen(ItemStack piece, String slot) {
        Upgrade there = in(piece, slot);
        if (there == null) {
            return "";
        }
        MetalCatalog metal = ofMetal(there) ? metal(there, piece) : null;
        return metal == null ? there.look() : metal.id;
    }

    public static ItemStack part(Upgrade upgrade, ItemStack piece) {
        if (upgrade.needs().isEmpty()) {
            return ItemStack.EMPTY;
        }
        Need need = upgrade.needs().getFirst();
        Fitted fitted = fitted(upgrade, piece);
        ItemStack part = new MailWork.Need(fitted != null ? fitted.item() : fill(clean(need.item(), piece), piece), count(need, piece)).icon();
        if (fitted != null && ofMetal(upgrade)) {
            Quality.set(part, fitted.quality());
        }
        return part;
    }

    private static int count(Need need, ItemStack piece) {
        return need.countBy().getOrDefault(MailWork.suffix(piece), need.count());
    }

    public static double mixed(ItemStack piece, java.util.function.ToDoubleFunction<MetalCatalog> what) {
        MetalCatalog own = MailWork.metalOf(piece);
        Map<String, Fitted> parts = piece.get(Smithing.FITTED.get());
        ArmorRecipes.Recipe recipe = own == null || parts == null ? null : ArmorRecipes.of(MailWork.suffix(piece));
        if (recipe == null) {
            return 1;
        }
        double sum = recipe.count() * what.applyAsDouble(own);
        int all = recipe.count();
        for (MailWork.Need need : recipe.needs()) {
            if (ArmorRecipes.Recipe.ofMetal(need)) {
                Fitted fitted = parts.get(ArmorRecipes.Recipe.memory(need));
                MetalCatalog metal = fitted == null ? null : fitted.metal();
                sum += need.count() * what.applyAsDouble(metal == null ? own : metal);
                all += need.count();
            }
        }
        return sum / all / what.applyAsDouble(own);
    }

    private static MetalCatalog metal(Upgrade upgrade, ItemStack piece) {
        if (upgrade.needs().isEmpty()) {
            return null;
        }
        Fitted fitted = fitted(upgrade, piece);
        String item = fitted != null ? fitted.item() : fill(upgrade.needs().getFirst().item(), piece);
        return MetalCatalog.ofItem(item);
    }

    private static boolean ofMetal(Upgrade upgrade) {
        return !upgrade.needs().isEmpty() && upgrade.needs().getFirst().item().contains("{metal}");
    }

    public static String metalOf(ItemStack piece, String look) {
        for (Upgrade upgrade : UPGRADES.values()) {
            if (upgrade.look().equals(look) && ofMetal(upgrade) && matches(upgrade, piece) && fits(upgrade, piece)) {
                MetalCatalog metal = metal(upgrade, piece);
                return metal == null ? "" : metal.id;
            }
        }
        return "";
    }

    static double strength(MetalCatalog metal, int quality) {
        return (metal == null ? 1 : metal.mail) * grade(quality);
    }

    private static double grade(int quality) {
        return 0.7 + 0.3 * Quality.factor(quality);
    }

    public static double strength(Upgrade upgrade, ItemStack piece) {
        MetalCatalog metal = metal(upgrade, piece);
        Fitted fitted = ofMetal(upgrade) ? fitted(upgrade, piece) : null;
        return strength(metal, fitted != null ? fitted.quality() : Quality.of(piece));
    }

    public static double against(Upgrade upgrade, ItemStack piece, double thrust) {
        MetalCatalog own = MailWork.metalOf(piece);
        double held = own != null ? own.mail * grade(Quality.of(piece)) : Math.max(0.2, thrust / PLATE_THRUST);
        return strength(upgrade, piece) / held;
    }

    public static double weight(Upgrade upgrade, ItemStack piece) {
        MetalCatalog metal = ofMetal(upgrade) ? metal(upgrade, piece) : null;
        return upgrade.weight() * (metal == null ? 1 : metal.heft());
    }

    private static boolean inTheWay(Upgrade upgrade, List<Upgrade> there) {
        return there.stream().anyMatch(other -> upgrade.notWith().contains(other.id()) || other.notWith().contains(upgrade.id()));
    }

    private static boolean matches(Upgrade upgrade, ItemStack piece) {
        for (Map.Entry<String, JsonElement> set : upgrade.sets().entrySet()) {
            DataComponentType<?> type = type(set.getKey());
            if (type == null || !same(piece, type, set.getValue())) {
                return false;
            }
        }
        return true;
    }

    private static <T> boolean same(ItemStack piece, DataComponentType<T> type, JsonElement value) {
        T now = piece.get(type);
        return now != null && type.codec() != null
                && type.codec().parse(JsonOps.INSTANCE, value).result().filter(now::equals).isPresent();
    }

    static boolean takes(ItemStack piece) {
        return !piece.isEmpty() && UPGRADES.values().stream().anyMatch(upgrade -> fits(upgrade, piece));
    }

    static boolean anyComesOff(ItemStack piece) {
        return on(piece).stream().anyMatch(Upgrade::comesOff);
    }

    static List<ItemStack> comesOff(ItemStack piece) {
        return new ArrayList<>(on(piece).stream().filter(Upgrade::comesOff).map(upgrade -> part(upgrade, piece)).filter(part -> !part.isEmpty()).toList());
    }

    static void takeOff(ItemStack piece) {
        on(piece).stream().filter(Upgrade::comesOff).forEach(upgrade -> takeOff(upgrade, piece));
    }

    static void takeOff(Upgrade upgrade, ItemStack piece) {
        upgrade.sets().keySet().forEach(id -> piece.remove(type(id)));
        if (upgrade.durability() != 0) {
            piece.set(DataComponents.MAX_DAMAGE, Math.max(1, piece.getMaxDamage() - upgrade.durability()));
            piece.setDamageValue(Math.min(piece.getDamageValue(), piece.getMaxDamage() - 1));
        }
        if (!Visor.on(piece)) {
            piece.remove(Smithing.VISOR_UP.get());
        }
        remember(piece, upgrade.id(), null);
    }

    static void remember(ItemStack piece, String id, Fitted part) {
        Map<String, Fitted> parts = new TreeMap<>(piece.getOrDefault(Smithing.FITTED.get(), Map.of()));
        if (part == null) {
            parts.remove(id);
        } else {
            parts.put(id, part);
        }
        if (parts.isEmpty()) {
            piece.remove(Smithing.FITTED.get());
        } else {
            piece.set(Smithing.FITTED.get(), Map.copyOf(parts));
        }
    }

    private static String clean(String text, ItemStack piece) {
        MetalCatalog own = MailWork.metalOf(piece);
        return own == null || own.rustedFrom == null ? text : text.replace("{metal}", own.rustedFrom);
    }

    private static String fill(String text, ItemStack piece) {
        String metal = MailWork.metal(piece);
        return text.replace("{piece}", MailWork.family(piece)).replace("{metal}", metal == null ? "" : metal);
    }

    public static List<MailWork.Option> options(ItemStack piece) {
        List<MailWork.Option> found = new ArrayList<>();
        List<Upgrade> there = on(piece);
        for (Upgrade upgrade : there) {
            if (upgrade.comesOff()) {
                found.add(new MailWork.Option(MailWork.OFF + upgrade.id(), "remove", Component.translatable("smithing.epos.take_off"), List.of()));
            }
        }
        for (Upgrade upgrade : UPGRADES.values()) {
            if (!fits(upgrade, piece) || !free(upgrade, piece, there)) {
                continue;
            }
            List<MailWork.Need> needs = new ArrayList<>();
            for (Need need : upgrade.needs()) {
                needs.add(new MailWork.Need(fill(clean(need.item(), piece), piece), count(need, piece), need.item().contains(ArmorRecipes.METAL)));
            }
            found.add(new MailWork.Option(upgrade.id(), upgrade.action(), Component.translatable(fill(upgrade.label(), piece)), needs));
        }
        return found;
    }

    private static boolean free(Upgrade upgrade, ItemStack piece, List<Upgrade> there) {
        List<Upgrade> held = there.stream().filter(other -> other.slot().equals(upgrade.slot())).toList();
        if (inTheWay(upgrade, there.stream().filter(other -> !held.contains(other)).toList())) {
            return false;
        }
        if (held.isEmpty()) {
            return !present(upgrade, piece);
        }
        return held.stream().allMatch(Upgrade::comesOff) && (ofMetal(upgrade) || !held.contains(upgrade));
    }

    static void apply(Upgrade upgrade, ItemStack result, List<ItemStack> used) {
        apply(upgrade, result);
        if (!used.isEmpty()) {
            remember(result, upgrade.id(), Fitted.of(used));
        }
    }

    public static void apply(Upgrade upgrade, ItemStack result) {
        upgrade.sets().forEach((id, value) -> set(result, type(id), value));
        if (upgrade.durability() != 0) {
            result.set(DataComponents.MAX_DAMAGE, result.getMaxDamage() + upgrade.durability());
        }
    }

    private static <T> void set(ItemStack stack, DataComponentType<T> type, JsonElement value) {
        if (type == null || type.codec() == null) {
            return;
        }
        type.codec().parse(JsonOps.INSTANCE, value).result().ifPresent(parsed -> stack.set(type, parsed));
    }

    public static List<String> learned(ItemStack piece) {
        List<String> found = new ArrayList<>();
        for (Upgrade upgrade : UPGRADES.values()) {
            if (!upgrade.knowledge().isEmpty() && fits(upgrade, piece) && matches(upgrade, piece) && !found.contains(upgrade.knowledge())) {
                found.add(upgrade.knowledge());
            }
        }
        return found;
    }

    public static void describe(ItemStack piece, Consumer<Component> lines) {
        for (Upgrade upgrade : UPGRADES.values()) {
            if (!upgrade.line().isEmpty() && fits(upgrade, piece) && matches(upgrade, piece)) {
                var line = Component.translatable(fill(upgrade.line(), piece));
                Fitted fitted = fitted(upgrade, piece);
                if (fitted != null && ofMetal(upgrade)) {
                    line.append(" (").append(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(fitted.item()))).getHoverName())
                            .append(", ").append(Quality.name(fitted.quality())).append(")");
                }
                lines.accept(line.withColor(0xA0A0A0));
            }
        }
    }

    static void describeMixed(ItemStack piece, Consumer<Component> lines) {
        MetalCatalog own = MailWork.metalOf(piece);
        piece.getOrDefault(Smithing.FITTED.get(), Map.<String, Fitted>of()).forEach((id, part) -> {
            if (id.startsWith("body:") && part.metal() != own) {
                lines.accept(Component.translatable("smithing.epos.made_with", new MailWork.Need(part.item(), 1).icon().getHoverName()).withColor(0xA0A0A0));
            }
        });
    }

    static Upgrade parse(String id, JsonObject json) {
        List<Need> needs = new ArrayList<>();
        if (json.has("needs")) {
            for (JsonElement element : json.getAsJsonArray("needs")) {
                JsonObject need = element.getAsJsonObject();
                Map<String, Integer> countBy = new TreeMap<>();
                if (need.has("count_by")) {
                    need.getAsJsonObject("count_by").entrySet().forEach(entry -> countBy.put(entry.getKey(), entry.getValue().getAsInt()));
                }
                needs.add(new Need(need.get("item").getAsString(), need.has("count") ? need.get("count").getAsInt() : 1, Map.copyOf(countBy)));
            }
        }
        Map<String, JsonElement> sets = new TreeMap<>();
        json.getAsJsonObject("sets").entrySet().forEach(entry -> sets.put(Identifier.parse(entry.getKey()).toString(), entry.getValue()));
        return new Upgrade(id, json.has("on") ? json.get("on").getAsString() : "",
                json.has("action") ? json.get("action").getAsString() : "sew",
                json.has("knowledge") ? Identifier.parse(json.get("knowledge").getAsString()).toString() : "",
                json.get("label").getAsString(),
                json.has("line") ? json.get("line").getAsString() : "",
                List.copyOf(needs), Map.copyOf(sets),
                json.has("durability") ? json.get("durability").getAsInt() : 0,
                json.has("look") ? json.get("look").getAsString() : "",
                json.has("comes_off") && json.get("comes_off").getAsBoolean(),
                json.has("armor") ? json.getAsJsonObject("armor") : new JsonObject(),
                json.has("weight") ? json.get("weight").getAsDouble() : 0,
                json.has("warmth") ? json.get("warmth").getAsDouble() : 0,
                json.has("not_with") ? json.getAsJsonArray("not_with").asList().stream().map(one -> Identifier.parse(one.getAsString()).toString()).toList() : List.of(),
                json.has("also_on") ? json.get("also_on").getAsString() : "",
                json.has("widened_by") ? Identifier.parse(json.get("widened_by").getAsString()).toString() : "epos:inventive",
                json.has("slot") ? json.get("slot").getAsString() : Identifier.parse(sets.keySet().iterator().next()).getPath(), armorBy(json));
    }

    private static Map<String, JsonObject> armorBy(JsonObject json) {
        Map<String, JsonObject> found = new TreeMap<>();
        if (json.has("armor_by")) {
            json.getAsJsonObject("armor_by").entrySet().forEach(entry -> found.put(entry.getKey(), entry.getValue().getAsJsonObject()));
        }
        return Map.copyOf(found);
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, Upgrade>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_upgrades");
        private static final String FOLDER = "smithing/upgrades";

        @Override
        protected Map<String, Upgrade> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<String, Upgrade> found = new TreeMap<>();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                String id = file.getKey().getNamespace() + ":" + path.substring(FOLDER.length() + 1, path.length() - 5);
                try (Reader reader = file.getValue().openAsReader()) {
                    found.put(id, parse(id, JsonParser.parseReader(reader).getAsJsonObject()));
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad upgrade " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<String, Upgrade> loaded, ResourceManager resources, ProfilerFiller profiler) {
            UPGRADES.clear();
            UPGRADES.putAll(loaded);
        }
    }
}
