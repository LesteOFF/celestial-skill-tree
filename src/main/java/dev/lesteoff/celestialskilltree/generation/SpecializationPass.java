package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.graph.*;

import java.util.*;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

public final class SpecializationPass {
    private record Evaluation(SpecializationMetrics metrics, Map<String, Integer> notableCosts) {
    }

    private record Proposal(SpecializationProfile profile, ClassDraw draw, List<Set<String>> alternatives) {
        Evaluation evaluate(SkillGraphSnapshot graph) {
            String sector = profile.classId();
            String root = sector + CatalogEntryParser.HUB_SUFFIX;
            var minors = SpecializationMetrics.minorIds(graph, sector, profile.themes());
            var notables = SpecializationMetrics.notableIds(profile.notables().orElseThrow());
            var targets = graph.nodes().values().stream().filter(n -> n.sector().equals(sector) && n.type() == NodeType.NOTABLE)
                    .map(SkillNodeDefinition::id);
            var costs = SpecializationMetrics.costs(graph, root, Stream.concat(targets, minors.stream()));
            var metrics = SpecializationMetrics.measure(graph, minors, notables, costs);
            minors.forEach(costs::remove);
            return new Evaluation(metrics, costs);
        }

        boolean accepted(Evaluation base, SkillGraphSnapshot graph) {
            var next = evaluate(graph);
            return next.metrics().improves(base.metrics(), profile.classId().equals("celestialskilltree:colonist"))
                    && preserves(base.notableCosts(), next.notableCosts(), alternatives);
        }
    }

    private SpecializationPass() {
    }

    public static boolean preserves(Map<String, Integer> before, Map<String, Integer> after, List<Set<String>> alternatives) {
        return after.keySet().containsAll(before.keySet()) && alternatives.stream()
                .allMatch(ids -> !inWindow(ids, before) || inWindow(ids, after));
    }

    private static boolean inWindow(Set<String> ids, Map<String, Integer> costs) {
        return ids.stream().anyMatch(id -> costs.getOrDefault(id, Integer.MAX_VALUE) <= SpecializationMetrics.WINDOW);
    }

    static TreeDraw apply(String treeId, Catalog catalog, List<ClassPool> pools, TreeShape shape, TreeDraw base, long seed,
                          ValidationReport report, UnaryOperator<SkillGraphSnapshot> price) {
        List<ClassDraw> covered = new ArrayList<>();
        Map<String, Proposal> proposals = new TreeMap<>();
        for (ClassShape sector : shape.classes()) {
            ClassPool pool = pools.get(sector.index());
            String id = pool.definition().id();
            ClassDraw original = base.of(id).orElseThrow();
            Set<String> locked = base.shortcutClass().filter(id::equals).map(ignored -> TreeAssembler.shortcutInnerSlot(sector, original))
                    .map(slot -> Set.of(slot.key())).orElse(Set.of());
            var slots = new SectorSlots(sector, original, locked, shape.links());
            var coverage = SectorCoverage.cover(pool, slots, catalog.rules());
            var candidate = SpecializationPicker.pick(pool, catalog, seed);
            covered.add(candidate.isPresent() ? coverage.draw() : original);
            if (!coverage.feasible()) {
                report.warn("skill_classes/" + id, "", "insufficient slots or fixed copies above cap; missing " + coverage.missing()
                        + ", excess " + slots.counts.entrySet().stream().filter(e -> e.getValue() > catalog.rules().maxCopiesPerSkill()).toList());
                if (!coverage.missing().isEmpty()) continue;
            }
            candidate.ifPresent(profile -> {
                var draw = SectorSpecializer.propose(pool, sector, slots, profile, catalog.rules(), seed);
                var alternatives = SpecializationPicker.eligible(pool, catalog).stream().filter(other -> !other.id().equals(profile.id()))
                        .map(other -> SpecializationMetrics.notableIds(other.notables().orElseThrow())).toList();
                if (!draw.equals(coverage.draw())) proposals.put(id, new Proposal(profile, draw, alternatives));
            });
        }
        TreeDraw baseline = new TreeDraw(List.copyOf(covered), base.shortcutClass(), base.star());
        if (proposals.isEmpty() && baseline.equals(base)) return base;
        var initial = snapshot(treeId, pools, shape, baseline).map(price);
        if (initial.isEmpty()) return base;
        Map<String, Evaluation> reference = new HashMap<>();
        proposals.forEach((id, proposal) -> reference.put(id, proposal.evaluate(initial.get())));
        while (!proposals.isEmpty()) {
            var classes = covered.stream().map(draw -> proposals.containsKey(draw.classId())
                    ? proposals.get(draw.classId()).draw() : draw).toList();
            TreeDraw combined = new TreeDraw(classes, base.shortcutClass(), base.star());
            var graph = snapshot(treeId, pools, shape, combined).map(price);
            if (graph.isEmpty()) return baseline;
            if (!proposals.entrySet().removeIf(entry -> !entry.getValue().accepted(reference.get(entry.getKey()), graph.get()))) {
                Map<String, SpecializationDraw> accepted = new TreeMap<>();
                proposals.forEach((id, proposal) -> accepted.put(id, SpecializationDraw.of(proposal.profile())));
                return new TreeDraw(classes, base.shortcutClass(), base.star(), Map.copyOf(accepted));
            }
        }
        return baseline;
    }

    private static Optional<SkillGraphSnapshot> snapshot(String treeId, List<ClassPool> pools, TreeShape shape, TreeDraw draw) {
        var report = new ValidationReport();
        var assembled = TreeAssembler.assemble(treeId, pools, shape, draw, report);
        if (report.hasErrors()) return Optional.empty();
        var graph = new SkillGraphSnapshot(treeId, assembled.nodes(), assembled.connections(), assembled.sectors(), assembled.groups());
        return new GraphValidator().validate(graph).hasErrors() ? Optional.empty() : Optional.of(graph);
    }
}
