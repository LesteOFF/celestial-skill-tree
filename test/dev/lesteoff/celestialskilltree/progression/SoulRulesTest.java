package dev.lesteoff.celestialskilltree.progression;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SoulRulesTest {
    private static final double TOLERANCE = 1e-9;
    private static final SoulRules RULES = new SoulRules(List.of(1, 5, 10, 15, 20, 25, 30), 100, 1.5, 0.02, 0.30, 0.80, 3);

    @Test
    void gradesFollowTheTable() {
        assertEquals(0, RULES.gradeOf(4));
        assertEquals(1, RULES.gradeOf(5));
        assertEquals(5, RULES.gradeOf(29));
        assertEquals(6, RULES.gradeOf(30));
        assertEquals(30, RULES.maxLevel());
        assertEquals(10, RULES.gradeStart(2));
    }

    @Test
    void xpCurveGrows() {
        assertEquals(100, RULES.xpToNext(1), TOLERANCE);
        assertEquals(800, RULES.xpToNext(4), TOLERANCE);
    }

    @Test
    void eachLevelAboveTheFirstAddsTwoPercent() {
        assertEquals(0, RULES.levelBonus(1), TOLERANCE);
        assertEquals(0.20, RULES.levelBonus(11), TOLERANCE);
    }

    @Test
    void commonMobsStartWholeAndGrowWithTheBossTable() {
        assertEquals(1.0, RULES.power(false, 0), TOLERANCE);
        assertEquals(1.4, RULES.power(false, 1), TOLERANCE);
        assertEquals(1.5, RULES.power(false, 2), TOLERANCE);
        assertEquals(1.8, RULES.power(false, 5), TOLERANCE);
        assertEquals(1.8, RULES.power(false, 6), TOLERANCE);
        assertEquals(0.5, RULES.power(true, 2), TOLERANCE);
    }

    @Test
    void sealClimbsFromThirtyToEighty() {
        assertEquals(0.30, RULES.sealFraction(0), TOLERANCE);
        assertEquals(0.40, RULES.sealFraction(1), TOLERANCE);
        assertEquals(0.80, RULES.sealFraction(5), TOLERANCE);
        assertEquals(0.80, RULES.sealFraction(6), TOLERANCE);
    }

    @Test
    void namingStartsAtKnight() {
        assertEquals(false, RULES.canName(9));
        assertEquals(true, RULES.canName(10));
    }

    @Test
    void bossTakesThreeSlots() {
        assertEquals(3, RULES.slotsFor(true));
        assertEquals(1, RULES.slotsFor(false));
    }

    @Test
    void dismissesOldestUntilItFits() {
        assertEquals(0, SoulRules.dismissCount(List.of(1, 1), 3, 1));
        assertEquals(1, SoulRules.dismissCount(List.of(1, 1, 1), 3, 1));
        assertEquals(3, SoulRules.dismissCount(List.of(1, 1, 1), 3, 3));
        assertEquals(1, SoulRules.dismissCount(List.of(3, 1), 4, 1));
        assertEquals(-1, SoulRules.dismissCount(List.of(), 2, 3));
    }
}
