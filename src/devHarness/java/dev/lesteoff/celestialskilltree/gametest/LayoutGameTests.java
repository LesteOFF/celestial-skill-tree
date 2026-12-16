package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.NotableDefinition;
import dev.lesteoff.celestialskilltree.data.SkillTreeReloadListener;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.Holdings;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class LayoutGameTests {
    private static final String MAJOR_FRAME = "assets/celestialskilltree/textures/gui/skill_tree/frames/major.png";

    private LayoutGameTests() {
    }

    @GameTest(template = Scenario.EMPTY)
    public static void majorIsAStrongMinorWithItsOwnFrame(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.check(NodeType.parse("major") == NodeType.MAJOR, "'major' parses to MAJOR");
            scenario.same(2, NodeType.MAJOR.defaultCost(), "major cost");
            scenario.check(Files.exists(ModList.get().getModFileById(CelestialSkillTree.MODID).getFile().findResource(MAJOR_FRAME)),
                    "the major frame texture exists");
            scenario.check(Language.getInstance().has("gui.celestialskilltree.type.major"), "the major type has a name");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aNotableWithOnlyAttributesIsDetectedAsMajor(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            List<NotableDefinition> notables = notablesOf(CatalogFixtures.parse(CatalogFixtures.classFile(),
                    CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("plain"), CatalogFixtures.conditionalNotable("tricky"))));
            scenario.check(notables.get(0).kind() == NodeType.MAJOR, "an attribute-only notable is a major");
            scenario.check(notables.get(1).kind() == NodeType.NOTABLE, "a conditional notable stays a notable");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void kindInJsonWinsOverDetection(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject forced = CatalogFixtures.with(CatalogFixtures.attributeNotable("forced"), "kind", new JsonPrimitive("notable"));
            List<NotableDefinition> notables = notablesOf(CatalogFixtures.parse(CatalogFixtures.classFile(), CatalogFixtures.themeWith(forced)));
            scenario.check(notables.get(0).kind() == NodeType.NOTABLE, "kind in the JSON wins");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void tierDefaultsToTwoAndRejectsOutOfRange(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            List<NotableDefinition> notables = notablesOf(CatalogFixtures.parse(CatalogFixtures.classFile(),
                    CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("plain"))));
            scenario.same(2, notables.get(0).tier(), "default tier");
            JsonObject tooHigh = CatalogFixtures.with(CatalogFixtures.attributeNotable("high"), "tier", new JsonPrimitive(4));
            CatalogParser.Outcome outcome = CatalogFixtures.parse(CatalogFixtures.classFile(), CatalogFixtures.themeWith(tooHigh));
            scenario.check(outcome.report().hasErrors(), "tier 4 is an error");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aBlackHoleCannotBeAMajor(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject hole = CatalogFixtures.with(CatalogFixtures.blackHoleNotable("hole"), "kind", new JsonPrimitive("major"));
            CatalogParser.Outcome outcome = CatalogFixtures.parse(CatalogFixtures.classFile(), CatalogFixtures.themeWith(hole));
            scenario.check(outcome.report().hasErrors(), "a black hole marked as major is an error");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void majorCostFollowsTheNotableCost(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Map<NodeType, Integer> overrides = SkillTreeReloadListener.costOverrides();
            scenario.check(overrides.containsKey(NodeType.MAJOR) && overrides.get(NodeType.MAJOR).equals(overrides.get(NodeType.NOTABLE)),
                    "strong minors cost what notables cost: " + overrides);
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void classGateBlockIsOptional(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject theme = CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("plain"));
            CatalogParser.Outcome withGate = CatalogFixtures.parse(CatalogFixtures.classWithGate(), theme);
            CatalogParser.Outcome without = CatalogFixtures.parse(CatalogFixtures.classFile(), theme);
            scenario.check(withGate.catalog().orElseThrow().classes().get(CatalogFixtures.CLASS).gate().isPresent(), "the gate block is read");
            scenario.check(without.catalog().orElseThrow().classes().get(CatalogFixtures.CLASS).gate().isEmpty(), "no gate block is fine");
            scenario.check(without.report().issues().isEmpty(), "no gate block gives no issue: " + without.report().issues());
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void blackHoleSealsOnlyRingNeighbours(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = MiniGraph.blackHoleRow(SkillConnection.RING_STYLE);
            Holdings held = Holdings.of(graph, MiniGraph.holding(MiniGraph.HUB, MiniGraph.LEFT, MiniGraph.HOLE));
            scenario.check(held.amplifierSealing(MiniGraph.RIGHT).isPresent(), "the other ring neighbour is sealed");
            scenario.check(held.amplifierSealing(MiniGraph.STAIR).isEmpty(), "the stair is not sealed");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void blackHoleBoostsOnlyRingNeighbours(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = MiniGraph.blackHoleRow(SkillConnection.RING_STYLE);
            PlayerSkillState state = MiniGraph.holding(MiniGraph.HUB, MiniGraph.LEFT, MiniGraph.HOLE, MiniGraph.STAIR);
            scenario.check(CompiledBuild.strength(graph, state, graph.nodes().get(MiniGraph.LEFT)) > 1, "the ring neighbour is boosted");
            scenario.near(1.0, CompiledBuild.strength(graph, state, graph.nodes().get(MiniGraph.STAIR)), "the stair is not boosted");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aRouteNeverCrossesAGateFromOneSideToTheOther(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = MiniGraph.gateOverTwoMinors();
            PathFinder.Route route = PathFinder.route(graph, MiniGraph.holding(MiniGraph.HUB, MiniGraph.LEFT), List.of(), MiniGraph.RIGHT)
                    .orElseThrow();
            scenario.check(route.valid() && !route.newNodes().contains(MiniGraph.HOLE), "the route goes around the gate: " + route);
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void handMadeTreeWithoutRingKeepsTheOldRule(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = MiniGraph.blackHoleRow("path");
            Holdings held = Holdings.of(graph, MiniGraph.holding(MiniGraph.HUB, MiniGraph.LEFT, MiniGraph.HOLE));
            scenario.check(held.amplifierSealing(MiniGraph.RIGHT).isPresent(), "the other neighbour is sealed");
            scenario.check(held.amplifierSealing(MiniGraph.STAIR).isPresent(), "without ring links every neighbour is sealed");
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void oldWorldPlayerKeepsReachableNodesAndGetsTheRestBack(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = MiniGraph.blackHoleRow(SkillConnection.RING_STYLE);
            PlayerSkillState state = MiniGraph.holding(MiniGraph.HUB, MiniGraph.LEFT, "mini/gone");
            int before = state.availablePoints() + paid(state);
            Reconciler.Report report = Reconciler.reconcile(state, graph, Map.of());
            scenario.same(before, state.availablePoints() + paid(state), "points before and after");
            scenario.check(report.removed().contains("mini/gone") && state.isAllocated(MiniGraph.LEFT), "the reachable node stays");
            scenario.check(SkillService.treeChangedMessage(report).map(Component::getContents)
                    .filter(contents -> contents instanceof TranslatableContents translatable
                            && translatable.getKey().equals("message.celestialskilltree.tree_changed")).isPresent(), "the player is told");
            scenario.check(Language.getInstance().has("message.celestialskilltree.tree_changed"), "the message has a text");
        });
    }

    private static int paid(PlayerSkillState state) {
        return state.allocations().values().stream().mapToInt(Allocation::paidCost).sum();
    }

    private static List<NotableDefinition> notablesOf(CatalogParser.Outcome outcome) {
        return outcome.catalog().orElseThrow(() -> new IllegalStateException(outcome.report().issues().toString()))
                .themes().get(CatalogFixtures.THEME).notables();
    }
}
