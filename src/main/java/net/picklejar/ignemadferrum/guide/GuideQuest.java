package net.picklejar.ignemadferrum.guide;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.skills.Skill;

public record GuideQuest(Identifier id, int order, String title, List<Step> steps, Skill skill, double xp, String info, String chain, boolean tutorial) {
    private static String info(String raw) {
        int hash = raw.indexOf('#');
        return hash < 0 ? Identifier.parse(raw).toString() : Identifier.parse(raw.substring(0, hash)) + raw.substring(hash);
    }

    public record Part(String text, List<String> criteria) {
    }

    public record Step(Identifier advancement, String text, List<Part> parts, String info) {
    }

    private static volatile List<GuideQuest> sorted = List.of();
    private static volatile Set<Identifier> advancements = Set.of();

    public static List<GuideQuest> all() {
        return sorted;
    }

    static boolean uses(Identifier advancement) {
        return advancements.contains(advancement);
    }

    private static GuideQuest parse(Identifier id, JsonObject json) {
        String title = json.has("title") ? json.get("title").getAsString()
                : "guide." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        List<Step> steps = new ArrayList<>();
        for (var element : json.getAsJsonArray("steps")) {
            JsonObject step = element.getAsJsonObject();
            Identifier advancement = Identifier.parse(step.get("advancement").getAsString());
            String name = advancement.getPath().substring(advancement.getPath().lastIndexOf('/') + 1);
            String text = step.has("text") ? step.get("text").getAsString() : title + "." + name;
            List<Part> parts = new ArrayList<>();
            if (step.has("parts")) {
                for (var p : step.getAsJsonArray("parts")) {
                    JsonObject part = p.getAsJsonObject();
                    List<String> criteria = new ArrayList<>();
                    if (part.has("criteria")) {
                        part.getAsJsonArray("criteria").forEach(c -> criteria.add(c.getAsString()));
                    }
                    String partText = part.has("text") ? part.get("text").getAsString() : criteria.isEmpty() ? null : text + "." + criteria.getFirst();
                    if (partText != null) {
                        parts.add(new Part(partText, List.copyOf(criteria)));
                    }
                }
            }
            steps.add(new Step(advancement, text, List.copyOf(parts),
                    step.has("info") ? info(step.get("info").getAsString()) : ""));
        }
        Skill skill = null;
        double xp = 0;
        if (json.has("reward")) {
            JsonObject reward = json.getAsJsonObject("reward");
            skill = Skill.byId(reward.get("skill").getAsString());
            xp = reward.get("xp").getAsDouble();
            if (skill == null) {
                throw new IllegalArgumentException("no skill " + reward.get("skill").getAsString());
            }
        }
        return new GuideQuest(id, json.has("order") ? json.get("order").getAsInt() : 100, title, List.copyOf(steps), skill, xp,
                json.has("info") ? Identifier.parse(json.get("info").getAsString()).toString() : "",
                json.has("quest") ? Identifier.parse(json.get("quest").getAsString()).toString() : "",
                json.has("tutorial") && json.get("tutorial").getAsBoolean());
    }

    static final class Loader extends SimplePreparableReloadListener<Map<Identifier, GuideQuest>> {
        static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "guide");
        private static final String FOLDER = "guide";

        @Override
        protected Map<Identifier, GuideQuest> prepare(ResourceManager resources, ProfilerFiller profiler) {
            Map<Identifier, GuideQuest> found = new HashMap<>();
            for (var file : resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                String path = file.getKey().getPath();
                Identifier id = Identifier.fromNamespaceAndPath(file.getKey().getNamespace(),
                        path.substring(FOLDER.length() + 1, path.length() - 5));
                try (Reader reader = file.getValue().openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    if (!json.has("enabled") || json.get("enabled").getAsBoolean()) {
                        found.put(id, parse(id, json));
                    }
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad guide quest " + file.getKey() + ": " + exception.getMessage());
                }
            }
            return found;
        }

        @Override
        protected void apply(Map<Identifier, GuideQuest> loaded, ResourceManager resources, ProfilerFiller profiler) {
            Set<Identifier> used = new HashSet<>();
            loaded.values().forEach(quest -> quest.steps().forEach(step -> used.add(step.advancement())));
            advancements = Set.copyOf(used);
            sorted = loaded.values().stream()
                    .sorted(Comparator.comparingInt(GuideQuest::order).thenComparing(quest -> quest.id().toString())).toList();
        }
    }
}
