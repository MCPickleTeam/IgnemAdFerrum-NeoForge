package net.picklejar.epos.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.picklejar.epos.talk.Demands.Demand;
import net.picklejar.epos.talk.Demands.End;
import net.picklejar.epos.talk.Demands.Step;
import org.junit.jupiter.api.Test;

class DemandsTest {
    private static final int RESTS = 600;

    private static Demand ignored(int times) {
        Demand demand = Demand.NEW;
        for (int i = 0; i < times; i++) {
            demand = demand.after(End.LEFT, true, 0, RESTS);
        }
        return demand;
    }

    @Test
    void nobodyAsksOrStrikesWhileThePlayerIsInTrouble() {
        for (int times = 0; times < 6; times++) {
            assertEquals(Step.WAITS, ignored(times).step(true, false, RESTS, 3));
            assertEquals(Step.WAITS, ignored(times).step(true, true, RESTS, 3));
        }
    }

    @Test
    void thePauseRunsFromTheEndOfTheTalkWhateverTheEnd() {
        for (End end : End.values()) {
            Demand demand = Demand.NEW.after(end, true, 5000, RESTS);
            assertEquals(Step.WAITS, demand.step(false, false, 5000 + RESTS - 1, 3));
            assertEquals(Step.ASKS, demand.step(false, false, 5000 + RESTS, 3));
        }
    }

    @Test
    void silenceIsIgnoringButBeingAttackedIsNot() {
        assertEquals(1, Demand.NEW.after(End.SILENT, true, 0, RESTS).ignored());
        assertEquals(1, Demand.NEW.after(End.LEFT, true, 0, RESTS).ignored());
        assertEquals(0, Demand.NEW.after(End.BROKEN, true, 0, RESTS).ignored());
        assertEquals(0, Demand.NEW.after(End.SETTLED, true, 0, RESTS).ignored());
    }

    @Test
    void theWatchStrikesOnlyAfterThePatienceAndThePause() {
        assertEquals(Step.ASKS, ignored(2).step(false, false, RESTS, 3));
        assertEquals(Step.WAITS, ignored(3).step(false, false, RESTS - 1, 3));
        assertEquals(Step.STRIKES, ignored(3).step(false, false, RESTS, 3));
    }

    @Test
    void aDrawnWeaponIsWarnedAboutAndNoShelter() {
        assertEquals(Step.WARNS, ignored(0).step(false, true, RESTS, 3));
        assertEquals(Step.STRIKES, ignored(3).step(false, true, RESTS, 3));
    }

    @Test
    void aPaidDebtIsForgottenButThePauseStays() {
        assertEquals(new Demand(0, 100 + RESTS), ignored(2).after(End.LEFT, false, 100, RESTS));
        assertEquals(new Demand(0, RESTS), ignored(2).settled());
    }

    @Test
    void everyKindOfTalkRunsOut() {
        Dialogue.Patience patience = new Dialogue.Patience(100, 50, 300, 20, RESTS, 3);
        assertFalse(patience.out(99, false, false, false));
        assertTrue(patience.out(100, false, false, false));
        assertFalse(patience.out(49, false, false, true));
        assertTrue(patience.out(50, false, false, true));
        assertFalse(patience.out(299, true, false, false));
        assertTrue(patience.out(300, true, false, false));
        assertTrue(patience.out(20, false, true, true));
    }

    @Test
    void aBlowIsRememberedForThreeSeconds() {
        assertTrue(Talks.fresh(100, 100));
        assertTrue(Talks.fresh(159, 100));
        assertFalse(Talks.fresh(160, 100));
    }

    @Test
    void patienceIsInheritedAndCanBeReplaced() {
        Dialogue.Patience own = new Dialogue.Patience(1, 2, 3, 4, 5, 6);
        Dialogue plain = new Dialogue(Optional.empty(), Map.of(), Map.of(), Map.of(), Optional.empty());
        Dialogue patient = new Dialogue(Optional.empty(), Map.of(), Map.of(), Map.of(), Optional.of(own));
        assertEquals(Dialogue.Patience.USUAL, Dialogue.merge(List.of(plain)).patience());
        assertEquals(own, Dialogue.merge(List.of(patient, plain)).patience());
        assertEquals(own, Dialogue.merge(List.of(plain, patient)).patience());
    }
}
