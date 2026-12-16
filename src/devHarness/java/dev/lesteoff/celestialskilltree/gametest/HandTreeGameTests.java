package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.GraphCodec;
import dev.lesteoff.celestialskilltree.graph.GraphValidator;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.TreeImage;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.Holdings;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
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

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class HandTreeGameTests {
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private HandTreeGameTests() {
    }

    @GameTest(template = Scenario.EMPTY)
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
                    "center"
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

    @GameTest(template = Scenario.EMPTY)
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

    @GameTest(template = Scenario.EMPTY)
    public static void assemblesClassesNodesAndLinks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            String rootId = "celestialskilltree:a_root";
            String minorId = "celestialskilltree:a_minor";
            String freeId = "celestialskilltree:free_node";

            HandTree.HandNode rootNode = testNode(rootId, "root", Optional.of("celestialskilltree:a"),
                    new Vec2(0.0, 0.0), Optional.empty(), new JsonObject());
            HandTree.HandNode minorNode = testNode(minorId, "minor", Optional.of("celestialskilltree:a"),
                    new Vec2(40.0, 0.0), Optional.empty(), new JsonObject());
            HandTree.HandNode freeNode = testNode(freeId, "notable", Optional.empty(),
                    new Vec2(80.0, 0.0), Optional.empty(), new JsonObject());

            HandTree tree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(rootNode, minorNode, freeNode),
                    List.of(
                            new HandTree.HandLink(rootId, minorId, "path", List.of(), false),
                            new HandTree.HandLink(minorId, freeId, "path", List.of(), false)
                    ),
                    List.of(),
                    Optional.empty()
            );

            ValidationReport report = new ValidationReport();
            Optional<SkillGraphSnapshot> assembled = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report);
            scenario.check(!report.hasErrors(), "no assembly errors: " + report.errors());
            scenario.check(assembled.isPresent(), "assembled graph present");

            SkillGraphSnapshot graph = assembled.get();
            scenario.same(3, graph.nodes().size(), "assembled node count");
            scenario.same(2, graph.connections().size(), "assembled connection count");
            scenario.same(HandTreeAssembler.NO_CLASS, graph.nodes().get(freeId).sector(), "classless node sector");
            Sector classSector = graph.sectors().stream()
                    .filter(sector -> sector.id().equals("celestialskilltree:a"))
                    .findFirst()
                    .orElseThrow();
            scenario.same(rootId, classSector.root(), "class sector root");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aTreeWithoutRootIsRefused(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            HandTree.HandNode minorNode = testNode("celestialskilltree:a_minor", "minor",
                    Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0), Optional.empty(), new JsonObject());
            HandTree tree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(minorNode),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );

            ValidationReport report = new ValidationReport();
            Optional<SkillGraphSnapshot> assembled = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report);
            scenario.check(report.hasErrors(), "missing root produces errors");
            scenario.check(assembled.isEmpty(), "tree without root returns empty");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void anUnreachableNodeIsRefusedButHiddenOnesWarn(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            HandTree.HandNode rootNode = testNode("celestialskilltree:a_root", "root",
                    Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0), Optional.empty(), new JsonObject());
            String disconnectedId = "celestialskilltree:island";

            HandTree.HandNode normalDisconnected = testNode(disconnectedId, "minor",
                    Optional.of("celestialskilltree:a"), new Vec2(100.0, 0.0), Optional.empty(), new JsonObject());
            HandTree refusedTree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(rootNode, normalDisconnected),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );

            ValidationReport refusedReport = new ValidationReport();
            Optional<SkillGraphSnapshot> refused = HandTreeAssembler.assemble(refusedTree, KnownIds.PERMISSIVE, refusedReport);
            scenario.check(refusedReport.hasErrors(), "disconnected normal node produces error");
            scenario.check(refused.isEmpty(), "tree with disconnected normal node returns empty");

            HandTree.HandNode hiddenDisconnected = testNode(disconnectedId, "minor",
                    Optional.of("celestialskilltree:a"), new Vec2(100.0, 0.0),
                    Optional.of("celestialskilltree:some_discovery"), new JsonObject());
            HandTree hiddenTree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(rootNode, hiddenDisconnected),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );

            ValidationReport hiddenReport = new ValidationReport();
            Optional<SkillGraphSnapshot> accepted = HandTreeAssembler.assemble(hiddenTree, KnownIds.PERMISSIVE, hiddenReport);
            scenario.check(!hiddenReport.hasErrors(), "disconnected hidden node has no errors: " + hiddenReport.errors());
            scenario.check(accepted.isPresent(), "tree with disconnected hidden node is accepted");
            scenario.check(hiddenReport.warnings().stream().anyMatch(issue -> issue.toString().contains(disconnectedId)),
                    "warnings mention disconnected hidden node: " + hiddenReport.warnings());
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void classPointsOnAClasslessNodeIsRefused(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            String rootId = "celestialskilltree:a_root";
            String freeId = "celestialskilltree:free_node";

            HandTree.HandNode rootNode = testNode(rootId, "root", Optional.of("celestialskilltree:a"),
                    new Vec2(0.0, 0.0), Optional.empty(), new JsonObject());
            JsonObject requires = new JsonObject();
            requires.addProperty("class_points", 3);
            HandTree.HandNode freeNode = testNode(freeId, "minor", Optional.empty(),
                    new Vec2(40.0, 0.0), Optional.empty(), requires);

            HandTree tree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(rootNode, freeNode),
                    List.of(new HandTree.HandLink(rootId, freeId, "path", List.of(), false)),
                    List.of(),
                    Optional.empty()
            );

            ValidationReport report = new ValidationReport();
            Optional<SkillGraphSnapshot> assembled = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report);
            scenario.check(report.hasErrors(), "class_points on classless node produces error");
            scenario.check(assembled.isEmpty(), "tree with class_points on classless node returns empty");
        });
    }

    @GameTest(template = Scenario.EMPTY)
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

    @GameTest(template = Scenario.EMPTY)
    public static void fromScratchIsAValidTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ValidationReport report = new ValidationReport();
            Optional<SkillGraphSnapshot> assembledOpt = HandTreeAssembler.assemble(HandTreeConversion.fromScratch(), McKnownIds.INSTANCE, report);
            scenario.check(!report.hasErrors(), "scratch tree has no errors: " + report.errors());
            scenario.check(assembledOpt.isPresent(), "scratch tree assembles");
            SkillGraphSnapshot assembled = assembledOpt.orElseThrow();
            scenario.same(1L, (long) assembled.nodes().size(), "scratch tree node count");
            SkillNodeDefinition root = assembled.nodes().values().iterator().next();
            scenario.check(root.isRoot(), "scratch tree node is root");
            scenario.same(new Vec2(0.0, 0.0), root.position(), "scratch tree root at origin");
            scenario.same("New class", HandTreeConversion.scratchClassName("en_us"), "english starter class name");
            scenario.same("Nova classe", HandTreeConversion.scratchClassName("pt_br"), "portuguese starter class name");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void classlessPointsCountForNoClass(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            String rootId = "celestialskilltree:a_root";
            String minorId = "celestialskilltree:a_minor";
            String freeId = "celestialskilltree:free_node";

            HandTree.HandNode rootNode = testNodeWithCost(rootId, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0), 1);
            HandTree.HandNode minorNode = testNodeWithCost(minorId, "minor", Optional.of("celestialskilltree:a"), new Vec2(40.0, 0.0), 2);
            HandTree.HandNode freeNode = testNodeWithCost(freeId, "minor", Optional.empty(), new Vec2(-40.0, 0.0), 3);

            HandTree tree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(rootNode, minorNode, freeNode),
                    List.of(
                            new HandTree.HandLink(rootId, minorId, "path", List.of(), false),
                            new HandTree.HandLink(rootId, freeId, "path", List.of(), false)
                    ),
                    List.of(),
                    Optional.empty()
            );

            ValidationReport report = new ValidationReport();
            Optional<SkillGraphSnapshot> assembled = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report);
            scenario.check(!report.hasErrors(), "no assembly errors: " + report.errors());
            SkillGraphSnapshot graph = assembled.orElseThrow();

            PlayerSkillState state = new PlayerSkillState();
            LedgerService.grant(state, 10, 100, true);
            AllocationService.BatchResult allocated = AllocationService.confirm(graph, state, List.of(rootId, freeId));
            scenario.check(allocated.ok(), "root and classless node allocate");

            Holdings holdings = Holdings.of(graph, state);
            int rootPaidCost = state.allocations().get(rootId).paidCost();
            scenario.same((long) rootPaidCost, (long) holdings.pointsIn("celestialskilltree:a"), "class A points equal root paid cost");
            scenario.same(0L, (long) holdings.pointsIn(HandTreeAssembler.NO_CLASS), "NO_CLASS points are zero");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void sizeFrameAndColorReachTheGraph(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            String rootId = "celestialskilltree:a_root";
            String shapedId = "celestialskilltree:a_shaped";

            HandTree.HandNode rootNode = testNode(rootId, "root", Optional.of("celestialskilltree:a"),
                    new Vec2(0.0, 0.0), Optional.empty(), new JsonObject());
            HandTree.HandNode shapedNode = new HandTree.HandNode(
                    shapedId,
                    "notable",
                    Optional.of("celestialskilltree:a"),
                    new Vec2(80.0, 0.0),
                    "Shaped",
                    "",
                    "celestialskilltree:textures/skill_icons/a.png",
                    1,
                    1,
                    new JsonArray(),
                    1.75,
                    Optional.of("keystone"),
                    Optional.of(0x33CC99),
                    Optional.empty(),
                    Optional.empty(),
                    false,
                    1.0,
                    new JsonObject(),
                    Optional.empty()
            );

            HandTree tree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(rootNode, shapedNode),
                    List.of(new HandTree.HandLink(rootId, shapedId, "path", List.of(), false)),
                    List.of(),
                    Optional.empty()
            );

            ValidationReport report = new ValidationReport();
            SkillGraphSnapshot assembled = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report).orElseThrow();
            scenario.check(!report.hasErrors(), "valid size and shape assemble without errors: " + report.errors());
            SkillGraphSnapshot decoded;
            try {
                decoded = GraphCodec.decode(GraphCodec.encode(assembled));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            SkillNodeDefinition node = decoded.nodes().get(shapedId);
            scenario.same(1.75, node.size(), "decoded node size");
            scenario.same("keystone", node.frame(), "decoded node frame");
            scenario.same(Optional.of(0x33CC99), node.color(), "decoded node color");
            scenario.same(GraphValidator.radius(NodeType.NOTABLE) * 1.75, GraphValidator.radius(node), "radius scales with size");

            HandTree.HandNode invalidShapeNode = new HandTree.HandNode(
                    shapedId,
                    "notable",
                    Optional.of("celestialskilltree:a"),
                    new Vec2(80.0, 0.0),
                    "Bad Shape",
                    "",
                    "celestialskilltree:textures/skill_icons/a.png",
                    1,
                    1,
                    new JsonArray(),
                    1.0,
                    Optional.of("triangle"),
                    Optional.empty(),
                    Optional.empty(),
                    false,
                    1.0,
                    new JsonObject(),
                    Optional.empty()
            );
            HandTree badTree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(rootNode, invalidShapeNode),
                    List.of(new HandTree.HandLink(rootId, shapedId, "path", List.of(), false)),
                    List.of(),
                    Optional.empty()
            );
            ValidationReport badReport = new ValidationReport();
            Optional<SkillGraphSnapshot> refused = HandTreeAssembler.assemble(badTree, KnownIds.PERMISSIVE, badReport);
            scenario.check(badReport.hasErrors(), "invalid shape produces validation error");
            scenario.check(refused.isEmpty(), "invalid shape tree is refused");
            scenario.check(hasError(badReport, "skill_nodes/" + shapedId, "shape"), "error points to shape field");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void curveIsSavedAndCleared(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            String rootId = "celestialskilltree:a_root";
            String childId = "celestialskilltree:a_child";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(
                            testNode(rootId, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0), Optional.empty(), new JsonObject()),
                            testNode(childId, "minor", Optional.of("celestialskilltree:a"), new Vec2(60.0, 0.0), Optional.empty(), new JsonObject())
                    ),
                    List.of(new HandTree.HandLink(rootId, childId, "path", List.of(), false)),
                    List.of(),
                    Optional.empty()
            );

            EditorDocument document = new EditorDocument(HandTreeJson.files(initial));
            JsonArray curve = new JsonArray();
            curve.add(pair(20.0, -30.0));
            curve.add(pair(40.0, 30.0));
            document.apply(new EditorOperation.SetLinkField(rootId, childId, "curve", curve));

            ValidationReport curvedReport = new ValidationReport();
            HandTree curvedTree = HandTreeJson.parse(document.files(), curvedReport).orElseThrow();
            scenario.check(!curvedReport.hasErrors(), "curved tree parses cleanly: " + curvedReport.errors());
            SkillGraphSnapshot curvedGraph = HandTreeAssembler.assemble(curvedTree, KnownIds.PERMISSIVE, curvedReport).orElseThrow();
            SkillGraphSnapshot decodedCurved;
            try {
                decodedCurved = GraphCodec.decode(GraphCodec.encode(curvedGraph));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            SkillConnection curvedConn = decodedCurved.connections().get(0);
            scenario.same(List.of(new Vec2(20.0, -30.0), new Vec2(40.0, 30.0)), curvedConn.points(), "curve points round-trip");

            document.apply(new EditorOperation.SetLinkField(rootId, childId, "curve", JsonNull.INSTANCE));
            ValidationReport clearedReport = new ValidationReport();
            HandTree clearedTree = HandTreeJson.parse(document.files(), clearedReport).orElseThrow();
            SkillGraphSnapshot clearedGraph = HandTreeAssembler.assemble(clearedTree, KnownIds.PERMISSIVE, clearedReport).orElseThrow();
            scenario.same(List.of(), clearedGraph.connections().get(0).points(), "cleared curve has empty points");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void hiddenLinkStillAllowsBuying(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            String rootId = "celestialskilltree:a_root";
            String hiddenTargetId = "celestialskilltree:a_secret";

            HandTree tree = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(
                            testNodeWithCost(rootId, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0), 1),
                            testNodeWithCost(hiddenTargetId, "minor", Optional.of("celestialskilltree:a"), new Vec2(60.0, 0.0), 1)
                    ),
                    List.of(new HandTree.HandLink(rootId, hiddenTargetId, "path", List.of(), true)),
                    List.of(),
                    Optional.empty()
            );

            ValidationReport report = new ValidationReport();
            SkillGraphSnapshot assembled = HandTreeAssembler.assemble(tree, KnownIds.PERMISSIVE, report).orElseThrow();
            scenario.check(!report.hasErrors(), "hidden link tree assembles cleanly: " + report.errors());
            SkillGraphSnapshot decoded;
            try {
                decoded = GraphCodec.decode(GraphCodec.encode(assembled));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
            scenario.check(decoded.connections().get(0).hidden(), "hidden flag survives assembly and codec");

            PlayerSkillState state = new PlayerSkillState();
            LedgerService.grant(state, 5, 100, true);
            AllocationService.BatchResult result = AllocationService.confirm(decoded, state, List.of(rootId, hiddenTargetId));
            scenario.check(result.ok(), "hidden link still allows buying connected node");
            scenario.check(state.isAllocated(hiddenTargetId), "connected node is allocated");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void imagesTravelToTheClient(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            HandTree.HandClass classA = new HandTree.HandClass(
                    "celestialskilltree:a", "Class A", 0xFF336699, "celestialskilltree:textures/skill_icons/a.png");
            String rootId = "celestialskilltree:a_root";
            HandTree initial = new HandTree(
                    HandTree.VERSION,
                    List.of(classA),
                    List.of(testNode(rootId, "root", Optional.of("celestialskilltree:a"), new Vec2(0.0, 0.0), Optional.empty(), new JsonObject())),
                    List.of(),
                    List.of(),
                    Optional.empty()
            );

            EditorDocument document = new EditorDocument(HandTreeJson.files(initial));
            HandTree.HandImage banner = new HandTree.HandImage(
                    "image_1",
                    "celestialskilltree:textures/skill_icons/hub_arcanist.png",
                    "",
                    new Vec2(120.0, -40.0),
                    64.0,
                    32.0,
                    30.0,
                    "center"
            );
            HandTree.HandImage label = new HandTree.HandImage(
                    "text_1",
                    "",
                    "gui.celestialskilltree.title",
                    new Vec2(-80.0, 60.0),
                    110.0,
                    18.0,
                    0.0,
                    "center"
            );
            HandTree.HandImage temporary = new HandTree.HandImage(
                    "temp_image",
                    "minecraft:nether_star",
                    "",
                    new Vec2(0.0, 50.0),
                    24.0,
                    24.0,
                    0.0,
                    "center"
            );
            document.apply(new EditorOperation.AddImage(banner));
            document.apply(new EditorOperation.AddImage(label));
            document.apply(new EditorOperation.AddImage(temporary));
            document.apply(new EditorOperation.SetImageField("text_1", "align", new JsonPrimitive("left")));
            document.apply(new EditorOperation.RemoveImage("temp_image"));

            ValidationReport report = new ValidationReport();
            HandTree parsed = HandTreeJson.parse(document.files(), report).orElseThrow();
            scenario.check(!report.hasErrors(), "images tree parses cleanly: " + report.errors());
            SkillGraphSnapshot assembled = HandTreeAssembler.assemble(parsed, KnownIds.PERMISSIVE, report).orElseThrow();
            scenario.check(!report.hasErrors(), "images tree assembles cleanly: " + report.errors());

            SkillGraphSnapshot decoded;
            try {
                decoded = GraphCodec.decode(GraphCodec.encode(assembled));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }

            TreeImage expectedBanner = new TreeImage(
                    "image_1",
                    "celestialskilltree:textures/skill_icons/hub_arcanist.png",
                    "",
                    new Vec2(120.0, -40.0),
                    64.0,
                    32.0,
                    30.0,
                    "center"
            );
            TreeImage expectedLabel = new TreeImage(
                    "text_1",
                    "",
                    "gui.celestialskilltree.title",
                    new Vec2(-80.0, 60.0),
                    110.0,
                    18.0,
                    0.0,
                    "left"
            );
            scenario.same(List.of(expectedBanner, expectedLabel), decoded.images(), "images survive assembly and codec");
            scenario.check(decoded.images().get(0).hasTexture() && !decoded.images().get(0).hasText(), "banner has texture only");
            scenario.check(!decoded.images().get(1).hasTexture() && decoded.images().get(1).hasText(), "label has text only");

            document.apply(new EditorOperation.SetImageField("image_1", "rotation", new JsonPrimitive(45.0)));
            ValidationReport updatedReport = new ValidationReport();
            HandTree updatedTree = HandTreeJson.parse(document.files(), updatedReport).orElseThrow();
            SkillGraphSnapshot updatedGraph = HandTreeAssembler.assemble(updatedTree, KnownIds.PERMISSIVE, updatedReport).orElseThrow();
            scenario.check(!assembled.fingerprint().equals(updatedGraph.fingerprint()), "image change updates graph fingerprint");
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

    private static HandTree.HandNode testNodeWithCost(String id, String kind, Optional<String> classId, Vec2 position, int cost) {
        return testNode(id, kind, classId, position, cost, Optional.empty(), new JsonObject());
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
}
