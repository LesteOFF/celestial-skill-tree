package dev.lesteoff.celestialskilltree.client.summon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoulHoldTest {
    private final SoulHold hold = new SoulHold();

    @Test
    void aTapSummonsAndAHoldDoesNot() {
        hold.press(0);
        hold.tick(100);
        assertTrue(hold.release());
        hold.press(1000);
        hold.tick(1170);
        assertTrue(hold.open());
        assertFalse(hold.release());
        assertFalse(hold.open());
    }

    @Test
    void aScrollOpensAtOnceAndCancelNeverSummons() {
        hold.press(0);
        hold.interact();
        assertTrue(hold.open());
        hold.cancel();
        assertFalse(hold.open());
        assertFalse(hold.release());
    }

    @Test
    void anInteractionWithoutTheKeyOpensNothing() {
        hold.interact();
        assertFalse(hold.open());
    }
}
