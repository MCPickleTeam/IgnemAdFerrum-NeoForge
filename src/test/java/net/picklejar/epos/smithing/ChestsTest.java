package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.picklejar.epos.common.catalog.items.MetalCatalog;
import org.junit.jupiter.api.Test;

class ChestsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/epos");
    private static final Path DATA = Path.of("src/main/resources/data/epos");
    private static final String[] METALS = {"iron", "steel", "black_steel", "hartstal", "moralite", "cursed_moralite", "bronze", "rusty_iron"};

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    @Test
    void everyKindIsLearnedAndNamed() throws IOException {
        for (String language : new String[] {"uk_ua", "en_us"}) {
            JsonObject names = json(Path.of("src/main/lang/" + language + ".json"));
            for (MetalCatalog.Part chest : MetalCatalog.CHESTS) {
                JsonObject source = json(DATA.resolve("knowledge_sources/disassemble/armor_" + chest.suffix() + ".json"));
                assertEquals(chest.suffix(), source.getAsJsonObject("when").get("work").getAsString());
                String knowledge = source.getAsJsonArray("grants").get(0).getAsString().substring("epos:".length());
                assertTrue(Files.exists(DATA.resolve("knowledge/" + knowledge + ".json")), knowledge);
                assertTrue(names.has("knowledge.epos." + knowledge.replace('/', '.')), knowledge);
                assertTrue(names.has("smithing.epos.plate." + chest.suffix()), chest.suffix());
            }
            for (String part : new String[] {"back", "belly", "bands", "reinforce", "mirror", "edge", "fur", "gorget"}) {
                JsonObject upgrade = json(DATA.resolve("smithing/upgrades/plate_" + part + ".json"));
                assertTrue(names.has(upgrade.get("label").getAsString()) && names.has(upgrade.get("line").getAsString()), part);
            }
            for (String metal : METALS) {
                assertTrue(names.has("item.epos." + metal + "_cuirass.front"), metal);
            }
        }
    }

    @Test
    void everyPartIsDrawnOnTheBodyItFits() throws IOException {
        for (String part : new String[] {"back", "belly", "bands", "reinforce", "mirror", "edge", "fur", "gorget"}) {
            JsonObject upgrade = json(DATA.resolve("smithing/upgrades/plate_" + part + ".json"));
            String on = (upgrade.has("on") ? upgrade.get("on").getAsString() + "," : "") + (upgrade.has("also_on") ? upgrade.get("also_on").getAsString() : "");
            List<String> pieces = new ArrayList<>();
            for (String one : on.split(",")) {
                if (one.equals("chest")) {
                    MetalCatalog.CHESTS.forEach(chest -> pieces.add(chest.suffix()));
                } else {
                    pieces.add(one.substring(one.indexOf(':') + 1));
                }
            }
            for (String piece : pieces) {
                Set<String> looks = new HashSet<>();
                for (JsonElement quad : json(ASSETS.resolve("worn_mesh/" + piece + ".json")).getAsJsonArray("quads")) {
                    if (quad.getAsJsonObject().has("when")) {
                        looks.addAll(List.of(quad.getAsJsonObject().get("when").getAsString().split(",")));
                    }
                }
                assertTrue(looks.contains(upgrade.get("look").getAsString()), part + " on " + piece);
            }
        }
    }

    @Test
    void everySkinFitsItsMeshAndEveryIconIsThere() throws IOException {
        List<String> ids = new ArrayList<>(List.of("cuir_bouilli_cuirass"));
        MetalCatalog.CHESTS.forEach(chest -> ids.add(chest.suffix()));
        for (String piece : ids) {
            JsonObject mesh = json(ASSETS.resolve("worn_mesh/" + piece + ".json"));
            assertTrue(mesh.getAsJsonArray("quads").size() > 4, piece);
            for (String metal : METALS) {
                String id = piece.startsWith("cuir_") ? piece : metal + "_" + piece;
                for (String layer : new String[] {"", "_dirt", "_blood"}) {
                    var skin = ImageIO.read(ASSETS.resolve("textures/entity/worn/" + id + layer + ".png").toFile());
                    assertEquals(mesh.getAsJsonArray("texture_size").get(0).getAsInt(), skin.getWidth(), id);
                    assertEquals(mesh.getAsJsonArray("texture_size").get(1).getAsInt(), skin.getHeight(), id);
                }
                if (!piece.startsWith("cuir_")) {
                    models(json(ASSETS.resolve("items/" + id + ".json")), id);
                }
            }
        }
    }

    @Test
    void aSharedPartTeachesNobodysArmour() throws IOException {
        ArmorRecipes.use(ArmorAssemblyTest.recipes());
        List<String> shared = List.of("epos:armor/banded_cuirass", "epos:faction/moremia/brigandine", "epos:smithing/plate");
        assertEquals(List.of("epos:smithing/plate"), MailWork.telling(shared));
        assertEquals(List.of("epos:armor/peascod_cuirass"), MailWork.telling(List.of("epos:armor/peascod_cuirass")));
    }

    @Test
    void aBetterPartOfABetterMetalHoldsMore() {
        MetalCatalog iron = MetalCatalog.byId("iron");
        MetalCatalog steel = MetalCatalog.byId("steel");
        assertTrue(Upgrades.strength(steel, 50) > Upgrades.strength(iron, 50));
        assertTrue(Upgrades.strength(iron, 95) > Upgrades.strength(iron, 50));
        assertTrue(Upgrades.strength(iron, 5) < Upgrades.strength(iron, 50));
        assertTrue(MetalCatalog.byId("bronze").heft() > iron.heft());
        assertEquals(1, iron.heft(), 0.001);
    }

    @Test
    void everyMetalOfAPartHasItsSkin() {
        for (String metal : METALS) {
            for (String layer : new String[] {"", "_dirt", "_blood", "_dye", "_trim"}) {
                assertTrue(Files.exists(ASSETS.resolve("textures/entity/worn/" + metal + "_cuir_bouilli_cuirass" + layer + ".png")), metal + layer);
            }
        }
    }

    @Test
    void everyPieceTakesVanillaTrims() throws IOException {
        for (var part : Stream.concat(MetalCatalog.HELMETS.stream().filter(one -> one != MetalCatalog.HELMET), MetalCatalog.CHESTS.stream()).toList()) {
            String kind = part.suffix();
            JsonObject mesh = JsonParser.parseString(Files.readString(ASSETS.resolve("worn_mesh/" + kind + ".json"))).getAsJsonObject();
            assertEquals(MetalCatalog.isHelmet(kind) ? "head" : "body", mesh.get("trim").getAsString(), kind);
            assertTrue(Files.exists(ASSETS.resolve("textures/item/" + kind + "_ornament.png")), kind);
            for (String metal : METALS) {
                assertTrue(Files.readString(ASSETS.resolve("items/" + metal + "_" + kind + ".json")).contains("epos:item/" + kind + "_ornament"), metal + kind);
            }
        }
    }

    private static void models(JsonElement element, String id) throws IOException {
        if (element.isJsonArray()) {
            for (JsonElement one : element.getAsJsonArray()) {
                models(one, id);
            }
        } else if (element.isJsonObject()) {
            for (var entry : element.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals("model") && entry.getValue().isJsonPrimitive()) {
                    String texture = entry.getValue().getAsString().substring("epos:item/".length());
                    assertTrue(Files.exists(ASSETS.resolve("textures/item/" + texture + ".png")), id + " " + texture);
                } else {
                    models(entry.getValue(), id);
                }
            }
        }
    }
}
