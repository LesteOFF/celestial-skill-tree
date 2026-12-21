package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;

@PrefixGameTestTemplate(false)
public final class TreeSizeGameTests {
    private static final List<Long> WORLD_SEEDS = List.of(0L, 7_919L, 20_261_006L, -4_172_391_872L);
    private static final int SMALLER_TREE = 110;
    private static final int NEAR_THE_ASKED_SIZE = 12;
    private static final double LONGEST_STEP_ALONG_AN_ORBIT = 200;
    private static final String HIDDEN = "celestialskilltree:hidden";

    private TreeSizeGameTests() {
    }

    private static TreeLimits skills(int size) {
        return new TreeLimits(OptionalInt.of(size), OptionalInt.empty());
    }

    private static long skills(SkillGraphSnapshot graph, String sector) {
        return graph.nodes().values().stream().filter(node -> node.sector().equals(sector) && node.type() != NodeType.PORTAL).count();
    }

    private static long largest(SkillGraphSnapshot graph) {
        return graph.sectors().stream().filter(sector -> !sector.id().equals(HIDDEN)).mapToLong(sector -> skills(graph, sector.id())).max().orElse(0);
    }

    private static List<String> gapsAlongTheOrbits(SkillGraphSnapshot graph) {
        return graph.connections().stream().filter(connection -> !connection.isPortal())
                .filter(connection -> !graph.nodes().get(connection.a()).traits().amplifiesNeighbours()
                        && !graph.nodes().get(connection.b()).traits().amplifiesNeighbours())
                .filter(connection -> connection.isRing() || !graph.nodes().get(connection.a()).sector().equals(graph.nodes().get(connection.b()).sector()))
                .filter(connection -> graph.nodes().get(connection.a()).position().distanceTo(graph.nodes().get(connection.b()).position())
                        > LONGEST_STEP_ALONG_AN_ORBIT)
                .map(connection -> connection.a() + " " + connection.b()).toList();
    }

    private static SkillGraphSnapshot graph(TreeGenerator.Result result) {
        return result.graph().orElseThrow(() -> new IllegalStateException(result.report().errors().toString()));
    }

    private static boolean essential(SkillNodeDefinition node) {
        return node.type() == NodeType.KEYSTONE || node.type() == NodeType.ROOT || node.type() == NodeType.PORTAL
                || node.traits().amplifiesNeighbours() && !node.id().contains("/gate_");
    }

    private static void keepsTheEssentials(Scenario scenario, SkillGraphSnapshot full, SkillGraphSnapshot smaller, String label) {
        full.nodes().values().stream().filter(TreeSizeGameTests::essential)
                .forEach(node -> scenario.check(smaller.contains(node.id()), label + ": " + node.id() + " stays"));
        smaller.sectors().stream().filter(sector -> !sector.id().equals(HIDDEN)).forEach(sector -> scenario.check(
                smaller.nodes().values().stream().anyMatch(node -> node.sector().equals(sector.id())
                        && (node.type() == NodeType.NOTABLE || node.type() == NodeType.MAJOR) && !node.traits().amplifiesNeighbours()),
                label + ": " + sector.id() + " keeps notables"));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 2400)
    public static void aSizeLimitReallyShrinksNewAndExistingWorlds(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            for (long seed : WORLD_SEEDS) {
                TreeGenerator.Result full = RealTree.generate(catalog, seed, TreeDraw.EMPTY);
                SkillGraphSnapshot fresh = graph(RealTree.generate(catalog, seed, TreeDraw.EMPTY, skills(SMALLER_TREE)));
                SkillGraphSnapshot reopened = graph(RealTree.generate(catalog, seed, full.draw(), skills(SMALLER_TREE)));
                Map<String, Long> sizes = new TreeMap<>();
                fresh.sectors().forEach(sector -> sizes.put(sector.id(), skills(fresh, sector.id())));
                CelestialSkillTree.LOGGER.info("[tree size test] seed {} full {} asked {} got {}", seed, largest(graph(full)), SMALLER_TREE, sizes);
                scenario.check(largest(fresh) <= SMALLER_TREE, "seed " + seed + " new world: " + sizes);
                scenario.check(largest(fresh) >= SMALLER_TREE - NEAR_THE_ASKED_SIZE, "seed " + seed + " stays near the asked size: " + sizes);
                scenario.check(gapsAlongTheOrbits(fresh).isEmpty(), "seed " + seed + " orbits without gaps: " + gapsAlongTheOrbits(fresh));
                scenario.check(RealLayoutGameTests.layoutProblems(fresh).isEmpty(), "seed " + seed + ": " + RealLayoutGameTests.layoutProblems(fresh));
                scenario.check(largest(reopened) <= SMALLER_TREE, "seed " + seed + " existing world: " + largest(reopened));
                keepsTheEssentials(scenario, graph(full), fresh, "seed " + seed);
            }
        });
    }
}
