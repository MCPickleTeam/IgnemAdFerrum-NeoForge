package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.picklejar.epos.common.catalog.items.MetalCatalog;
import org.junit.jupiter.api.Test;

class LimbsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/epos");
    private static final Path DATA = Path.of("src/main/resources/data/epos");
    private static final List<String> METALS = List.of("iron", "steel", "black_steel", "hartstal", "moralite", "cursed_moralite", "bronze", "rusty_iron");
    private static final List<String> PARTS = List.of("arm_shoulder_lames", "arm_shoulder_plate", "arm_shoulder_scales",
            "arm_shoulder_simple", "arm_elbow", "leg_knee");

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static Set<String> looks(String kind) throws IOException {
        Set<String> looks = new HashSet<>();
        for (JsonElement quad : json(ASSETS.resolve("worn_mesh/" + kind + ".json")).getAsJsonArray("quads")) {
            if (quad.getAsJsonObject().has("when")) {
                looks.addAll(List.of(quad.getAsJsonObject().get("when").getAsString().split(",")));
            }
        }
        return looks;
    }

    @Test
    void everyKindIsMadeLearnedAndNamed() throws IOException {
        Set<String> made = new HashSet<>();
        for (String language : List.of("uk_ua", "en_us")) {
            JsonObject names = json(Path.of("src/main/lang/" + language + ".json"));
            for (MetalCatalog.Part limb : MetalCatalog.LIMBS) {
                String kind = limb.suffix();
                assertTrue(made.add(language + kind), kind);
                assertEquals(kind, json(DATA.resolve("knowledge_sources/disassemble/armor_" + kind + ".json")).getAsJsonObject("when").get("work").getAsString());
                assertTrue(Files.exists(DATA.resolve("knowledge/armor/" + kind + ".json")), kind);
                assertTrue(names.has("knowledge.epos.armor." + kind) && names.has("smithing.epos.plate." + kind), kind);
            }
            for (String part : PARTS) {
                JsonObject upgrade = json(DATA.resolve("smithing/upgrades/" + part + ".json"));
                assertTrue(names.has(upgrade.get("label").getAsString()) && names.has(upgrade.get("line").getAsString()), part);
            }
            assertTrue(names.has("smithing.epos.form.sabaton_shell"));
        }
        assertEquals(10, MetalCatalog.LIMBS.size());
    }

    @Test
    void everyPartIsDrawnOnThePieceItFits() throws IOException {
        for (String part : PARTS) {
            JsonObject upgrade = json(DATA.resolve("smithing/upgrades/" + part + ".json"));
            String on = upgrade.get("on").getAsString() + (upgrade.has("also_on") ? "," + upgrade.get("also_on").getAsString() : "");
            for (String kind : on.split(",")) {
                assertTrue(MetalCatalog.isArms(kind) || MetalCatalog.isLegs(kind), kind);
                assertTrue(looks(kind).contains(upgrade.get("look").getAsString()), part + " on " + kind);
            }
        }
        for (MetalCatalog.Part limb : MetalCatalog.LIMBS) {
            if (!MetalCatalog.isFeet(limb.suffix())) {
                assertTrue(looks(limb.suffix()).containsAll(List.of("chained", "lined")), limb.suffix());
            }
        }
    }

    @Test
    void everySkinFitsItsMeshAndEveryIconIsThere() throws IOException {
        for (MetalCatalog.Part limb : MetalCatalog.LIMBS) {
            String kind = limb.suffix();
            JsonObject mesh = json(ASSETS.resolve("worn_mesh/" + kind + ".json"));
            assertEquals(MetalCatalog.isArms(kind) ? "arms" : MetalCatalog.isLegs(kind) ? "legs" : "feet", mesh.get("trim").getAsString());
            for (String metal : METALS) {
                String id = metal + "_" + kind;
                for (String layer : List.of("", "_dirt", "_blood")) {
                    var skin = ImageIO.read(ASSETS.resolve("textures/entity/worn/" + id + layer + ".png").toFile());
                    assertEquals(mesh.getAsJsonArray("texture_size").get(0).getAsInt(), skin.getWidth(), id);
                    assertEquals(mesh.getAsJsonArray("texture_size").get(1).getAsInt(), skin.getHeight(), id);
                }
                String item = Files.readString(ASSETS.resolve("items/" + id + ".json"));
                assertTrue(item.contains("epos:item/" + kind + "_ornament"), id);
                var models = java.util.regex.Pattern.compile("epos:item/([a-z_]+)").matcher(item);
                while (models.find()) {
                    assertTrue(Files.exists(ASSETS.resolve("textures/item/" + models.group(1) + ".png")), id + " " + models.group(1));
                    assertTrue(Files.exists(ASSETS.resolve("models/item/" + models.group(1) + ".json"))
                            || Files.exists(Path.of("src/generated/resources/assets/epos/models/item/" + models.group(1) + ".json")), id + " " + models.group(1));
                }
            }
        }
    }

    @Test
    void everyPieceGuardsItsOwnPlace() throws IOException {
        JsonObject numbers = json(Path.of("src/generated/resources/data/epos/combat/armor/metals.json")).getAsJsonObject("items");
        Map<String, String> places = Map.of("vambrace", "arm", "greaves", "calf", "boots", "foot");
        for (MetalCatalog.Part limb : MetalCatalog.LIMBS) {
            JsonObject piece = numbers.getAsJsonObject("epos:iron_" + limb.suffix());
            assertNotNull(piece, limb.suffix());
            String slot = MetalCatalog.isArms(limb.suffix()) ? "vambrace" : MetalCatalog.isLegs(limb.suffix()) ? "greaves" : "boots";
            assertTrue(piece.getAsJsonObject("protected_parts").has(places.get(slot)), limb.suffix());
            assertTrue(!piece.getAsJsonObject("protected_parts").has("shoulder"), limb.suffix());
        }
        for (String part : PARTS) {
            JsonObject guards = json(DATA.resolve("smithing/upgrades/" + part + ".json")).getAsJsonObject("armor").getAsJsonObject("protected_parts");
            assertTrue(guards.has(part.startsWith("arm_shoulder") ? "shoulder" : part.equals("arm_elbow") ? "arm" : "knee"), part);
        }
    }

    @Test
    void theLandsWearWhatExists() throws IOException {
        Set<String> kinds = new HashSet<>();
        for (String file : List.of("gear/warrior", "gear/bandit", "land/ternus")) {
            String text = Files.readString(DATA.resolve("npc/" + file + ".json"));
            for (MetalCatalog.Part limb : MetalCatalog.LIMBS) {
                for (String metal : METALS) {
                    if (text.contains("\"epos:" + metal + "_" + limb.suffix() + "\"")) {
                        kinds.add(limb.suffix());
                    }
                }
            }
            for (var part = java.util.regex.Pattern.compile("\"epos:((?:arm|leg)_[a-z_]+)\"").matcher(text); part.find(); ) {
                assertTrue(PARTS.contains(part.group(1)), part.group(1));
            }
        }
        assertEquals(new HashSet<>(Arrays.asList(MetalCatalog.LIMBS.stream().map(MetalCatalog.Part::suffix).toArray())), kinds);
    }
}
