package net.picklejar.ignemadferrum.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AmountsTest {
    @Test
    void wholeThingsComeOutOfTheMetal() {
        assertEquals(27, Amounts.units(27, 1, 9, 0, false));
        assertEquals(2, Amounts.units(18, 9, 1, 0, true));
        assertEquals(1, Amounts.units(12, 9, 1, 0, true));
    }

    @Test
    void ringsLeaveScrap() {
        assertEquals(1, Amounts.each(9, 6, 3));
        assertEquals(6, Amounts.units(9, 1, 6, 3, false));
        assertEquals(18, Amounts.units(27, 1, 6, 3, false));
    }

    @Test
    void steelBurnsAQuarter() {
        assertEquals(0, Amounts.units(9, 9, 1, 3, false));
        assertEquals(1, Amounts.units(12, 9, 1, 3, false));
    }

    @Test
    void recipeLeadsToItsShape() {
        var target = java.util.Map.of("length", new float[] {70, 90}, "thickness", new float[] {0, 20});
        java.util.Map<String, Float> shape = java.util.Map.of("length", 20F, "thickness", 60F);
        for (int i = 0; i < 11; i++) {
            shape = Shaping.toward(shape, target, 10);
        }
        assertEquals(80, shape.get("length"), 0.01F);
        assertEquals(10, shape.get("thickness"), 0.01F);
    }

    @Test
    void headsForgiveAQuarter() {
        assertEquals(0, Amounts.units(6, 9, 1, 0, true));
        assertEquals(1, Amounts.units(7, 9, 1, 0, true));
        assertEquals(0, Amounts.units(20, 27, 1, 0, true));
        assertEquals(1, Amounts.units(21, 27, 1, 0, true));
        assertEquals(0, Amounts.units(8, 9, 1, 0, false));
    }

    @Test
    void wearIsLostMetal() {
        assertEquals(5, Amounts.left(9, 0.5F));
        assertEquals(1, Amounts.left(9, 1));
    }
}
