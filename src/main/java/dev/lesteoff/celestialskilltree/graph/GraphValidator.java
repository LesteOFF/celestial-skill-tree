package dev.lesteoff.celestialskilltree.graph;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;

public final class GraphValidator {
    private static final double OVERLAP_MARGIN = 2;

    public static double radius(NodeType nodeType) {
        return switch (nodeType) {
            case MINOR -> 6.5;
            case MAJOR -> 7.5;
            case NOTABLE -> 8.5;
            case KEYSTONE -> 12.0;
            case LEGENDARY -> 14.0;
            case ROOT -> 15.0;
            case STAR -> 15.0;
            case PORTAL -> 30.0;
        };
    }

    public static double radius(SkillNodeDefinition node) {
        return radius(node.type()) * node.size();
    }

    public ValidationReport validate(SkillGraphSnapshot graph) {
        ValidationReport report = new ValidationReport();
        if (graph.nodes().isEmpty()) {
            report.error(graph.treeId(), "", "tree has no nodes");
            return report;
        }
        checkSectors(graph, report);
        checkConnections(graph, report);
        checkGroups(graph, report);
        checkRequirementReferences(graph, report);
        if (report.hasErrors()) {
            return report;
        }
        Set<String> loose = checkReachability(graph, report);
        checkExclusiveBlockade(graph, loose, report);
        checkBlackHoleBlockade(graph, loose, report);
        checkTraits(graph, loose, report);
        checkSatisfiable(graph, loose, report);
        warnAboutExclusiveRequirements(graph, report);
        overlapDiagnostics(graph, report);
        return report;
    }

    private static void warnAboutExclusiveRequirements(SkillGraphSnapshot graph, ValidationReport report) {
        for (SkillNodeDefinition node : graph.nodes().values()) {
            if (node.mirrorOf().isPresent()) {
                continue;
            }
            Set<String> heldTogether = new TreeSet<>(graph.canonical(node.requirements().allOf()));
            heldTogether.add(node.id());
            for (ExclusiveGroup group : graph.exclusiveGroups().values()) {
                List<String> rivals = heldTogether.stream().filter(group.members()::contains).toList();
                if (rivals.size() > group.maxActive()) {
                    report.warn("skill_nodes/" + node.id(), "requirements",
                            "nobody can buy this skill: it needs skills that exclude each other: " + rivals);
                }
            }
        }
    }

    private static void checkSectors(SkillGraphSnapshot graph, ValidationReport report) {
        String source = "skill_trees/" + graph.treeId();
        Set<String> ids = new HashSet<>();
        for (Sector sector : graph.sectors()) {
            if (!ids.add(sector.id())) {
                report.error(source, "sectors", "duplicate sector '" + sector.id() + "'");
            }
            String rootField = "sectors." + sector.id() + ".root";
            SkillNodeDefinition root = graph.nodes().get(sector.root());
            if (sector.isRootless()) {
                continue;
            }
            if (root == null) {
                report.error(source, rootField, "root node '" + sector.root() + "' does not exist");
            } else if (!root.isRoot()) {
                report.error(source, rootField, "'" + sector.root() + "' is not of type root");
            }
        }
        if (graph.roots().isEmpty()) {
            report.error(source, "sectors", "tree has no root nodes");
        }
        for (SkillNodeDefinition node : graph.nodes().values()) {
            if (!ids.contains(node.sector())) {
                report.error("skill_nodes/" + node.id(), "sector", "unknown sector '" + node.sector() + "'");
            }
        }
    }

    private static void checkConnections(SkillGraphSnapshot graph, ValidationReport report) {
        Set<String> ids = new HashSet<>();
        Set<String> pairs = new HashSet<>();
        for (SkillConnection connection : graph.connections()) {
            String source = "skill_connections/" + connection.id();
            if (!ids.add(connection.id())) {
                report.error(source, "id", "duplicate connection id");
            }
            if (connection.a().equals(connection.b())) {
                report.error(source, "b", "self edge on '" + connection.a() + "'");
            }
            if (!graph.contains(connection.a())) {
                report.error(source, "a", "unknown node '" + connection.a() + "'");
            }
            if (!graph.contains(connection.b())) {
                report.error(source, "b", "unknown node '" + connection.b() + "'");
            }
            if (!pairs.add(unorderedPair(connection.a(), connection.b()))) {
                report.error(source, "", "duplicate edge between '" + connection.a() + "' and '" + connection.b() + "'");
            }
            if (graph.contains(connection.a()) && graph.contains(connection.b())) {
                String sectorA = graph.nodes().get(connection.a()).sector();
                boolean crossSector = !sectorA.equals(graph.nodes().get(connection.b()).sector());
                if (crossSector != connection.bridge()) {
                    report.warn(source, "bridge", crossSector ? "connects two sectors but is not marked as a bridge"
                            : "marked as a bridge but stays inside one sector");
                }
            }
        }
    }

