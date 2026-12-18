package net.picklejar.ignemadferrum.knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class KnowledgeTest {
    private static final Map<String, KnowledgeGraph.Entry> ENTRIES = Map.of(
            "a:sword", new KnowledgeGraph.Entry(List.of(), List.of("a:hilt", "a:guard")),
            "a:hilt", new KnowledgeGraph.Entry(List.of(), List.of()),
            "a:guard", new KnowledgeGraph.Entry(List.of("a:hilt"), List.of()),
            "a:loop1", new KnowledgeGraph.Entry(List.of("a:loop2"), List.of()),
            "a:loop2", new KnowledgeGraph.Entry(List.of("a:loop1"), List.of()),
            "a:ring1", new KnowledgeGraph.Entry(List.of(), List.of("a:ring2")),
            "a:ring2", new KnowledgeGraph.Entry(List.of(), List.of("a:ring1")));

    @Test
    void grantsImpliedOnceAndNothingTwice() {
        List<String> fresh = KnowledgeGraph.resolve(Set.of(), List.of("a:sword"), ENTRIES);
        assertEquals(Set.of("a:sword", "a:hilt", "a:guard"), Set.copyOf(fresh));
        assertEquals(List.of(), KnowledgeGraph.resolve(Set.copyOf(fresh), List.of("a:sword", "a:guard"), ENTRIES));
    }

    @Test
    void loopsEndAndUnknownIsSkipped() {
        assertEquals(List.of(), KnowledgeGraph.resolve(Set.of(), List.of("a:loop1", "a:missing"), ENTRIES));
        assertEquals(Set.of("a:ring1", "a:ring2"), Set.copyOf(KnowledgeGraph.resolve(Set.of(), List.of("a:ring1"), ENTRIES)));
    }
}
