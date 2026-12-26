package dev.lesteoff.celestialskilltree.progression;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkPhaseTest {
    @Test
    void fullWinsThenDistanceThenPace() {
        assertEquals(MarkPhase.FULL, MarkPhase.of(false, true, false));
        assertEquals(MarkPhase.FAR, MarkPhase.of(false, false, true));
        assertEquals(MarkPhase.FILLING, MarkPhase.of(true, false, true));
        assertEquals(MarkPhase.STUCK, MarkPhase.of(true, false, false));
    }

    @Test
    void onlyEndingsAreInactive() {
        assertTrue(MarkPhase.FAR.active());
        assertTrue(MarkPhase.FULL.active());
        assertFalse(MarkPhase.LOST.active());
        assertFalse(MarkPhase.TAKEN.active());
    }
}
