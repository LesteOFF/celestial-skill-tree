package dev.lesteoff.celestialskilltree.editor;

import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntryTemplatesTest {
    private static final String CLASS = "celestialskilltree:arcanist";
    private static final String THEME = "celestialskilltree:arcanist/antidote";

    @Test
    void everyNewEntryIsAcceptedByTheParsers() {
        EditorDocument document = EditorDocumentTest.bundled();
        document.apply(EntryTemplates.newClass(document));
        document.apply(EntryTemplates.newTheme(document, CLASS));
        document.apply(EntryTemplates.newKeystone(document, CLASS));
        document.apply(EntryTemplates.newNotable(document, THEME));
        document.apply(EntryTemplates.newLooseNode(document, CLASS, new Vec2(10.4, -3.6), Set.of()));
        document.apply(EntryTemplates.duplicate(document, EditorDocument.Folder.THEMES, THEME));
        ValidationReport report = LocalIssues.validate(document);
        assertTrue(report.errors().isEmpty(), () -> report.errors().toString());
    }

    @Test
    void newIdsNeverCollide() {
        EditorDocument document = EditorDocumentTest.bundled();
        EditorOperation.AddEntry first = EntryTemplates.newTheme(document, CLASS);
        document.apply(first);
        EditorOperation.AddEntry second = EntryTemplates.newTheme(document, CLASS);
        assertNotEquals(first.id(), second.id());
        assertEquals("a_3", EntryTemplates.uniqueId("a", Set.of("a", "a_2")::contains));
    }
}
