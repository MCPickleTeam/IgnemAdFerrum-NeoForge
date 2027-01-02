package net.picklejar.epos.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RightHandTest {
    @Test
    void theWheelReachesTheRightHandOnlyWhenItHoldsSomething() {
        assertEquals(1, RightHand.next(0, 1, 2, false));
        assertEquals(0, RightHand.next(1, 1, 2, false));
        assertEquals(RightHand.PLACE, RightHand.next(1, 1, 2, true));
        assertEquals(0, RightHand.next(RightHand.PLACE, 1, 2, true));
        assertEquals(RightHand.PLACE, RightHand.next(0, -1, 2, true));
        assertEquals(1, RightHand.next(RightHand.PLACE, -1, 2, true));
    }
}
