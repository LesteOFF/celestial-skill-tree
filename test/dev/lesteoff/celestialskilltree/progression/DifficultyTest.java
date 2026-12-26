package dev.lesteoff.celestialskilltree.progression;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DifficultyTest {
    private static final double TOLERANCE = 1e-9;
    private static final double NO_FLOOR = 1;
    private static final double SIXTEEN_TIMES_ORDINARY = Difficulty.ORDINARY_HEALTH * 16;

    private static Difficulty.Track afterStrongKills(int types) {
        Difficulty.Track health = new Difficulty().health();
        for (int i = 0; i < types; i++) {
            health.record("pack:strong_" + i, SIXTEEN_TIMES_ORDINARY);
        }
        return health;
    }

    @Test
    void theHealthTrackExposesTheOrdinaryHealth() {
        assertEquals(Difficulty.ORDINARY_HEALTH, new Difficulty().health().ordinary(), TOLERANCE);
    }

    @Test
    void aFreshPlayerStartsAtTheFloor() {
        assertEquals(0, new Difficulty().health().doublings(NO_FLOOR), TOLERANCE);
        assertEquals(2, new Difficulty().health().doublings(4), TOLERANCE);
    }

    @Test
    void fourStrongTypesSetTheLevel() {
        assertEquals(4, afterStrongKills(4).doublings(NO_FLOOR), TOLERANCE);
    }

    @Test
    void aLoneBossCountsAQuarter() {
        assertEquals(1, afterStrongKills(1).doublings(NO_FLOOR), TOLERANCE);
    }

    @Test
    void farmingOneWeakTypeDoesNotLowerTheLevel() {
        Difficulty.Track health = afterStrongKills(4);
        for (int i = 0; i < 1_000; i++) {
            health.record("minecraft:zombie", Difficulty.ORDINARY_HEALTH);
        }
        assertEquals(4, health.doublings(NO_FLOOR), TOLERANCE);
    }

    @Test
    void strongTypesAreForgottenAfterManyOthers() {
        Difficulty.Track health = afterStrongKills(4);
        for (int i = 0; i < Difficulty.REMEMBERED_TYPES; i++) {
            health.record("minecraft:weak_" + i, Difficulty.ORDINARY_HEALTH);
        }
        assertEquals(0, health.doublings(NO_FLOOR), TOLERANCE);
        assertEquals(Difficulty.REMEMBERED_TYPES, health.samples().size());
    }

    @Test
    void aTypeThatGrowsStrongerMovesHalfWay() {
        Difficulty.Track health = new Difficulty().health();
        health.record("pack:mob", Difficulty.ORDINARY_HEALTH);
        health.record("pack:mob", SIXTEEN_TIMES_ORDINARY);
        assertEquals(Difficulty.ORDINARY_HEALTH * 4, health.samples().get(0).value(), TOLERANCE);
    }

    @Test
    void brokenValuesAreIgnoredAndHugeOnesClamped() {
        Difficulty.Track health = new Difficulty().health();
        health.record("pack:broken", Double.NaN);
        health.record("pack:broken", Double.POSITIVE_INFINITY);
        health.record("pack:broken", 0);
        assertTrue(health.samples().isEmpty());
        health.record("pack:instakill", Float.MAX_VALUE);
        assertEquals(1e9, health.samples().get(0).value(), TOLERANCE);
    }

    @Test
    void samplesRestoreTheSameOrderAndLevel() {
        Difficulty.Track health = afterStrongKills(3);
        Difficulty restored = new Difficulty(health.samples(), List.of());
        assertEquals(health.samples(), restored.health().samples());
    }

    @Test
    void theFloorFollowsTheInstalledMonstersAndNeverDropsBelowVanilla() {
        assertEquals(1, Difficulty.typicalRatio(List.of(20.0, 20.0), List.of(5.0, 5.0)), TOLERANCE);
        assertEquals(5, Difficulty.typicalRatio(List.of(20.0), List.of(20.0, 100.0, 100.0, 100.0, 100.0)), TOLERANCE);
        assertEquals(1, Difficulty.typicalRatio(List.of(), List.of(100.0)), TOLERANCE);
    }
}
