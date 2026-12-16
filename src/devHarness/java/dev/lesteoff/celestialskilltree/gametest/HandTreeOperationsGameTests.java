package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.GroupActions;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.EntryTemplates;
import dev.lesteoff.celestialskilltree.graph.ExclusiveGroup;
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
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@GameTestHolder(CelestialSkillTree.MODID)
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

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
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

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void setNodeClassMovesTheFile(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            HandTree.HandClass classB = new HandTree.HandClass("celestialskilltree:b", "B", 0xFF445566, ICON);
            String nodeA = "celestialskilltree:a/one";
            String nodeB = "celestialskilltree:b/two";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA, classB),
                    List.of(node(nodeA, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                            node(nodeB, "minor", Optional.of("celestialskilltree:b"), new Vec2(30.0, 0.0))),
                    List.of(new HandTree.HandLink(nodeA, nodeB, "path", List.of(), false)),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(initial));

            document.apply(new EditorOperation.SetNodeClass(nodeA, Optional.of("celestialskilltree:b")));
            Map<String, JsonObject> inB = document.files();
            scenario.same("classes/b.json", HandTreeOperations.locateNode(inB, nodeA).orElseThrow().path(), "moved to class B");
            scenario.same(0L, (long) inB.get("classes/a.json").getAsJsonArray("nodes").size(), "class A has no nodes");
            scenario.same(0L, (long) inB.get("classes/a.json").getAsJsonArray("links").size(), "class A has no links");
            scenario.same(2L, (long) inB.get("classes/b.json").getAsJsonArray("nodes").size(), "class B holds both nodes");
            scenario.same(1L, (long) inB.get("classes/b.json").getAsJsonArray("links").size(), "class B holds the link");

            document.apply(new EditorOperation.SetNodeClass(nodeA, Optional.empty()));
            Map<String, JsonObject> inNone = document.files();
            scenario.same(HandTreeJson.NO_CLASS_FILE, HandTreeOperations.locateNode(inNone, nodeA).orElseThrow().path(), "moved to _none");
            scenario.same(1L, (long) inNone.get(HandTreeJson.NO_CLASS_FILE).getAsJsonArray("nodes").size(), "_none holds nodeA");
            scenario.same(1L, (long) inNone.get(HandTreeJson.NO_CLASS_FILE).getAsJsonArray("links").size(), "link stays with smaller id in _none");
            scenario.same(0L, (long) inNone.get("classes/b.json").getAsJsonArray("links").size(), "class B no longer holds link");
            HandTree parsed = HandTreeOperations.tree(document).orElseThrow();
            scenario.same(2L, (long) parsed.nodes().size(), "both nodes still parse");
            scenario.same(1L, (long) parsed.links().size(), "link still parses");
            scenario.check(parsed.nodes().stream().filter(n -> n.id().equals(nodeA)).findFirst().orElseThrow().classId().isEmpty(),
                    "nodeA has no class");

            document.apply(new EditorOperation.SetNodeClass(nodeA, Optional.of("celestialskilltree:a")));
            scenario.check(!document.files().containsKey(HandTreeJson.NO_CLASS_FILE), "empty _none.json removed");
            scenario.same("classes/a.json", HandTreeOperations.locateNode(document.files(), nodeA).orElseThrow().path(), "back in class A");
            scenario.same(1L, (long) document.files().get("classes/a.json").getAsJsonArray("links").size(), "link returned to class A");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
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

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void nextIdIsUnique(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            String star = "celestialskilltree:a/star";
            HandTree first = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(node(star, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0))),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );
            scenario.same("celestialskilltree:a/fresh", HandTreeOperations.nextId(first, "celestialskilltree:a/fresh"), "unused id unchanged");
            scenario.same("celestialskilltree:a/star_2", HandTreeOperations.nextId(first, star), "first collision gets _2");

            HandTree second = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(node(star, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                            node("celestialskilltree:a/star_2", "minor", Optional.of("celestialskilltree:a"), new Vec2(20.0, 0.0))),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );
            scenario.same("celestialskilltree:a/star_3", HandTreeOperations.nextId(second, star), "second collision gets _3");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void removingAClassMovesItsNodes(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            HandTree.HandClass classB = new HandTree.HandClass("celestialskilltree:b", "B", 0xFF445566, ICON);
            String rootA = "celestialskilltree:a/root";
            String minorA = "celestialskilltree:a/minor";
            String rootB = "celestialskilltree:b/root";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA, classB),
                    List.of(
                            node(rootA, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                            node(minorA, "minor", Optional.of("celestialskilltree:a"), new Vec2(24.0, 0.0)),
                            node(rootB, "root", Optional.of("celestialskilltree:b"), new Vec2(48.0, 0.0))
                    ),
                    List.of(
                            new HandTree.HandLink(rootA, minorA, "path", List.of(), false),
                            new HandTree.HandLink(minorA, rootB, "path", List.of(), false)
                    ),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(initial));

            document.apply(new EditorOperation.RemoveClass("celestialskilltree:a", Optional.of("celestialskilltree:b")));

            scenario.check(!document.files().containsKey("classes/a.json"), "classes/a.json removed");
            HandTree afterFirst = HandTreeOperations.tree(document).orElseThrow();
            scenario.same(List.of("celestialskilltree:b"), afterFirst.classes().stream().map(HandTree.HandClass::id).toList(), "class A is gone");
            scenario.check(afterFirst.nodes().stream().noneMatch(n -> Optional.of("celestialskilltree:a").equals(n.classId())), "no node points to A");
            scenario.same("classes/b.json", HandTreeOperations.locateNode(document.files(), rootA).orElseThrow().path(), "rootA moved to classes/b.json");
            scenario.same("classes/b.json", HandTreeOperations.locateNode(document.files(), minorA).orElseThrow().path(), "minorA moved to classes/b.json");
            scenario.same(Optional.of("celestialskilltree:b"), afterFirst.nodes().stream().filter(n -> n.id().equals(rootA)).findFirst().orElseThrow().classId(), "rootA classId is B");
            scenario.same(Optional.of("celestialskilltree:b"), afterFirst.nodes().stream().filter(n -> n.id().equals(minorA)).findFirst().orElseThrow().classId(), "minorA classId is B");
            ValidationReport firstReport = new ValidationReport();
            scenario.check(HandTreeAssembler.assemble(afterFirst, KnownIds.PERMISSIVE, firstReport).isPresent(), "first assemble succeeds");
            scenario.check(!firstReport.hasErrors(), "first assemble has no errors");

            document.apply(new EditorOperation.RemoveClass("celestialskilltree:b", Optional.empty()));

            scenario.check(!document.files().containsKey("classes/b.json"), "classes/b.json removed");
            HandTree afterSecond = HandTreeOperations.tree(document).orElseThrow();
            scenario.same(0L, (long) afterSecond.classes().size(), "no classes left");
            scenario.same(HandTreeJson.NO_CLASS_FILE, HandTreeOperations.locateNode(document.files(), rootA).orElseThrow().path(), "rootA in _none.json");
            scenario.same(HandTreeJson.NO_CLASS_FILE, HandTreeOperations.locateNode(document.files(), minorA).orElseThrow().path(), "minorA in _none.json");
            scenario.same(HandTreeJson.NO_CLASS_FILE, HandTreeOperations.locateNode(document.files(), rootB).orElseThrow().path(), "rootB in _none.json");
            scenario.check(afterSecond.nodes().stream().allMatch(n -> n.classId().isEmpty()), "all nodes classless");
            ValidationReport secondReport = new ValidationReport();
            scenario.check(HandTreeAssembler.assemble(afterSecond, KnownIds.PERMISSIVE, secondReport).isPresent(), "second assemble succeeds");
            scenario.check(!secondReport.hasErrors(), "second assemble has no errors");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void movingAClassUpChangesTheOrder(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(
                            new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON),
                            new HandTree.HandClass("celestialskilltree:b", "B", 0xFF445566, ICON),
                            new HandTree.HandClass("celestialskilltree:c", "C", 0xFF778899, ICON)
                    ),
                    List.of(),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(initial));

            document.apply(new EditorOperation.ReorderClass("celestialskilltree:c", -1));
            scenario.same(
                    List.of("celestialskilltree:a", "celestialskilltree:c", "celestialskilltree:b"),
                    HandTreeOperations.tree(document).orElseThrow().classes().stream().map(HandTree.HandClass::id).toList(),
                    "c moved up once"
            );

            document.apply(new EditorOperation.ReorderClass("celestialskilltree:c", -1));
            scenario.same(
                    List.of("celestialskilltree:c", "celestialskilltree:a", "celestialskilltree:b"),
                    HandTreeOperations.tree(document).orElseThrow().classes().stream().map(HandTree.HandClass::id).toList(),
                    "c moved up twice"
            );

            document.apply(new EditorOperation.ReorderClass("celestialskilltree:c", 1));
            scenario.same(
                    List.of("celestialskilltree:a", "celestialskilltree:c", "celestialskilltree:b"),
                    HandTreeOperations.tree(document).orElseThrow().classes().stream().map(HandTree.HandClass::id).toList(),
                    "c moved down once"
            );
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void batchMoveUndoesInOneStep(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            String first = "celestialskilltree:a/first";
            String second = "celestialskilltree:a/second";
            String third = "celestialskilltree:a/third";
            Vec2 startFirst = new Vec2(0.0, 0.0);
            Vec2 startSecond = new Vec2(24.0, 12.0);
            Vec2 startThird = new Vec2(-16.0, 30.0);
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(
                            node(first, "root", Optional.of("celestialskilltree:a"), startFirst),
                            node(second, "minor", Optional.of("celestialskilltree:a"), startSecond),
                            node(third, "minor", Optional.of("celestialskilltree:a"), startThird)
                    ),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(initial));
            Vec2 endFirst = new Vec2(startFirst.x() + 10.0, startFirst.y() - 5.0);
            Vec2 endSecond = new Vec2(startSecond.x() + 10.0, startSecond.y() - 5.0);
            Vec2 endThird = new Vec2(startThird.x() + 10.0, startThird.y() - 5.0);

            doc.apply(new EditorOperation.Batch(List.of(
                    new EditorOperation.MoveNode(first, endFirst),
                    new EditorOperation.MoveNode(second, endSecond),
                    new EditorOperation.MoveNode(third, endThird)
            )));

            HandTree moved = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same(endFirst, positionOf(moved, first), "first node moved");
            scenario.same(endSecond, positionOf(moved, second), "second node moved");
            scenario.same(endThird, positionOf(moved, third), "third node moved");

            scenario.check(doc.undo(), "single undo succeeds");
            HandTree reverted = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same(startFirst, positionOf(reverted, first), "first node reverted");
            scenario.same(startSecond, positionOf(reverted, second), "second node reverted");
            scenario.same(startThird, positionOf(reverted, third), "third node reverted");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void linkAllToLinksEach(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            String a = "celestialskilltree:a/root";
            String b = "celestialskilltree:a/b";
            String c = "celestialskilltree:a/c";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(
                            node(a, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                            node(b, "minor", Optional.of("celestialskilltree:a"), new Vec2(20.0, 0.0)),
                            node(c, "minor", Optional.of("celestialskilltree:a"), new Vec2(-20.0, 0.0))
                    ),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(initial));

            doc.apply(GroupActions.linkAllTo(a, Set.of(a, b, c)));

            HandTree linked = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same(2L, (long) linked.links().size(), "two links added");
            scenario.check(hasLink(linked, b, a), "b linked to a");
            scenario.check(hasLink(linked, c, a), "c linked to a");
            scenario.check(!hasLink(linked, a, a), "no self link");

            doc.apply(GroupActions.unlinkFrom(a, Set.of(a, b, c)));
            HandTree unlinked = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same(0L, (long) unlinked.links().size(), "links removed by unlinkFrom");

            doc.apply(GroupActions.linkToAll(a, Set.of(a, b, c)));
            HandTree relinked = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same(2L, (long) relinked.links().size(), "two links added by linkToAll");
            scenario.check(hasLink(relinked, a, b), "a linked to b");
            scenario.check(hasLink(relinked, a, c), "a linked to c");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void setClassOfAllMovesFiles(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            HandTree.HandClass classB = new HandTree.HandClass("celestialskilltree:b", "B", 0xFF445566, ICON);
            String n1 = "celestialskilltree:a/n1";
            String n2 = "celestialskilltree:a/n2";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA, classB),
                    List.of(
                            node(n1, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                            node(n2, "minor", Optional.of("celestialskilltree:a"), new Vec2(24.0, 0.0))
                    ),
                    List.of(new HandTree.HandLink(n1, n2, "path", List.of(), false)),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(initial));

            doc.apply(GroupActions.setClassOfAll(Optional.of("celestialskilltree:b"), Set.of(n1, n2)));

            Map<String, JsonObject> files = doc.files();
            scenario.same(0L, (long) files.get("classes/a.json").getAsJsonArray("nodes").size(), "class A has 0 nodes");
            scenario.same(2L, (long) files.get("classes/b.json").getAsJsonArray("nodes").size(), "class B has 2 nodes");
            HandTree moved = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same(Optional.of("celestialskilltree:b"), nodeOf(moved, n1).classId(), "n1 classId is B");
            scenario.same(Optional.of("celestialskilltree:b"), nodeOf(moved, n2).classId(), "n2 classId is B");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void makeExclusiveSharesOneGroup(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            String root = "celestialskilltree:a/root";
            String n1 = "celestialskilltree:a/n1";
            String n2 = "celestialskilltree:a/n2";
            String n3 = "celestialskilltree:a/n3";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(
                            node(root, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                            node(n1, "minor", Optional.of("celestialskilltree:a"), new Vec2(20.0, 0.0)),
                            node(n2, "minor", Optional.of("celestialskilltree:a"), new Vec2(0.0, 20.0)),
                            node(n3, "minor", Optional.of("celestialskilltree:a"), new Vec2(-20.0, 0.0))
                    ),
                    List.of(
                            new HandTree.HandLink(root, n1, "path", List.of(), false),
                            new HandTree.HandLink(root, n2, "path", List.of(), false),
                            new HandTree.HandLink(root, n3, "path", List.of(), false)
                    ),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(initial));

            doc.apply(GroupActions.makeExclusive(Set.of(n1, n2, n3)));

            HandTree parsed = HandTreeOperations.tree(doc).orElseThrow();
            Optional<String> group1 = nodeOf(parsed, n1).exclusiveWith();
            Optional<String> group2 = nodeOf(parsed, n2).exclusiveWith();
            Optional<String> group3 = nodeOf(parsed, n3).exclusiveWith();
            scenario.check(group1.isPresent() && !group1.get().isEmpty(), "n1 has exclusive_with");
            scenario.same(group1, group2, "n2 shares exclusive_with");
            scenario.same(group1, group3, "n3 shares exclusive_with");

            ValidationReport report = new ValidationReport();
            SkillGraphSnapshot graph = HandTreeAssembler.assemble(parsed, KnownIds.PERMISSIVE, report).orElseThrow();
            scenario.check(!report.hasErrors(), "assembled without errors");
            scenario.same(1L, (long) graph.exclusiveGroups().size(), "one exclusive group assembled");
            ExclusiveGroup group = graph.exclusiveGroups().get(group1.get());
            scenario.check(group != null, "exclusive group keyed by id");
            scenario.same(Set.of(n1, n2, n3), Set.copyOf(group.members()), "group contains all 3 nodes");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void deleteAllRemovesLinks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            String root = "celestialskilltree:a/root";
            String n1 = "celestialskilltree:a/n1";
            String n2 = "celestialskilltree:a/n2";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(
                            node(root, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                            node(n1, "minor", Optional.of("celestialskilltree:a"), new Vec2(20.0, 0.0)),
                            node(n2, "minor", Optional.of("celestialskilltree:a"), new Vec2(40.0, 0.0))
                    ),
                    List.of(
                            new HandTree.HandLink(root, n1, "path", List.of(), false),
                            new HandTree.HandLink(root, n2, "path", List.of(), false),
                            new HandTree.HandLink(n1, n2, "path", List.of(), false)
                    ),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(initial));

            doc.apply(GroupActions.deleteAll(Set.of(n1, n2)));

            HandTree afterDelete = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same(1L, (long) afterDelete.nodes().size(), "only root remains");
            scenario.same(root, afterDelete.nodes().get(0).id(), "root kept");
            scenario.same(0L, (long) afterDelete.links().size(), "all touching links removed");

            scenario.check(doc.undo(), "single undo succeeds");
            HandTree restored = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same(3L, (long) restored.nodes().size(), "all 3 nodes restored");
            scenario.same(3L, (long) restored.links().size(), "all 3 links restored");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void addEffectAndAppearanceToAll(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            String n1 = "celestialskilltree:a/n1";
            String n2 = "celestialskilltree:a/n2";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(
                            node(n1, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0)),
                            node(n2, "minor", Optional.of("celestialskilltree:a"), new Vec2(20.0, 0.0))
                    ),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(initial));
            Set<String> targets = Set.of(n1, n2);

            scenario.same(EffectSchema.EFFECTS.keySet(),
                    EffectSchema.types().stream().map(EffectSchema.Type::id).collect(Collectors.toSet()),
                    "EffectSchema.types matches EFFECTS keys");

            JsonObject effect = EffectSchema.defaultEffect("damage_modifier");
            doc.apply(GroupActions.addEffectToAll(effect, targets));
            doc.apply(GroupActions.setSizeOfAll(1.5, targets));
            doc.apply(GroupActions.setShapeOfAll("keystone", targets));

            HandTree updated = HandTreeOperations.tree(doc).orElseThrow();
            for (String id : targets) {
                HandTree.HandNode updatedNode = nodeOf(updated, id);
                scenario.same(1L, (long) updatedNode.effects().size(), id + " has 1 effect");
                scenario.same("damage_modifier", updatedNode.effects().get(0).getAsJsonObject().get("type").getAsString(),
                        id + " has damage_modifier effect");
                scenario.same(1.5, updatedNode.size(), id + " has size 1.5");
                scenario.same(Optional.of("keystone"), updatedNode.shape(), id + " has the keystone frame");
            }

            doc.apply(GroupActions.setSizeOfAll(1.0, targets));
            doc.apply(GroupActions.setShapeOfAll("", targets));
            HandTree resetAppearance = HandTreeOperations.tree(doc).orElseThrow();
            for (String id : targets) {
                HandTree.HandNode resetNode = nodeOf(resetAppearance, id);
                scenario.same(1.0, resetNode.size(), id + " reset to size 1.0");
                scenario.same(Optional.empty(), resetNode.shape(), id + " reset to default shape");
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void nodeCreatedWithEffectHasIt(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(HandTreeConversion.fromScratch()));
            HandTree tree = HandTreeOperations.tree(doc).orElseThrow();
            String classId = "celestialskilltree:new_class";
            String hubId = "celestialskilltree:new_class/hub";
            HandTree.HandNode created = EntryTemplates.nodeWithEffect(tree, Optional.of(classId), new Vec2(30.0, 0.0),
                    EffectSchema.defaultEffect("trigger"));

            doc.apply(new EditorOperation.Batch(List.of(
                    new EditorOperation.AddNode(created),
                    new EditorOperation.AddLink(new HandTree.HandLink(hubId, created.id(), "path", List.of(), false))
            )));

            HandTree parsed = HandTreeOperations.tree(doc).orElseThrow();
            HandTree.HandNode found = nodeOf(parsed, created.id());
            scenario.same("minor", found.kind(), "created node has kind minor");
            scenario.same(1L, (long) found.effects().size(), "created node has 1 effect");
            scenario.same("trigger", found.effects().get(0).getAsJsonObject().get("type").getAsString(), "effect is trigger");
            ValidationReport report = new ValidationReport();
            scenario.check(HandTreeAssembler.assemble(parsed, KnownIds.PERMISSIVE, report).isPresent(), "assembles cleanly");
            scenario.check(!report.hasErrors(), "assemble has no errors");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void movingAnEffectSwapsOrder(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            String nodeId = "celestialskilltree:a/n1";
            JsonArray effects = new JsonArray();
            effects.add(EffectSchema.defaultEffect("attribute"));
            effects.add(EffectSchema.defaultEffect("damage_modifier"));
            HandTree.HandNode withEffects = new HandTree.HandNode(
                    nodeId,
                    "minor",
                    Optional.of("celestialskilltree:a"),
                    new Vec2(0.0, 0.0),
                    nodeId,
                    "",
                    ICON,
                    1,
                    SkillNodeDefinition.SINGLE_RANK,
                    effects,
                    1.0,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    false,
                    NodeTraits.NO_MULTIPLIER,
                    new JsonObject(),
                    Optional.empty()
            );
            HandTree initial = new HandTree(HandTree.VERSION, List.of(classA), List.of(withEffects), List.of(), List.of(), Optional.empty());
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(initial));

            doc.apply(new EditorOperation.MoveNodeEffect(nodeId, 0, 1));
            HandTree moved = HandTreeOperations.tree(doc).orElseThrow();
            JsonArray movedEffects = nodeOf(moved, nodeId).effects();
            scenario.same("damage_modifier", movedEffects.get(0).getAsJsonObject().get("type").getAsString(), "index 0 is damage_modifier");
            scenario.same("attribute", movedEffects.get(1).getAsJsonObject().get("type").getAsString(), "index 1 is attribute");

            scenario.check(doc.undo(), "undo succeeds");
            HandTree reverted = HandTreeOperations.tree(doc).orElseThrow();
            JsonArray revertedEffects = nodeOf(reverted, nodeId).effects();
            scenario.same("attribute", revertedEffects.get(0).getAsJsonObject().get("type").getAsString(), "undo restores attribute at 0");
            scenario.same("damage_modifier", revertedEffects.get(1).getAsJsonObject().get("type").getAsString(), "undo restores damage_modifier at 1");
        });
    }

    @GameTest(template = Scenario.EMPTY, batch = BATCH)
    public static void useEffectIconSetsTheNodeIcon(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass("celestialskilltree:a", "A", 0xFF112233, ICON);
            String nodeId = "celestialskilltree:a/root";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(node(nodeId, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0))),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );
            EditorDocument doc = EditorDocument.unsaved(HandTreeJson.files(initial));

            JsonObject seasoning = EffectSchema.defaultEffect("seasoning");
            doc.apply(new EditorOperation.SetNodeField(nodeId, "icon", new JsonPrimitive(EffectSchema.iconOf(seasoning))));
            HandTree afterSeasoning = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same("minecraft:textures/mob_effect/regeneration.png", nodeOf(afterSeasoning, nodeId).icon(),
                    "seasoning icon uses mob effect texture");
            ValidationReport firstReport = new ValidationReport();
            scenario.check(HandTreeAssembler.assemble(afterSeasoning, KnownIds.PERMISSIVE, firstReport).isPresent(), "seasoning icon assembles");
            scenario.check(!firstReport.hasErrors(), "seasoning icon has no errors");

            JsonObject trigger = EffectSchema.defaultEffect("trigger");
            doc.apply(new EditorOperation.SetNodeField(nodeId, "icon", new JsonPrimitive(EffectSchema.iconOf(trigger))));
            HandTree afterTrigger = HandTreeOperations.tree(doc).orElseThrow();
            scenario.same("celestialskilltree:textures/gui/sprites/hud/icon/editor/value_heal.png", nodeOf(afterTrigger, nodeId).icon(),
                    "trigger heal icon uses value_heal texture");
            ValidationReport secondReport = new ValidationReport();
            scenario.check(HandTreeAssembler.assemble(afterTrigger, KnownIds.PERMISSIVE, secondReport).isPresent(), "trigger icon assembles");
            scenario.check(!secondReport.hasErrors(), "trigger icon has no errors");
        });
    }

    private static boolean hasLink(HandTree tree, String a, String b) {
        return tree.links().stream().anyMatch(link -> (link.a().equals(a) && link.b().equals(b)));
    }

    private static HandTree.HandNode nodeOf(HandTree tree, String id) {
        return tree.nodes().stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow();
    }

    private static Vec2 positionOf(HandTree tree, String id) {
        return tree.nodes().stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow().position();
    }
}
