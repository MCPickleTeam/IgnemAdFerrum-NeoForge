package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.picklejar.epos.common.catalog.items.MetalCatalog;
import org.junit.jupiter.api.Test;

class HelmetsTest {
    private static final List<String> PARTS = List.of("helmet_visor", "helmet_nasal", "helmet_cheeks", "helmet_cheeks_shishak", "helmet_fur", "helmet_plume", "helmet_band");

    @Test
    void everyPartGoesWhereItIsDrawn() throws IOException {
        for (String part : PARTS) {
            var upgrade = upgrade(part);
            List<String> usual = List.of(upgrade.on().split(","));
            List<String> unusual = upgrade.alsoOn().isEmpty() ? List.of() : List.of(upgrade.alsoOn().split(","));
            assertTrue(Collections.disjoint(usual, unusual), part);
            assertEquals("epos:inventive", upgrade.widenedBy());
            assertTrue(upgrade.comesOff());
            for (String helmet : Stream.concat(usual.stream(), unusual.stream()).toList()) {
                String mesh = Files.readString(ASSETS.resolve("worn_mesh/" + helmet + ".json"));
                assertTrue(mesh.contains("\"when\": \"" + upgrade.look()), helmet + " " + upgrade.look());
                for (String metal : new String[] {"iron", "steel", "black_steel", "hartstal", "moralite", "cursed_moralite", "bronze", "rusty_iron"}) {
                    var models = Pattern.compile("epos:item/([a-z_]+)").matcher(Files.readString(ASSETS.resolve("items/" + metal + "_" + helmet + ".json")));
                    boolean drawn = false;
                    while (models.find()) {
                        if (models.group(1).equals(metal + "_" + helmet)) {
                            continue;
                        }
                        assertTrue(Files.exists(ASSETS.resolve("models/item/" + models.group(1) + ".json")), models.group(1));
                        assertTrue(Files.exists(ASSETS.resolve("textures/item/" + models.group(1) + ".png")), models.group(1));
                        drawn |= models.group(1).endsWith("_" + upgrade.look());
                    }
                    assertTrue(drawn, metal + helmet + upgrade.look());
                }
            }
        }
    }

    @Test
    void theVisorLeavesNoRoomForTheNasalOrCheeks() throws IOException {
        var visor = upgrade("helmet_visor");
        assertEquals(visor.sets().keySet(), upgrade("helmet_nasal").sets().keySet());
        assertEquals(List.of("epos:helmet_visor"), upgrade("helmet_cheeks").notWith());
        assertEquals(List.of("epos:plate_chain", "epos:helmet_visor"), upgrade("helmet_cheeks_shishak").notWith());
        assertTrue(visor.armor().get("stamina_cost_increase").getAsDouble() > 0);
    }

    private static Upgrades.Upgrade upgrade(String id) throws IOException {
        return Upgrades.parse("epos:" + id, JsonParser.parseString(Files.readString(DATA.resolve("smithing/upgrades/" + id + ".json"))).getAsJsonObject());
    }

    private static final Path ASSETS = Path.of("src/main/resources/assets/epos");
    private static final Path DATA = Path.of("src/main/resources/data/epos");

    @Test
    void everyHelmetHasItsBowlKnowledgeAndName() throws IOException {
        String ukrainian = Files.readString(Path.of("src/main/lang/uk_ua.json"));
        assertEquals(MetalCatalog.HELMETS.size(), MetalCatalog.BOWLS.size());
        for (int i = 0; i < MetalCatalog.HELMETS.size(); i++) {
            String helmet = MetalCatalog.HELMETS.get(i).suffix();
            assertEquals(helmet + "_bowl", MetalCatalog.BOWLS.get(i).suffix());
            assertTrue(Files.exists(DATA.resolve("smithing/shapes/" + helmet + "_bowl.json")), helmet);
            assertTrue(Files.exists(DATA.resolve("knowledge/armor/" + helmet + ".json")), helmet);
            assertTrue(Files.exists(DATA.resolve("knowledge_sources/disassemble/armor_" + helmet + ".json")), helmet);
            for (String key : new String[] {"knowledge.epos.armor." + helmet, "smithing.epos.plate." + helmet, "smithing.epos.form." + helmet + "_bowl"}) {
                assertTrue(ukrainian.contains("\"" + key + "\""), key);
            }
        }
    }

    @Test
    void everyMeshFitsTheSkinOfEveryMetal() throws IOException {
        for (MetalCatalog.Part helmet : MetalCatalog.HELMETS) {
            if (helmet == MetalCatalog.HELMET) {
                continue;
            }
            JsonObject mesh = JsonParser.parseString(Files.readString(ASSETS.resolve("worn_mesh/" + helmet.suffix() + ".json"))).getAsJsonObject();
            int width = mesh.getAsJsonArray("texture_size").get(0).getAsInt();
            int height = mesh.getAsJsonArray("texture_size").get(1).getAsInt();
            for (var quad : mesh.getAsJsonArray("quads")) {
                var uv = quad.getAsJsonObject().getAsJsonArray("uv");
                assertEquals(12, quad.getAsJsonObject().getAsJsonArray("at").size());
                for (int i = 0; i < 8; i++) {
                    float value = uv.get(i).getAsFloat();
                    assertTrue(value >= 0 && value <= (i % 2 == 0 ? width : height), helmet.suffix());
                }
            }
            for (String metal : new String[] {"iron", "steel", "black_steel", "hartstal", "moralite", "cursed_moralite", "bronze", "rusty_iron"}) {
                for (String layer : new String[] {"", "_dirt", "_blood"}) {
                    var skin = ImageIO.read(ASSETS.resolve("textures/entity/worn/" + metal + "_" + helmet.suffix() + layer + ".png").toFile());
                    assertEquals(width, skin.getWidth());
                    assertEquals(height, skin.getHeight());
                }
                for (String icon : new String[] {"", "_bowl", "_chained"}) {
                    assertTrue(Files.exists(ASSETS.resolve("textures/item/" + metal + "_" + helmet.suffix() + icon + ".png")), metal + helmet.suffix() + icon);
                }
            }
        }
    }
}
