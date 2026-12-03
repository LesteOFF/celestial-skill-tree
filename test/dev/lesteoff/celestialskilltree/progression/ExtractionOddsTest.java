package dev.lesteoff.celestialskilltree.progression;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExtractionOddsTest {
    private static final double TOLERANCE = 1e-9;
    private static final ExtractionOdds ODDS = new ExtractionOdds(0.70, 0.20, 0.08, 0.05, 0.01, 0.95);

    @Test
    void equalStrengthAtOnceIsSeventyPercent() {
        assertEquals(0.70, ODDS.chance(1, 0, 0, false), TOLERANCE);
    }

    @Test
    void strongerAndLaterIsHarder() {
        assertEquals(0.14, ODDS.chance(3, 2, 0, false), TOLERANCE);
    }

    @Test
    void weakerNeverHelpsAboveBase() {
        assertEquals(0.70, ODDS.chance(0.2, 0, 0, false), TOLERANCE);
    }

    @Test
    void clampsPerKind() {
        assertEquals(0.05, ODDS.chance(50, 5, 0, false), TOLERANCE);
        assertEquals(0.01, ODDS.chance(50, 5, 0, true), TOLERANCE);
        assertEquals(0.95, ODDS.chance(1, 0, 0.5, false), TOLERANCE);
    }

    @Test
    void strengthUsesDoublings() {
        assertEquals(2.0, ExtractionOdds.strength(80, 20, 1), TOLERANCE);
        assertEquals(4.0, ExtractionOdds.strength(80, 20, 0), TOLERANCE);
    }
}
