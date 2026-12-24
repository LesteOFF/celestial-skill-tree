package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.*;
import dev.lesteoff.celestialskilltree.graph.*;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.*;

@PrefixGameTestTemplate(false)
public final class SpecializationDrawGameTests {
    private static ClassPool sample(Scenario scenario) {
        var pool = ClassPool.select(RealTree.catalog(scenario.server(), RealTree.NO_MODS)).getFirst();
        var themes = List.of("a", "b", "c").stream().map(id -> new ThemeDefinition(id, pool.definition().id(), 1,
                pool.themes().getFirst().minor(), List.of())).toList();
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
        return new ClassShape(0, slot("hub"), List.of(), List.of(arc), List.of(arc.getFirst()), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of());
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void specializationRespectsItsLimits(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            coveragePrecedesExtraCopies(scenario);
            extraCopiesStopAtSeven(scenario);
            neverFundsAnExtraCopyWithTheLastOne(scenario);
            shortcutAndGateNeighboursStayFixed(scenario);
            saturatedSectorKeepsOnlyUnavoidableExcess(scenario);
        });
    }

    private static void coveragePrecedesExtraCopies(Scenario scenario) {
        var base = draw("aab");
        base.placements().put("tip", TreeDraw.Placement.notable("c", "special"));
        var result = SectorCoverage.cover(sample(scenario), shape(3), base, TreeRules.DEFAULT, Set.of("s0"));
        scenario.check(result.feasible(), "coverage feasible");
        scenario.same(TreeDraw.Placement.minor("c"), result.draw().placements().get("s1"), "missing common");
        scenario.same(base.placements().get("tip"), result.draw().placements().get("tip"), "notable retained");
    }

    private static SpecializationProfile profile() {
        return new SpecializationProfile("pack:test", "sample", "k", "d", List.of("a"), Optional.of(List.of("a/n")), false);
    }

    private static void extraCopiesStopAtSeven(Scenario scenario) {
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
    }

    private static void neverFundsAnExtraCopyWithTheLastOne(Scenario scenario) {
        var base = draw("abc");
        scenario.same(base, SectorSpecializer.propose(sample(scenario), shape(3), base, profile(), TreeRules.DEFAULT, 0, Set.of()), "last copy");
    }

    private static void shortcutAndGateNeighboursStayFixed(Scenario scenario) {
        var arc = shape(7);
        var shape = new ClassShape(0, arc.hub(), arc.inner(), arc.arcs(), arc.arrivals(), List.of(slot("gate")), List.of(1),
                List.of(), List.of(), List.of(), List.of());
        var base = draw("bcbbcba");
        var result = SectorSpecializer.propose(sample(scenario), shape, base, profile(), TreeRules.DEFAULT, 0, Set.of("s0"));
        for (String key : List.of("s0", "s1", "s4")) {
            scenario.same(base.placements().get(key), result.placements().get(key), "protected " + key);
        }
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

    private static void saturatedSectorKeepsOnlyUnavoidableExcess(Scenario scenario) {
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
            int averageCeiling = Math.ceilDiv(skills, identities);
            for (var placement : new HashSet<>(sector.placements().values())) {
                if (placement.role() != TreeDraw.Role.MINOR) continue;
                int cap = profile != null && profile.themes().contains(placement.theme().orElseThrow()) ? 7 : 5;
                int prior = Collections.frequency(original.placements().values(), placement);
                int now = Collections.frequency(sector.placements().values(), placement);
                scenario.check(now <= Math.max(cap, averageCeiling), "avoidable excess " + placement + " was " + prior);
            }
        }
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
}
