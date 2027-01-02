package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class BowsTest {
    private static final List<String> SHOOTERS = List.of("bow", "crossbow");

    private static Map<String, JsonObject> files(String folder) throws IOException {
        Map<String, JsonObject> found = new TreeMap<>();
        for (String root : List.of("src/main/resources", "src/generated/resources")) {
            Path path = Path.of(root, "data/epos/smithing", folder);
            if (Files.isDirectory(path)) {
                try (Stream<Path> all = Files.list(path)) {
                    for (Path file : all.filter(one -> one.toString().endsWith(".json")).toList()) {
                        found.put(file.getFileName().toString().replace(".json", ""), JsonParser.parseString(Files.readString(file)).getAsJsonObject());
                    }
                }
            }
        }
        return found;
    }

    private static List<ToolSlots.Slot> slots(String kind) throws IOException {
        List<ToolSlots.Slot> found = new ArrayList<>();
        files("slots").forEach((id, json) -> {
            ToolSlots.Slot slot = ToolSlots.parse(id, json);
            if (slot.suits(kind)) {
                found.add(slot);
            }
        });
        return found;
    }

    private static List<ModularTools.Module> modules() throws IOException {
        ModularTools.ModuleLoader loader = new ModularTools.ModuleLoader();
        return files("modules").values().stream().map(loader::parse).toList();
    }

    private static HeadKinds.Kind kind(String id) throws IOException {
        return HeadKinds.parse(id, files("kinds").get(id));
    }

    private static Set<String> ids(List<ToolSlots.Slot> slots) {
        Set<String> ids = new HashSet<>();
        slots.forEach(slot -> ids.add(slot.id()));
        return ids;
    }

    @Test
    void eachHasItsOwnPlaces() throws IOException {
        assertTrue(ids(slots("bow")).containsAll(Set.of("string", "tips", "backing", "wrap")));
        assertFalse(ids(slots("bow")).contains("binding"));
        assertTrue(ids(slots("crossbow")).containsAll(Set.of("string", "trigger", "stirrup", "binding")));
        assertFalse(ids(slots("crossbow")).contains("wrap"));
        for (String other : List.of("long_sword", "axe", "spear")) {
            Set<String> own = ids(slots(other));
            assertTrue(own.containsAll(Set.of("binding", "wrap")), other);
            assertTrue(own.stream().noneMatch(Set.of("string", "tips", "backing", "trigger", "stirrup")::contains), other);
        }
        assertTrue(kind("bow").bare());
        assertEquals("epos:crossbow", kind("crossbow").item());
    }

    @Test
    void thePlainOneHasOnlyWhatItNeeds() throws IOException {
        Map<String, ModularTools.Module> byItem = new TreeMap<>();
        modules().forEach(module -> byItem.put(module.item(), module));
        for (String shooter : SHOOTERS) {
            ModularTools.Module head = modules().stream().filter(module -> module.becomes().equals("epos:" + shooter)).findFirst().orElseThrow();
            Set<String> has = new HashSet<>(Set.of("head"));
            head.madeWith().forEach(item -> has.add(byItem.get(item).slot()));
            Set<String> needs = new HashSet<>();
            slots(shooter).stream().filter(ToolSlots.Slot::required).map(ToolSlots.Slot::id)
                    .filter(slot -> !slot.equals("guard") && !(shooter.equals("bow") && slot.equals("handle"))).forEach(needs::add);
            assertEquals(needs, has, shooter);
        }
    }

    @Test
    void everyPartIsDrawn() throws IOException {
        for (String shooter : SHOOTERS) {
            String look = Files.readString(Path.of("src/main/resources/assets/epos/items/" + shooter + ".json"));
            Set<String> own = ids(slots(shooter));
            own.removeAll(Set.of("guard", "pommel", "pair"));
            for (ModularTools.Module part : modules()) {
                boolean fits = part.slot().equals("head") ? part.kind().equals(shooter)
                        : part.slot().equals("handle") ? part.length().equals(kind(shooter).handle())
                        : own.contains(part.slot()) && HeadKinds.fits(part.holds(), kind(shooter).holds());
                assertTrue(!fits || part.slot().equals("binding") && part.clasp() > 0 && !part.key().equals("lashing")
                        || look.contains("\"when\": \"" + part.key() + "\""), part.key() + " on " + shooter);
            }
        }
    }

    @Test
    void everyPartCanBeMade() throws IOException {
        Set<String> made = new HashSet<>();
        files("carving").values().forEach(json -> made.add(json.get("make").getAsString()));
        files("anvil").values().forEach(json -> made.add(json.get("result").getAsString()));
        for (ModularTools.Module part : modules()) {
            boolean own = SHOOTERS.contains(part.kind()) || part.length().equals("stock") || Set.of("string", "tips", "trigger", "stirrup").contains(part.slot());
            assertTrue(!own || part.item().contains("rusty") || made.contains(part.item()), part.item());
        }
    }
}
