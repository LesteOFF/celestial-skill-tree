package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@PrefixGameTestTemplate(false)
public final class HandTreeOperationsGameTests {
    private static final String BATCH = "handtree_ops";
    private static final String ICON = "celestialskilltree:textures/skill_icons/hub_arcanist.png";

    private HandTreeOperationsGameTests() {
    }

    private static HandTree.HandNode node(String id, String kind, Optional<String> classId, Vec2 position) {
        return new HandTree.HandNode(
                id,
                kind,
                classId,
                position,
                id,
                "",
                ICON,
                1,
                SkillNodeDefinition.SINGLE_RANK,
                new JsonArray(),
                1.0,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                false,
                NodeTraits.NO_MULTIPLIER,
                new JsonObject(),
                Optional.empty()
        );
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void removeNodeDropsItsLinks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(HandTreeConversion.fromScratch()));
            String rootId = "celestialskilltree:new_class/hub";
            String minorId = "celestialskilltree:new_class/minor_1";
            document.apply(new EditorOperation.AddNode(node(minorId, "minor", Optional.of("celestialskilltree:new_class"), new Vec2(32.0, 0.0))));
            document.apply(new EditorOperation.AddLink(new HandTree.HandLink(rootId, minorId, "path", List.of(), false)));

            HandTree before = HandTreeOperations.tree(document).orElseThrow();
            scenario.same(2L, (long) before.nodes().size(), "two nodes before removal");
            scenario.same(1L, (long) before.links().size(), "one link before removal");

            document.apply(new EditorOperation.RemoveNode(minorId));

            HandTree after = HandTreeOperations.tree(document).orElseThrow();
            scenario.same(1L, (long) after.nodes().size(), "one node after removal");
            scenario.same(rootId, after.nodes().get(0).id(), "root remains");
            scenario.same(0L, (long) after.links().size(), "link dropped when node removed");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void batchUndoesInOneStep(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(HandTreeConversion.fromScratch()));
            Map<String, JsonObject> before = document.files();

            HandTree.HandClass warrior = new HandTree.HandClass("celestialskilltree:warrior", "Warrior", 0xFFFF6E6E, ICON);
            String hub = "celestialskilltree:new_class/hub";
            String slash = "celestialskilltree:warrior/slash";
            document.apply(new EditorOperation.Batch(List.of(
                    new EditorOperation.AddClass(warrior),
                    new EditorOperation.AddNode(node(slash, "notable", Optional.of("celestialskilltree:warrior"), new Vec2(48.0, 0.0))),
                    new EditorOperation.AddLink(new HandTree.HandLink(hub, slash, "path", List.of(), false))
            )));

            HandTree afterBatch = HandTreeOperations.tree(document).orElseThrow();
            scenario.same(2L, (long) afterBatch.classes().size(), "batch added class");
            scenario.same(2L, (long) afterBatch.nodes().size(), "batch added node");
            scenario.same(1L, (long) afterBatch.links().size(), "batch added link");
            scenario.check(document.files().containsKey("classes/warrior.json"), "warrior file created");

            scenario.check(document.undo(), "single undo succeeds");
            scenario.same(before, document.files(), "single undo reverts all three operations");

            scenario.check(document.redo(), "single redo succeeds");
            HandTree afterRedo = HandTreeOperations.tree(document).orElseThrow();
            scenario.same(2L, (long) afterRedo.classes().size(), "redo restored class");
            scenario.same(2L, (long) afterRedo.nodes().size(), "redo restored node");
            scenario.same(1L, (long) afterRedo.links().size(), "redo restored link");
        });
    }
}
