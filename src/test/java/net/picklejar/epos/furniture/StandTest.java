package net.picklejar.epos.furniture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class StandTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/epos");

    @Test
    void modelsStayWithinReach() throws Exception {
        for (String name : List.of("armour_stand", "armour_stand_top", "armour_stand_limbs", "armour_stand_item", "weapon_rack", "weapon_rack_wall",
                "weapon_stand", "weapon_stand_side", "weapon_stand_item", "grindstone", "grindstone_stool", "grindstone_wheel")) {
            JsonObject model = JsonParser.parseString(Files.readString(ASSETS.resolve("models/block/" + name + ".json"))).getAsJsonObject();
            for (JsonElement element : model.getAsJsonArray("elements")) {
                for (String end : List.of("from", "to")) {
                    for (JsonElement at : element.getAsJsonObject().getAsJsonArray(end)) {
                        assertTrue(at.getAsDouble() >= -16 && at.getAsDouble() <= 32, name + " " + at);
                    }
                }
                element.getAsJsonObject().getAsJsonObject("faces").entrySet().forEach(face -> assertTrue(
                        model.getAsJsonObject("textures").has(face.getValue().getAsJsonObject().get("texture").getAsString().substring(1)), name));
            }
        }
    }

    @Test
    void everyStateHasItsModel() throws Exception {
        for (String block : List.of("armour_stand", "weapon_rack", "weapon_stand", "grindstone")) {
            JsonObject variants = JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/" + block + ".json"))).getAsJsonObject().getAsJsonObject("variants");
            assertEquals(8, variants.size(), block);
            variants.entrySet().forEach(one -> assertTrue(Files.exists(ASSETS.resolve("models/"
                    + one.getValue().getAsJsonObject().get("model").getAsString().substring("epos:".length()) + ".json")), block + " " + one.getKey()));
        }
    }
}
