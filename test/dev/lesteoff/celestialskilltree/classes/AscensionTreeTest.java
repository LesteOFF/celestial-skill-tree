package dev.lesteoff.celestialskilltree.classes;

import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AscensionTreeTest {
    private static AscensionTree bundled() throws IOException {
        ValidationReport report = new ValidationReport();
        String json = Files.readString(ClassCatalogsTest.DATA.resolve("ascension_tree/main.json"), StandardCharsets.UTF_8);
        Optional<AscensionTree> tree = AscensionTree.parse(JsonParser.parseString(json), report);
        assertTrue(report.issues().isEmpty(), report.issues().toString());
        return tree.orElseThrow();
    }

    @Test
    void bundledTreeHasARootAndTheSummonerUnlock() throws IOException {
        AscensionTree tree = bundled();
        assertEquals(2, tree.graph().nodes().size());
        assertEquals(NodeType.ROOT, tree.graph().nodes().get(AscensionTree.ROOT).type());
        String unlock = tree.nodeUnlocking(ClassIds.SUMMONER).orElseThrow();
        assertTrue(tree.graph().accessFrom(unlock).contains(AscensionTree.ROOT));
        assertEquals(Optional.of(ClassIds.SUMMONER), tree.classUnlockedBy(unlock));
    }

    @Test
    void anUnlockNodeIsHeldOnceItsClassIsUnlocked() throws IOException {
        AscensionTree tree = bundled();
        String unlock = tree.nodeUnlocking(ClassIds.SUMMONER).orElseThrow();
        ClassProgress progress = new ClassProgress();
        assertFalse(tree.held(progress).contains(unlock));
        assertTrue(tree.held(progress).contains(AscensionTree.ROOT));
        progress.addEssence(10);
        progress.unlock(ClassIds.SUMMONER, 10);
        assertTrue(tree.held(progress).contains(unlock));
    }

    @Test
    void rejectsALinkToAnUnknownNode() {
        ValidationReport report = new ValidationReport();
        String json = """
                { "root": { "name": "r", "x": 0, "y": 0 },
                  "nodes": { "a": { "name": "a", "x": 0, "y": -50, "links": ["ghost"] } } }
                """;
        assertFalse(AscensionTree.parse(JsonParser.parseString(json), report).isPresent());
        assertFalse(report.errors().isEmpty());
    }
}
