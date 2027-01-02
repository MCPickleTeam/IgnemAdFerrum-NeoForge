package net.picklejar.epos.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class BeltTest {
    private static final Path DATA = Path.of("src/main/resources/data/epos");
    private static final Path ASSETS = Path.of("src/main/resources/assets/epos");

    private static JsonObject read(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    @Test
    void everyRestrictedBagHasPlacesAndKnownHeads() throws Exception {
        JsonObject places = read(DATA.resolve("data_maps/item/bag_places.json")).getAsJsonObject("values");
        JsonObject holds = read(DATA.resolve("data_maps/item/bag_holds.json")).getAsJsonObject("values");
        Set<String> seen = new HashSet<>();
        for (String bag : holds.keySet()) {
            assertTrue(places.has(bag), bag);
            JsonObject one = holds.getAsJsonObject(bag);
            assertTrue(one.has("items") || one.has("heads"), bag);
            if (one.has("heads")) {
                assertEquals(1, places.get(bag).getAsInt(), bag);
                for (JsonElement head : one.getAsJsonArray("heads")) {
                    JsonObject kind = read(DATA.resolve("smithing/kinds/" + head.getAsString() + ".json"));
                    assertTrue(kind.get("blade").getAsBoolean(), head.getAsString());
                    assertTrue(seen.add(head.getAsString()), "two sheaths for " + head);
                }
            }
        }
    }

    @Test
    void everyBagHasItsModels() throws Exception {
        for (String bag : read(DATA.resolve("data_maps/item/bag_places.json")).getAsJsonObject("values").keySet()) {
            String name = bag.substring("epos:".length());
            assertTrue(Files.exists(ASSETS.resolve("items/" + name + ".json")), name);
            Matcher used = Pattern.compile("\"epos:(item/[a-z_/0-9]+)\"").matcher(Files.readString(ASSETS.resolve("items/" + name + ".json")));
            while (used.find()) {
                JsonObject model = read(ASSETS.resolve("models/" + used.group(1) + ".json"));
                for (String texture : model.getAsJsonObject("textures").keySet()) {
                    String file = model.getAsJsonObject("textures").get(texture).getAsString().substring("epos:".length());
                    assertTrue(Files.exists(ASSETS.resolve("textures/" + file + ".png")), file);
                }
                if (!model.has("elements")) {
                    continue;
                }
                for (JsonElement element : model.getAsJsonArray("elements")) {
                    for (String end : List.of("from", "to")) {
                        for (JsonElement at : element.getAsJsonObject().getAsJsonArray(end)) {
                            assertTrue(at.getAsDouble() >= -16 && at.getAsDouble() <= 32, name + " " + at);
                        }
                    }
                }
            }
        }
    }

    @Test
    void largeWeaponsAreKnown() throws Exception {
        assertTrue(read(DATA.resolve("smithing/kinds/long_sword.json")).get("bulky").getAsBoolean());
        assertEquals("back", read(DATA.resolve("smithing/kinds/great_sword.json")).get("carry").getAsString());
        for (String small : List.of("dagger", "short_sword")) {
            JsonObject kind = read(DATA.resolve("smithing/kinds/" + small + ".json"));
            assertTrue(!kind.has("bulky") && !kind.has("carry"), small);
        }
    }

    @Test
    void partsOfASheathDoNothingElse() throws Exception {
        for (String id : List.of("dark", "wood", "cord", "red", "fittings")) {
            JsonObject part = read(DATA.resolve("smithing/upgrades/sheath_" + id + ".json"));
            for (String number : List.of("weight", "warmth", "durability", "armor", "armor_by", "knowledge")) {
                assertTrue(!part.has(number), id + " " + number);
            }
        }
    }

    @Test
    void bothBeltPlacesTakeEveryBag() {
        assertEquals(List.of(EquipmentSlotKind.BAG, EquipmentSlotKind.BELT), TooHeavyTho.BELT);
        assertTrue(EquipmentSlotKind.BELT.keptIndex() >= 0 && EquipmentSlotKind.BAG.keptIndex() >= 0);
    }
}
