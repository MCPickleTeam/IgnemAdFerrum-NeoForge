package net.picklejar.epos.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class NpcFilesTest {
    private static final Path DATA = Path.of("src", "main", "resources", "data", "epos");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static Map<Identifier, JsonObject> files(String folder) throws IOException {
        Map<Identifier, JsonObject> files = new TreeMap<>();
        try (Stream<Path> all = Files.list(DATA.resolve(folder))) {
            for (Path file : all.filter(Files::isRegularFile).toList()) {
                files.put(Identifier.parse("epos:" + file.getFileName().toString().replace(".json", "")), json(Files.readString(file)));
            }
        }
        return files;
    }

    private static NpcParents alone(Map<Identifier, JsonObject> people) {
        return new NpcParents(people, Map.of(), Map.of(), Map.of());
    }

    private static NpcParents everybody() throws IOException {
        return new NpcParents(files("npc"), files("npc/land"), files("npc/profession"), files("npc/gear"));
    }

    private static Identifier id(String id) {
        return Identifier.parse(id);
    }

    @Test
    void aChildChangesOnlyWhatItNames() {
        Map<Identifier, JsonObject> files = Map.of(
                id("a:old"), json("{'worth':1,'spawn':{},'attributes':{'x':1,'y':1},'outfit':[{'slot':'shirt','chance':1},{'slot':'hat','chance':1}]}"),
                id("a:new"), json("{'parent':'a:old','spawn':null,'attributes':{'y':2},'outfit':[{'slot':'hat','chance':0}]}"));
        assertEquals(json("{'worth':1,'attributes':{'x':1,'y':2},'outfit':[{'slot':'shirt','chance':1},{'slot':'hat','chance':0}]}"), alone(files).person(id("a:new")));
        assertTrue(files.get(id("a:old")).has("spawn"));
    }

    @Test
    void circlesAndMissingParentsAreRefused() {
        NpcParents files = alone(Map.of(id("a:one"), json("{'parent':'a:two'}"),
                id("a:two"), json("{'parent':'a:one'}"), id("a:three"), json("{'parent':'a:none'}")));
        assertThrows(IllegalArgumentException.class, () -> files.person(id("a:one")));
        assertThrows(IllegalArgumentException.class, () -> files.person(id("a:three")));
    }

    @Test
    void aPersonIsLandAndProfessionAndGear() {
        NpcParents parts = new NpcParents(Map.of(id("a:hill_cook"), json("{'worth':99}")),
                Map.of(id("a:hill"), json("{'faction':'a:hill','professions':{'epos:worker':{'speed':2}}}"),
                        id("a:dale"), json("{'parent':'a:hill','faction':'a:dale'}")),
                Map.of(id("epos:worker"), json("{'gear':'epos:plain','worth':1,'weight':5,'grades':{'master':{'weight':1,'worth':3}}}"),
                        id("epos:smith"), json("{'parent':'epos:worker','gear':'epos:smith','grades':{'master':{'purse':2}}}"),
                        id("a:cook"), json("{'parent':'epos:worker'}"), id("b:cook"), json("{'parent':'epos:worker','grades':null,'faction':'b:own'}")),
                Map.of(id("epos:plain"), json("{'weapons':[1],'outfit':[{'slot':'shirt'}]}"), id("epos:smith"), json("{'weapons':null,'outfit':[{'slot':'gloves'}]}")));
        Map<Identifier, JsonObject> all = parts.all();
        assertEquals(json("{'title':'profession.epos.smith','faction':'a:dale','speed':2,'worth':1,'weight':5,'outfit':[{'slot':'shirt'},{'slot':'gloves'}],'others':{'a:dale_smith/master':1}}"),
                all.get(id("a:dale_smith")));
        assertEquals(json("{'title':'profession.epos.smith.master','faction':'a:hill','speed':2,'worth':3,'weight':1,'purse':2,'outfit':[{'slot':'shirt'},{'slot':'gloves'}]}"),
                all.get(id("a:hill_smith/master")));
        assertEquals(json("{'worth':99}"), all.get(id("a:hill_cook")));
        assertEquals(json("{}"), all.get(id("a:hill_b.cook")).getAsJsonObject("others"));
        assertTrue(all.containsKey(id("b:cook")));
        assertFalse(all.containsKey(id("epos:smith")));
    }

    @Test
    void everyFileLeadsSomewhere() throws IOException {
        NpcParents parts = everybody();
        Map<Identifier, JsonObject> people = parts.all();
        Map<Identifier, JsonObject> behaviors = files("epos/behavior");
        Map<Identifier, JsonObject> factions = files("epos/faction");
        Map<Identifier, JsonObject> trades = files("epos/trade");
        Map<Identifier, JsonObject> dialogues = files("epos/dialogue");
        JsonObject words = json(Files.readString(Path.of("src", "main", "lang", "en_us.json")));
        int composed = parts.lands().size() * parts.professions().keySet().stream().mapToInt(one -> 1 + parts.grades(one).size()).sum();
        assertTrue(people.size() >= composed + parts.people().size(), people.size() + " of " + composed);
        people.forEach((id, whole) -> {
            assertTrue(behaviors.containsKey(id(whole.get("behavior").getAsString())), id + " has no behavior");
            assertFalse(whole.has("faction") && !factions.containsKey(id(whole.get("faction").getAsString())), id + " has no faction");
            assertFalse(whole.has("trade") && !trades.containsKey(id(whole.get("trade").getAsString())), id + " has no trade");
            assertFalse(whole.has("dialogue") && !dialogues.containsKey(id(whole.get("dialogue").getAsString())), id + " has no dialogue");
            assertTrue(words.has(whole.has("title") ? whole.get("title").getAsString() : id.toLanguageKey("entity")), id + " has no name");
            whole.getAsJsonArray("outfit").forEach(slot -> slot.getAsJsonObject().getAsJsonArray("options").forEach(option -> {
                JsonObject piece = option.getAsJsonObject();
                assertTrue(slot.getAsJsonObject().has("chance") && slot.getAsJsonObject().get("chance").getAsFloat() == 0 || !piece.has("palette")
                        || whole.getAsJsonObject("palettes").has(piece.get("palette").getAsString()), id + " " + piece);
            }));
        });
        for (JsonObject behavior : behaviors.values()) {
            assertTrue(!behavior.has("parent") || behaviors.containsKey(id(behavior.get("parent").getAsString())));
        }
        for (JsonObject band : files("epos/road_band").values()) {
            band.getAsJsonArray("members").forEach(one -> assertEquals(band.get("faction"),
                    people.get(id(one.getAsJsonObject().get("data").getAsString())).get("faction")));
        }
    }

    @Test
    void everyLandHasSomebodyForEveryHouse() throws IOException {
        NpcParents parts = everybody();
        Map<Identifier, JsonObject> people = parts.all();
        Map<Identifier, JsonObject> buildings = files("epos/building");
        for (Identifier settlement : files("epos/settlement").keySet()) {
            assertTrue(parts.lands().containsKey(settlement), settlement + " is no land");
        }
        for (JsonObject household : files("epos/household").values()) {
            if (household.has("buildings")) {
                household.getAsJsonArray("buildings").forEach(one -> assertTrue(buildings.containsKey(id(one.getAsString())), one + ""));
            }
            household.getAsJsonArray("people").forEach(one -> {
                JsonObject dweller = one.getAsJsonObject();
                if (dweller.has("npc")) {
                    assertTrue(people.containsKey(id(dweller.get("npc").getAsString())), one + "");
                    return;
                }
                JsonElement who = dweller.get("profession");
                (who.isJsonArray() ? who.getAsJsonArray().asList() : List.of(who))
                        .forEach(profession -> assertTrue(parts.professions().containsKey(id(profession.getAsString())), one + ""));
            });
        }
    }

    @Test
    void everyLandsWeaponIsInTheOwnArms() throws IOException {
        Map<Identifier, JsonObject> arms = files("arms");
        JsonObject kinds = arms.get(id("epos:own")).getAsJsonObject("kinds");
        Map<Identifier, JsonObject> factions = files("epos/faction");
        for (net.picklejar.epos.common.catalog.items.MetalCatalog.Head head : net.picklejar.epos.common.catalog.items.MetalCatalog.HEADS) {
            if (!head.style().equals("common")) {
                assertTrue(kinds.has(head.kind()), head.kind());
                assertTrue(factions.containsKey(id("epos:" + head.style())), head.style());
            }
        }
        for (JsonObject set : arms.values()) {
            assertTrue(!set.has("own") || arms.containsKey(id(set.getAsJsonObject("own").get("arms").getAsString())));
        }
    }

    @Test
    void onlyMoremianWarriorsWearBrigandines() throws IOException {
        Map<Identifier, JsonObject> all = everybody().all();
        JsonObject warrior = all.get(id("epos:moremia_warrior"));
        long cuirasses = warrior.getAsJsonArray("outfit").asList().stream()
                .filter(slot -> slot.getAsJsonObject().get("slot").getAsString().equals("cuirass")).count();
        assertEquals(1, cuirasses);
        assertTrue(warrior.toString().contains("_brigandine"));
        assertTrue(warrior.toString().contains("iron_mail_hauberk"));
        all.forEach((who, person) -> assertTrue(!person.toString().contains("_brigandine") || person.get("faction").getAsString().equals("epos:moremia"), who.toString()));
    }
}