    private static String unorderedPair(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    private static void checkGroups(SkillGraphSnapshot graph, ValidationReport report) {
        Map<String, String> memberOf = new HashMap<>();
        for (ExclusiveGroup group : graph.exclusiveGroups().values()) {
            String groupField = "exclusive_groups." + group.id();
            for (String member : group.members()) {
                SkillNodeDefinition node = graph.nodes().get(member);
                String source = "skill_trees/" + graph.treeId();
                if (node == null) {
                    report.error(source, groupField, "unknown member '" + member + "'");
                    continue;
                }
                if (memberOf.put(member, group.id()) != null) {
                    report.error(source, groupField, "'" + member + "' belongs to more than one group");
                }
                if (!node.exclusiveGroup().equals(Optional.of(group.id()))) {
                    report.error("skill_nodes/" + member, "exclusive_group", "node does not declare group '" + group.id() + "'");
                }
                if (node.isRoot()) {
                    report.error("skill_nodes/" + member, "exclusive_group", "roots cannot be exclusive");
                }
            }
        }
        for (SkillNodeDefinition node : graph.nodes().values()) {
            node.exclusiveGroup().ifPresent(groupId -> {
                if (!graph.exclusiveGroups().containsKey(groupId)) {
                    report.error("skill_nodes/" + node.id(), "exclusive_group", "unknown group '" + groupId + "'");
                } else if (!groupId.equals(memberOf.get(node.id()))) {
                    report.error("skill_nodes/" + node.id(), "exclusive_group", "node is not listed in group '" + groupId + "'");
                }
            });
        }
    }

    private static void checkRequirementReferences(SkillGraphSnapshot graph, ValidationReport report) {
        for (SkillNodeDefinition node : graph.nodes().values()) {
            checkTerms(graph, node.id(), "requirements.all_of", node.requirements().allOf(), report);
            checkTerms(graph, node.id(), "requirements.any_of", node.requirements().anyOf(), report);
        }
    }

    private static void checkTerms(SkillGraphSnapshot graph, String nodeId, String field, List<String> terms, ValidationReport report) {
        for (String term : terms) {
            if (!term.startsWith("#") && !graph.contains(term)) {
                report.error("skill_nodes/" + nodeId, field, "unknown node '" + term + "'");
            }
            if (term.equals(nodeId)) {
                report.error("skill_nodes/" + nodeId, field, "node requires itself");
            }
        }
    }

    private static Set<String> checkReachability(SkillGraphSnapshot graph, ValidationReport report) {
        Set<String> loose = cutOff(graph, Set.of(), reachAll(graph, graph.roots(), Set.of()));
        reportEach(loose, "not reachable from any root", report);
        return loose;
    }

    private static Set<String> cutOff(SkillGraphSnapshot graph, Set<String> blockers, Set<String> seen) {
        return graph.ids().stream().filter(id -> !blockers.contains(id) && !seen.contains(id) && !standsAlone(graph, id))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static void reportBlocked(SkillGraphSnapshot graph, Set<String> blockers, Set<String> seen, Set<String> loose,
                                      String message, ValidationReport report) {
        Set<String> blocked = cutOff(graph, blockers, seen);
        blocked.removeAll(loose);
        reportEach(blocked, message, report);
    }

    private static void reportEach(Set<String> ids, String message, ValidationReport report) {
        ids.forEach(id -> report.error("skill_nodes/" + id, "", message));
    }

    private static void checkExclusiveBlockade(SkillGraphSnapshot graph, Set<String> loose, ValidationReport report) {
        Set<String> exclusive = new HashSet<>();
        graph.exclusiveGroups().values().forEach(group -> exclusive.addAll(group.members()));
        if (exclusive.isEmpty()) {
            return;
        }
        Set<String> seen = reachAll(graph, graph.roots(), exclusive);
        reportBlocked(graph, exclusive, seen, loose, "only reachable through an exclusive choice", report);
    }

    private static void checkBlackHoleBlockade(SkillGraphSnapshot graph, Set<String> loose, ValidationReport report) {
        Set<String> blackHoles = new HashSet<>();
        graph.nodes().values().stream().filter(node -> node.traits().amplifiesNeighbours()).forEach(node -> blackHoles.add(node.id()));
        if (blackHoles.isEmpty()) {
            return;
        }
        Set<String> seen = reachAll(graph, graph.roots(), (from, next) -> !graph.amplifies(from, next));
        reportBlocked(graph, blackHoles, seen, loose, "only reachable through a black hole, which would seal it", report);
    }

    private static void checkTraits(SkillGraphSnapshot graph, Set<String> loose, ValidationReport report) {
        Set<String> hidden = new HashSet<>();
        for (SkillNodeDefinition node : graph.nodes().values()) {
            boolean special = node.traits().hiddenUntil().isPresent() || node.traits().amplifiesNeighbours();
            if (node.isRoot() && special) {
                report.error("skill_nodes/" + node.id(), "type", "roots cannot be hidden or amplify their neighbours");
            }
            if (node.traits().hiddenUntil().isPresent()) {
                hidden.add(node.id());
            }
        }
        if (hidden.isEmpty()) {
            return;
        }
        Set<String> seen = reachAll(graph, graph.roots(), hidden);
        reportBlocked(graph, hidden, seen, loose, "only reachable through a hidden skill", report);
    }

    private static boolean standsAlone(SkillGraphSnapshot graph, String id) {
        return standsAlone(graph.nodes().get(id));
    }

    private static boolean standsAlone(SkillNodeDefinition node) {
        return node.traits().standsAlone() || node.type() == NodeType.STAR;
    }

    static Set<String> reach(SkillGraphSnapshot graph, String start, Set<String> blocked) {
        return reachAll(graph, List.of(start), blocked);
    }

    private static Set<String> reachAll(SkillGraphSnapshot graph, Collection<String> starts, Set<String> blocked) {
        Set<String> startSet = Set.copyOf(starts);
        return reachAll(graph, starts, (from, next) -> !blocked.contains(from) || startSet.contains(from));
    }

    private static Set<String> reachAll(SkillGraphSnapshot graph, Collection<String> starts, BiPredicate<String, String> canStep) {
        Map<String, List<String>> forward = new HashMap<>();
        for (SkillConnection connection : graph.connections()) {
            forward.computeIfAbsent(connection.a(), from -> new ArrayList<>()).add(connection.b());
            if (!connection.directed()) {
                forward.computeIfAbsent(connection.b(), from -> new ArrayList<>()).add(connection.a());
            }
        }
        for (SkillNodeDefinition node : graph.nodes().values()) {
            node.mirrorOf().ifPresent(original -> {
                forward.computeIfAbsent(node.id(), from -> new ArrayList<>()).add(original);
                forward.computeIfAbsent(original, from -> new ArrayList<>()).add(node.id());
            });
        }
        Set<String> seen = new HashSet<>();
        Deque<String> frontier = new ArrayDeque<>();
        for (String start : starts) {
            if (seen.add(start)) {
                frontier.add(start);
            }
        }
        while (!frontier.isEmpty()) {
            String current = frontier.poll();
            for (String next : forward.getOrDefault(current, List.of())) {
                if (canStep.test(current, next) && seen.add(next)) {
                    frontier.add(next);
                }
            }
        }
        return seen;
    }

    private static void checkSatisfiable(SkillGraphSnapshot graph, Set<String> loose, ValidationReport report) {
        Set<String> obtainable = new HashSet<>(graph.roots());
        Map<String, Integer> sectorCost = new HashMap<>();
        for (String root : graph.roots()) {
            sectorCost.merge(graph.nodes().get(root).sector(), graph.nodes().get(root).cost(), Integer::sum);
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (SkillNodeDefinition node : graph.nodes().values()) {
                if (obtainable.contains(node.id())) {
                    continue;
                }
                boolean adjacent = standsAlone(node) || graph.accessFrom(node.id()).stream().anyMatch(obtainable::contains);
                int sectorPoints = sectorCost.getOrDefault(node.sector(), 0);
                if (adjacent && RequirementCheck.satisfied(graph, node, obtainable, sectorPoints)) {
                    obtainable.add(node.id());
                    sectorCost.merge(node.sector(), node.cost(), Integer::sum);
                    changed = true;
                }
            }
        }
        for (String id : graph.ids()) {
            if (!obtainable.contains(id) && !loose.contains(id)) {
                report.error("skill_nodes/" + id, "requirements", "requirements can never be satisfied (cyclic or impossible)");
            }
        }
    }

    private static void overlapDiagnostics(SkillGraphSnapshot graph, ValidationReport report) {
        List<SkillNodeDefinition> leftToRight = graph.nodes().values().stream()
                .sorted(Comparator.comparingDouble(node -> node.position().x())).toList();
        double widest = leftToRight.stream().mapToDouble(GraphValidator::radius).max().orElse(0);
        Map<String, Set<String>> overlaps = new TreeMap<>();
        for (int i = 0; i < leftToRight.size(); i++) {
            SkillNodeDefinition node = leftToRight.get(i);
            double reach = node.position().x() + radius(node) + widest + OVERLAP_MARGIN;
            for (int j = i + 1; j < leftToRight.size() && leftToRight.get(j).position().x() < reach; j++) {
                SkillNodeDefinition other = leftToRight.get(j);
                double clearance = radius(node) + radius(other) + OVERLAP_MARGIN;
                if (node.position().distanceTo(other.position()) < clearance) {
                    boolean inOrder = node.id().compareTo(other.id()) < 0;
                    overlaps.computeIfAbsent(inOrder ? node.id() : other.id(), id -> new TreeSet<>()).add(inOrder ? other.id() : node.id());
                }
            }
        }
        overlaps.forEach((id, others) -> others.forEach(other ->
                report.warn("skill_nodes/" + id, "position", "visually overlaps '" + other + "'")));
    }
}
