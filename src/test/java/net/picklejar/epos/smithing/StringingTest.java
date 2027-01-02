package net.picklejar.epos.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StringingTest {
    private static final double POOL = 85;

    @Test
    void aBeginnerStringsAPlainBowButNotAStiffOne() {
        assertTrue(Stringing.Pull.of(1, 1, 1.5F, false).possible(POOL));
        assertFalse(Stringing.Pull.of(1, 1, 7, false).possible(POOL));
        assertTrue(Stringing.Pull.of(1, 1, 7, true).possible(POOL));
    }

    @Test
    void strengthBendsMoreWithEveryClick() {
        float gain = 0;
        for (int strength = 1; strength <= 20; strength++) {
            float now = Stringing.Pull.of(strength, 1, 6, false).gain();
            assertTrue(now > gain, "strength " + strength);
            gain = now;
        }
        assertTrue(Stringing.Pull.of(8, 1, 10, false).gain() < Stringing.Pull.of(8, 1, 4, false).gain());
    }

    @Test
    void strengthAndVitalityBothSpareTheBreath() {
        for (int level = 2; level <= 20; level++) {
            assertTrue(Stringing.Pull.of(level, 5, 3, false).drain() < Stringing.Pull.of(level - 1, 5, 3, false).drain());
            assertTrue(Stringing.Pull.of(5, level, 3, false).drain() < Stringing.Pull.of(5, level - 1, 3, false).drain());
        }
        assertEquals(Stringing.Pull.of(5, 1, 3, false).clicks(), Stringing.Pull.of(5, 20, 3, false).clicks());
    }

    @Test
    void theNamedStrengthIsEnoughAndOneLessIsNot() {
        for (float stiff : new float[] {6, 10.5F, 15}) {
            int needed = Stringing.Pull.needed(4, stiff, false, POOL);
            assertTrue(Stringing.Pull.of(needed, 4, stiff, false).possible(POOL), "stiff " + stiff);
            assertFalse(Stringing.Pull.of(needed - 1, 4, stiff, false).possible(POOL), "stiff " + stiff);
        }
    }
}
