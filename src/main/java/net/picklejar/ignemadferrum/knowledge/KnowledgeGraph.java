package net.picklejar.ignemadferrum.knowledge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class KnowledgeGraph {
    public record Entry(List<String> requires, List<String> implies) {
    }

    private KnowledgeGraph() {
    }

    public static List<String> resolve(Set<String> known, Collection<String> wanted, Map<String, Entry> entries) {
        Set<String> have = new LinkedHashSet<>(known);
        Set<String> fresh = new LinkedHashSet<>();
        List<String> waiting = new ArrayList<>(wanted);
        boolean moved = true;
        while (moved && !waiting.isEmpty()) {
            moved = false;
            List<String> next = new ArrayList<>();
            for (String id : waiting) {
                Entry entry = entries.get(id);
                if (entry == null || have.contains(id)) {
                    continue;
                }
                if (!have.containsAll(entry.requires())) {
                    next.add(id);
                    continue;
                }
                have.add(id);
                fresh.add(id);
                next.addAll(entry.implies());
                moved = true;
            }
            waiting = next;
        }
        return List.copyOf(fresh);
    }
}
