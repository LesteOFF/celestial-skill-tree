package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record SpecializationMetrics(int copies, OptionalInt firstNotableCost, int distinctThemesWithin15) {
    public static final int WINDOW = 15;

    public boolean improves(SpecializationMetrics base, boolean farmer) {
        int cost = firstNotableCost.orElse(Integer.MAX_VALUE);
        boolean closer = cost < base.firstNotableCost.orElse(Integer.MAX_VALUE);
        if (farmer && cost > WINDOW && !closer) return false;
        int gains = copies > base.copies ? 1 : 0;
        if (closer) gains++;
        if (distinctThemesWithin15 > base.distinctThemesWithin15) gains++;
        return gains >= 2;
    }

    public static SpecializationMetrics measure(SkillGraphSnapshot graph, String rootId, Set<String> minorIds, Set<String> notableIds) {
        return measure(graph, minorIds, notableIds, costs(graph, rootId, Stream.concat(minorIds.stream(), notableIds.stream())));
    }

    static SpecializationMetrics measure(SkillGraphSnapshot graph, Set<String> minors, Set<String> notables, Map<String, Integer> costs) {
        var first = notables.stream().filter(costs::containsKey).mapToInt(costs::get).min();
        long distinct = Stream.concat(minors.stream(), notables.stream()).filter(id -> costs.getOrDefault(id, Integer.MAX_VALUE) <= WINDOW)
                .map(id -> graph.nodes().get(id).cluster()).distinct().count();
        return new SpecializationMetrics(minors.size(), first, (int) distinct);
    }

    static Map<String, Integer> costs(SkillGraphSnapshot graph, String root, Stream<String> ids) {
        var state = new PlayerSkillState();
        state.grantForEditor(root, true);
        return PathFinder.validCosts(graph, state, ids.toList());
    }

    public static Set<String> minorIds(SkillGraphSnapshot graph, String sector, List<String> themes) {
        return graph.nodes().values().stream().filter(n -> n.type() == NodeType.MINOR && n.sector().equals(sector))
                .filter(n -> themes.contains(n.cluster())).map(SkillNodeDefinition::id).collect(Collectors.toSet());
    }

    public static Set<String> notableIds(List<String> keys) {
        return keys.stream().map(key -> {
            int split = key.lastIndexOf('/');
            return CatalogEntryParser.notableNodeId(key.substring(0, split), key.substring(split + 1));
        }).collect(Collectors.toSet());
    }
}
