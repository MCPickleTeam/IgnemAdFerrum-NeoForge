package net.picklejar.ignemadferrum.common.map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MapProjectionTest {
    @Test
    void negativeCoordinatesUseFloorDivision() {
        MapProjection projection = new MapProjection(64, 0, 0, 16, 16);

        assertEquals(-1, projection.blockToPixelX(-1));
        assertEquals(-1, projection.blockToPixelZ(-63));
        assertEquals(-1, projection.blockToPixelX(-64));
        assertEquals(-2, projection.blockToPixelX(-65));
    }
}