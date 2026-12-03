package net.picklejar.ignemadferrum.worldgen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeDensityPlacementModifierTest {
    @Test
    void treeDensityFadesSmoothlyToZeroAtConfiguredHeight() {
        double lowTerrain = TreeDensity.atHeight(80, 120, 224, 0.72, 0.0, 0.35);
        double belowFade = TreeDensity.atHeight(120, 120, 224, 0.72, 0.0, 0.35);
        double halfway = TreeDensity.atHeight(172, 120, 224, 0.72, 0.0, 0.35);
        double atFadeEnd = TreeDensity.atHeight(224, 120, 224, 0.72, 0.0, 0.35);

        assertEquals(0.72, lowTerrain, 1.0E-9);
        assertEquals(0.72, belowFade, 1.0E-9);
        assertEquals(0.36, halfway, 1.0E-9);
        assertEquals(0.0, atFadeEnd, 1.0E-9);
        assertTrue(belowFade > halfway);
    }

    @Test
    void treeDensityIsModulatedBySpatialNoise() {
        double sparsePatch = TreeDensity.atHeight(120, 120, 224, 0.72, -1.0, 0.35);
        double densePatch = TreeDensity.atHeight(120, 120, 224, 0.72, 1.0, 0.35);

        assertTrue(sparsePatch < densePatch);
        assertEquals(0.468, sparsePatch, 1.0E-9);
        assertEquals(0.972, densePatch, 1.0E-9);
    }

    @Test
    void treesAreRejectedOnSteepNeighboringColumns() {
        assertTrue(TreeDensity.isGentleSlope(100, new int[]{102, 98, 103, 101}, 3));
        assertFalse(TreeDensity.isGentleSlope(100, new int[]{102, 98, 104, 101}, 3));
    }
}