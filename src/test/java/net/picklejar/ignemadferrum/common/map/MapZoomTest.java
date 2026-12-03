package net.picklejar.ignemadferrum.common.map;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapZoomTest {
    @Test
    void sixtyFourBlocksPerPixelExpandToFourBlockCells() {
        assertEquals(4, MapZoom.levelsForScale(64));
        assertEquals(2, MapZoom.levelsForScale(16));
    }

    @Test
    void seededZoomBreaksStraightPixelBoundariesDeterministically() {
        MapZoom.PixelSampler pixels = (x, z) -> Math.floorMod(x, 2) + 2 * Math.floorMod(z, 2);
        Set<Integer> values = new HashSet<>();
        for (int z = 0; z < 32; z++) {
            for (int x = 0; x < 32; x++) {
                int value = MapZoom.sample(pixels, x, z, 64, 37L);
                values.add(value);
                assertEquals(value, MapZoom.sample(pixels, x, z, 64, 37L));
            }
        }

        assertTrue(values.size() > 1);
    }
}