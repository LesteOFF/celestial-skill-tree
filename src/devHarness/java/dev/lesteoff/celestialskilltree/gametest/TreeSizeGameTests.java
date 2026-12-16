package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonElement;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.generation.TreeTrimmer;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class TreeSizeGameTests {
    private static final List<Long> WORLD_SEEDS = List.of(0L, 7_919L, 20_261_006L, -4_172_391_872L);
    private static final int SMALLER_TREE = 110;
    private static final int NEAR_THE_ASKED_SIZE = 12;
    private static final double LONGEST_STEP_ALONG_AN_ORBIT = 200;
    private static final int IMPOSSIBLE_TREE = 12;
    private static final int FEWER_RINGS = 4;
    private static final String HIDDEN = "celestialskilltree:hidden";

    private TreeSizeGameTests() {
    }

    private static TreeLimits skills(int size) {
        return new TreeLimits(OptionalInt.of(size), OptionalInt.empty());
    }

    private static TreeLimits rings(int count) {
        return new TreeLimits(OptionalInt.empty(), OptionalInt.of(count));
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

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 2400)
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

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 2400)
    public static void fewerRingsGiveEverySectorThatManyOrbits(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            for (long seed : WORLD_SEEDS) {
                SkillGraphSnapshot full = graph(RealTree.generate(catalog, seed, TreeDraw.EMPTY));
                TreeGenerator.Result smaller = RealTree.generate(catalog, seed, TreeDraw.EMPTY, rings(FEWER_RINGS));
                SkillGraphSnapshot graph = graph(smaller);
                Map<String, Long> rings = RealLayoutGameTests.ringsBySector(graph);
                CelestialSkillTree.LOGGER.info("[tree rings test] seed {} rings {} largest {} -> {}, dropped {}", seed, rings, largest(full), largest(graph),
                        smaller.report().warnings().stream().filter(issue -> issue.source().equals(TreeGenerator.SIZE_SOURCE)).map(Object::toString).toList());
                rings.forEach((sector, count) -> scenario.check(count == FEWER_RINGS, "seed " + seed + " orbits of " + sector + ": " + count));
                scenario.check(RealLayoutGameTests.layoutProblems(graph).isEmpty(), "seed " + seed + ": " + RealLayoutGameTests.layoutProblems(graph));
                keepsTheEssentials(scenario, full, graph, "seed " + seed);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 2400)
    public static void aSizeAndRingsTogetherKeepEveryOrbitWhole(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            TreeLimits both = new TreeLimits(OptionalInt.of(SMALLER_TREE), OptionalInt.of(FEWER_RINGS + 1));
            for (long seed : WORLD_SEEDS) {
                SkillGraphSnapshot graph = graph(RealTree.generate(catalog, seed, TreeDraw.EMPTY, both));
                RealLayoutGameTests.ringsBySector(graph).forEach((sector, count) -> scenario.check(count == FEWER_RINGS + 1,
                        "seed " + seed + " orbits of " + sector + ": " + count));
                scenario.check(largest(graph) <= SMALLER_TREE, "seed " + seed + " size: " + largest(graph));
                scenario.check(gapsAlongTheOrbits(graph).isEmpty(), "seed " + seed + " orbits without gaps: " + gapsAlongTheOrbits(graph));
                scenario.check(RealLayoutGameTests.layoutProblems(graph).isEmpty(), "seed " + seed + ": " + RealLayoutGameTests.layoutProblems(graph));
            }
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void aSizeThatCannotFitUsesTheSmallestTreeAndSaysSo(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeGenerator.Result result = RealTree.generate(RealTree.loaded(scenario.server()), 7_919L, TreeDraw.EMPTY, skills(IMPOSSIBLE_TREE));
            scenario.check(result.graph().isPresent(), "the tree still generates: " + result.report().errors());
            scenario.check(result.report().warnings().stream().anyMatch(issue -> issue.message().contains("cannot get smaller")),
                    "the report says the size did not fit: " + result.report().warnings());
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void strongMinorsThatRepeatAnAttributeGoFirstAndNotablesLast(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Map<String, JsonElement> themes = new TreeMap<>();
            themes.put(CatalogFixtures.THEME + "_a", CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("unique", "minecraft:generic.armor"),
                    CatalogFixtures.conditionalNotable("mechanic_one"), CatalogFixtures.conditionalNotable("mechanic_two")));
            themes.put(CatalogFixtures.THEME + "_b", CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("health_one", "minecraft:generic.max_health")));
            themes.put(CatalogFixtures.THEME + "_c", CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("health_two", "minecraft:generic.max_health"),
                    CatalogFixtures.conditionalNotable("lonely")));
            Catalog catalog = CatalogFixtures.parseMany(CatalogFixtures.classFile(), themes).catalog().orElseThrow();
            List<String> order = TreeTrimmer.dropOrder(catalog, CatalogFixtures.CLASS);
            scenario.check(order.get(0).endsWith("health_one") || order.get(0).endsWith("health_two"), "a repeated attribute goes first: " + order);
            scenario.check(order.indexOf(order.stream().filter(key -> key.endsWith("unique")).findFirst().orElseThrow()) < 3,
                    "strong minors go before notables: " + order);
            scenario.check(order.stream().anyMatch(key -> key.endsWith("mechanic_one") || key.endsWith("mechanic_two")),
                    "a theme with two notables can lose one: " + order);
            scenario.check(order.stream().noneMatch(key -> key.endsWith("lonely")), "the last notable of a theme stays: " + order);
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void theWorldLimitsWinOverTheConfigDefault(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            WorldSkillData data = WorldSkillData.of(scenario.server());
            int sizeBefore = data.treeSize();
            int ringsBefore = data.treeRings();
            try {
                data.setTreeSize(SMALLER_TREE);
                data.setTreeRings(FEWER_RINGS);
                scenario.same(skills(SMALLER_TREE).skillsPerSector(), GeneratedTree.limits(scenario.server()).skillsPerSector(), "the world size");
                scenario.same(OptionalInt.of(FEWER_RINGS), GeneratedTree.limits(scenario.server()).rings(), "the world rings");
                data.setTreeSize(WorldSkillData.NO_LIMIT);
                data.setTreeRings(WorldSkillData.NO_LIMIT);
                scenario.same(TreeLimits.NONE, GeneratedTree.limits(scenario.server()), "no limit set means the full tree");
            } finally {
                data.setTreeSize(sizeBefore);
                data.setTreeRings(ringsBefore);
            }
        });
    }
}
