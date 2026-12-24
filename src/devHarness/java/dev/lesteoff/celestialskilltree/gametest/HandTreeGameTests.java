package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.editor.GroupActions;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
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
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@PrefixGameTestTemplate(false)
public final class HandTreeGameTests {
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String BATCH = "handtree_ops";
    private static final String ICON = "celestialskilltree:textures/skill_icons/hub_arcanist.png";

    private HandTreeGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void handTreeRoundTrips(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            HandTree.HandClass classB = new HandTree.HandClass(
                    "celestialskilltree:b", "Class B", 0xFF996633, "celestialskilltree:textures/skill_icons/b.png");

            JsonArray effectsA = new JsonArray();
            JsonObject effect = new JsonObject();
            effect.addProperty("type", "attribute");
            effect.addProperty("attribute", "minecraft:generic.max_health");
            effect.addProperty("operation", "add_value");
            effect.addProperty("value", 2.0);
            effectsA.add(effect);

            JsonObject requiresB = new JsonObject();
            requiresB.addProperty("min_level", 5);

            HandTree.HandNode nodeA = new HandTree.HandNode(
                    "celestialskilltree:z_in_a",
                    "root",
                    Optional.of("celestialskilltree:a"),
                    new Vec2(10.0, -20.5),
                    "Node A",
                    "Starts A",
                    "celestialskilltree:textures/skill_icons/node_a.png",
                    1,
                    1,
                    effectsA,
                    1.25,
                    Optional.of("keystone"),
                    Optional.of(0xAA3355),
                    Optional.empty(),
                    Optional.empty(),
                    false,
                    1.0,
                    new JsonObject(),
                    Optional.empty()
            );

            HandTree.HandNode nodeB = new HandTree.HandNode(
                    "celestialskilltree:a_in_b",
                    "notable",
                    Optional.of("celestialskilltree:b"),
                    new Vec2(-40.0, 15.0),
                    "Node B",
                    "",
                    "celestialskilltree:textures/skill_icons/node_b.png",
                    2,
                    3,
                    new JsonArray(),
                    1.0,
                    Optional.empty(),
                    Optional.of("group_alpha"),
                    Optional.of("celestialskilltree:z_in_a"),
                    true,
                    1.5,
                    requiresB,
                    Optional.of("celestialskilltree:z_in_a")
            );

            HandTree.HandNode nodeNone = new HandTree.HandNode(
                    "celestialskilltree:free_node",
                    "minor",
                    Optional.empty(),
                    new Vec2(0.0, 0.0),
                    "Free Node",
                    "No class",
                    "celestialskilltree:textures/skill_icons/free.png",
                    1,
                    1,
                    new JsonArray(),
                    1.0,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    false,
                    1.0,
                    new JsonObject(),
                    Optional.empty()
            );

            HandTree.HandLink crossLink = new HandTree.HandLink(
                    "celestialskilltree:z_in_a",
                    "celestialskilltree:a_in_b",
                    SkillConnection.RING_STYLE,
                    List.of(new Vec2(-15.0, -2.5)),
                    true
            );

            HandTree.HandImage image = new HandTree.HandImage(
                    "celestialskilltree:banner",
                    "celestialskilltree:textures/gui/banner.png",
                    "Banner",
                    new Vec2(100.0, -50.0),
                    64.0,
                    32.0,
                    15.0,
                    "center",
                    true
            );

            HandTree tree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA, classB),
                    List.of(nodeA, nodeB, nodeNone),
                    List.of(crossLink),
                    List.of(image),
                    Optional.of("celestialskilltree:a")
            );

            Map<String, JsonObject> files = HandTreeJson.files(tree);
            scenario.same(
                    Set.of("tree.json", "classes/a.json", "classes/b.json", "classes/_none.json"),
                    files.keySet(),
                    "generated hand-tree files"
            );

            scenario.same(0, files.get("classes/a.json").getAsJsonArray("links").size(), "larger-id file has no link");
            scenario.same(1, files.get("classes/b.json").getAsJsonArray("links").size(), "smaller-id file owns cross-class link");

            ValidationReport report = new ValidationReport();
            Optional<HandTree> parsed = HandTreeJson.parse(files, report);
            scenario.check(!report.hasErrors(), "no parse errors: " + report.errors());
            scenario.check(parsed.isPresent(), "parsed hand tree present");
            scenario.same(tree, parsed.get(), "round-tripped hand tree");

            Path tempFolder = createTempFolder("handtree_read");
            try {
                writeFiles(tempFolder, files);
                ValidationReport diskReport = new ValidationReport();
                Optional<HandTree> fromDisk = HandTreeJson.read(tempFolder, diskReport);
                scenario.check(!diskReport.hasErrors(), "no disk read errors: " + diskReport.errors());
                scenario.check(fromDisk.isPresent(), "disk hand tree present");
                scenario.same(tree, fromDisk.get(), "disk round-tripped hand tree");
            } finally {
                TreeFolderGameTests.deleteRecursively(tempFolder);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void brokenFilesAreReportedNotThrown(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject treeJson = new JsonObject();
            treeJson.addProperty("version", HandTree.VERSION);
            JsonArray classes = new JsonArray();
            JsonObject classA = new JsonObject();
            classA.addProperty("id", "celestialskilltree:a");
            classA.addProperty("name", "Class A");
            classA.addProperty("color", 0xFFFFFF);
            classA.addProperty("icon", "celestialskilltree:textures/skill_icons/a.png");
            classes.add(classA);
            treeJson.add("classes", classes);

            JsonObject missingPosition = new JsonObject();
            missingPosition.addProperty("id", "celestialskilltree:missing_pos");
            missingPosition.addProperty("kind", "minor");
            missingPosition.addProperty("class", "celestialskilltree:a");
            missingPosition.addProperty("name", "Missing Pos");
            missingPosition.addProperty("icon", "celestialskilltree:textures/skill_icons/a.png");

            JsonObject unknownKind = new JsonObject();
            unknownKind.addProperty("id", "celestialskilltree:bad_kind");
            unknownKind.addProperty("kind", "mythic");
            unknownKind.addProperty("class", "celestialskilltree:a");
            unknownKind.add("position", pair(10.0, 20.0));
            unknownKind.addProperty("name", "Bad Kind");
            unknownKind.addProperty("icon", "celestialskilltree:textures/skill_icons/a.png");

            JsonObject unknownClass = new JsonObject();
            unknownClass.addProperty("id", "celestialskilltree:bad_class");
            unknownClass.addProperty("kind", "notable");
            unknownClass.addProperty("class", "celestialskilltree:unknown_class");
            unknownClass.add("position", pair(30.0, 40.0));
            unknownClass.addProperty("name", "Bad Class");
            unknownClass.addProperty("icon", "celestialskilltree:textures/skill_icons/a.png");

            JsonArray nodes = new JsonArray();
            nodes.add(missingPosition);
            nodes.add(unknownKind);
            nodes.add(unknownClass);

            JsonObject classFile = new JsonObject();
            classFile.add("nodes", nodes);
            classFile.add("links", new JsonArray());

            Map<String, JsonObject> files = Map.of(
                    "tree.json", treeJson,
                    "classes/a.json", classFile
            );

            ValidationReport report = new ValidationReport();
            Optional<HandTree> parsed = HandTreeJson.parse(files, report);
            scenario.check(report.hasErrors(), "report has errors");
            scenario.check(parsed.isEmpty(), "parse returns empty on errors");
            scenario.check(hasError(report, "classes/a.json", "position"), "reports missing position");
            scenario.check(hasError(report, "classes/a.json", "kind"), "reports unknown kind");
            scenario.check(hasError(report, "classes/a.json", "class"), "reports undeclared class");

            Path tempFolder = createTempFolder("handtree_broken");
            try {
                writeFiles(tempFolder, Map.of("tree.json", treeJson));
                Path brokenClass = tempFolder.resolve("classes/broken.json");
                Files.createDirectories(brokenClass.getParent());
                Files.writeString(brokenClass, "{ not valid json", StandardCharsets.UTF_8);
                ValidationReport diskReport = new ValidationReport();
                Optional<HandTree> diskParsed = HandTreeJson.read(tempFolder, diskReport);
                scenario.check(diskReport.hasErrors(), "disk report has errors");
                scenario.check(diskParsed.isEmpty(), "read returns empty on unreadable file");
                scenario.check(hasError(diskReport, "classes/broken.json", ""), "reports unreadable json file");
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            } finally {
                TreeFolderGameTests.deleteRecursively(tempFolder);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void conversionKeepsWhatPlayersSee(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot current = scenario.graph();
            HandTree converted = HandTreeConversion.fromGraph(current, TreeFolder.catalogFiles(scenario.server().getResourceManager()));
            ValidationReport report = new ValidationReport();
            Optional<SkillGraphSnapshot> assembledOpt = HandTreeAssembler.assemble(converted, McKnownIds.INSTANCE, report);
            scenario.check(!report.hasErrors(), "converted tree has no errors: " + report.errors());
            scenario.check(assembledOpt.isPresent(), "converted tree assembles");
            SkillGraphSnapshot assembled = assembledOpt.orElseThrow();
            scenario.same(current.nodes().keySet(), assembled.nodes().keySet(), "node ids match");
            for (SkillNodeDefinition expected : current.nodes().values()) {
                SkillNodeDefinition actual = assembled.nodes().get(expected.id());
                scenario.check(actual != null, "missing node " + expected.id());
                scenario.same(expected.position(), actual.position(), "position for " + expected.id());
                scenario.same((long) expected.cost(), (long) actual.cost(), "cost for " + expected.id());
                scenario.same((long) expected.effects().size(), (long) actual.effects().size(), "effects count for " + expected.id());
            }
            Map<String, String> expectedLinks = connectionPairs(current.connections());
            Map<String, String> actualLinks = connectionPairs(assembled.connections());
            scenario.same(expectedLinks, actualLinks, "connection pairs and styles match");
        });
    }

    private static Map<String, String> connectionPairs(List<SkillConnection> connections) {
        Map<String, String> pairs = new HashMap<>();
        for (SkillConnection connection : connections) {
            String key = connection.a().compareTo(connection.b()) <= 0
                    ? connection.a() + "|" + connection.b()
                    : connection.b() + "|" + connection.a();
            pairs.put(key, connection.style());
        }
        return pairs;
    }

    private static HandTree.HandNode testNode(String id, String kind, Optional<String> classId, Vec2 position,
                                              Optional<String> hiddenUntil, JsonObject requires) {
        return testNode(id, kind, classId, position, 1, hiddenUntil, requires);
    }

    private static HandTree.HandNode testNode(String id, String kind, Optional<String> classId, Vec2 position, int cost,
                                              Optional<String> hiddenUntil, JsonObject requires) {
        return new HandTree.HandNode(
                id,
                kind,
                classId,
                position,
                id,
                "",
                "celestialskilltree:textures/skill_icons/a.png",
                cost,
                1,
                new JsonArray(),
                1.0,
                Optional.empty(),
                Optional.empty(),
                hiddenUntil,
                false,
                1.0,
                requires,
                Optional.empty()
        );
    }

    private static Path createTempFolder(String prefix) {
        try {
            return Files.createTempDirectory(prefix);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void writeFiles(Path folder, Map<String, JsonObject> files) {
        try {
            for (Map.Entry<String, JsonObject> entry : files.entrySet()) {
                Path target = folder.resolve(entry.getKey());
                Files.createDirectories(target.getParent());
                Files.writeString(target, PRETTY.toJson(entry.getValue()), StandardCharsets.UTF_8);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static JsonArray pair(double x, double y) {
        JsonArray array = new JsonArray();
        array.add(x);
        array.add(y);
        return array;
    }

    private static boolean hasError(ValidationReport report, String source, String fieldPart) {
        return report.errors().stream().anyMatch(issue ->
                issue.source().equals(source) && issue.field().contains(fieldPart));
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
    public static void pickedSkillsBlockEachOther(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(HandTreeConversion.fromScratch()));
            String rootId = "celestialskilltree:new_class/hub";
            List<String> skills = List.of("t:one", "t:two", "t:three");
            for (String id : skills) {
                document.apply(new EditorOperation.AddNode(node(id, "minor", Optional.of("celestialskilltree:new_class"),
                        new Vec2(40.0 * (skills.indexOf(id) + 1), 40.0))));
                document.apply(new EditorOperation.AddLink(new HandTree.HandLink(rootId, id, "path", List.of(), false)));
            }
            document.apply(GroupActions.joinExclusive(document.tree().orElseThrow(), "t:one", "t:two"));
            document.apply(GroupActions.joinExclusive(document.tree().orElseThrow(), "t:one", "t:three"));

            ValidationReport report = new ValidationReport();
            SkillGraphSnapshot graph = HandTreeAssembler.assemble(document.tree().orElseThrow(), KnownIds.PERMISSIVE, report).orElseThrow();
            scenario.check(!report.hasErrors(), "the tree is valid: " + report.errors());
            scenario.same(1L, (long) graph.exclusiveGroups().size(), "one group");
            scenario.same(Set.copyOf(skills), Set.copyOf(graph.exclusiveGroups().values().iterator().next().members()), "its skills");

            document.apply(GroupActions.leaveExclusive(document.tree().orElseThrow(), "t:three"));
            scenario.same(List.of("t:two"), GroupActions.partnersOf(document.tree().orElseThrow(), "t:one"), "the others stay");
            document.apply(GroupActions.leaveExclusive(document.tree().orElseThrow(), "t:one"));
            scenario.check(document.tree().orElseThrow().nodes().stream().allMatch(found -> found.exclusiveWith().isEmpty()),
                    "no skill is left alone in a group");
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

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void removingASkillRemovesItsMirrorsAndRequirements(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            EditorDocument document = EditorDocument.unsaved(HandTreeJson.files(HandTreeConversion.fromScratch()));
            Map<String, JsonObject> before = document.files();
            Optional<String> newClass = Optional.of("celestialskilltree:new_class");
            for (String id : List.of("gone", "kept", "mirror", "needs_both", "needs_one")) {
                document.apply(new EditorOperation.AddNode(node("t:" + id, "minor", newClass, new Vec2(32.0, 0.0))));
            }
            document.apply(new EditorOperation.SetNodeField("t:mirror", "mirror_of", new JsonPrimitive("t:gone")));
            document.apply(new EditorOperation.SetNodeField("t:needs_both", "requires", JsonParser.parseString("{'all_of':['t:gone','t:kept']}")));
            document.apply(new EditorOperation.SetNodeField("t:needs_one", "requires", JsonParser.parseString("{'any_of':['t:gone']}")));
            Map<String, JsonObject> full = document.files();

            document.apply(new EditorOperation.RemoveNode("t:gone"));

            Map<String, HandTree.HandNode> left = HandTreeOperations.tree(document).orElseThrow().nodes().stream()
                    .collect(Collectors.toMap(HandTree.HandNode::id, node -> node));
            scenario.check(!left.containsKey("t:gone") && !left.containsKey("t:mirror"), "the skill and its mirror are gone: " + left.keySet());
            scenario.same("{\"all_of\":[\"t:kept\"]}", left.get("t:needs_both").requires().toString(), "the other requirement stays");
            scenario.check(left.get("t:needs_one").requires().isEmpty(), "an empty requirement is dropped");
            document.undo();
            scenario.same(full, document.files(), "one undo brings everything back");
            scenario.check(!full.equals(before), "the setup changed the tree");
        });
    }
}
