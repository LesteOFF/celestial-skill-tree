package dev.lesteoff.celestialskilltree.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SilhouetteMaskTest {
    @Test
    void onlyEnclosedGapsAreFilled() {
        boolean[] ring = {
                true, true, true, false,
                true, false, true, false,
                true, true, true, false};
        boolean[] filled = SilhouetteMask.fillHoles(ring, 4, 3);
        assertTrue(filled[5]);
        assertFalse(filled[3]);
        assertFalse(filled[7]);
    }
}
