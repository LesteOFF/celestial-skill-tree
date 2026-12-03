package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;

import java.util.Optional;
import java.util.Set;

public record ClassTree(String id, String name, String icon, int unlockCost, SkillGraphSnapshot graph) {
    public Set<String> nodeIds() {
        return graph.nodes().keySet();
    }

    public boolean isRoot(String nodeId) {
        return graph.roots().contains(nodeId);
    }

    public Optional<SkillNodeDefinition> node(String nodeId) {
        return Optional.ofNullable(graph.nodes().get(nodeId));
    }
}
