package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.graph.GraphCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IssueTextsTest {
    private static final Path LANG = Path.of("src/main/resources/assets/celestialskilltree/lang");
    private static final String PREFIX = "gui.celestialskilltree.editor.issue.";
    private static final String HUB = "celestialskilltree:new_class/hub";

    @ParameterizedTest
    @ValueSource(strings = {"en_us", "pt_br"})
    void everyRuleHasATextWithItsArguments(String language) throws IOException {
        JsonObject texts = JsonParser.parseString(Files.readString(LANG.resolve(language + ".json"))).getAsJsonObject();
        for (IssueTexts.Rule rule : IssueTexts.rules()) {
            String key = PREFIX + rule.key();
            assertTrue(texts.has(key), key);
            assertEquals(rule.arguments(), texts.get(key).getAsString().split("%s", -1).length - 1, key);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            not reachable from any root                                                | unreachable     |
            unknown node 'a:b'                                                         | unknown_skill   | a:b
            unknown shape 'round'                                                      | unknown_value   | round
            unknown attribute 'a:b'                                                    | unknown_id      | a:b
            unknown scope 'x' (use one of [all, melee] or #<damage type tag id>)       | unknown_choice  | x;all, melee
            use one of [major, minor]                                                  | choose_one      | major, minor
            must be within -0.95..10                                                   | between         | -0.95;10
            must be within 0..100000.0                                                 | between         | 0;100000.0
            must be a number within 0.0..1.0                                           | between         | 0.0;1.0
            heal_percent amount must be within (0, 1.0]                                | amount          | 1.0
            must be finite and within +/-1000                                          | finite          |
            must be a whole number: 1.5 is read as 1                                   | whole_read      | 1.5;1
            must be [x, y]                                                             | position        |
            needs an Astral Sorcery constellation id                                   | needs_value     |
            the installed ars does not register the attribute 'ars:x', so this entry is left out | not_registered | ars;ars:x
            unsupported version 3 (supported: 1)                                       | version         | 3;1
            requirements can never be satisfied (cyclic or impossible)                 | never_satisfied |
            """)
    void messagesAreRecognised(String message, String key, String arguments) {
        IssueTexts.Text text = IssueTexts.of(message).orElseThrow();
        assertEquals(key, text.key());
        assertEquals(arguments == null ? List.of() : List.of(arguments.split(";")), text.arguments());
    }

    private static List<LocalIssues.Located> issuesOf(EditorDocument document) {
        return LocalIssues.locate(document, LocalIssues.validate(document));
    }

    private static void addClasses(EditorDocument document, String... ids) {
        JsonObject tree = document.file("tree.json").orElseThrow().deepCopy();
        for (String id : ids) {
            JsonObject added = tree.getAsJsonArray("classes").get(0).getAsJsonObject().deepCopy();
            added.addProperty("id", id);
            tree.getAsJsonArray("classes").add(added);
        }
        document.apply(new EditorOperation.ReplaceFile("tree.json", tree));
    }

    private static List<String> keysOf(EditorDocument document) {
        return issuesOf(document).stream().flatMap(located -> IssueTexts.of(located.issue().message()).stream()).map(IssueTexts.Text::key).toList();
    }

    @Test
    void aMissingRequiredSkillPointsAtItsRule() {
        EditorDocument document = EditorDocumentTest.starter();
        document.apply(new EditorOperation.SetNodeField("celestialskilltree:new_class/spark", "requires",
                JsonParser.parseString("{'any_of':['celestialskilltree:gone']}")));
        assertTrue(issuesOf(document).stream().anyMatch(located -> located.pointer().equals("/nodes/1/requires/any_of")), "" + issuesOf(document));
    }

    @Test
    void twoClassesNeverShareAFile() {
        EditorDocument document = EditorDocumentTest.starter();
        addClasses(document, "celestialskilltree:pack/mage", "pack:mage");
        assertEquals(List.of("class_file"), keysOf(document));
        EditorDocument reserved = EditorDocumentTest.starter();
        addClasses(reserved, "celestialskilltree:_none");
        assertEquals(List.of("class_file"), keysOf(reserved));
    }

    @Test
    void moreClassesThanPlayersCanReceiveAreRefused() {
        EditorDocument full = EditorDocumentTest.starter();
        addClasses(full, IntStream.range(1, GraphCodec.MAX_CLASSES).mapToObj(number -> "pack:class_" + number).toArray(String[]::new));
        assertEquals(List.of(), keysOf(full));
        EditorDocument document = EditorDocumentTest.starter();
        addClasses(document, IntStream.rangeClosed(1, GraphCodec.MAX_CLASSES).mapToObj(number -> "pack:class_" + number).toArray(String[]::new));
        assertEquals(List.of("too_many"), keysOf(document));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.001, 0.2, 5, 101})
    void theFormAndTheGameAcceptTheSameSizes(double size) {
        EditorDocument document = EditorDocumentTest.starter();
        document.apply(new EditorOperation.SetNodeField(HUB, "size", new JsonPrimitive(size)));
        boolean inTheForm = EntrySchema.NODE.fields().stream().filter(field -> field.name().equals("size")).findFirst().orElseThrow().accepts(size);
        assertEquals(inTheForm, !LocalIssues.validate(document).hasErrors());
    }

    @Test
    void everythingWrongInABrokenTreeIsTranslated() {
        EditorDocument document = EditorDocumentTest.starter();
        document.apply(new EditorOperation.SetNodeField(HUB, "size", new JsonPrimitive("big")));
        document.apply(new EditorOperation.SetNodeField(HUB, "shape", new JsonPrimitive("round")));
        document.apply(new EditorOperation.SetNodeField(HUB, "color", new JsonPrimitive(-5)));
        document.apply(new EditorOperation.SetNodeField(HUB, "kind", new JsonPrimitive("star")));
        List<String> untranslated = LocalIssues.validate(document).issues().stream().map(issue -> issue.message())
                .filter(message -> IssueTexts.of(message).isEmpty()).toList();
        assertEquals(List.of(), untranslated);
        assertTrue(LocalIssues.validate(document).hasErrors());
    }
}
