package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.GraphValidator;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class LayoutApplier {
    private static final String SOURCE = LayoutParser.SOURCE;

    private LayoutApplier() {
    }

    public static SkillGraphSnapshot apply(SkillGraphSnapshot generated, LayoutOverrides overrides, ValidationReport report) {
        if (overrides.isEmpty()) {
            return generated;
        }
        SkillGraphSnapshot changed = build(generated, overrides, report);
        ValidationReport validation = new GraphValidator().validate(changed);
        if (!validation.hasErrors()) {
            return changed;
        }
        culprits(generated, overrides).forEach(pair -> report.error(SOURCE, LayoutParser.REMOVED_LINKS,
                "removing the link " + pair + " leaves skills that cannot be reached"));
        validation.errors().forEach(issue -> report.error(SOURCE, "", "the layout breaks the tree, so it was not applied: " + issue));
        return generated;
    }

    private static SkillGraphSnapshot build(SkillGraphSnapshot generated, LayoutOverrides overrides, ValidationReport report) {
        Map<String, SkillNodeDefinition> nodes = new LinkedHashMap<>(generated.nodes());
        addLoose(generated, overrides, nodes, report);
        overrides.pins().forEach((id, position) -> {
            if (nodes.containsKey(id)) {
                nodes.put(id, nodes.get(id).withPosition(position));
            } else {
                report.warn(SOURCE, LayoutParser.PINS, "the pinned skill '" + id + "' is not in this tree, so its position is ignored");
            }
        });
        List<SkillConnection> connections = withoutRemoved(generated.connections(), overrides.removed(), report);
        overrides.added().forEach(link -> addLink(connections, nodes, link, report));
        return new SkillGraphSnapshot(generated.treeId(), nodes.values(), connections, generated.sectors(),
                List.copyOf(generated.exclusiveGroups().values()), generated.startView(), generated.images());
    }

    private static void addLoose(SkillGraphSnapshot generated, LayoutOverrides overrides, Map<String, SkillNodeDefinition> nodes,
                                 ValidationReport report) {
        for (SkillNodeDefinition node : overrides.loose()) {
            if (nodes.containsKey(node.id())) {
                report.warn(SOURCE, LayoutParser.LOOSE_NODES, "'" + node.id() + "' already exists in the tree, so the loose skill is ignored");
            } else if (generated.sectors().stream().noneMatch(sector -> sector.id().equals(node.sector()))) {
                report.warn(SOURCE, LayoutParser.LOOSE_NODES, "the class '" + node.sector() + "' of '" + node.id()
                        + "' is not in this tree, so the loose skill is ignored");
            } else {
                nodes.put(node.id(), node);
            }
        }
    }

    private static List<SkillConnection> withoutRemoved(List<SkillConnection> connections, List<LayoutOverrides.Pair> removed,
                                                        ValidationReport report) {
        List<SkillConnection> kept = new ArrayList<>(connections);
        for (LayoutOverrides.Pair pair : removed) {
            if (!kept.removeIf(connection -> pair.joins(connection.a(), connection.b()))) {
                report.warn(SOURCE, LayoutParser.REMOVED_LINKS, "the link " + pair + " is not in this tree, so removing it does nothing");
            }
        }
        return kept;
    }

    private static void addLink(List<SkillConnection> connections, Map<String, SkillNodeDefinition> nodes, LayoutOverrides.Link link,
                                ValidationReport report) {
        LayoutOverrides.Pair pair = new LayoutOverrides.Pair(link.a(), link.b());
        if (!nodes.containsKey(link.a()) || !nodes.containsKey(link.b())) {
            report.warn(SOURCE, LayoutParser.ADDED_LINKS, "the link " + pair + " names a skill that is not in this tree, so it is ignored");
            return;
        }
        if (connections.stream().anyMatch(connection -> pair.joins(connection.a(), connection.b()))) {
            report.warn(SOURCE, LayoutParser.ADDED_LINKS, "the link " + pair + " already exists");
            return;
        }
        boolean bridge = !nodes.get(link.a()).sector().equals(nodes.get(link.b()).sector());
        connections.add(new SkillConnection(GraphParser.derivedId(link.a(), link.b()), link.a(), link.b(), false, link.style(), List.of(),
                bridge, Optional.empty()));
    }

    private static List<LayoutOverrides.Pair> culprits(SkillGraphSnapshot generated, LayoutOverrides overrides) {
        return overrides.removed().stream().filter(pair -> {
            LayoutOverrides alone = new LayoutOverrides(Map.of(), List.of(), List.of(pair), List.of());
            return new GraphValidator().validate(build(generated, alone, new ValidationReport())).hasErrors();
        }).toList();
    }
}
