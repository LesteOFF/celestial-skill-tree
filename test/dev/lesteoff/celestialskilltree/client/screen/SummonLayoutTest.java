package dev.lesteoff.celestialskilltree.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SummonLayoutTest {
    @Test
    void layoutMatchesTheApprovedPage() {
        SummonLayout normal = SummonLayout.of(640, 360);
        assertEquals(480, normal.poolX());
        assertEquals(346, normal.poolY());
        assertEquals(520, normal.textLeft());
        assertEquals(303, normal.listFloor());
        SummonLayout small = SummonLayout.of(480, 270);
        assertTrue(small.small());
        assertEquals(370, small.poolX());
        assertEquals(217, small.listFloor());
        assertEquals(240 - 9 - 38, SummonLayout.of(427, 240).poolY());
    }
}
