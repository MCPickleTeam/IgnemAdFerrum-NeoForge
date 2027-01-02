package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HeftTest {
    private static final Heft.Rules RULES = Heft.Rules.USUAL;

    private static double heft(double metal, double density, double arm, double handle, double length) {
        return metal * RULES.unit() * density * arm + handle * length / 2;
    }

    @Test
    void heavierWeaponsAreSlower() {
        double dagger = RULES.speed(heft(9, Heft.IRON, 0.3, 0.12, 0.6));
        double shortSword = RULES.speed(heft(18, Heft.IRON, 0.55, 0.12, 0.6));
        double longSword = RULES.speed(heft(27, Heft.IRON, 0.8, 0.12, 0.6));
        double broadAxe = RULES.speed(heft(27, Heft.IRON, 1.6, 0.8, 1.6));
        assertTrue(dagger > shortSword && shortSword > longSword && longSword > broadAxe);
        assertEquals(1.1, shortSword, 0.08);
        assertEquals(0.9, longSword, 0.08);
    }

    @Test
    void aGuardStopsByItsShapeWeightAndMetal() {
        double iron = Heft.stops(1, 5 * RULES.unit() * Heft.IRON, 1);
        assertEquals(1, iron, 0.01);
        assertTrue(Heft.stops(1.2, 6 * RULES.unit() * Heft.IRON, 1) > iron);
        assertTrue(Heft.stops(1, 5 * RULES.unit() * Heft.IRON, 1.2) > iron);
        assertTrue(Heft.stops(1, 5 * RULES.unit() * 9, 1) > iron);
        assertTrue(Heft.stops(1, 5 * RULES.unit() * 19.3, 0.5) < iron);
        assertTrue(Heft.stops(1, 0.08, 0.6) < 0.5 * iron);
    }

    @Test
    void denserMetalIsSlower() {
        assertTrue(RULES.speed(heft(27, 19.3, 0.8, 0.12, 0.6)) < RULES.speed(heft(27, Heft.IRON, 0.8, 0.12, 0.6)));
    }

    @Test
    void longerHandleIsSlowerAndHitsHarder() {
        double normal = heft(9, Heft.IRON, 1, 0.25, 1);
        double pole = heft(9, Heft.IRON, 1.6, 0.8, 1.6);
        assertTrue(RULES.speed(pole) < RULES.speed(normal));
        assertTrue(Heft.ratio(pole, normal) > 1);
    }

    @Test
    void weakHandsSufferAndMasteryHelps() {
        int need = RULES.need(heft(27, Heft.IRON, 0.8, 0.12, 0.6));
        assertTrue(need > 3);
        assertEquals(0, RULES.lack(need, need, 0), 1.0E-9);
        double novice = RULES.lack(need, 1, 0);
        assertTrue(novice > 0);
        assertEquals(novice / 2, RULES.lack(need, 1, 1), 1.0E-9);
    }

    @Test
    void speedTurnsBackIntoHeft() {
        assertEquals(0.7, RULES.heftAt(RULES.speed(0.7)), 1.0E-9);
    }
}
