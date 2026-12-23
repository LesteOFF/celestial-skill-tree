package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeRules;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;

@PrefixGameTestTemplate(false)
public final class RealLayoutGameTests {
    private static final String HIDDEN = "celestialskilltree:hidden";
    private static final double SAME_RING = 100;
    private static final int MIN_MINORS_BETWEEN = 2;
    private static final double MIN_GATE_SPACING = 200;

    static final List<Long> SEEDS = LongStream.rangeClosed(0, 20).map(seed -> seed * 7_919L).boxed().toList();

    private RealLayoutGameTests() {
    }

    private static List<SkillNodeDefinition> visible(SkillGraphSnapshot graph) {
        return graph.nodes().values().stream().filter(node -> !node.sector().equals(HIDDEN)).toList();
    }

    private static double radius(Vec2 point) {
        return Math.hypot(point.x(), point.y());
    }

    static List<String> layoutProblems(SkillGraphSnapshot graph) {
        List<String> problems = new ArrayList<>();
        Map<String, Vec2> positions = new HashMap<>();
        visible(graph).forEach(node -> positions.put(node.id(), node.position()));
        List<LayoutRules.Edge> drawn = graph.connections().stream().filter(connection -> !connection.isPortal())
                .map(connection -> new LayoutRules.Edge(connection.a(), connection.b())).toList();
        List<LayoutRules.Edge> walkable = graph.connections().stream()
                .map(connection -> new LayoutRules.Edge(connection.a(), connection.b())).toList();
        problems.addAll(LayoutRules.tooClose(positions).stream().map(found -> "too close: " + found).toList());
        problems.addAll(LayoutRules.linksOverNodes(positions, drawn).stream().map(found -> "link over node: " + found).toList());
        for (String root : graph.roots()) {
            Set<String> reached = LayoutRules.reachable(root, walkable);
            positions.keySet().stream().filter(id -> !reached.contains(id)).findFirst()
                    .ifPresent(id -> problems.add(id + " unreachable from " + root));
        }
        for (SkillConnection ring : graph.connections().stream().filter(SkillConnection::isRing).toList()) {
            double gap = Math.abs(radius(positions.get(ring.a())) - radius(positions.get(ring.b())));
            if (gap > SAME_RING) {
                problems.add("ring style on a link between levels: " + ring.a() + " " + ring.b());
            }
        }
        problems.addAll(bigNodesWithoutTwoMinorsBetween(graph).stream().map(pair -> "fewer than two minors between " + pair).toList());
        problems.addAll(gatesTooClose(graph).stream().map(pair -> "gates too close: " + pair).toList());
        Map<String, Long> rings = ringsBySector(graph);
        if (rings.values().stream().distinct().count() > 1) {
            problems.add("sectors with different ring counts: " + rings);
        }
        Map<String, List<SkillNodeDefinition>> bySector = visible(graph).stream().collect(Collectors.groupingBy(SkillNodeDefinition::sector));
        bySector.forEach((sector, nodes) -> {
            long gates = nodes.stream().filter(node -> node.traits().amplifiesNeighbours()).count();
            long skills = nodes.stream().filter(node -> node.type() != NodeType.PORTAL).count();
            if (gates < 2) {
                problems.add(sector + " has " + gates + " gates");
            }
            if (skills > TreeRules.MAX_NODES_PER_CLASS) {
                problems.add(sector + " has " + skills + " skills");
            }
            nodes.stream().filter(node -> node.traits().amplifiesNeighbours()).forEach(gate -> {
                List<String> sides = RealTree.ringNeighbours(graph, gate.id());
                if (sides.size() != 2) {
                    problems.add(gate.id() + " does not have two ring neighbours");
                }
                sides.stream().filter(side -> graph.nodes().get(side).type() == NodeType.MINOR)
                        .forEach(side -> problems.add(gate.id() + " has a minor beside it: " + side));
            });
        });
        return problems;
    }

