package dev.lesteoff.celestialskilltree.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SoulPagesTest {
    @Test
    void thereIsAlwaysOnePage() {
        assertEquals(1, SoulPages.pageCount(0, 4));
        assertEquals(1, SoulPages.pageCount(16, 4));
        assertEquals(2, SoulPages.pageCount(17, 4));
    }

    @Test
    void aTallerBookShowsMoreRows() {
        assertEquals(4, SoulPages.rows(312));
        assertEquals(3, SoulPages.rows(254));
        assertEquals(2, SoulPages.rows(224));
        assertEquals(2, SoulPages.rows(120));
    }
}
