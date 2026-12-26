package dev.lesteoff.celestialskilltree.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RowFigureTest {
    @Test
    void aDyingFigureKeepsItsLeastHeightOutOfThePool() {
        assertEquals(1, RowFigure.share(1, 18, 11));
        assertEquals(11, RowFigure.share(0, 18, 11) * 18, 1e-9);
        assertEquals(11, RowFigure.share(0, 13, 11) * 13, 1e-9);
        assertEquals(1, RowFigure.share(0, 8, 11));
        assertTrue(RowFigure.share(0.5, 18, 11) > RowFigure.share(0.2, 18, 11));
    }

    @Test
    void aTallFigureShowsItsHeadInASquare() {
        RowFigure.Bust bust = RowFigure.bust(10, 24, 10, 14);
        assertEquals(10, bust.width());
        assertEquals(10, bust.height());
        assertEquals(0, bust.from(), 1e-9);
        assertEquals(1, bust.to(), 1e-9);
        assertEquals(10.0 / 24, bust.bottom(), 1e-9);
    }

    @Test
    void aWideFigureIsShownWhole() {
        RowFigure.Bust spider = RowFigure.bust(24, 12, 10, 14);
        assertEquals(new RowFigure.Bust(14, 7, 0, 1, 1), spider);
        assertEquals(new RowFigure.Bust(10, 10, 0, 1, 1), RowFigure.bust(24, 24, 10, 14));
    }
}
