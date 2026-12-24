package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.graph.GraphValidator;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorSafetyTest {
    private static final String CLASS_ID = "celestialskilltree:new_class";
    private static final String CLASS_PATH = "classes/new_class.json";
    private static final String PLACE = "Play.Example.net:25565";

    @TempDir
    Path folder;

    private static EditorDocument edited() {
        EditorDocument document = EditorDocumentTest.starter();
        rename(document, "Edited");
        return document;
    }

    private static void rename(EditorDocument document, String name) {
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/name", new JsonPrimitive(name)));
    }

    private EditorDrafts drafts() {
        return new EditorDrafts(folder, PLACE);
    }

    @Test
    void aWrongValueKeepsTheSkillOnTheMapButCannotBeApplied() {
        EditorDocument document = EditorDocumentTest.starter();
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/size", new JsonPrimitive("1,5")));
        ValidationReport report = new ValidationReport();
        assertTrue(HandTreeJson.parse(document.files(), report).isEmpty());
        assertTrue(report.hasErrors());
        HandTree shown = HandTreeOperations.tree(document).orElseThrow();
        assertEquals(2, shown.nodes().size());
        assertEquals(1.0, shown.nodes().get(1).size());
    }

    @Test
    void aNewSkillNeverTakesTheIdOfABrokenOne() {
        EditorDocument document = EditorDocumentTest.starter();
        for (int added = 0; added < 2; added++) {
            HandTree tree = HandTreeOperations.tree(document).orElseThrow();
            document.apply(new EditorOperation.AddNode(EntryTemplates.emptyNode(tree, Optional.of(CLASS_ID), new Vec2(80, 0), "New")));
            document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/" + (2 + added) + "/size", new JsonPrimitive("1,5")));
        }
        assertEquals(4, HandTreeOperations.tree(document).orElseThrow().nodes().stream().map(HandTree.HandNode::id).distinct().count());
    }

    @Test
    void anEffectThatIsNotAnObjectIsReportedInsteadOfThrown() {
        for (String effects : new String[]{"['heal']", "[{'type':'conditional','condition':{'type':[]},'effects':[1]}]", "[{'type':{}}]", "[null]"}) {
            EditorDocument document = EditorDocumentTest.starter();
            document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/effects", JsonParser.parseString(effects)));
            ValidationReport report = new ValidationReport();
            HandTreeJson.parse(document.files(), report).ifPresent(tree -> HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report));
            assertTrue(report.hasErrors(), effects);
        }
    }

    @Test
    void theDraftComesBackWithTheTreeItWasMadeFrom() {
        EditorDocument document = edited();
        drafts().save(document);
        EditorDrafts.Opened opened = drafts().open(EditorDocumentTest.starter());
        assertEquals(EditorDrafts.Outcome.RESTORED, opened.outcome());
        assertEquals(document.files(), opened.document().files());
        assertTrue(opened.document().isDirty());
    }

    @Test
    void theDraftIsSetAsideWhenTheTreeChanged() {
        drafts().save(edited());
        EditorDocument changed = EditorDocumentTest.starter();
        rename(changed, "Changed by someone else");
        EditorDocument served = new EditorDocument(changed.files());
        EditorDrafts drafts = drafts();
        EditorDrafts.Opened opened = drafts.open(served);
        assertEquals(EditorDrafts.Outcome.OUTDATED, opened.outcome());
        assertFalse(opened.document().isDirty());
        assertTrue(Files.isRegularFile(drafts.outdatedFile()));
        assertEquals(EditorDrafts.Outcome.NONE, drafts().open(served).outcome());
    }

    @Test
    void anAppliedOrRevertedDraftIsForgotten() {
        EditorDocument document = edited();
        drafts().save(document);
        assertEquals(EditorDrafts.Outcome.NONE, drafts().open(new EditorDocument(document.files())).outcome());

        EditorDrafts drafts = drafts();
        drafts.save(document);
        document.revertAll();
        drafts.save(document);
        assertEquals(EditorDrafts.Outcome.NONE, drafts().open(EditorDocumentTest.starter()).outcome());
    }

    @Test
    void discardingCanBeUndone() {
        EditorDocument document = edited();
        var changed = document.files();
        document.revertAll();
        assertFalse(document.isDirty());
        assertTrue(document.undo());
        assertEquals(changed, document.files());
    }

    @Test
    void aMistypedFieldIsPointedOutAndNotAnError() {
        EditorDocument document = EditorDocumentTest.starter();
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/exclusive_wiht", new JsonPrimitive("a")));
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/_note", new JsonPrimitive("mine")));
        ValidationReport report = new ValidationReport();
        assertTrue(HandTreeJson.parse(document.files(), report).isPresent());
        assertFalse(report.hasErrors());
        assertEquals(List.of("unknown field 'exclusive_wiht' is ignored, did you mean 'exclusive_with'?"), messages(report));
    }

    @Test
    void anEffectOfAMissingModSaysWhichMod() {
        EditorDocument document = EditorDocumentTest.starter();
        document.apply(new EditorOperation.SetField(CLASS_PATH, "/nodes/1/effects", JsonParser.parseString(
                "[{'type':'attribute','attribute':'gone_mod:magic','operation':'add_value','amount':1}]")));
        KnownIds withoutTheMod = new KnownIds() {
            @Override
            public boolean isAttribute(String id) {
                return !id.startsWith("gone_mod:");
            }

            @Override
            public boolean isMobEffect(String id) {
                return true;
            }
        };
        ValidationReport report = new ValidationReport();
        HandTreeAssembler.assemble(HandTreeJson.parse(document.files(), report).orElseThrow(), withoutTheMod, report);
        assertTrue(messages(report).stream().anyMatch(message -> message.contains("'gone_mod:magic'") && message.contains("the mod 'gone_mod' is missing")),
                () -> report.issues().toString());
    }

    @Test
    void everySkillWithoutAPathIsListed() {
        EditorDocument document = EditorDocumentTest.starter();
        for (int added = 0; added < 3; added++) {
            HandTree tree = HandTreeOperations.tree(document).orElseThrow();
            document.apply(new EditorOperation.AddNode(EntryTemplates.emptyNode(tree, Optional.of(CLASS_ID), new Vec2(80, 60 * added), "New")));
        }
        ValidationReport report = new ValidationReport();
        HandTreeAssembler.assemble(HandTreeJson.parse(document.files(), report).orElseThrow(), KnownIds.PERMISSIVE, report)
                .ifPresent(graph -> report.addAll(new GraphValidator().validate(graph)));
        assertEquals(3, messages(report).stream().filter("not reachable from any root"::equals).count(), () -> report.issues().toString());
    }

    private static List<String> messages(ValidationReport report) {
        return report.issues().stream().map(ValidationReport.Issue::message).toList();
    }
}
