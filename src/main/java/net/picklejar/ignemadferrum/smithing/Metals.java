package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class Metals {
    private static final Map<Identifier, Metal> METALS = new HashMap<>();

    private Metals() {
    }

    public record Metal(Identifier id, List<String> items, float workMin, float workMax, float burns, float hardness, String nugget) {
        boolean matches(ItemStack stack) {
            for (String item : items) {
                if (item.startsWith("#") ? stack.is(ItemTags.create(Identifier.parse(item.substring(1))))
                        : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(item)) {
                    return true;
                }
            }
            return false;
        }
    }

    public static Metal of(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        String marked = stack.has(Smithing.ORIGIN.get()) ? stack.get(Smithing.METAL.get()) : null;
        if (marked != null) {
            for (Metal metal : METALS.values()) {
                if (metal.id().getPath().equals(marked)) {
                    return metal;
                }
            }
        }
        for (Metal metal : METALS.values()) {
            if (metal.matches(stack)) {
                return metal;
            }
        }
        var made = MailWork.metalOf(stack);
        if (made != null && made.kind.forge) {
            for (Metal metal : METALS.values()) {
                if (metal.id().getPath().equals(made.id)) {
                    return metal;
                }
            }
        }
        return null;
    }

    static Metal parse(Identifier id, JsonObject json) {
        List<String> items = new ArrayList<>();
        json.getAsJsonArray("items").forEach(e -> items.add(e.getAsString()));
        JsonArray work = json.getAsJsonArray("work");
        return new Metal(id, items, work.get(0).getAsFloat(), work.get(1).getAsFloat(), json.get("burns").getAsFloat(),
                json.has("hardness") ? json.get("hardness").getAsFloat() : 1.0F,
                json.has("nugget") ? json.get("nugget").getAsString() : null);
    }

    public static final class Loader extends SimplePreparableReloadListener<Map<Identifier, Metal>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_metals");

        @Override
        protected Map<Identifier, Metal> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<Identifier, Metal> found = new HashMap<>();
            String folder = "smithing/metals";
            for (var file : resources.listResources(folder, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                Identifier id = Identifier.fromNamespaceAndPath(file.getKey().getNamespace(),
                        path.substring(folder.length() + 1, path.length() - 5));
                try (Reader reader = file.getValue().openAsReader()) {
                    found.put(id, parse(id, JsonParser.parseReader(reader).getAsJsonObject()));
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad metal " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<Identifier, Metal> loaded, ResourceManager resources, ProfilerFiller profiler) {
            METALS.clear();
            METALS.putAll(loaded);
            Shaping.forget();
        }
    }
}
