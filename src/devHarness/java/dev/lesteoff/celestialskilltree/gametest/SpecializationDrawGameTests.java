package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.generation.*;
import dev.lesteoff.celestialskilltree.graph.*;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.*;

@PrefixGameTestTemplate(false)
public final class SpecializationDrawGameTests {
    private static ClassPool sample(Scenario scenario) {
        var pool = ClassPool.select(RealTree.catalog(scenario.server(), RealTree.NO_MODS)).get(0);
        var themes = List.of("a", "b", "c").stream().map(id -> new ThemeDefinition(id, pool.definition().id(), 1,
                pool.themes().get(0).minor(), List.of())).toList();
        return new ClassPool(pool.definition(), themes, List.of(), List.of(), List.of());
    }

    private static TreeDraw.ClassDraw draw(String sequence) {
        var slots = new TreeMap<String, TreeDraw.Placement>();
        for (int i = 0; i < sequence.length(); i++) {
            slots.put("s" + i, TreeDraw.Placement.minor(sequence.substring(i, i + 1)));
        }
        return new TreeDraw.ClassDraw("sample", slots, List.of());
    }

    private static Slot slot(String id) {
        return new Slot(id, SlotKind.ARC, new Vec2(0, 0));
    }

    private static ClassShape shape(int size) {
        var arc = java.util.stream.IntStream.range(0, size).mapToObj(i -> slot("s" + i)).toList();
        return new ClassShape(0, slot("hub"), List.of(), List.of(arc), List.of(arc.get(0)), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of());
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void coveragePrecedesExtraCopies(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var base = draw("aab");
            base.placements().put("tip", TreeDraw.Placement.notable("c", "special"));
            var result = SectorCoverage.cover(sample(scenario), shape(3), base, TreeRules.DEFAULT, Set.of("s0"));
            scenario.check(result.feasible(), "coverage feasible");
            scenario.same(TreeDraw.Placement.minor("c"), result.draw().placements().get("s1"), "missing common");
            scenario.same(base.placements().get("tip"), result.draw().placements().get("tip"), "notable retained");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void lockedMoonCountsAgainstCap(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var arc = shape(5);
            var moon = new ClassShape.Moon(0, slot("s2"), List.of(slot("s0"), slot("s1"), slot("tip")));
            var shape = new ClassShape(0, arc.hub(), arc.inner(), arc.arcs(), arc.arrivals(), arc.gates(), arc.gateEdges(),
                    List.of(moon), arc.stairs(), arc.keystones(), arc.portals());
            var rules = new TreeRules(100, 10, 4, 2, true, true);
            var result = SectorCoverage.cover(sample(scenario), shape, draw("aaabc"), rules, Set.of());
            scenario.check(result.feasible(), "free excess");
            scenario.same(2, Collections.frequency(new ArrayList<>(result.draw().placements().values()), TreeDraw.Placement.minor("a")), "cap");
            scenario.check(!SectorCoverage.cover(sample(scenario), shape, draw("aaabc"), rules, Set.of("s2")).feasible(), "locked excess");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void tinySectorReportsExactLoss(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var result = SectorCoverage.cover(sample(scenario), shape(2), draw("aa"), TreeRules.DEFAULT, Set.of());
            scenario.check(!result.feasible(), "two slots");
            scenario.same(List.of("c"), result.missing(), "exact loss");
            scenario.same(2, new HashSet<>(result.draw().placements().values()).size(), "maximum coverage");
        });
    }

    private static SpecializationProfile profile() {
        return new SpecializationProfile("pack:test", "sample", "k", "d", List.of("a"), Optional.of(List.of("a/n")), false);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void extraCopiesStopAtSeven(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var pool = sample(scenario);
            var base = draw("abacabacabcbcbc");
            for (int cap : List.of(6, 7, 8)) {
                var result = SectorSpecializer.propose(pool, shape(15), base, profile(),
                        new TreeRules(100, 10, 4, 5, true, true, cap), 123, Set.of());
                scenario.same(Math.min(7, cap), Collections.frequency(new ArrayList<>(result.placements().values()), TreeDraw.Placement.minor("a")), "cap");
                for (int i = 1; i < 15; i++) {
                    scenario.check(!result.placements().get("s" + i).equals(result.placements().get("s" + (i - 1))), "new repeat");
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void neverFundsAnExtraCopyWithTheLastOne(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var base = draw("abc");
            scenario.same(base, SectorSpecializer.propose(sample(scenario), shape(3), base, profile(), TreeRules.DEFAULT, 0, Set.of()), "last copy");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sameTierSwapKeepsMoonTogether(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var pool = sample(scenario);
            var themes = pool.themes().stream().map(theme -> new ThemeDefinition(theme.id(), theme.classId(), 1, theme.minor(),
                    List.of(new NotableDefinition("n", theme.minor(), 1, dev.lesteoff.celestialskilltree.graph.NodeTraits.NONE,
                            dev.lesteoff.celestialskilltree.graph.NodeType.NOTABLE, 2)))).toList();
            var near = new ClassShape.Moon(0, slot("s0"), List.of(slot("b1"), slot("b2"), slot("b3")));
            var far = new ClassShape.Moon(0, slot("s5"), List.of(slot("a1"), slot("a2"), slot("a3")));
            var arc = shape(6);
            var shape = new ClassShape(0, arc.hub(), arc.inner(), arc.arcs(), arc.arrivals(), List.of(), List.of(),
                    List.of(near, far), List.of(), List.of(), List.of());
            var base = draw("cccccc");
            for (var id : List.of("a", "b")) {
                base.placements().put(id + "1", TreeDraw.Placement.minor(id));
                base.placements().put(id + "2", TreeDraw.Placement.minor(id));
                base.placements().put(id + "3", TreeDraw.Placement.notable(id, "n"));
            }
            var result = SectorSpecializer.propose(new ClassPool(pool.definition(), themes, List.of(), List.of(), List.of()),
                    shape, base, profile(), TreeRules.DEFAULT, 0, base.placements().keySet().stream().filter(k -> k.startsWith("s")).collect(java.util.stream.Collectors.toSet()));
            for (int i = 1; i <= 3; i++) {
                scenario.same(base.placements().get("a" + i), result.placements().get("b" + i), "near");
                scenario.same(base.placements().get("b" + i), result.placements().get("a" + i), "far");
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void shortcutAndGateNeighboursStayFixed(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var arc = shape(7);
            var shape = new ClassShape(0, arc.hub(), arc.inner(), arc.arcs(), arc.arrivals(), List.of(slot("gate")), List.of(1),
                    List.of(), List.of(), List.of(), List.of());
            var base = draw("bcbbcba");
            var result = SectorSpecializer.propose(sample(scenario), shape, base, profile(), TreeRules.DEFAULT, 0, Set.of("s0"));
            for (String key : List.of("s0", "s1", "s4")) {
                scenario.same(base.placements().get(key), result.placements().get(key), "protected " + key);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void twoSignalsRequired(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var before = new SpecializationMetrics(4, OptionalInt.of(20), 1);
            scenario.check(!new SpecializationMetrics(6, OptionalInt.of(20), 1).improves(before, false), "copies alone");
            scenario.check(new SpecializationMetrics(6, OptionalInt.of(19), 1).improves(before, false), "copies and cost");
            scenario.check(new SpecializationMetrics(4, OptionalInt.of(15), 2).improves(before, false), "cost and variety");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void anglerNeedsFishingNotable(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var before = new SpecializationMetrics(4, OptionalInt.of(20), 1);
            scenario.check(!new SpecializationMetrics(6, OptionalInt.empty(), 3).improves(before, true), "no fishing notable");
            scenario.check(!new SpecializationMetrics(6, OptionalInt.of(20), 3).improves(before, true), "no gain beyond window");
            var original = RealTree.graph(RealTree.catalog(scenario.server(), RealTree.NO_MODS), 42);
            String root = "celestialskilltree:colonist/hub";
            String id = "celestialskilltree:colonist/quick_reel";
            var edge = new SkillConnection("edge", root, id, false, "", List.of(), false, Optional.empty());
            var graph = new SkillGraphSnapshot(RealTree.TREE, List.of(original.nodes().get(root), original.nodes().get(id)),
                    List.of(edge), List.of(), List.of());
            for (int cost : List.of(15, 16)) {
                var priced = SkillTreeManager.withCostOverrides(graph, Map.of(NodeType.NOTABLE, cost));
                var metric = SpecializationMetrics.measure(priced, root, Set.of(), Set.of(id, "unreachable"));
                scenario.same(OptionalInt.of(cost), metric.firstNotableCost(), "effective price");
                scenario.same(cost == 15 ? 1 : 0, metric.distinctThemesWithin15(), "window");
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void keepsOtherActivitiesReachable(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var before = Map.of("fish", 12, "chef", 15, "other", 25);
            scenario.check(!SpecializationPass.preserves(before, Map.of("fish", 9, "chef", 16, "other", 25), List.of(Set.of("chef", "other"))), "last option");
            scenario.check(SpecializationPass.preserves(before, Map.of("fish", 9, "chef", 16, "other", 15), List.of(Set.of("chef", "other"))), "alternative");
            scenario.check(!SpecializationPass.preserves(before, Map.of("fish", 9, "chef", 13), List.of()), "lost route");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void noBenefitKeepsCoveredDraw(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var real = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            var catalog = new Catalog(real.classes(), real.themes(), real.keystones(), real.legendaries(),
                    new TreeRules(100, 10, 4, 5, false, true), real.specializations());
            var extras = new TreeExtras(true, true, true);
            var first = TreeGenerator.generate(RealTree.TREE, catalog, 1, TreeDraw.EMPTY, TreeLimits.NONE, TreeLayout.SEEDED, extras);
            var second = TreeGenerator.generate(RealTree.TREE, catalog, 2, TreeDraw.EMPTY, TreeLimits.NONE, TreeLayout.SEEDED, extras);
            scenario.same(first.draw(), second.draw(), "shared seed");
            var neutral = new Catalog(real.classes(), real.themes(), real.keystones(), real.legendaries(), real.rules());
            scenario.same(RealTree.generate(neutral, 42, TreeDraw.EMPTY).draw(), TreeGenerator.generate(RealTree.TREE, neutral, 42,
                    TreeDraw.EMPTY, TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(false, false, true)).draw(), "no profile");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void saturatedSectorKeepsOnlyUnavoidableExcess(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            var before = RealTree.generate(catalog, 8472931, TreeDraw.EMPTY).draw();
            var after = TreeGenerator.generate(RealTree.TREE, catalog, 8472931, TreeDraw.EMPTY, TreeLimits.NONE,
                    TreeLayout.SEEDED, new TreeExtras(false, false, true)).draw();
            scenario.check(!after.specializations().isEmpty(), "full tree still favors accessible skills");
            for (var sector : after.classes()) {
                var original = before.of(sector.classId()).orElseThrow();
                scenario.same(original.placements().keySet(), sector.placements().keySet(), "fixed geometry");
                var profile = after.specializations().get(sector.classId());
                int skills = (int) sector.placements().values().stream().filter(p -> p.role() == TreeDraw.Role.MINOR).count();
                int identities = catalog.themesOf(sector.classId()).size() + 1;
                int averageCeiling = Mth.positiveCeilDiv(skills, identities);
                for (var placement : new HashSet<>(sector.placements().values())) {
                    if (placement.role() != TreeDraw.Role.MINOR) continue;
                    int cap = profile != null && profile.themes().contains(placement.theme().orElseThrow()) ? 7 : 5;
                    int prior = Collections.frequency(original.placements().values(), placement);
                    int now = Collections.frequency(sector.placements().values(), placement);
                    scenario.check(now <= Math.max(cap, averageCeiling), "avoidable excess " + placement + " was " + prior);
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void overflowIsSharedEvenly(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var pool = sample(scenario);
            var base = draw("aaaaaaaaaaaabbbccccc");
            for (int i = 0; i < 5; i++) base.placements().put("t" + i, TreeDraw.Placement.minor(TreeDraw.TRUNK_SKILL));
            var covered = SectorCoverage.cover(pool, shape(20), base, TreeRules.DEFAULT, Set.of());
            var counts = new ArrayList<Integer>();
            for (var id : List.of("a", "b", "c", TreeDraw.TRUNK_SKILL)) {
                counts.add(Collections.frequency(covered.draw().placements().values(), TreeDraw.Placement.minor(id)));
            }
            scenario.check(Collections.max(counts) - Collections.min(counts) <= 1, "balanced excess " + counts);
            var result = SectorSpecializer.propose(pool, shape(20), covered.draw(), profile(), TreeRules.DEFAULT, 1, Set.of());
            scenario.check(Collections.frequency(result.placements().values(), TreeDraw.Placement.minor("a")) >= 7, "priority");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void referenceSeedsPreserveVariety(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            Map<String, Set<String>> seen = new TreeMap<>();
            for (String name : List.of("Velthorn", "Frostspire", "8472931", "Emberveil", "630184")) {
                compare(scenario, catalog, name, seen);
            }
            for (int i = 1; i <= 100 && !contrasting(seen); i++) {
                compare(scenario, catalog, Integer.toString(i), seen);
            }
            scenario.check(contrasting(seen), "Guardian and Farmer contrast " + seen);
        });
    }

    private static boolean contrasting(Map<String, Set<String>> seen) {
        return List.of("guardian", "colonist").stream()
                .allMatch(id -> seen.getOrDefault("celestialskilltree:" + id, Set.of()).size() >= 2);
    }

    private static void compare(Scenario scenario, Catalog catalog, String name, Map<String, Set<String>> seen) {
        long seed = WorldOptions.parseSeed(name).orElseThrow();
        long start = System.nanoTime();
        var base = RealTree.reference(catalog, seed, false, graph -> graph);
        long middle = System.nanoTime();
        var priced = new ArrayList<SkillGraphSnapshot>();
        var result = RealTree.reference(catalog, seed, true, graph -> {
            priced.add(graph);
            return graph;
        });
        long end = System.nanoTime();
        var repeat = RealTree.reference(catalog, seed, true, graph -> graph);
        var original = base.graph().orElseThrow();
        var covered = priced.isEmpty() ? original : priced.get(0);
        var graph = result.graph().orElseThrow();
        scenario.check(result.draw().equals(repeat.draw()), "draw " + name);
        scenario.same(graph.fingerprint(), repeat.graph().orElseThrow().fingerprint(), "graph " + name);
        scenario.same(base.draw().star(), result.draw().star(), "star");
        scenario.same(base.draw().shortcutClass(), result.draw().shortcutClass(), "shortcut");
        scenario.check(edges(original).equals(edges(graph)), "geometry " + name);
        scenario.check(repeatedEdges(original).containsAll(repeatedEdges(graph)), "new identical neighbours " + name);
        for (var entry : base.draw().classes()) {
            var updated = result.draw().of(entry.classId()).orElseThrow();
            scenario.same(entry.legendaries(), updated.legendaries(), "legendaries");
            scenario.same(entry.keystones(), updated.keystones(), "keystones");
        }
        for (var node : original.nodes().values()) {
            if (node.type() != NodeType.MINOR && node.type() != NodeType.NOTABLE) {
                scenario.same(node, graph.nodes().get(node.id()), "fixed skill");
            } else if (node.type() == NodeType.NOTABLE) {
                scenario.same(node, graph.nodes().get(node.id()).withPosition(node.position()), "notable identity");
            }
        }
        CelestialSkillTree.LOGGER.info("SEED {} {} {} {}", name, seed, (middle - start) / 1000000, (end - middle) / 1000000);
        for (var pool : ClassPool.select(catalog)) {
            String id = pool.definition().id();
            var accepted = result.draw().specializations().get(id);
            var profile = SpecializationPicker.pick(pool, catalog, seed).orElseThrow();
            if (accepted != null) {
                scenario.same(profile.id(), accepted.profileId(), "selected");
                seen.computeIfAbsent(id, key -> new TreeSet<>()).add(profile.id());
            }
            measure(scenario, name, pool, profile, "original", original);
            var baseline = measure(scenario, name, pool, profile, "covered", covered);
            var after = measure(scenario, name, pool, profile, accepted == null ? "neutral" : "accepted", graph);
            if (accepted != null) {
                scenario.check(after.improves(baseline, id.endsWith(":colonist")), "two gains " + name + id);
            }
        }
    }

    private static Set<String> repeatedEdges(SkillGraphSnapshot graph) {
        Set<String> repeated = new TreeSet<>();
        for (var edge : graph.connections()) {
            var a = graph.nodes().get(edge.a());
            var b = graph.nodes().get(edge.b());
            if (a.type() == NodeType.MINOR && b.type() == NodeType.MINOR && a.cluster().equals(b.cluster())) {
                repeated.add(a.position() + "/" + b.position());
            }
        }
        return repeated;
    }

    private static List<String> edges(SkillGraphSnapshot graph) {
        return graph.connections().stream().map(edge -> graph.nodes().get(edge.a()).position() + "/" +
                graph.nodes().get(edge.b()).position() + "/" + edge.style() + "/" + edge.bridge()).sorted().toList();
    }

    private static SpecializationMetrics measure(Scenario scenario, String seed, ClassPool pool, SpecializationProfile profile,
                                                  String stage, SkillGraphSnapshot graph) {
        String id = pool.definition().id();
        var counts = new TreeMap<String, Integer>();
        graph.nodes().values().stream().filter(n -> n.type() == NodeType.MINOR && n.sector().equals(id))
                .forEach(n -> counts.merge(n.cluster().equals(id) ? "trunk" : n.cluster().substring(id.length() + 1), 1, Integer::sum));
        var missing = pool.themes().stream().map(ThemeDefinition::id).filter(theme -> !counts.containsKey(theme.substring(id.length() + 1))).toList();
        var keys = pool.themes().stream().flatMap(theme -> theme.notables().stream().map(n -> theme.id() + "/" + n.id())).toList();
        var absent = SpecializationMetrics.notableIds(keys);
        absent.removeAll(graph.ids());
        var minors = SpecializationMetrics.minorIds(graph, id, profile.themes());
        var notables = SpecializationMetrics.notableIds(profile.notables().orElseThrow());
        var metrics = SpecializationMetrics.measure(graph, id + "/hub", minors, notables);
        long repeats = graph.connections().stream().filter(edge -> {
            var a = graph.nodes().get(edge.a());
            var b = graph.nodes().get(edge.b());
            return a.sector().equals(id) && a.type() == NodeType.MINOR && b.type() == NodeType.MINOR && a.cluster().equals(b.cluster());
        }).count();
        CelestialSkillTree.LOGGER.info("SECTOR {} {} {} {} {} {} {} {} {} {} {} {}", seed, profile.id(), stage,
                pool.themes().size(), keys.size(), metrics.copies(), metrics.firstNotableCost().orElse(-1),
                metrics.distinctThemesWithin15(), repeats, missing, absent, counts);
        scenario.check(missing.isEmpty() && absent.isEmpty(), "missing " + seed + id + missing + absent);
        return metrics;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void batchedCostsMatchIndividualRoutes(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var graph = RealTree.graph(RealTree.catalog(scenario.server(), RealTree.NO_MODS), 8472931);
            String root = "celestialskilltree:colonist/hub";
            var state = new dev.lesteoff.celestialskilltree.progression.PlayerSkillState();
            state.grantForEditor(root, true);
            var targets = graph.nodes().values().stream().filter(node -> node.sector().endsWith(":colonist"))
                    .map(SkillNodeDefinition::id).toList();
            var costs = PathFinder.validCosts(graph, state, targets);
            for (String id : targets) {
                var expected = PathFinder.route(graph, state, List.of(), id).filter(PathFinder.Route::valid).map(PathFinder.Route::cost);
                scenario.same(expected, Optional.ofNullable(costs.get(id)), id);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void fullSectorFavorsWithoutConcentratingExcess(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            var base = draw("abcxabcxabcxabcxabcxabcxb");
            base.placements().replaceAll((key, value) -> value.equals(TreeDraw.Placement.minor("x"))
                    ? TreeDraw.Placement.minor(TreeDraw.TRUNK_SKILL) : value);
            var proposed = SectorSpecializer.propose(sample(scenario), shape(25), base, profile(), TreeRules.DEFAULT, 0, Set.of());
            scenario.same(7, Collections.frequency(proposed.placements().values(), TreeDraw.Placement.minor("a")), "priority");
            scenario.same(6, Collections.frequency(proposed.placements().values(), TreeDraw.Placement.minor("b")), "avoid extra deficit");
        });
    }
}
