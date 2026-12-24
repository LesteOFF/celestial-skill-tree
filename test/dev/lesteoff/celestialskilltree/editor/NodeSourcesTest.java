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
import java.util.Map;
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

    @Test
    void eachKindOfNodeFindsItsCatalogSource() {
        String theme = "celestialskilltree:arcanist/antidote";
        String themePath = NodeSources.themePath(theme);
        String classPath = NodeSources.classPath(CLASS);
        Map<String, com.google.gson.JsonObject> files = Map.of(
                themePath, JsonParser.parseString("{\"notables\":[{\"id\":\"clear\"}]}").getAsJsonObject(),
                classPath, JsonParser.parseString("{\"hub\":{},\"trunk\":{}}").getAsJsonObject()
        );
        assertEquals(new NodeSources.Source(themePath, "/notables/0", true),
                NodeSources.of(files, node(CLASS + "/clear", NodeType.NOTABLE, theme)).get(0));
        assertTrue(NodeSources.of(files, node(theme + "_3", NodeType.MINOR, theme)).get(1).hasEffects());
        assertEquals(List.of(false, true),
                NodeSources.of(files, node(CLASS + "/hub", NodeType.ROOT, CLASS)).stream().map(NodeSources.Source::hasEffects).toList());
        assertEquals("/trunk", NodeSources.of(files, node(CLASS + "/trunk_2", NodeType.MINOR, CLASS)).get(0).pointer());
        assertTrue(NodeSources.of(files, node(CLASS + "/portal", NodeType.PORTAL, CLASS)).isEmpty());
    }

    @Test
    void anOutOfBoundsValueIsLocatedOnItsNodeField() {
        EditorDocument document = EditorDocumentTest.starter();
        String path = "classes/new_class.json";
        document.apply(new EditorOperation.SetField(path, "/nodes/1/effects/0/amount", new JsonPrimitive(5000)));
        ValidationReport report = LocalIssues.validate(document);
        assertTrue(LocalIssues.locate(document, report).stream().anyMatch(located -> located.isError() && located.path().equals(path)
                && located.pointer().equals("/nodes/1/effects/0/amount")), () -> report.errors().toString());
    }

    @Test
    void typingIntoOneFieldIsOneUndoStep() {
        EditorDocument document = EditorDocumentTest.starter();
        String path = "classes/new_class.json";
        for (String typed : List.of("A", "An", "Ant")) {
            document.type(new EditorOperation.SetField(path, "/nodes/0/name", new JsonPrimitive(typed)));
        }
        assertTrue(document.undo());
        assertTrue(!document.canUndo() && !document.isDirty());
    }
}
