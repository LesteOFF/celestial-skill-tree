package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorDocumentTest {
    private static final String CLASS_ID = "celestialskilltree:new_class";
    private static final String CLASS_PATH = "classes/new_class.json";
    private static final String HUB_ID = "celestialskilltree:new_class/hub";
    private static final String ICON = "minecraft:nether_star";
    private static final Path DATA = Path.of(System.getProperty("celestialskilltree.dataRoot",
            "src/main/resources/data/celestialskilltree")).getParent();

    static EditorDocument bundled() {
        Map<String, JsonObject> files = new TreeMap<>();
        for (String directory : List.of("skill_classes", "skill_themes", "skill_keystones", "skill_rules")) {
            Path base = DATA.resolve("celestialskilltree").resolve(directory);
            try (Stream<Path> paths = Files.walk(base)) {
                for (Path path : paths.filter(found -> found.toString().endsWith(".json")).toList()) {
                    String key = DATA.relativize(path).toString().replace('\\', '/');
                    files.put(key, JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject());
                }
            } catch (IOException unreadable) {
                throw new IllegalStateException(unreadable);
            }
        }
        return new EditorDocument(files);
    }

    static EditorDocument starter() {
        HandTree tree = HandTreeConversion.fromScratch();
        HandTree.HandNode child = new HandTree.HandNode(
                "celestialskilltree:new_class/spark",
                "minor",
                Optional.of(CLASS_ID),
                new Vec2(40, 0),
                "Spark",
                "",
                ICON,
                1,
                SkillNodeDefinition.SINGLE_RANK,
                effectsWithAmount(1),
                1.0,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                false,
                NodeTraits.NO_MULTIPLIER,
                new JsonObject(),
                Optional.empty()
        );
        HandTree withTwo = new HandTree(
                tree.version(),
                tree.classes(),
                List.of(tree.nodes().get(0), child),
                List.of(new HandTree.HandLink(HUB_ID, child.id(), "path", List.of(), false)),
                List.of(),
                Optional.empty()
        );
        return new EditorDocument(HandTreeJson.files(withTwo));
    }

    private static JsonArray effectsWithAmount(double amount) {
        JsonArray effects = new JsonArray();
        JsonObject effect = EntryTemplates.effect();
        effect.addProperty("amount", amount);
        effects.add(effect);
        return effects;
    }

    @Test
    void applyThenUndoGivesTheSameDocument() {
        EditorDocument document = starter();
        Map<String, JsonObject> before = document.files();
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/effects/0/amount", new JsonPrimitive(2.5)));
        document.apply(new EditorOperation.MoveNode(HUB_ID, new Vec2(10, 20)));
        document.apply(new EditorOperation.AddNode(EntryTemplates.emptyNode(HandTreeConversion.fromScratch(), Optional.of(CLASS_ID), new Vec2(80, 0))));
        assertTrue(document.isDirty());
        while (document.undo()) {
        }
        assertEquals(before, document.files());
        assertFalse(document.isDirty());
        assertTrue(document.redo());
        assertEquals(2.5, document.file(CLASS_PATH).orElseThrow().getAsJsonArray("nodes")
                .get(1).getAsJsonObject().getAsJsonArray("effects").get(0).getAsJsonObject().get("amount").getAsDouble());
    }

    @Test
    void removingAClassFileIsTrackedInRemovedFiles() {
        EditorDocument document = starter();
        document.apply(new EditorOperation.RemoveFile(CLASS_PATH));
        assertTrue(document.removedFiles().contains(CLASS_PATH));
        assertTrue(document.isDirty());
        assertEquals(1, document.changedCount());
    }

    @Test
    void changedFilesListsOnlyWhatWasTouched() {
        EditorDocument document = starter();
        document.apply(new EditorOperation.SetNodeField(HUB_ID, "name", new JsonPrimitive("Origin")));
        HandTree.HandClass added = new HandTree.HandClass("celestialskilltree:temp", "Temp", 0xFF112233, ICON);
        document.apply(new EditorOperation.AddClass(added));
        document.apply(new EditorOperation.RemoveClass(added.id(), Optional.empty()));
        assertEquals(Set.of(CLASS_PATH), document.changedFiles().keySet());
    }

    @Test
    void handTreeDocumentAssemblesWithoutErrors() {
        EditorDocument document = starter();
        ValidationReport report = new ValidationReport();
        HandTree tree = HandTreeJson.parse(document.files(), report).orElseThrow();
        Optional<SkillGraphSnapshot> graph = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report);
        assertTrue(report.errors().isEmpty(), () -> report.errors().toString());
        assertTrue(graph.isPresent());
        assertEquals(2, graph.get().nodes().size());
    }

    @Test
    void addAndRemoveLinkCancelEachOther() {
        EditorDocument document = starter();
        Map<String, JsonObject> before = document.files();
        HandTree.HandNode extra = EntryTemplates.emptyNode(HandTreeConversion.fromScratch(), Optional.of(CLASS_ID), new Vec2(80, 0));
        document.apply(new EditorOperation.AddLink(new HandTree.HandLink(HUB_ID, extra.id(), "path", List.of(), false)));
        document.apply(new EditorOperation.RemoveLink(extra.id(), HUB_ID));
        assertEquals(before, document.files());
        assertFalse(document.isDirty());
    }

    @Test
    void textRoundTripKeepsTheFiles() {
        EditorDocument document = starter();
        assertEquals(document.files(), EditorDocument.fromText(document.toText()).files());
    }

    @Test
    void clicksOnTheSameFieldAreSeparateUndoSteps() {
        EditorDocument document = starter();
        document.type(new EditorOperation.SetField(CLASS_PATH, "/nodes/0/name", new JsonPrimitive("A")));
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/0/effects", JsonParser.parseString("[]")));
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/0/effects", JsonParser.parseString("[{}]")));
        assertTrue(document.undo());
        assertEquals(0, document.file(CLASS_PATH).orElseThrow().getAsJsonArray("nodes")
                .get(0).getAsJsonObject().getAsJsonArray("effects").size());
        assertTrue(document.undo() && document.undo());
        assertFalse(document.isDirty());
    }

    @Test
    void settingAFieldThroughTheWrongShapeReplacesIt() {
        JsonObject root = JsonParser.parseString("{\"minor\":[1,2]}").getAsJsonObject();
        JsonPointer.set(root, "/minor/name", new JsonPrimitive("Spark"));
        assertEquals("Spark", JsonPointer.string(root, "/minor/name").orElseThrow());
    }
}
