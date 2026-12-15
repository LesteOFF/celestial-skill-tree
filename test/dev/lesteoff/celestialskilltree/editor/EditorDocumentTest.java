package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorDocumentTest {
    private static final Path DATA = Path.of(System.getProperty("celestialskilltree.dataRoot",
            "src/main/resources/data/celestialskilltree")).getParent();
    private static final String THEME = "celestialskilltree:arcanist/antidote";
    private static final String THEME_PATH = "celestialskilltree/skill_themes/arcanist/antidote.json";
    private static final KnownIds EVERYTHING = new KnownIds() {
        @Override
        public boolean isAttribute(String id) {
            return true;
        }

        @Override
        public boolean isMobEffect(String id) {
            return true;
        }
    };

    static EditorDocument bundled() {
        Map<String, JsonObject> files = new TreeMap<>();
        for (Folder folder : Folder.CATALOG) {
            Path base = DATA.resolve("celestialskilltree").resolve(folder.directory());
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

    private static CatalogParser.Outcome parse(EditorDocument document) {
        return new CatalogParser(EVERYTHING).parse(document.toSources().availableWith(mod -> false));
    }

    private static JsonObject notable(String id) {
        JsonObject notable = JsonParser.parseString("{\"name\":\"Test\",\"effects\":[{\"type\":\"attribute\","
                + "\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"amount\":1}]}").getAsJsonObject();
        notable.addProperty("id", id);
        return notable;
    }

    @Test
    void applyThenUndoGivesTheSameDocument() {
        EditorDocument document = bundled();
        Map<String, JsonObject> before = document.files();
        document.apply(new EditorOperation.SetField(THEME_PATH, "/minor/effects/0/amount", new JsonPrimitive(-0.02)));
        document.apply(new EditorOperation.AddNotable(THEME, notable("tested")));
        document.apply(new EditorOperation.PinNode("celestialskilltree:arcanist/hub", 10, 20));
        document.apply(new EditorOperation.AddLink("celestialskilltree:a", "celestialskilltree:b", "line"));
        assertTrue(document.isDirty());
        while (document.undo()) {
        }
        assertEquals(before, document.files());
        assertFalse(document.isDirty());
        assertTrue(document.redo());
        assertEquals(-0.02, document.file(THEME_PATH).orElseThrow().getAsJsonObject("minor")
                .getAsJsonArray("effects").get(0).getAsJsonObject().get("amount").getAsDouble());
    }

    @Test
    void removingABundledThemeWritesADisabledFile() {
        EditorDocument document = bundled();
        document.apply(new EditorOperation.RemoveEntry(Folder.THEMES, THEME));
        JsonObject written = document.changedFiles().get(THEME_PATH);
        assertTrue(EditorDocument.isDisabled(written), () -> String.valueOf(written));
        CatalogParser.Outcome outcome = parse(document);
        assertTrue(outcome.report().errors().isEmpty(), () -> outcome.report().errors().toString());
        assertFalse(outcome.catalog().orElseThrow().themes().containsKey(THEME));
    }

    @Test
    void changedFilesListsOnlyWhatWasTouched() {
        EditorDocument document = bundled();
        document.apply(new EditorOperation.SetField(THEME_PATH, "/weight", new JsonPrimitive(20)));
        document.apply(new EditorOperation.AddEntry(Folder.THEMES, "celestialskilltree:arcanist/brand_new", new JsonObject()));
        document.apply(new EditorOperation.RemoveEntry(Folder.THEMES, "celestialskilltree:arcanist/brand_new"));
        assertEquals(Set.of(THEME_PATH), document.changedFiles().keySet());
    }

    @Test
    void toSourcesParsesWithTheCatalogParser() {
        CatalogParser.Outcome outcome = parse(bundled());
        assertTrue(outcome.report().errors().isEmpty(), () -> outcome.report().errors().toString());
        assertTrue(outcome.catalog().isPresent());
    }

    @Test
    void layoutOperationsCancelEachOther() {
        EditorDocument document = bundled();
        document.apply(new EditorOperation.RemoveLink("celestialskilltree:a", "celestialskilltree:b"));
        document.apply(new EditorOperation.AddLink("celestialskilltree:b", "celestialskilltree:a", "line"));
        JsonObject layout = document.file(EditorDocument.LAYOUT).orElseThrow();
        assertEquals(0, layout.getAsJsonArray("removed_links").size());
        assertEquals(0, layout.getAsJsonArray("added_links").size());
    }

    @Test
    void textRoundTripKeepsTheFiles() {
        EditorDocument document = bundled();
        assertEquals(document.files(), EditorDocument.fromText(document.toText()).files());
    }

    @Test
    void clicksOnTheSameFieldAreSeparateUndoSteps() {
        EditorDocument document = bundled();
        document.type(new EditorOperation.SetField(THEME_PATH, "/name", new JsonPrimitive("A")));
        document.apply(new EditorOperation.SetField(THEME_PATH, "/notables", JsonParser.parseString("[]")));
        document.apply(new EditorOperation.SetField(THEME_PATH, "/notables", JsonParser.parseString("[{}]")));
        assertTrue(document.undo());
        assertEquals(0, document.file(THEME_PATH).orElseThrow().getAsJsonArray("notables").size());
        assertTrue(document.undo() && document.undo());
        assertFalse(document.isDirty());
    }

    @Test
    void settingAFieldThroughTheWrongShapeReplacesIt() {
        JsonObject root = JsonParser.parseString("{\"minor\":[1,2]}").getAsJsonObject();
        JsonPointer.set(root, "/minor/name", new JsonPrimitive("Spark"));
        assertEquals("Spark", JsonPointer.string(root, "/minor/name").orElseThrow());
    }

    @Test
    void malformedNotablesDoNotBreakANewNotable() {
        JsonObject theme = JsonParser.parseString("{\"notables\":[{\"id\":{}},3,{\"id\":\"new_notable\"}]}").getAsJsonObject();
        EditorDocument document = new EditorDocument(Map.of(THEME_PATH, theme));
        assertEquals("new_notable_2", EntryTemplates.newNotable(document, THEME).json().get("id").getAsString());
    }
}
