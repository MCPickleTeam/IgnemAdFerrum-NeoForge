package net.picklejar.ignemadferrum.smithing;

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
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class Upgrades {
    public record Need(String item, int count, Map<String, Integer> countBy) {
    }

    public record Upgrade(String id, String on, String action, String knowledge, String label, String line, List<Need> needs,
            Map<String, JsonElement> sets, int durability) {
    }

    private static final Map<String, Upgrade> UPGRADES = new TreeMap<>();

    private Upgrades() {
    }

    public static Upgrade byId(String id) {
        return UPGRADES.get(id);
    }

    public static Map<String, Upgrade> all() {
        return Map.copyOf(UPGRADES);
    }

    private static boolean fits(Upgrade upgrade, ItemStack piece) {
        String on = upgrade.on();
        if (on.startsWith("#")) {
            return piece.is(TagKey.create(Registries.ITEM, Identifier.parse(on.substring(1))));
        }
        return switch (on) {
            case "plate" -> MailWork.isPlateArmour(piece);
            case "garment" -> MailWork.isGarment(piece);
            default -> BuiltInRegistries.ITEM.getKey(piece.getItem()).equals(Identifier.parse(on));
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

    private static String fill(String text, ItemStack piece) {
        String metal = MailWork.metal(piece);
        return text.replace("{piece}", MailWork.suffix(piece)).replace("{metal}", metal == null ? "" : metal);
    }

    public static List<MailWork.Option> options(ItemStack piece) {
        List<MailWork.Option> found = new ArrayList<>();
        for (Upgrade upgrade : UPGRADES.values()) {
            if (!fits(upgrade, piece) || present(upgrade, piece)) {
                continue;
            }
            List<MailWork.Need> needs = new ArrayList<>();
            for (Need need : upgrade.needs()) {
                needs.add(new MailWork.Need(fill(need.item(), piece), need.countBy().getOrDefault(MailWork.suffix(piece), need.count())));
            }
            found.add(new MailWork.Option(upgrade.id(), upgrade.action(), Component.translatable(fill(upgrade.label(), piece)), needs));
        }
        return found;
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
            if (!upgrade.knowledge().isEmpty() && fits(upgrade, piece) && present(upgrade, piece) && !found.contains(upgrade.knowledge())) {
                found.add(upgrade.knowledge());
            }
        }
        return found;
    }

    public static void describe(ItemStack piece, Consumer<Component> lines) {
        for (Upgrade upgrade : UPGRADES.values()) {
            if (!upgrade.line().isEmpty() && fits(upgrade, piece) && present(upgrade, piece)) {
                lines.accept(Component.translatable(fill(upgrade.line(), piece)).withColor(0xA0A0A0));
            }
        }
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
        return new Upgrade(id, json.get("on").getAsString(),
                json.has("action") ? json.get("action").getAsString() : "sew",
                json.has("knowledge") ? Identifier.parse(json.get("knowledge").getAsString()).toString() : "",
                json.get("label").getAsString(),
                json.has("line") ? json.get("line").getAsString() : "",
                List.copyOf(needs), Map.copyOf(sets),
                json.has("durability") ? json.get("durability").getAsInt() : 0);
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<String, Upgrade>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_upgrades");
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
                    IgnemAdFerrum.LOGGER.warn("Bad upgrade " + file.getKey() + ": " + exception.getMessage());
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
