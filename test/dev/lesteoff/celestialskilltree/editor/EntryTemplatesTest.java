package dev.lesteoff.celestialskilltree.editor;

import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntryTemplatesTest {
    private static final String CLASS = "celestialskilltree:new_class";
    private static final String HUB = "celestialskilltree:new_class/hub";

    @Test
    void everyNewNodeAndClassIsAcceptedByTheParsers() {
        EditorDocument document = EditorDocumentTest.starter();
        HandTree tree = HandTreeOperations.tree(document).orElseThrow();
        HandTree.HandClass addedClass = EntryTemplates.newClass(tree, "Novo setor");
        document.apply(new EditorOperation.AddClass(addedClass));
        HandTree.HandNode empty = EntryTemplates.emptyNode(tree, Optional.of(CLASS), new Vec2(10.4, -3.6), "Nova skill");
        HandTree.HandNode keystone = EntryTemplates.keystoneNode(tree, Optional.of(addedClass.id()), new Vec2(60, 0), "Nova keystone", "Texto");
        HandTree.HandNode blackHole = EntryTemplates.blackHoleNode(tree, Optional.empty(), new Vec2(100, 0), "Buraco negro");
        HandTree.HandNode root = EntryTemplates.rootNode(tree, Optional.of(addedClass.id()), new Vec2(140, 0), "Partida");

        assertEquals("Novo setor", addedClass.name());
        assertEquals("Nova skill", empty.name());

        assertEquals("minor", empty.kind());
        assertTrue(empty.effects().isEmpty());
        assertEquals("keystone", keystone.kind());
        assertFalse(keystone.effects().isEmpty());
        assertEquals("notable", blackHole.kind());
        assertEquals(1.5, blackHole.neighbourMultiplier());
        assertEquals("celestialskilltree:textures/skill_icons/black_hole.png", blackHole.icon());
        assertTrue(blackHole.effects().isEmpty());
        assertEquals("root", root.kind());
        assertTrue(root.effects().isEmpty());

        document.apply(new EditorOperation.Batch(List.of(
                new EditorOperation.AddNode(empty),
                new EditorOperation.AddLink(new HandTree.HandLink(HUB, empty.id(), "path", List.of(), false)),
                new EditorOperation.AddNode(keystone),
                new EditorOperation.AddLink(new HandTree.HandLink(empty.id(), keystone.id(), "path", List.of(), false)),
                new EditorOperation.AddNode(blackHole),
                new EditorOperation.AddLink(new HandTree.HandLink(keystone.id(), blackHole.id(), "path", List.of(), false)),
                new EditorOperation.AddNode(root),
                new EditorOperation.AddLink(new HandTree.HandLink(blackHole.id(), root.id(), "path", List.of(), false))
        )));

        ValidationReport report = LocalIssues.validate(document);
        assertTrue(report.errors().isEmpty(), () -> report.errors().toString());
    }

    @Test
    void newIdsNeverCollide() {
        HandTree tree = HandTreeConversion.fromScratch();
        HandTree.HandNode first = EntryTemplates.emptyNode(tree, Optional.of(CLASS), new Vec2(20, 0), "First");
        HandTree updated = new HandTree(tree.version(), tree.classes(), List.of(tree.nodes().get(0), first), tree.links(), tree.images(), tree.startView());
        HandTree.HandNode second = EntryTemplates.emptyNode(updated, Optional.of(CLASS), new Vec2(40, 0), "Second");
        assertNotEquals(first.id(), second.id());
        assertEquals("a_3", EntryTemplates.uniqueId("a", Set.of("a", "a_2")::contains));
    }

    @Test
    void newImageAndTextGenerateUniqueIdsAndValidate() {
        EditorDocument document = EditorDocumentTest.starter();
        HandTree tree = HandTreeOperations.tree(document).orElseThrow();
        HandTree.HandImage firstImage = EntryTemplates.newImage(tree, "minecraft:nether_star", new Vec2(10.6, -4.4));
        assertEquals("image_1", firstImage.id());
        assertEquals(48.0, firstImage.width());
        assertEquals(48.0, firstImage.height());
        assertEquals(new Vec2(11.0, -4.0), firstImage.position());
        assertEquals("center", firstImage.align());

        HandTree.HandImage firstText = EntryTemplates.newText(tree, "Hello", new Vec2(-5.2, 8.7));
        assertEquals("text_1", firstText.id());
        assertEquals(110.0, firstText.width());
        assertEquals(18.0, firstText.height());
        assertEquals("Hello", firstText.text());
        assertEquals(new Vec2(-5.0, 9.0), firstText.position());

        document.apply(new EditorOperation.Batch(List.of(
                new EditorOperation.AddImage(firstImage),
                new EditorOperation.AddImage(firstText)
        )));
        HandTree updated = HandTreeOperations.tree(document).orElseThrow();
        assertEquals("image_2", EntryTemplates.newImage(updated, "minecraft:emerald", new Vec2(0, 0)).id());
        assertEquals("text_2", EntryTemplates.newText(updated, "World", new Vec2(0, 0)).id());

        ValidationReport report = LocalIssues.validate(document);
        assertTrue(report.errors().isEmpty(), () -> report.errors().toString());
    }
}
