package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.knowledge.ItemRules;

public final class BenchWork {
    private static final int PAUSE = 14;
    private static final Target.Spec OTHER = new Target.Spec(3, 0.05F, 0.1F);
    private static volatile List<Act> acts = List.of();

    private BenchWork() {
    }

    public enum Motion {
        HEW, SCRAPE, JOIN, DRIVE, RIVET, WRAP, SEW, PULL;

        public boolean hammered() {
            return this == DRIVE || this == RIVET;
        }
    }

    public record Act(String id, String kind, List<ItemRules.Rule> parts, Motion motion, int pause, Target.Spec target) {
        int closeness() {
            return parts.stream().mapToInt(rule -> rule.item().replace("*", "").length()).min().orElse(0);
        }

        boolean takes(String kind, String part) {
            Identifier item = Identifier.tryParse(part);
            ItemStack stack = item == null || part.isEmpty() || !BuiltInRegistries.ITEM.containsKey(item) ? ItemStack.EMPTY
                    : new ItemStack(BuiltInRegistries.ITEM.getValue(item));
            return this.kind.equals(kind) && parts.stream().anyMatch(rule -> rule.matches(stack, part));
        }
    }

    private static List<ItemRules.Rule> rules(JsonElement part) {
        if (part == null) {
            return List.of(new ItemRules.Rule("*", ""));
        }
        List<ItemRules.Rule> rules = new ArrayList<>();
        (part.isJsonArray() ? part.getAsJsonArray().asList() : List.of(part)).forEach(one -> rules.add(new ItemRules.Rule(one.getAsString(), "")));
        return List.copyOf(rules);
    }

    public static Act of(String kind, String part) {
        if (kind == null) {
            return null;
        }
        for (Act act : acts) {
            if (act.takes(kind, part)) {
                return act;
            }
        }
        return new Act("", kind, List.of(), Motion.JOIN, PAUSE, OTHER);
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Act>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_bench");

        @Override
        protected List<Act> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Act> found = new ArrayList<>();
            resources.listResources("smithing/bench", path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    found.add(new Act(file.toString(), json.get("kind").getAsString(),
                            rules(json.get("part")),
                            Motion.valueOf(json.get("motion").getAsString().toUpperCase(Locale.ROOT)),
                            json.has("pause") ? Math.max(0, json.get("pause").getAsInt()) : PAUSE,
                            Target.Spec.read(json.getAsJsonObject("target"))));
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad bench work " + file + ": " + exception.getMessage());
                }
            });
            found.sort(Comparator.comparingInt((Act act) -> -act.closeness()).thenComparing(Act::id));
            return List.copyOf(found);
        }

        @Override
        protected void apply(List<Act> loaded, ResourceManager resources, ProfilerFiller profiler) {
            acts = loaded;
        }
    }
}
