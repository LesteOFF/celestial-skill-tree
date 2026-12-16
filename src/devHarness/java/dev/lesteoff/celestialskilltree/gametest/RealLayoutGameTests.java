package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeRules;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.progression.Holdings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class RealLayoutGameTests {
    private static final String HIDDEN = "celestialskilltree:hidden";
    private static final double SAME_RING = 100;
    private static final String COLONIST = "celestialskilltree:colonist";
    private static final int MIN_MINORS_BETWEEN = 2;
    private static final String ARC_SLOT = "/arc_";
    private static final int MOVED_SHARE_ALLOWED = 5;
    private static final long VISUAL_QA_SEED = 20261006L;
    private static final double MIN_GATE_SPACING = 200;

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
        for (long seed : ShapeGameTests.SEEDS) {
            TreeGenerator.Result first = RealTree.generate(catalog, seed, TreeDraw.EMPTY);
            SkillGraphSnapshot graph = first.graph().orElseThrow(() -> new IllegalStateException("seed " + seed + ": " + first.report().errors()));
            List<String> problems = new ArrayList<>(layoutProblems(graph));
            first.report().warnings().stream().filter(issue -> issue.message().contains("left out")).forEach(issue -> problems.add(issue.toString()));
            scenario.check(problems.isEmpty(), "seed " + seed + ": " + problems.stream().limit(6).toList());
            String again = RealTree.graph(catalog, seed).fingerprint();
            scenario.check(graph.fingerprint().equals(again), "seed " + seed + " gives the same tree twice");
        }
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void realCatalogWithoutModsPassesEveryLayoutRule(GameTestHelper helper) {
        Scenario.run(helper, scenario -> eachSeed(scenario, RealTree.NO_MODS));
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void realCatalogWithEveryModPassesEveryLayoutRule(GameTestHelper helper) {
        Scenario.run(helper, scenario -> eachSeed(scenario, RealTree.EVERY_MOD));
    }

    @GameTest(template = Scenario.EMPTY)
    public static void modsArrivingKeepMostArcNotablesInTheirSlot(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            long seed = ShapeGameTests.SEEDS.get(3);
            TreeGenerator.Result plain = RealTree.generate(RealTree.catalog(scenario.server(), RealTree.NO_MODS), seed, TreeDraw.EMPTY);
            TreeGenerator.Result modded = RealTree.generate(RealTree.catalog(scenario.server(), RealTree.COLONIST_MODS), seed, plain.draw());
            Map<String, String> before = notableSlots(plain.draw());
            Map<String, String> after = notableSlots(modded.draw());
            List<String> moved = before.keySet().stream().filter(after::containsKey).filter(notable -> before.get(notable).contains(ARC_SLOT))
                    .filter(notable -> !after.get(notable).equals(before.get(notable)))
                    .map(notable -> notable + " " + before.get(notable) + " -> " + after.get(notable)).toList();
            scenario.check(!before.isEmpty(), "the colonist has notables without mods");
            long onArcs = before.values().stream().filter(slot -> slot.contains(ARC_SLOT)).count();
            scenario.check(moved.size() * MOVED_SHARE_ALLOWED <= onArcs, "too many colonist arc notables changed slot when mods arrived: " + moved);
        });
    }

    private static Map<String, String> notableSlots(TreeDraw draw) {
        Map<String, String> slots = new HashMap<>();
        draw.of(COLONIST).ifPresent(colonist -> colonist.placements().forEach((slot, placement) ->
                placement.notable().ifPresent(notable -> slots.put(placement.theme().orElse("") + "/" + notable, slot))));
        return slots;
    }

    @GameTest(template = Scenario.EMPTY)
    public static void theVisualQaWorldPassesEveryLayoutRule(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            List<String> problems = layoutProblems(RealTree.graph(RealTree.loaded(scenario.server()), VISUAL_QA_SEED));
            scenario.check(problems.isEmpty(), "visual QA world: " + problems.stream().limit(6).toList());
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void smallCatalogWithFewThemesStillFillsEverySlot(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Map<String, JsonElement> themes = CatalogFixtures.sampleThemes(3, "hole");
            themes.put(CatalogFixtures.THEME + "_bare", CatalogFixtures.themeWith());
            CatalogParser.Outcome outcome = CatalogFixtures.parseMany(CatalogFixtures.classFile(), themes);
            TreeGenerator.Result result = RealTree.generate(outcome.catalog().orElseThrow(), 11L, TreeDraw.EMPTY);
            scenario.check(result.graph().isPresent(), "a small class still generates: " + result.report().errors());
            result.graph().ifPresent(graph -> scenario.check(layoutProblems(graph).isEmpty(), "small layout: " + layoutProblems(graph)));
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void exportWritesEveryNodeAndLink(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = SkillTreeManager.graph().orElseThrow();
            try {
                LayoutExport.write(graph, LayoutExport.TARGET);
                JsonObject written = JsonParser.parseString(Files.readString(LayoutExport.TARGET)).getAsJsonObject();
                scenario.same(graph.nodes().size(), written.getAsJsonArray("nodes").size(), "exported nodes");
                scenario.same(graph.connections().size(), written.getAsJsonArray("links").size(), "exported links");
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void blackHoleLearnedFromOneSideSealsTheOtherAndNotTheStair(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = RealTree.graph(RealTree.loaded(scenario.server()), ShapeGameTests.SEEDS.get(1));
            SkillNodeDefinition gate = graph.nodes().values().stream()
                    .filter(node -> node.sector().equals(COLONIST) && node.traits().amplifiesNeighbours())
                    .min(Comparator.comparingDouble(node -> radius(node.position()))).orElseThrow();
            List<String> sides = RealTree.ringNeighbours(graph, gate.id());
            String stair = graph.neighbours(gate.id()).stream().filter(id -> !sides.contains(id)).findFirst().orElseThrow();
            Holdings held = Holdings.of(graph, MiniGraph.holding(sides.get(0), gate.id()));
            scenario.check(held.amplifierSealing(sides.get(1)).isPresent(), "the other side of the gate is sealed");
            scenario.check(held.amplifierSealing(stair).isEmpty(), "the stair above the gate stays open");
        });
    }
}
