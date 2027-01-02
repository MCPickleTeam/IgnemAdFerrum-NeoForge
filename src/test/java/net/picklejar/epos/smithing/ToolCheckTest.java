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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class ToolCheckTest {
    private static Map<String, JsonObject> files(String folder) throws IOException {
        Map<String, JsonObject> found = new TreeMap<>();
        for (String root : List.of("src/main/resources", "src/generated/resources")) {
            Path path = Path.of(root, "data/epos/smithing", folder);
            if (Files.isDirectory(path)) {
                try (Stream<Path> all = Files.walk(path)) {
                    for (Path file : all.filter(one -> one.toString().endsWith(".json")).toList()) {
                        String name = path.relativize(file).toString().replace('\\', '/');
                        found.put(name.substring(0, name.length() - 5), JsonParser.parseString(Files.readString(file)).getAsJsonObject());
                    }
                }
            }
        }
        return found;
    }

    private static List<HeadKinds.Kind> kinds() throws IOException {
        return files("kinds").entrySet().stream().map(file -> HeadKinds.parse(file.getKey(), file.getValue())).toList();
    }

    private static List<ModularTools.Module> modules() throws IOException {
        ModularTools.ModuleLoader loader = new ModularTools.ModuleLoader();
        return files("modules").values().stream().map(loader::parse).toList();
    }

    private static List<String> check(List<ModularTools.Module> modules, List<HeadKinds.Kind> kinds) throws IOException {
        Set<String> materials = files("tool_materials").values().stream().map(json -> json.get("material").getAsString()).collect(Collectors.toSet());
        return ToolCheck.problems(modules, Map.of("trial:head", Identifier.parse("trial:smithing/modules/head.json")),
                files("slots").keySet(), kinds, materials);
    }

    private static List<String> check(String json) throws IOException {
        return check(List.of(new ModularTools.ModuleLoader().parse(JsonParser.parseString(json).getAsJsonObject())), kinds());
    }

    @Test
    void ownPartsAreFine() throws IOException {
        List<ModularTools.Module> modules = modules();
        assertFalse(modules.isEmpty());
        assertEquals(List.of(), check(modules, kinds()));
    }

    @Test
    void mistakesNameTheFile() throws IOException {
        List<String> found = new ArrayList<>(check("{\"item\":\"trial:head\",\"slot\":\"head\",\"kind\":\"axxe\",\"material\":\"irn\"}"));
        assertEquals(2, found.size());
        assertTrue(found.get(0).startsWith("trial:smithing/modules/head.json: unknown kind \"axxe\""));
        assertTrue(found.get(1).startsWith("trial:smithing/modules/head.json: unknown material \"irn\""));
        assertEquals(1, check("{\"item\":\"trial:head\",\"slot\":\"hed\"}").size());
        assertEquals(1, check("{\"item\":\"trial:head\",\"slot\":\"binding\",\"holds\":\"tnag\"}").size());
    }

    @Test
    void ownPartsHoldAsBefore() throws IOException {
        for (ModularTools.Module module : modules()) {
            for (HeadKinds.Kind kind : kinds()) {
                boolean eye = kind.holds().equals("eye");
                boolean before = switch (module.holds()) {
                    case "eye" -> eye;
                    case "tang", "stock" -> kind.holds().equals(module.holds());
                    case "pair" -> false;
                    default -> true;
                };
                assertEquals(before, HeadKinds.fits(module.holds(), kind.holds()), module.item() + " on " + kind.id());
            }
        }
    }

    @Test
    void onlyTheHammerForges() throws IOException {
        assertEquals(List.of("hammer"), kinds().stream().filter(HeadKinds.Kind::hammer).map(HeadKinds.Kind::id).toList());
        assertTrue(HeadKinds.parse("sledge", JsonParser.parseString("{\"hammer\":true}").getAsJsonObject()).hammer());
    }

    @Test
    void handlesAreAsLongAsBefore() throws IOException {
        for (HeadKinds.Kind kind : kinds()) {
            if (kind.shoots()) {
                continue;
            }
            boolean pole = List.of("spear", "broad_axe", "halberd").contains(kind.id());
            assertEquals(kind.blade() && !kind.id().equals("great_sword") ? "short" : pole ? "long" : "normal", kind.handle(), kind.id());
        }
    }

    @Test
    void everyPartOfOursHasItsLook() throws IOException {
        String looks = "";
        for (String item : List.of("modular_tool", "bow", "crossbow")) {
            looks += Files.readString(Path.of("src/main/resources/assets/epos/items/" + item + ".json"));
        }
        for (ModularTools.Module part : modules()) {
            assertEquals("", part.look(), part.item());
            assertTrue(!part.slot().equals(ToolSlots.HEAD) || looks.contains("\"when\": \"" + part.key() + "\""), part.key());
        }
    }

    @Test
    void addonsBringTheirOwnHold() throws IOException {
        assertTrue(HeadKinds.fits("socket", "socket"));
        assertFalse(HeadKinds.fits("socket", "tang"));
        assertFalse(HeadKinds.fits("tang", "socket"));
        List<HeadKinds.Kind> kinds = new ArrayList<>(kinds());
        kinds.add(HeadKinds.parse("lance", JsonParser.parseString("{\"holds\":\"socket\"}").getAsJsonObject()));
        assertEquals(1, check(modules(), kinds).size());
        List<ModularTools.Module> modules = new ArrayList<>(modules());
        modules.add(new ModularTools.ModuleLoader().parse(JsonParser.parseString("{\"item\":\"trial:pole\",\"slot\":\"handle\",\"holds\":\"socket\"}").getAsJsonObject()));
        assertEquals(List.of(), check(modules, kinds));
    }
}