    private static boolean isBig(SkillNodeDefinition node) {
        return (node.type() == NodeType.NOTABLE || node.type() == NodeType.MAJOR) && !node.traits().amplifiesNeighbours();
    }

    static List<String> bigNodesWithoutTwoMinorsBetween(SkillGraphSnapshot graph) {
        List<String> pairs = new ArrayList<>();
        for (SkillNodeDefinition start : graph.nodes().values().stream().filter(RealLayoutGameTests::isBig).toList()) {
            Set<String> seen = new HashSet<>(Set.of(start.id()));
            List<String> frontier = List.of(start.id());
            for (int step = 1; step <= MIN_MINORS_BETWEEN; step++) {
                List<String> next = new ArrayList<>();
                for (String id : frontier) {
                    for (String neighbour : graph.neighbours(id)) {
                        SkillNodeDefinition node = graph.nodes().get(neighbour);
                        if (!seen.add(neighbour) || node.traits().amplifiesNeighbours() || node.type() == NodeType.PORTAL) {
                            continue;
                        }
                        if (isBig(node)) {
                            if (start.id().compareTo(neighbour) < 0) {
                                pairs.add(start.id() + " " + neighbour);
                            }
                            continue;
                        }
                        next.add(neighbour);
                    }
                }
                frontier = next;
            }
        }
        return pairs;
    }

    static Map<String, Long> ringsBySector(SkillGraphSnapshot graph) {
        Map<String, Set<Long>> radii = new HashMap<>();
        graph.connections().stream().filter(SkillConnection::isRing).flatMap(ring -> Stream.of(ring.a(), ring.b()))
                .map(id -> graph.nodes().get(id)).filter(node -> !node.traits().amplifiesNeighbours())
                .forEach(node -> radii.computeIfAbsent(node.sector(), sector -> new HashSet<>()).add(Math.round(radius(node.position()) / SAME_RING)));
        Map<String, Long> rings = new HashMap<>();
        radii.forEach((sector, found) -> rings.put(sector, (long) found.size()));
        return rings;
    }

    static List<String> gatesTooClose(SkillGraphSnapshot graph) {
        List<SkillNodeDefinition> gates = visible(graph).stream().filter(node -> node.traits().amplifiesNeighbours()).toList();
        List<String> pairs = new ArrayList<>();
        for (int first = 0; first < gates.size(); first++) {
            for (int second = first + 1; second < gates.size(); second++) {
                if (gates.get(first).position().distanceTo(gates.get(second).position()) < MIN_GATE_SPACING) {
                    pairs.add(gates.get(first).id() + " " + gates.get(second).id());
                }
            }
        }
        return pairs;
    }

    private static void eachSeed(Scenario scenario, Predicate<String> mods) {
        Catalog catalog = RealTree.catalog(scenario.server(), mods);
        for (long seed : SEEDS) {
            TreeGenerator.Result first = RealTree.generate(catalog, seed, TreeDraw.EMPTY);
            SkillGraphSnapshot graph = first.graph().orElseThrow(() -> new IllegalStateException("seed " + seed + ": " + first.report().errors()));
            List<String> problems = new ArrayList<>(layoutProblems(graph));
            first.report().warnings().stream().filter(issue -> issue.message().contains("left out")).forEach(issue -> problems.add(issue.toString()));
            scenario.check(problems.isEmpty(), "seed " + seed + ": " + problems.stream().limit(6).toList());
            String again = RealTree.graph(catalog, seed).fingerprint();
            scenario.check(graph.fingerprint().equals(again), "seed " + seed + " gives the same tree twice");
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void realCatalogWithoutModsPassesEveryLayoutRule(GameTestHelper helper) {
        Scenario.run(helper, scenario -> eachSeed(scenario, RealTree.NO_MODS));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void realCatalogWithEveryModPassesEveryLayoutRule(GameTestHelper helper) {
        Scenario.run(helper, scenario -> eachSeed(scenario, RealTree.EVERY_MOD));
    }
}
