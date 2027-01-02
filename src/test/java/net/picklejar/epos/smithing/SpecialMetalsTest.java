package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.picklejar.epos.common.catalog.items.MetalCatalog;
import org.junit.jupiter.api.Test;

class SpecialMetalsTest {
    private static final Path TEXTURES = Path.of("src/main/resources/assets/epos/textures");
    private static final Path DATA = Path.of("src/main/resources/data/epos");
    private static final MetalCatalog VORNSHTAR = MetalCatalog.byId("black_steel");
    private static final List<MetalCatalog> SPECIAL = List.of(VORNSHTAR, MetalCatalog.byId("hartstal"), MetalCatalog.byId("moralite"),
            MetalCatalog.byId("cursed_moralite"));

    @Test
    void theyServeForArmourAndWeaponsAlike() {
        for (MetalCatalog metal : SPECIAL) {
            List<MetalCatalog.Part> parts = metal.parts();
            assertTrue(parts.containsAll(MetalCatalog.PLATE_PIECES) && parts.containsAll(MetalCatalog.SHAPED) && parts.containsAll(MetalCatalog.MAIL_PIECES), metal.id);
            assertTrue(parts.contains(MetalCatalog.NAILS) && parts.contains(MetalCatalog.GUARD) && parts.contains(MetalCatalog.POMMEL), metal.id);
        }
    }

    @Test
    void vornshtarAndHartstalAreEqualButNotAlike() {
        MetalCatalog hartstal = MetalCatalog.byId("hartstal");
        double ours = 0, theirs = 0;
        for (String blow : List.of("thrust", "strike", "slash")) {
            ours += VORNSHTAR.against(blow);
            theirs += hartstal.against(blow);
        }
        assertEquals(ours, theirs, 0.001);
        assertEquals((double) VORNSHTAR.damage * VORNSHTAR.durability, (double) hartstal.damage * hartstal.durability, 1);
        assertEquals(VORNSHTAR.tier, hartstal.tier);
        assertTrue(hartstal.damage > VORNSHTAR.damage && hartstal.against("slash") > VORNSHTAR.against("slash"));
        assertTrue(VORNSHTAR.durability > hartstal.durability && VORNSHTAR.lasts > hartstal.lasts && VORNSHTAR.heft() > hartstal.heft() && VORNSHTAR.against("thrust") > hartstal.against("thrust"));
    }

    @Test
    void everythingOfItIsDrawn() {
        for (MetalCatalog metal : SPECIAL) {
            for (MetalCatalog.Part part : metal.parts()) {
                String id = metal.itemId(part);
                assertTrue(Files.exists(TEXTURES.resolve("item/" + id + ".png")), id);
                if (part.gear() != null) {
                    for (String layer : List.of("", "_dirt", "_blood")) {
                        assertTrue(Files.exists(TEXTURES.resolve("entity/worn/" + id + layer + ".png")), id + layer);
                    }
                }
            }
        }
    }

    @Test
    void itIsBetterThanSteelButNotByMuch() {
        MetalCatalog steel = MetalCatalog.byId("steel");
        for (MetalCatalog metal : SPECIAL) {
            for (String blow : List.of("thrust", "strike", "slash")) {
                double more = metal.against(blow) / steel.against(blow);
                assertTrue(more > 1 && more < 1.2, metal.id + " " + blow + " " + more);
            }
        }
        assertTrue(VORNSHTAR.against("thrust") > VORNSHTAR.against("slash"));
        assertTrue(VORNSHTAR.heft() > steel.heft());
    }

    @Test
    void itIsASecretAndNobodySellsIt() throws IOException {
        for (MetalCatalog metal : SPECIAL) {
            assertTrue(Files.exists(DATA.resolve("knowledge/" + metal.knowledge.substring("epos:".length()) + ".json")), metal.id);
            String file = metal == VORNSHTAR ? "vornshtar" : metal.id;
            var source = JsonParser.parseString(Files.readString(DATA.resolve("knowledge_sources/disassemble/metal_" + file + ".json"))).getAsJsonObject();
            assertTrue(source.getAsJsonObject("when").get("metal").getAsString().equals(metal.id), metal.id);
            assertTrue(source.getAsJsonArray("grants").get(0).getAsString().equals(metal.knowledge), metal.id);
        }
        try (var trades = Files.list(DATA.resolve("epos/trade"))) {
            for (Path trade : trades.toList()) {
                String sold = Files.readString(trade);
                assertTrue(SPECIAL.stream().noneMatch(metal -> sold.contains(metal.id)), trade.toString());
            }
        }
    }

    @Test
    void theCurseGivesAndTakes() {
        MetalCatalog plain = MetalCatalog.byId("moralite");
        MetalCatalog cursed = MetalCatalog.byId("cursed_moralite");
        assertTrue(cursed.damage > plain.damage && cursed.against("strike") > plain.against("strike"));
        assertTrue(cursed.durability < plain.durability && cursed.lasts < plain.lasts && cursed.burden > plain.burden && cursed.heft() > plain.heft());
    }
}
