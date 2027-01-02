package net.picklejar.epos.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class DialogueTest {
    private static final Path DATA = Path.of("src", "main", "resources", "data", "epos");

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static Map<Identifier, Dialogue> dialogues() throws IOException {
        Map<Identifier, Dialogue> found = new TreeMap<>();
        try (Stream<Path> all = Files.list(DATA.resolve("epos/dialogue"))) {
            for (Path file : all.toList()) {
                found.put(Identifier.parse("epos:" + file.getFileName().toString().replace(".json", "")),
                        Dialogue.CODEC.parse(JsonOps.INSTANCE, json(file)).getOrThrow());
            }
        }
        return found;
    }

    private static Map<String, Dialogue.Node> whole(Map<Identifier, Dialogue> all, Dialogue one) {
        return Dialogue.merge(one.parent().map(parent -> List.of(all.get(parent), one)).orElse(List.of(one))).nodes();
    }

    @Test
    void everyWordIsTranslatedWithAllItsFacts() throws IOException {
        for (String language : List.of("en_us", "uk_ua")) {
            JsonObject words = json(Path.of("src", "main", "lang", language + ".json"));
            for (Dialogue dialogue : dialogues().values()) {
                dialogue.barks().values().stream().flatMap(List::stream).forEach(line -> {
                    assertTrue(words.has(line.say()), language + " " + line.say());
                    assertEquals(List.of(), line.facts());
                });
                for (Dialogue.Node node : dialogue.nodes().values()) {
                    node.choices().forEach(choice -> assertTrue(words.has(choice.say()), choice.say()));
                    node.lines().forEach(line -> {
                        assertTrue(words.has(line.say()), language + " " + line.say());
                        assertEquals(line.facts().size(), words.get(line.say()).getAsString().split("%s", -1).length - 1, line.say());
                    });
                }
            }
            Hearsay.winds().forEach(wind -> assertTrue(words.has("dialogue.epos.way." + wind), wind));
        }
    }

    @Test
    void everyChoiceLeadsSomewhereOnceTheWorkIsNamed() throws IOException {
        Map<Identifier, Dialogue> all = dialogues();
        for (Dialogue dialogue : all.values()) {
            Map<String, Dialogue.Node> nodes = whole(all, dialogue);
            nodes.values().stream().flatMap(node -> node.choices().stream()).flatMap(choice -> choice.to().stream())
                    .filter(to -> dialogue.parent().isPresent() || !to.equals("work")).forEach(to -> assertTrue(nodes.containsKey(to), to));
        }
    }

    @Test
    void onlyWhatCanBeAnsweredIsOffered() throws IOException {
        Map<Identifier, Dialogue> all = dialogues();
        Map<String, Dialogue.Node> nodes = whole(all, all.get(Identifier.parse("epos:peasant")));
        assertEquals(List.of("work", "", "land", "chat", "farewell"), Dialogue.choices(nodes, Dialogue.START, choice -> choice.opinion().has(0) && choice.reputation().has(0), line -> line.facts().isEmpty())
                .stream().map(choice -> choice.to().orElse("")).toList());
        assertEquals(8, Dialogue.choices(nodes, "work", choice -> choice.reputation().has(0), line -> true).size());
        assertEquals(List.of(), Dialogue.choices(nodes, Dialogue.START, choice -> choice.reputation().has(-30) && choice.opinion().has(0), line -> true));
        assertEquals(List.of(), Dialogue.choices(nodes, "farewell", choice -> true, line -> true));
    }

    @Test
    void everyNatureHasItsOwnWordsAndEveryCheckAnEnd() throws IOException {
        Map<Identifier, Dialogue> all = dialogues();
        Dialogue common = all.get(Dialogue.COMMON);
        common.nodes().values().stream().flatMap(node -> node.choices().stream()).flatMap(choice -> choice.check().stream())
                .forEach(check -> assertTrue(common.nodes().containsKey(check.fails()), check.fails()));
        try (Stream<Path> natures = Files.list(DATA.resolve("epos/nature"))) {
            for (Path file : natures.toList()) {
                Nature.CODEC.parse(JsonOps.INSTANCE, json(file)).getOrThrow();
                Identifier nature = Identifier.parse("epos:" + file.getFileName().toString().replace(".json", ""));
                for (String node : List.of("self", "life", "gossip", "chat", "farewell")) {
                    assertTrue(common.nodes().get(node).lines().stream().anyMatch(line -> line.natures().contains(nature)), nature + " " + node);
                }
                for (double opinion : new double[] {-50, 0, 50}) {
                    assertTrue(common.barks().get("greet").stream().anyMatch(line -> line.natures().contains(nature) && line.opinion().has(opinion)), nature + " " + opinion);
                }
            }
        }
    }

    @Test
    void everyAnswerIsThereAndHagglingHasItsWords() throws IOException {
        Map<Identifier, Dialogue> all = dialogues();
        Map<String, List<Dialogue.Line>> common = all.get(Dialogue.COMMON).barks();
        all.values().stream().flatMap(one -> Stream.concat(one.barks().values().stream(), one.adds().values().stream())).flatMap(List::stream)
                .flatMap(line -> line.reply().stream()).forEach(reply -> assertTrue(common.containsKey(reply), reply));
        for (String language : List.of("en_us", "uk_ua")) {
            JsonObject words = json(Path.of("src", "main", "lang", language + ".json"));
            for (String occasion : List.of("open", "more", "tired", "enough", "no_room", "bye", "insulted", "done", "too_poor", "empty_purse", "gone")) {
                for (int i = 1; i <= 10; i++) {
                    assertTrue(words.has("trade.epos." + occasion + "." + i), language + " " + occasion + " " + i);
                }
            }
            all.values().stream().flatMap(one -> one.adds().values().stream()).flatMap(List::stream).forEach(line -> assertTrue(words.has(line.say()), line.say()));
        }
    }

    @Test
    void nobodyRepeatsWhatWasJustSaid() throws IOException {
        List<Dialogue.Line> lines = dialogues().get(Dialogue.COMMON).barks().get("busy").subList(0, 3);
        String first = lines.get(0).say();
        String second = lines.get(1).say();
        String third = lines.get(2).say();
        assertEquals(List.of(lines.get(2)), Talks.fresh(lines, List.of(first, second)));
        assertEquals(List.of(lines.get(1)), Talks.fresh(lines, List.of(second, third, first)));
    }

    @Test
    void aTradeAddsItsWordsToTheCommonOnes() throws IOException {
        Map<Identifier, Dialogue> all = dialogues();
        Dialogue common = all.get(Dialogue.COMMON);
        Dialogue smith = all.get(Identifier.parse("epos:smith"));
        assertEquals(common.barks().get("chat").size() + smith.adds().get("chat").size(), Dialogue.merge(List.of(common, smith)).barks().get("chat").size());
    }

    @Test
    void everyNameIsTranslated() throws IOException {
        JsonObject words = json(Path.of("src", "main", "lang", "uk_ua.json"));
        try (Stream<Path> banks = Files.list(DATA.resolve("epos/folk_names"))) {
            for (Path file : banks.toList()) {
                FolkNames.CODEC.parse(JsonOps.INSTANCE, json(file)).getOrThrow().names().forEach(name -> assertTrue(words.has(FolkNames.key(name)), name));
            }
        }
    }

    @Test
    void peopleRememberAndForgive() {
        Memories memories = new Memories();
        Nature nature = new Nature(1, 0, 4, 1, 2, 0, 0.5F, 0.5F, Manner.PLAIN);
        java.util.UUID who = new java.util.UUID(1, 2);
        memories.think(who, -10, 5, nature);
        assertEquals(-20, memories.opinion(who, 5, nature));
        assertEquals(-12, memories.opinion(who, 7, nature));
        assertEquals(0, memories.opinion(who, 30, nature));
        assertTrue(memories.once(who, "joke", 5, nature));
        assertTrue(!memories.once(who, "joke", 5, nature));
        assertTrue(memories.once(who, "joke", 6, nature));
    }

    @Test
    void theWayIsTold() {
        assertEquals("north", Hearsay.wind(0, -100));
        assertEquals("east", Hearsay.wind(100, 0));
        assertEquals("south_west", Hearsay.wind(-100, 100));
        assertEquals("north_east", Hearsay.wind(100, -100));
        assertEquals("west", Hearsay.wind(-100, 1));
        assertEquals(1, Hearsay.minutes(20));
        assertEquals(4, Hearsay.minutes(1000));
    }
}
