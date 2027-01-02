package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.picklejar.epos.common.catalog.items.MetalCatalog;
import org.junit.jupiter.api.Test;

class ArmorAssemblyTest {
    private static final Path DATA = Path.of("src/main/resources/data/epos");
    private static final List<String> ARMOUR = List.of("iron", "steel", "black_steel", "hartstal", "moralite", "cursed_moralite", "bronze");

    private static Map<String, JsonObject> folder(String name) throws IOException {
        Map<String, JsonObject> found = new TreeMap<>();
        try (var files = Files.list(DATA.resolve("smithing/" + name))) {
            for (Path file : files.toList()) {
                found.put(file.getFileName().toString().replace(".json", ""), JsonParser.parseString(Files.readString(file)).getAsJsonObject());
            }
        }
        return found;
    }

    static Map<String, ArmorRecipes.Recipe> recipes() throws IOException {
        Map<String, ArmorRecipes.Recipe> found = new HashMap<>();
        folder("armor").forEach((kind, json) -> found.put(kind, ArmorRecipes.parse(kind, json)));
        return found;
    }

    private static Map<String, Upgrades.Upgrade> upgrades() throws IOException {
        Map<String, Upgrades.Upgrade> found = new TreeMap<>();
        folder("upgrades").forEach((id, json) -> found.put(id, Upgrades.parse("epos:" + id, json)));
        return found;
    }

    private static boolean made(String metal, String suffix) {
        MetalCatalog one = MetalCatalog.byId(metal);
        return one.parts().stream().anyMatch(part -> one.itemId(part).equals(metal + "_" + suffix));
    }

    @Test
    void everyKindOfPlateArmourHasItsRecipe() throws IOException {
        var recipes = recipes();
        assertEquals(MetalCatalog.PLATE_PIECES.stream().map(MetalCatalog.Part::suffix).collect(Collectors.toSet()), recipes.keySet());
        for (var recipe : recipes.values()) {
            for (String metal : ARMOUR) {
                assertTrue(made(metal, recipe.from()), metal + " " + recipe.from());
                for (MailWork.Need need : recipe.needs()) {
                    assertEquals(need.item().contains("{metal}"), need.any(), recipe.kind());
                    if (need.any()) {
                        assertTrue(made(metal, need.item().substring("epos:{metal}_".length())), metal + " " + need.item());
                    }
                }
            }
            assertTrue(recipe.needs().stream().anyMatch(need -> need.item().equals(recipe.binding())), recipe.kind());
            assertTrue(Files.exists(DATA.resolve("knowledge/" + recipe.knowledge().substring("epos:".length()) + ".json")), recipe.knowledge());
        }
    }

    @Test
    void aNewPieceHasNoParts() throws IOException {
        for (var upgrade : upgrades().values()) {
            String part = upgrade.needs().isEmpty() ? "" : upgrade.needs().getFirst().item();
            for (var recipe : recipes().values()) {
                assertTrue(part.isEmpty() || !upgrade.on().contains(recipe.kind()) || recipe.needs().stream().noneMatch(need -> need.item().equals(part)),
                        recipe.kind() + " already has " + upgrade.id());
            }
        }
        String defaults = Files.readString(Path.of("src/main/java/net/picklejar/epos/smithing/Batches.java"));
        for (String component : new String[] {"BACK", "BELLY", "FACE", "CHAINED"}) {
            assertFalse(defaults.contains("Smithing." + component), component);
        }
    }

    @Test
    void everyPartHasANamedPlaceAndComesOff() throws IOException {
        var slots = folder("armor_slots").keySet();
        for (var upgrade : upgrades().values()) {
            assertTrue(slots.contains(upgrade.slot()), upgrade.id() + " " + upgrade.slot());
            assertTrue(upgrade.comesOff(), upgrade.id());
        }
        for (String language : new String[] {"uk_ua", "en_us"}) {
            JsonObject names = JsonParser.parseString(Files.readString(Path.of("src/main/lang/" + language + ".json"))).getAsJsonObject();
            for (String slot : slots) {
                assertTrue(names.has(new ArmorSlots.Slot(slot, 0).lang()), language + " " + slot);
            }
        }
    }

    @Test
    void partsThatShareDataShareThePlace() throws IOException {
        var all = upgrades().values();
        for (var one : all) {
            for (var other : all) {
                if (one.sets().keySet().equals(other.sets().keySet())) {
                    assertEquals(one.slot(), other.slot(), one.id() + " " + other.id());
                }
            }
        }
    }

    @Test
    void ringsGoOnLikeAnyOtherPart() throws IOException {
        var rings = upgrades().get("plate_chain");
        assertEquals("epos:{metal}_chains", rings.needs().getFirst().item());
        assertFalse(rings.look().isEmpty());
        assertTrue(rings.weight() > 0);
        assertEquals(java.util.Set.of("helmet", "vambraces", "greaves"), rings.armorBy().keySet());
        for (String metal : ARMOUR) {
            assertTrue(made(metal, "chains"), metal);
        }
    }
}
