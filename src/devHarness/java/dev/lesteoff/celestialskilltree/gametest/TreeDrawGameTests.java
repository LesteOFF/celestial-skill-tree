package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.NotableDefinition;
import dev.lesteoff.celestialskilltree.generation.ThemeDefinition;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class TreeDrawGameTests {
    private static final long SEED = 7_919L;
    private static final String OLD_DRAW = "[{\"class\":\"celestialskilltree:colonist\",\"trunk\":[\"trunk\"],\"ribs\":{},\"keystones\":[]}]";

    private TreeDrawGameTests() {
    }

    private static Catalog fixture(boolean withGateBlock, String... blackHoles) {
        CatalogParser.Outcome outcome = CatalogFixtures.parseMany(withGateBlock ? CatalogFixtures.classWithGate() : CatalogFixtures.classFile(),
                CatalogFixtures.sampleThemes(6, blackHoles));
        return outcome.catalog().orElseThrow(() -> new IllegalStateException(outcome.report().issues().toString()));
    }

    private static List<SkillNodeDefinition> generatedGates(SkillGraphSnapshot graph, String classId) {
        return graph.nodes().values().stream().filter(node -> node.id().startsWith(classId + "/gate_")).toList();
    }

    @GameTest(template = Scenario.EMPTY)
    public static void theRealCatalogGeneratesWithoutErrors(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeGenerator.Result result = RealTree.generate(RealTree.loaded(scenario.server()), SEED, TreeDraw.EMPTY);
            scenario.check(result.graph().isPresent() && !result.report().hasErrors(), "errors: " + result.report().errors());
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void gateNeighboursOnTheRingAreNotables(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = RealTree.graph(RealTree.loaded(scenario.server()), SEED);
            graph.nodes().values().stream().filter(node -> node.traits().amplifiesNeighbours()).forEach(gate ->
                    RealTree.ringNeighbours(graph, gate.id()).forEach(neighbour -> scenario.check(
                            graph.nodes().get(neighbour).type() != NodeType.MINOR, neighbour + " next to " + gate.id() + " is a notable or a major")));
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void previousPlacementsAreKept(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            TreeGenerator.Result first = RealTree.generate(catalog, SEED, TreeDraw.EMPTY);
            TreeGenerator.Result again = RealTree.generate(catalog, SEED, first.draw());
            scenario.check(first.graph().orElseThrow().fingerprint().equals(again.graph().orElseThrow().fingerprint()),
                    "drawing again from the saved draw gives the same tree");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void oldMinorsOnTheArcsNeverTakeTheSidesOfAGate(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            TreeDraw old = new TreeDraw(RealTree.generate(catalog, SEED, TreeDraw.EMPTY).draw().classes().stream()
                    .map(drawn -> new TreeDraw.ClassDraw(drawn.classId(), minorsOnEveryArc(drawn.placements()), drawn.keystones())).toList());
            SkillGraphSnapshot graph = RealTree.generate(catalog, SEED, old).graph().orElseThrow();
            graph.nodes().values().stream().filter(node -> node.traits().amplifiesNeighbours()).forEach(gate ->
                    RealTree.ringNeighbours(graph, gate.id()).forEach(neighbour -> scenario.check(
                            graph.nodes().get(neighbour).type() != NodeType.MINOR, neighbour + " beside " + gate.id() + " is not an old minor")));
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void oldNotablesNextToAGateNeverPushItsSidesOut(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            TreeDraw old = new TreeDraw(RealTree.generate(catalog, SEED, TreeDraw.EMPTY).draw().classes().stream()
                    .map(drawn -> new TreeDraw.ClassDraw(drawn.classId(), shiftedOneSlot(drawn.placements()), drawn.keystones())).toList());
            SkillGraphSnapshot graph = RealTree.generate(catalog, SEED, old).graph().orElseThrow();
            graph.nodes().values().stream().filter(node -> node.traits().amplifiesNeighbours()).forEach(gate ->
                    RealTree.ringNeighbours(graph, gate.id()).forEach(neighbour -> scenario.check(
                            graph.nodes().get(neighbour).type() != NodeType.MINOR, neighbour + " beside " + gate.id() + " is a notable")));
        });
    }

    private static Map<String, TreeDraw.Placement> shiftedOneSlot(Map<String, TreeDraw.Placement> placements) {
        Map<String, TreeDraw.Placement> old = new HashMap<>();
        placements.forEach((slot, placement) -> {
            int split = slot.lastIndexOf('_');
            String moved = slot.contains("/arc_") ? slot.substring(0, split + 1) + (Integer.parseInt(slot.substring(split + 1)) + 1) : slot;
            old.put(moved, placement);
        });
        return old;
    }

    private static Map<String, TreeDraw.Placement> minorsOnEveryArc(Map<String, TreeDraw.Placement> placements) {
        Map<String, TreeDraw.Placement> old = new HashMap<>(placements);
        old.replaceAll((slot, placement) -> slot.contains("/arc_") ? TreeDraw.Placement.minor(TreeDraw.TRUNK_SKILL) : placement);
        return old;
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aClassWithOneBlackHoleGetsGeneratedGatesForTheRest(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = RealTree.graph(RealTree.loaded(scenario.server()), SEED);
            graph.sectors().stream().filter(sector -> sector.root() != null && graph.contains(sector.root())).forEach(sector -> {
                List<SkillNodeDefinition> gates = generatedGates(graph, sector.id());
                scenario.check(!gates.isEmpty(), sector.id() + " has generated gates");
                gates.forEach(gate -> scenario.check(gate.traits().amplifiesNeighbours(), gate.id() + " boosts its neighbours"));
            });
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void generatedGateUsesTheClassGateBlock(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = RealTree.graph(fixture(true, "hole"), SEED);
            List<SkillNodeDefinition> gates = generatedGates(graph, CatalogFixtures.CLASS);
            scenario.check(!gates.isEmpty(), "the fixture has generated gates");
            gates.forEach(gate -> scenario.same(1, gate.effects().size(), gate.id() + " effects"));
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void generatedGateWithoutBlockOnlyBoosts(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeGenerator.Result result = RealTree.generate(fixture(false, "hole"), SEED, TreeDraw.EMPTY);
            SkillGraphSnapshot graph = result.graph().orElseThrow(() -> new IllegalStateException(result.report().errors().toString()));
            generatedGates(graph, CatalogFixtures.CLASS).forEach(gate -> {
                scenario.same(0, gate.effects().size(), gate.id() + " effects");
                scenario.check(gate.traits().amplifiesNeighbours(), gate.id() + " boosts");
            });
            scenario.check(result.report().issues().stream().noneMatch(issue -> issue.toString().contains("gate")), "no gate issue");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void generatedGateIdsFollowTheirSlot(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String withHole = outermostGate(RealTree.graph(fixture(false, "hole"), SEED));
            String without = outermostGate(RealTree.graph(fixture(false), SEED));
            scenario.check(withHole.equals(without), "the top gate keeps its id when the black hole theme leaves: " + withHole + " vs " + without);
        });
    }

    private static String outermostGate(SkillGraphSnapshot graph) {
        return graph.nodes().values().stream().filter(node -> node.traits().amplifiesNeighbours())
                .max(Comparator.comparingDouble(node -> Math.hypot(node.position().x(), node.position().y()))).orElseThrow().id();
    }

    @GameTest(template = Scenario.EMPTY)
    public static void gateOrderFollowsIds(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = RealTree.graph(fixture(false, "zeta", "alpha"), SEED);
            List<SkillNodeDefinition> themed = graph.nodes().values().stream()
                    .filter(node -> node.traits().amplifiesNeighbours() && !node.id().contains("/gate_"))
                    .sorted(Comparator.comparingDouble(node -> Math.hypot(node.position().x(), node.position().y()))).toList();
            scenario.same(2, themed.size(), "themed gates");
            scenario.check(themed.get(0).id().endsWith("alpha"), "the first gate is the smallest id: " + themed.get(0).id());
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void ringLinksBecomeRingConnectionsAndMajorsKeepTheirIds(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            SkillGraphSnapshot graph = RealTree.graph(catalog, SEED);
            scenario.check(graph.connections().stream().anyMatch(connection -> connection.isRing()), "there are ring connections");
            long majors = 0;
            for (ThemeDefinition theme : catalog.themes().values()) {
                for (NotableDefinition notable : theme.notables()) {
                    String id = theme.id().substring(0, Math.max(theme.id().lastIndexOf('/'), theme.id().indexOf(':')) + 1) + notable.id();
                    if (notable.kind() == NodeType.MAJOR && graph.contains(id)) {
                        scenario.check(graph.nodes().get(id).type() == NodeType.MAJOR, id + " is a major");
                        majors++;
                    }
                }
            }
            scenario.check(majors > 0, "the real tree has majors");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void drawRoundTripsAndOldDrawsAreDiscarded(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeDraw draw = RealTree.generate(RealTree.loaded(scenario.server()), SEED, TreeDraw.EMPTY).draw();
            DrawJson.Read read = DrawJson.read(DrawJson.write(draw));
            scenario.check(!read.discarded() && read.draw().equals(draw), "the draw survives a round trip");
            DrawJson.Read old = DrawJson.read(OLD_DRAW);
            scenario.check(old.discarded() && old.draw().equals(TreeDraw.EMPTY), "the old format is discarded");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void worldWithOldDrawGeneratesTheNewShape(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            WorldSkillData.of(scenario.server()).setSavedTreeDraw(OLD_DRAW);
            GeneratedTree.generateFor(scenario.server());
            SkillGraphSnapshot graph = SkillTreeManager.graph().orElseThrow();
            scenario.check(graph.nodes().values().stream().anyMatch(node -> node.type() == NodeType.MAJOR), "the world tree has majors");
            scenario.check(graph.connections().stream().anyMatch(connection -> connection.isRing()), "the world tree has ring links");
        });
    }
}
