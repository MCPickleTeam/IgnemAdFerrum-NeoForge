package net.picklejar.epos.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.Epos;

public final class Carving {
    private static final String PREFIX = "carve_";
    private static volatile List<Carve> carvings = List.of();

    private Carving() {
    }

    public record Carve(String id, String from, int count, String make, int amount, String sound, int order, List<MailWork.Need> with) {
        public String option() {
            return PREFIX + id;
        }

        public List<MailWork.Need> needs() {
            List<MailWork.Need> needs = new ArrayList<>(with);
            if (count > 1) {
                needs.add(new MailWork.Need(from, count - 1));
            }
            return needs;
        }

        public ItemStack result() {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(make)), amount);
        }

        public boolean takes(ItemStack stack) {
            return from.startsWith("#") ? stack.is(ItemTags.create(Identifier.parse(from.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(from);
        }
    }

    public static List<Carve> all() {
        return carvings;
    }

    public static List<Carve> of(ItemStack stack) {
        return stack.isEmpty() ? List.of() : carvings.stream().filter(carve -> carve.takes(stack)).toList();
    }

    public static Carve byOption(String option) {
        for (Carve carve : carvings) {
            if (carve.option().equals(option)) {
                return carve;
            }
        }
        return null;
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Carve>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_carving");

        @Override
        protected List<Carve> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Carve> found = new ArrayList<>();
            resources.listResources("smithing/carving", path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    int amount = json.has("amount") ? json.get("amount").getAsInt() : 1;
                    if (amount <= 0) {
                        return;
                    }
                    String make = json.get("make").getAsString();
                    if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse(make))) {
                        throw new IllegalArgumentException("no item " + make);
                    }
                    String path = file.getPath();
                    found.add(new Carve(file.getNamespace() + ":" + path.substring("smithing/carving/".length(), path.length() - 5),
                            json.get("from").getAsString(), json.has("count") ? Math.max(1, json.get("count").getAsInt()) : 1, make, amount,
                            json.has("sound") ? json.get("sound").getAsString() : "minecraft:block.wood.hit",
                            json.has("order") ? json.get("order").getAsInt() : 100,
                            json.has("with") ? List.of(new MailWork.Need(json.get("with").getAsString(), json.has("with_count") ? json.get("with_count").getAsInt() : 1)) : List.of()));
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad carving " + file + ": " + exception.getMessage());
                }
            });
            found.sort(Comparator.comparingInt(Carve::order).thenComparing(Carve::id));
            return List.copyOf(found);
        }

        @Override
        protected void apply(List<Carve> loaded, ResourceManager resources, ProfilerFiller profiler) {
            carvings = loaded;
        }
    }
}
