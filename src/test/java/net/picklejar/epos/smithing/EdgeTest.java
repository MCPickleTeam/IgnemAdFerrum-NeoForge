package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import net.picklejar.epos.combat.WeaponWear;
import org.junit.jupiter.api.Test;

class EdgeTest {
    private static int cared(int lasts, int between, int times) {
        float worth = Edge.worth(lasts);
        int lost = 0;
        for (int i = 0; i < times; i++) {
            float edge = 1;
            for (int hit = 0; hit < between; hit++) {
                edge = Edge.dulled(edge, 1, worth);
                lost++;
            }
            while (edge < 1) {
                float next = edge > 0.895F ? 1 : edge + 0.1F;
                lost -= Edge.back(edge, next, worth);
                edge = next;
            }
        }
        return lost;
    }

    @Test
    void regularSharpeningKeepsTheWeaponWhole() {
        assertEquals(0, cared(1000, 60, 50));
        assertEquals(0, cared(1000, 100, 50));
    }

    @Test
    void whatIsLostBeyondOneSharpeningStaysLost() {
        assertEquals(150, cared(1000, 250, 1));
        assertEquals(300, cared(1000, 250, 2));
    }

    @Test
    void aBluntBladeBitesWeakly() {
        assertEquals(1, WeaponWear.keen(1), 1e-6);
        assertEquals(1, WeaponWear.keen(0.5F), 1e-6);
        assertEquals(0.5, WeaponWear.keen(0), 1e-6);
        assertTrue(WeaponWear.keen(0.3F) < 1);
    }

    @Test
    void onlyWhatCutsHasAnEdge() {
        assertTrue(HeadKinds.parse("sword", JsonParser.parseString("{\"blade\":true}").getAsJsonObject()).edge());
        assertTrue(HeadKinds.parse("axe", JsonParser.parseString("{\"mines\":\"axe\"}").getAsJsonObject()).edge());
        assertTrue(HeadKinds.parse("spear", JsonParser.parseString("{\"edge\":true}").getAsJsonObject()).edge());
        assertFalse(HeadKinds.parse("mace", JsonParser.parseString("{}").getAsJsonObject()).edge());
    }

    @Test
    void grindingSharpensOnlyTheTouchedStretch() {
        java.util.List<Float> places = java.util.Collections.nCopies(Edge.PLACES, 0.5F);
        java.util.List<Float> next = Edge.changed(places, Edge.place(1), 0.1F);
        assertEquals(0.6F, next.get(Edge.PLACES - 1), 1.0E-4F);
        assertEquals(0.5F, next.get(0), 1.0E-4F);
        assertEquals(0.5F + 0.1F / Edge.PLACES, Edge.mean(next), 1.0E-4F);
        assertEquals(0, Edge.place(0));
    }

    @Test
    void aSlowWheelDoesNotBite() {
        assertEquals(0, Edge.bite(GrindstoneBlockEntity.SLOW));
        assertEquals(1, Edge.bite(GrindstoneBlockEntity.BEST));
    }
}
