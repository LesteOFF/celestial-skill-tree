package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.TestGraphs;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.lesteoff.celestialskilltree.graph.TestGraphs.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PendingSelectionTest {
    @Test
    void undoAndRedoWalkThroughEveryChange() {
        PendingSelection pending = new PendingSelection();
        pending.add("a");
        pending.add("b");
        pending.addRank("a");

        assertTrue(pending.undo());
        assertEquals(List.of("a", "b"), pending.request());
        assertTrue(pending.undo());
        assertEquals(List.of("a"), pending.request());
        assertTrue(pending.redo());
        assertTrue(pending.redo());
        assertEquals(List.of("a", "b", "a"), pending.request());
        assertFalse(pending.redo());
    }

    @Test
    void aNewChangeDropsTheRedoneFutureAndForgetClearsHistory() {
        PendingSelection pending = new PendingSelection();
        pending.add("a");
        pending.undo();
        pending.add("c");

        assertFalse(pending.redo());
        pending.forget();
        assertTrue(pending.isEmpty());
        assertFalse(pending.undo());
    }

    @Test
    void marksSurviveReopeningTheSameTreeButNotAnotherTreeOrWorld() {
        PendingSelection pending = new PendingSelection();
        assertFalse(pending.loseMarksOfAnotherTree(1));
        pending.add("a");
        assertFalse(pending.loseMarksOfAnotherTree(1));
        assertEquals(List.of("a"), pending.request());

        assertTrue(pending.loseMarksOfAnotherTree(2));
        assertTrue(pending.isEmpty());
        assertFalse(pending.undo());

        pending.add("b");
        pending.leaveWorld();
        assertTrue(pending.isEmpty());
        assertFalse(pending.loseMarksOfAnotherTree(3));
    }

    @Test
    void marksMadeWhileTheServerAnswersSurviveTheConfirmation() {
        PendingSelection pending = new PendingSelection();
        pending.add("a");
        pending.addRank("r");
        List<String> request = pending.request();
        pending.add("b");
        pending.addRank("r");

        pending.confirmed(request);

        assertEquals(List.of("b", "r"), pending.request());
        assertFalse(pending.undo(), "undo never brings back what was already bought");
    }

    @Test
    void marksThatLostTheirPathAreDropped() {
        TestGraphs layout = new TestGraphs().sector("a").minor("a/m1", "a").minor("a/m2", "a").chain("a/hub", "a/m1", "a/m2");
        SkillGraphSnapshot graph = layout.build();
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, 10, 120, true);
        assertTrue(AllocationService.confirm(graph, state, List.of(id("a/hub"))).ok());
        PendingSelection pending = new PendingSelection();
        pending.addAll(List.of(id("a/m1"), id("a/m2")));

        pending.retainValid(graph, state);
        assertEquals(List.of(id("a/m1"), id("a/m2")), pending.request());

        pending.remove(id("a/m1"));
        pending.retainValid(graph, state);
        assertTrue(pending.isEmpty());
    }

    @Test
    void clearingAnEmptySelectionLeavesNothingToUndo() {
        PendingSelection pending = new PendingSelection();
        pending.clear();

        assertFalse(pending.undo());
    }
}
