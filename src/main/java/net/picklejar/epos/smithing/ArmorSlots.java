package net.picklejar.epos.smithing;

import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.picklejar.epos.Epos;

public final class ArmorSlots {
    public record Slot(String id, int order) {
        public String lang() {
            int colon = id.indexOf(':');
            return "smithing." + (colon < 0 ? Epos.MODID : id.substring(0, colon)) + ".armor_slot_" + id.substring(colon + 1);
        }
    }

    private static volatile List<Slot> sorted = List.of();

    private ArmorSlots() {
    }

    public static List<Slot> all() {
        return sorted;
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Slot>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "smithing_armor_slots");
        private static final String FOLDER = "smithing/armor_slots";

        @Override
        protected List<Slot> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Slot> found = new ArrayList<>();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                Identifier name = file.getKey();
                String path = name.getPath().substring(FOLDER.length() + 1, name.getPath().length() - 5);
                try (Reader reader = file.getValue().openAsReader()) {
                    found.add(new Slot(name.getNamespace().equals(Epos.MODID) ? path : name.getNamespace() + ":" + path,
                            JsonParser.parseReader(reader).getAsJsonObject().get("order").getAsInt()));
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad armour slot " + name + ": " + exception.getMessage());
                }
            }
            found.sort(Comparator.comparingInt(Slot::order).thenComparing(Slot::id));
            return List.copyOf(found);
        }

        @Override
        protected void apply(List<Slot> loaded, ResourceManager resources, ProfilerFiller profiler) {
            sorted = loaded;
        }
    }
}
