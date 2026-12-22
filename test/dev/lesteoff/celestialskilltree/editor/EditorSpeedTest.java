package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorSpeedTest {
    private static final String CLASS_PATH = "classes/new_class.json";
    private static final String HUB = "celestialskilltree:new_class/hub";
    private static final String SPARK = "celestialskilltree:new_class/spark";

    private static HandTree tree(EditorDocument document) {
        return HandTreeOperations.tree(document).orElseThrow();
    }

    private static List<EditorOperation.MoveNode> moves(double x, String... ids) {
        return List.of(ids).stream().map(id -> new EditorOperation.MoveNode(id, new Vec2(x, 0))).toList();
    }

    private static int undoSteps(EditorDocument document) {
        int steps = 0;
        while (document.undo()) {
            steps++;
        }
        return steps;
    }

    @Test
    void theTreeIsReadOnceUntilSomethingChanges() {
        EditorDocument document = EditorDocumentTest.starter();
        HandTree first = tree(document);
        assertSame(first, tree(document));

        document.apply(new EditorOperation.SetClassField("celestialskilltree:new_class", "name", new JsonPrimitive("Renamed")));
        assertNotSame(first, tree(document));
        assertEquals("Renamed", tree(document).classes().getFirst().name());

        document.undo();
        assertEquals(first, tree(document));
    }

    @Test
    void theIndexFindsTheSamePlacesAsASearch() {
        EditorDocument document = EditorDocumentTest.starter();
        document.locateNode(SPARK);
        document.apply(new EditorOperation.RemoveNode(HUB));
        Map<String, JsonObject> files = document.files();
        assertTrue(document.locateNode(HUB).isEmpty());
        assertTrue(document.locateNode(SPARK).isPresent());
        assertEquals(HandTreeOperations.locateNode(files, SPARK), document.locateNode(SPARK));
    }

    @Test
    void anIssueStillPointsAtItsSkill() {
        EditorDocument document = EditorDocumentTest.starter();
        ValidationReport report = new ValidationReport();
        report.error("skill_nodes/" + SPARK, "effects[0].amount", "too big");
        LocalIssues.Located located = LocalIssues.locate(document, report).getFirst();
        assertEquals(CLASS_PATH, located.path());
        assertEquals("/nodes/1/effects/0/amount", located.pointer());
    }

    @Test
    void onlyTouchedSkillsAreMarkedAsEdited() {
        EditorDocument document = EditorDocumentTest.starter();
        assertEquals(Set.of(), document.editedNodes());
        document.nudge(moves(41, SPARK));
        assertEquals(Set.of(SPARK), document.editedNodes());
        assertSame(document.editedNodes(), document.editedNodes());
        document.undo();
        assertEquals(Set.of(), document.editedNodes());
    }

    @Test
    void holdingAnArrowKeyIsOneUndoStep() {
        EditorDocument document = EditorDocumentTest.starter();
        Map<String, JsonObject> before = document.files();
        for (int step = 1; step <= 30; step++) {
            document.nudge(moves(40 + step, SPARK));
        }
        assertEquals(70, tree(document).nodes().get(1).position().x());
        assertTrue(document.undo());
        assertEquals(before, document.files());
        assertFalse(document.canUndo());
        assertTrue(document.redo());
        assertEquals(70, tree(document).nodes().get(1).position().x());
    }

    @Test
    void anotherSelectionOrEditStartsANewUndoStep() {
        EditorDocument document = EditorDocumentTest.starter();
        document.nudge(moves(41, SPARK));
        document.nudge(moves(1, HUB));
        document.nudge(moves(2, HUB, SPARK));
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/name", new JsonPrimitive("Other")));
        document.nudge(moves(3, HUB, SPARK));
        assertEquals(5, undoSteps(document));
    }

    @Test
    void theUndoHistoryHasALimit() {
        EditorDocument document = EditorDocumentTest.starter();
        for (int edit = 0; edit < EditorDocument.MAX_UNDO_STEPS + 50; edit++) {
            document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/name", new JsonPrimitive("Name " + edit)));
        }
        assertEquals(EditorDocument.MAX_UNDO_STEPS, undoSteps(document));
        assertEquals("Name 49", tree(document).nodes().get(1).name());
    }
}
