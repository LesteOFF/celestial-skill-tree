package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Requirements;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NodeSourcesTest {
    private static final String CLASS = "celestialskilltree:arcanist";

    private static SkillNodeDefinition node(String id, NodeType type, String cluster) {
        return new SkillNodeDefinition(id, "celestialskilltree:main", CLASS, type, new Vec2(0, 0), "n", "", "minecraft:stone", "f", 1, 1,
                Requirements.NONE, List.of(), Set.of(), cluster, Optional.empty(), NodeTraits.NONE);
    }

    private static String firstNotableId(EditorDocument document, String theme) {
        return document.entry(EditorDocument.Folder.THEMES, theme).orElseThrow().getAsJsonArray("notables").get(0).getAsJsonObject()
                .get("id").getAsString();
    }

    @Test
    void eachKindOfNodeFindsItsEntry() {
        EditorDocument document = EditorDocumentTest.bundled();
        String theme = document.ids(EditorDocument.Folder.THEMES).stream()
                .filter(id -> document.entry(EditorDocument.Folder.THEMES, id).orElseThrow().getAsJsonArray("notables").size() > 0)
                .findFirst().orElseThrow();
        String notable = theme.substring(0, theme.lastIndexOf('/') + 1) + firstNotableId(document, theme);
        assertEquals(new NodeSources.Source(EntrySchema.NOTABLE, EditorDocument.Folder.THEMES.path(theme), "/notables/0"),
                NodeSources.of(document, node(notable, NodeType.NOTABLE, theme)).get(0));
        assertEquals(EntrySchema.MINOR, NodeSources.of(document, node(theme + "_3", NodeType.MINOR, theme)).get(1).schema());
        assertEquals(List.of(EntrySchema.CLASS, EntrySchema.HUB),
                NodeSources.of(document, node(CLASS + "/hub", NodeType.ROOT, CLASS)).stream().map(NodeSources.Source::schema).toList());
        assertEquals("/trunk", NodeSources.of(document, node(CLASS + "/trunk_2", NodeType.MINOR, CLASS)).get(0).pointer());
        assertTrue(NodeSources.of(document, node(CLASS + "/portal", NodeType.PORTAL, CLASS)).isEmpty());
    }

    @Test
    void aLooseNodePointsIntoTheLayout() {
        EditorDocument document = EditorDocumentTest.bundled();
        document.apply(new EditorOperation.AddLooseNode(JsonParser.parseString("{\"id\":\"" + CLASS + "/free\"}").getAsJsonObject()));
        assertEquals(new NodeSources.Source(EntrySchema.LOOSE, EditorDocument.LAYOUT, "/loose_nodes/0"),
                NodeSources.of(document, node(CLASS + "/free", NodeType.NOTABLE, CLASS)).get(0));
    }

    @Test
    void anOutOfBoundsValueIsLocatedOnItsField() {
        EditorDocument document = EditorDocumentTest.bundled();
        String path = EditorDocument.Folder.THEMES.path("celestialskilltree:arcanist/antidote");
        document.apply(new EditorOperation.SetField(path, "/minor/effects/0/amount", new JsonPrimitive(50)));
        ValidationReport report = LocalIssues.validate(document);
        assertTrue(LocalIssues.locate(report).stream().anyMatch(located -> located.isError() && located.path().equals(path)
                && located.pointer().equals("/minor/effects/0/amount")), () -> report.errors().toString());
    }

    @Test
    void typingIntoOneFieldIsOneUndoStep() {
        EditorDocument document = EditorDocumentTest.bundled();
        String path = EditorDocument.Folder.THEMES.path("celestialskilltree:arcanist/antidote");
        for (String typed : List.of("A", "An", "Ant")) {
            document.type(new EditorOperation.SetField(path, "/name", new JsonPrimitive(typed)));
        }
        assertTrue(document.undo());
        assertTrue(!document.canUndo() && !document.isDirty());
    }
}
