package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MilestonesTest {
    private static final List<Milestones.Milestone> ALL = List.of(
            new Milestones.Milestone(20, 0.05, 10), new Milestones.Milestone(60, 0.15, 15), new Milestones.Milestone(150, 0.35, 25));
    private static final int TOTAL_NODES = 1000;

    @Test
    void paysWhenBothConditionsMet() {
        ClassProgress progress = new ClassProgress();
        assertEquals(10, Milestones.award(ALL, progress, 20, 50, TOTAL_NODES));
        assertEquals(10, progress.essence());
    }

    @Test
    void doesNotPayWithOnlyPoints() {
        assertEquals(0, Milestones.award(ALL, new ClassProgress(), 200, 49, TOTAL_NODES));
    }

    @Test
    void doesNotPayWithOnlyPercent() {
        assertEquals(0, Milestones.award(ALL, new ClassProgress(), 19, 900, TOTAL_NODES));
    }

    @Test
    void paysEachMilestoneOnce() {
        ClassProgress progress = new ClassProgress();
        Milestones.award(ALL, progress, 20, 50, TOTAL_NODES);
        assertEquals(0, Milestones.award(ALL, progress, 20, 50, TOTAL_NODES));
        assertEquals(10, progress.essence());
    }

    @Test
    void refundAndRespendDoesNotRepay() {
        ClassProgress progress = new ClassProgress();
        Milestones.award(ALL, progress, 20, 50, TOTAL_NODES);
        Milestones.award(ALL, progress, 0, 0, TOTAL_NODES);
        assertEquals(0, Milestones.award(ALL, progress, 20, 50, TOTAL_NODES));
    }

    @Test
    void reorderingTheConfigDoesNotRepayOrSkip() {
        ClassProgress progress = new ClassProgress();
        Milestones.award(ALL, progress, 20, 50, TOTAL_NODES);
        List<Milestones.Milestone> reordered = List.of(new Milestones.Milestone(10, 0.02, 5), ALL.get(0), ALL.get(1));
        assertEquals(5, Milestones.award(reordered, progress, 20, 50, TOTAL_NODES));
        assertEquals(15, progress.essence());
    }

    @Test
    void paysSeveralAtOnce() {
        assertEquals(25, Milestones.award(ALL, new ClassProgress(), 60, 150, TOTAL_NODES));
    }

    @Test
    void emptyTreePaysNothing() {
        assertEquals(0, Milestones.award(ALL, new ClassProgress(), 500, 0, 0));
    }

    @Test
    void nextIsFirstUnpaid() {
        ClassProgress progress = new ClassProgress();
        Milestones.award(ALL, progress, 20, 50, TOTAL_NODES);
        assertEquals(Optional.of(ALL.get(1)), Milestones.next(ALL, progress));
    }

    @Test
    void parsesConfigEntries() {
        assertEquals(new Milestones.Milestone(20, 0.05, 10), Milestones.parse("20:0.05:10"));
        assertTrue(Milestones.isValid("300:0.6:40"));
        assertFalse(Milestones.isValid("300:1.5:40"));
        assertFalse(Milestones.isValid("abc"));
        assertFalse(Milestones.isValid("10:0.1"));
    }
}
