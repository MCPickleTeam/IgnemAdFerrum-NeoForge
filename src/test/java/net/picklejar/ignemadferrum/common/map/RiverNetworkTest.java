package net.picklejar.ignemadferrum.common.map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiverNetworkTest {
    private static final int SIZE = 60;

    private static boolean[] line(int from, int to, int thickness) {
        boolean[] river = new boolean[SIZE * SIZE];
        for (int x = from; x < to; x++) {
            for (int z = 30; z < 30 + thickness; z++) {
                river[z * SIZE + x] = true;
            }
        }
        return river;
    }

    @Test
    void banksKeepTheirOwnLand() {
        int[] pixels = new int[SIZE * SIZE];
        boolean[] river = line(0, SIZE, 3);
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = river[i] ? 9 : i / SIZE < 30 ? 1 : 2;
        }
        int[] filled = RiverNetwork.fill(pixels, SIZE, SIZE, colour -> colour == 9);
        for (int colour : filled) {
            assertTrue(colour == 1 || colour == 2);
        }
        assertEquals(1, filled[30 * SIZE + 20]);
        assertEquals(2, filled[32 * SIZE + 20]);
    }

    @Test
    void followsTheMiddleOfTheDrawing() {
        RiverNetwork rivers = RiverNetwork.trace(line(5, 55, 5), new boolean[SIZE * SIZE], SIZE, SIZE, 6.0);
        RiverNetwork.Near near = rivers.nearest(30.0, 35.5);
        assertNotNull(near);
        assertEquals(3.0, near.distance(), 0.6);
        assertEquals(5.0, near.breadth(), 1.1);
        assertNull(rivers.nearest(30.0, 50.0));
    }

    @Test
    void reachesTheSea() {
        boolean[] sea = new boolean[SIZE * SIZE];
        for (int i = 0; i < sea.length; i++) {
            sea[i] = i % SIZE >= 50;
        }
        RiverNetwork rivers = RiverNetwork.trace(line(5, 48, 3), sea, SIZE, SIZE, 6.0);
        assertEquals(0.0, rivers.nearest(51.0, 31.5).distance(), 0.6);
    }

    @Test
    void joinsBranches() {
        boolean[] river = line(5, 55, 1);
        for (int step = 0; step < 20; step++) {
            river[(30 - step) * SIZE + 30 + step] = true;
        }
        RiverNetwork rivers = RiverNetwork.trace(river, new boolean[SIZE * SIZE], SIZE, SIZE, 6.0);
        assertEquals(0.0, rivers.nearest(31.5, 29.5).distance(), 0.6);
        assertEquals(0.0, rivers.nearest(45.5, 15.5).distance(), 0.6);
        assertEquals(0.0, rivers.nearest(15.5, 30.5).distance(), 0.6);
    }
}
