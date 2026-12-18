package net.picklejar.ignemadferrum.client;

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
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class InfoChapters {
    public static final String DEFAULT_BOOK = IgnemAdFerrum.MODID + ":commoner_survival";
    public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "info_chapters");
    private static final String FOLDER = "iaf_info";

    public record Picture(Identifier texture, int width, int height, int frames, int frameTime, int scale) {
    }

    public record Chapter(String id, String book, int order, String title, String text, List<Picture> pictures, List<Identifier> itemIds) {
        public String paragraph(int index) {
            String[] paragraphs = KeyNames.fill(text).split("\n");
            return paragraphs[Math.clamp(index, 0, paragraphs.length - 1)];
        }

        public List<ItemStack> items() {
            List<ItemStack> items = new ArrayList<>();
            itemIds.forEach(id -> BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> items.add(new ItemStack(item))));
            return items;
        }
    }

    private static volatile List<Chapter> all = List.of();

    private InfoChapters() {
    }

    public static List<Chapter> all() {
        return all;
    }

    public static Chapter get(String id) {
        for (Chapter chapter : all) {
            if (chapter.id().equals(id)) {
                return chapter;
            }
        }
        return null;
    }

    public static String id(String chapter) {
        return chapter.indexOf(':') < 0 ? IgnemAdFerrum.MODID + ":" + chapter : chapter;
    }

    public static String key(String chapter, String what) {
        Identifier id = Identifier.parse(id(chapter));
        return "info." + id.getNamespace() + "." + id.getPath().replace('/', '.') + "." + what;
    }

    private static Chapter parse(String id, JsonObject json) {
        List<Picture> pictures = new ArrayList<>();
        if (json.has("pictures")) {
            json.getAsJsonArray("pictures").forEach(element -> {
                JsonObject picture = element.getAsJsonObject();
                pictures.add(new Picture(Identifier.parse(picture.get("texture").getAsString()), picture.get("width").getAsInt(),
                        picture.get("height").getAsInt(), picture.has("frames") ? picture.get("frames").getAsInt() : 1,
                        picture.has("frame_time") ? picture.get("frame_time").getAsInt() : 10,
                        picture.has("scale") ? picture.get("scale").getAsInt() : 1));
            });
        }
        List<Identifier> items = new ArrayList<>();
        if (json.has("items")) {
            json.getAsJsonArray("items").forEach(element -> items.add(Identifier.parse(element.getAsString())));
        }
        return new Chapter(id, json.has("book") ? Identifier.parse(json.get("book").getAsString()).toString() : DEFAULT_BOOK, json.has("order") ? json.get("order").getAsInt() : 1000,
                json.has("title") ? json.get("title").getAsString() : key(id, "title"),
                json.has("text") ? json.get("text").getAsString() : key(id, "text"), List.copyOf(pictures), List.copyOf(items));
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Chapter>> {
        @Override
        protected List<Chapter> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Chapter> found = new ArrayList<>();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                String id = file.getKey().getNamespace() + ":" + path.substring(FOLDER.length() + 1, path.length() - 5);
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    if (!json.has("enabled") || json.get("enabled").getAsBoolean()) {
                        found.add(parse(id, json));
                    }
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad info chapter " + file.getKey() + ": " + exception.getMessage());
                }
            }
            found.sort(Comparator.comparingInt(Chapter::order).thenComparing(Chapter::id));
            return found;
        }

        @Override
        protected void apply(List<Chapter> loaded, ResourceManager resources, ProfilerFiller profiler) {
            all = List.copyOf(loaded);
        }
    }
}
