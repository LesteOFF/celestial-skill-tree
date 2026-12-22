package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.NodeClipboard;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@PrefixGameTestTemplate(false)
public final class ClipboardGameTests {
    private static final String BATCH = "clipboard";
    private static final String CLASS_ID = "celestialskilltree:a";
    private static final String ICON = "celestialskilltree:textures/skill_icons/hub_arcanist.png";

    private ClipboardGameTests() {
    }

    private static HandTree.HandNode node(String id, String kind, Vec2 position) {
        return new HandTree.HandNode(
                id,
                kind,
                Optional.of(CLASS_ID),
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

    private static HandTree sampleTree() {
        HandTree.HandClass classA = new HandTree.HandClass(CLASS_ID, "A", 0xFF112233, ICON);
        String root = "celestialskilltree:a/root";
        String n1 = "celestialskilltree:a/one";
        String n2 = "celestialskilltree:a/two";
        return new HandTree(
                HandTree.VERSION,
                List.of(classA),
                List.of(
                        node(root, "root", new Vec2(0.0, 0.0)),
                        node(n1, "minor", new Vec2(20.0, -10.0)),
                        node(n2, "minor", new Vec2(20.0, 10.0))
                ),
                List.of(
                        new HandTree.HandLink(root, n1, "path", List.of(), false),
                        new HandTree.HandLink(root, n2, "path", List.of(), false),
                        new HandTree.HandLink(n1, n2, "path", List.of(new Vec2(25.0, 0.0)), false)
                ),
                List.of(),
                Optional.empty()
        );
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void pastingTwiceMakesUniqueIds(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree initial = sampleTree();
            String root = "celestialskilltree:a/root";
            String n1 = "celestialskilltree:a/one";
            String n2 = "celestialskilltree:a/two";
            Set<String> originals = Set.of(root, n1, n2);
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(initial));

            NodeClipboard clipboard = new NodeClipboard();
            clipboard.copy(initial, Set.of(n1, n2));
            scenario.same(2L, (long) clipboard.size(), "copied two nodes");

            EditorOperation.Batch paste1 = clipboard.paste(initial, new Vec2(100.0, 0.0), true);
            document.apply(paste1);
            HandTree tree1 = HandTreeOperations.tree(document).orElseThrow();
            Set<String> paste1Ids = tree1.nodes().stream()
                    .map(HandTree.HandNode::id)
                    .filter(id -> !originals.contains(id))
                    .collect(Collectors.toSet());
            scenario.same(2L, (long) paste1Ids.size(), "first paste added 2 nodes");

            EditorOperation.Batch paste2 = clipboard.paste(tree1, new Vec2(200.0, 0.0), true);
            document.apply(paste2);
            HandTree tree2 = HandTreeOperations.tree(document).orElseThrow();

            scenario.same(7L, (long) tree2.nodes().size(), "7 nodes total after two pastes");
            Set<String> allIds = tree2.nodes().stream().map(HandTree.HandNode::id).collect(Collectors.toSet());
            scenario.same(7L, (long) allIds.size(), "all 7 node IDs are unique");

            Set<String> paste2Ids = new HashSet<>(allIds);
            paste2Ids.removeAll(originals);
            paste2Ids.removeAll(paste1Ids);
            scenario.same(2L, (long) paste2Ids.size(), "second paste added 2 unique nodes");

            scenario.same(5L, (long) tree2.links().size(), "3 original + 2 pasted internal links");
            List<HandTree.HandLink> newLinks = tree2.links().stream()
                    .filter(link -> !originals.contains(link.a()) && !originals.contains(link.b()))
                    .toList();
            scenario.same(2L, (long) newLinks.size(), "both new links avoid original nodes");
            long inPaste1 = newLinks.stream()
                    .filter(link -> paste1Ids.contains(link.a()) && paste1Ids.contains(link.b()))
                    .count();
            long inPaste2 = newLinks.stream()
                    .filter(link -> paste2Ids.contains(link.a()) && paste2Ids.contains(link.b()))
                    .count();
            scenario.same(1L, inPaste1, "one link inside paste 1");
            scenario.same(1L, inPaste2, "one link inside paste 2");

            String serialized = clipboard.toClipboardString();
            scenario.check(serialized.startsWith(NodeClipboard.CLIPBOARD_PREFIX), "clipboard string has prefix");
            NodeClipboard reloaded = new NodeClipboard();
            scenario.check(reloaded.loadFromClipboardString(serialized), "reloaded clipboard string");
            scenario.same(2L, (long) reloaded.size(), "reloaded clipboard size");
            scenario.check(!reloaded.loadFromClipboardString("not-valid"), "invalid clipboard string rejected");
            EditorOperation.Batch paste3 = reloaded.paste(tree2, new Vec2(300.0, 0.0), true);
            document.apply(paste3);
            HandTree tree3 = HandTreeOperations.tree(document).orElseThrow();
            scenario.same(9L, (long) tree3.nodes().size(), "reloaded clipboard pastes 2 more nodes");
            scenario.same(6L, (long) tree3.links().size(), "reloaded clipboard pastes 1 more link");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void pastedSkillsOnlyReferToEachOther(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String root = "celestialskilltree:a/root";
            String one = "celestialskilltree:a/one";
            String two = "celestialskilltree:a/two";
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(sampleTree()));
            document.apply(new EditorOperation.SetNodeField(two, "requires",
                    JsonParser.parseString("{'all_of':['" + one + "','" + root + "']}")));
            for (String id : List.of(one, two)) {
                document.apply(new EditorOperation.SetNodeField(id, "exclusive_with", new JsonPrimitive("pair")));
            }
            HandTree tree = HandTreeOperations.tree(document).orElseThrow();
            NodeClipboard clipboard = new NodeClipboard();
            clipboard.copy(tree, Set.of(one, two));
            document.apply(clipboard.paste(tree, new Vec2(100.0, 0.0), true));

            Map<String, HandTree.HandNode> nodes = HandTreeOperations.tree(document).orElseThrow().nodes().stream()
                    .collect(Collectors.toMap(HandTree.HandNode::id, node -> node));
            HandTree.HandNode pasted = nodes.get(two + "_2");
            scenario.same("{\"all_of\":[\"" + one + "_2\",\"" + root + "\"]}", pasted.requires().toString(), "what the pasted skill needs");
            scenario.same(Optional.of("pair_2"), pasted.exclusiveWith(), "group of the pasted skill");
            scenario.same(Optional.of("pair_2"), nodes.get(one + "_2").exclusiveWith(), "group of the other pasted skill");
            scenario.same(Optional.of("pair"), nodes.get(two).exclusiveWith(), "group of the original");
        });
    }
}
