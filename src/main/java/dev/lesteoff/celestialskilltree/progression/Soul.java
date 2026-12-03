package dev.lesteoff.celestialskilltree.progression;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record Soul(int level, double xp, List<String> nodes, Optional<String> name, long cooldownUntil, boolean awaitingApproval) {
    public Soul {
        nodes = List.copyOf(nodes);
    }

    public static Soul fresh() {
        return new Soul(1, 0, List.of(), Optional.empty(), 0, false);
    }

    Soul withProgress(int newLevel, double newXp, boolean awaiting) {
        return new Soul(newLevel, newXp, nodes, name, cooldownUntil, awaiting);
    }

    Soul withNode(String nodeId) {
        List<String> grown = new ArrayList<>(nodes);
        grown.add(nodeId);
        return new Soul(level, xp, grown, name, cooldownUntil, awaitingApproval);
    }

    Soul withName(Optional<String> newName) {
        return new Soul(level, xp, nodes, newName, cooldownUntil, awaitingApproval);
    }

    Soul withCooldown(long until) {
        return new Soul(level, xp, nodes, name, until, awaitingApproval);
    }
}
