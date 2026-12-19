package net.picklejar.ignemadferrum.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class InfoChapters {
    public static final String DEFAULT_BOOK = IgnemAdFerrum.MODID + ":commoner_survival";
    public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "info_chapters");
    private static final String FOLDER = "iaf_info";

    public record Picture(Identifier texture, int textureWidth, int frameHeight, int frames, int frameTime, int width) {
        public int height() {
            return frameHeight * width / textureWidth;
        }
    }

    public record Page(Picture picture, String text, Identifier recipe, String form) {
    }

    public record Chapter(String id, String book, int order, String title, List<Page> pages) {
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

    public static Page page(String chapter, int page) {
        Chapter found = get(chapter);
        return found == null || found.pages().isEmpty() ? null : found.pages().get(Math.clamp(page, 0, found.pages().size() - 1));
    }

    private static String key(Identifier id, String what) {
        return "info." + id.getNamespace() + "." + id.getPath().replace('/', '.') + "." + what;
    }

    private static int[] size(ResourceManager resources, Identifier texture) {
        try (InputStream in = resources.open(texture)) {
            byte[] head = in.readNBytes(24);
            int width = ((head[16] & 0xFF) << 24) | ((head[17] & 0xFF) << 16) | ((head[18] & 0xFF) << 8) | (head[19] & 0xFF);
            int height = ((head[20] & 0xFF) << 24) | ((head[21] & 0xFF) << 16) | ((head[22] & 0xFF) << 8) | (head[23] & 0xFF);
            return new int[] {width, height};
        } catch (Exception exception) {
            return null;
        }
    }

    private static Chapter parse(ResourceManager resources, Identifier id, JsonObject json) {
        List<Page> pages = new ArrayList<>();
        var list = json.getAsJsonArray("pages");
        for (int i = 0; list != null && i < list.size(); i++) {
            JsonObject page = list.get(i).getAsJsonObject();
            Picture picture = null;
            if (page.has("picture")) {
                Identifier name = Identifier.parse(page.get("picture").getAsString());
                Identifier texture = name.withPath(path -> "textures/" + path + ".png");
                int frames = page.has("frames") ? page.get("frames").getAsInt() : 1;
                int[] size = size(resources, texture);
                if (size != null) {
                    picture = new Picture(texture, size[0], size[1] / Math.max(1, frames), frames,
                            page.has("frame_time") ? page.get("frame_time").getAsInt() : 10,
                            page.has("width") ? page.get("width").getAsInt() : size[0]);
                } else {
                    IgnemAdFerrum.LOGGER.warn("No picture " + texture + " for info chapter " + id);
                }
            }
            pages.add(new Page(picture, page.has("text") ? page.get("text").getAsString() : key(id, String.valueOf(i)),
                    page.has("recipe") ? Identifier.parse(page.get("recipe").getAsString()) : null,
                    page.has("form") ? page.get("form").getAsString() : null));
        }
        return new Chapter(id.toString(), json.has("book") ? Identifier.parse(json.get("book").getAsString()).toString() : DEFAULT_BOOK,
                json.has("order") ? json.get("order").getAsInt() : 1000,
                json.has("title") ? json.get("title").getAsString() : key(id, "title"), List.copyOf(pages));
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Chapter>> {
        @Override
        protected List<Chapter> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Chapter> found = new ArrayList<>();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                Identifier id = Identifier.fromNamespaceAndPath(file.getKey().getNamespace(), path.substring(FOLDER.length() + 1, path.length() - 5));
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    if (!json.has("enabled") || json.get("enabled").getAsBoolean()) {
                        found.add(parse(resources, id, json));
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
