package net.picklejar.ignemadferrum.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class QualityTest {
    @Test
    void beginnerMostlyMakesPoorThings() {
        float[] chances = Quality.craftChances(1);
        assertTrue(chances[1] > chances[0]);
        assertEquals(chances[0], chances[2], 1.0E-4F);
        assertTrue(chances[3] < chances[2] && chances[3] > 0);
    }

    @Test
    void legendaryOpensAtFifteen() {
        for (int level = 1; level <= 19; level++) {
            assertEquals(level < 15 ? 0 : 0.005F, Quality.craftChances(level)[7], 1.0E-5F);
        }
    }

    @Test
    void chancesAddUpAtEveryLevel() {
        for (int level = 1; level <= 20; level++) {
            assertTrue(Quality.craftChances(level)[0] > 0);
            float sum = 0;
            for (float chance : Quality.craftChances(level)) {
                sum += chance;
            }
            assertEquals(1, sum, 1.0E-4F);
        }
    }
}
