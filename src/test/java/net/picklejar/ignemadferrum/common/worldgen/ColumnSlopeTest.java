package net.picklejar.ignemadferrum.common.worldgen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColumnSlopeTest {
    @Test
    void samplesNeighboringWorldColumnsAcrossChunkBoundary() {
        ColumnSlope.HeightSampler height = (x, z) -> x < 16 ? 100.0 : 105.0;
        int leftSurfaceY = (int) Math.ceil(height.heightAt(15, 8)) - 1;
        int rightSurfaceY = (int) Math.ceil(height.heightAt(16, 8)) - 1;
        int leftBottomY = (int) Math.ceil(ColumnSlope.lowestNeighborHeight(15, 8, height)) - 1;
        int rightBottomY = (int) Math.ceil(ColumnSlope.lowestNeighborHeight(16, 8, height)) - 1;

        assertEquals(99, leftBottomY);
        assertEquals(99, rightBottomY);
        assertFalse(leftSurfaceY - leftBottomY >= 5);
        assertTrue(rightSurfaceY - rightBottomY >= 5);
    }

    @Test
    void rejectsSnowInDepressionWithRockAboveIt() {
        ColumnSlope.HeightSampler height = (x, z) -> {
            if (x == 1 && z == 0) {
                return 105.0;
            }
            if (x == 0 && z == -1) {
                return 98.0;
            }
            return 100.0;
        };

        assertFalse(ColumnSlope.isWithinNeighborHeightDifference(0, 0, 100.0, 3.0, height));
    }

    @Test
    void acceptsSnowWhenEveryNeighborIsWithinTheSlopeLimit() {
        ColumnSlope.HeightSampler height = (x, z) -> x == 0 && z == 0 ? 100.0 : 102.0;

        assertTrue(ColumnSlope.isWithinNeighborHeightDifference(0, 0, 100.0, 3.0, height));
    }
}