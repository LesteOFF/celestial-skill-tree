package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class ClassRules {
    private ClassRules() {
    }

    public static boolean unlock(ClassProgress progress, ClassTree tree) {
        return progress.unlock(tree.id(), tree.unlockCost());
    }

    public static boolean canBuy(ClassProgress progress, ClassTree tree, String nodeId) {
        return buy(progress.copy(), tree, nodeId);
    }

    public static boolean buy(ClassProgress progress, ClassTree tree, String nodeId) {
        Optional<SkillNodeDefinition> node = tree.node(nodeId);
        Set<String> held = held(progress, tree);
        if (node.isEmpty() || held.contains(nodeId) || !reachable(tree, node.get(), held) || rivalHeld(tree, node.get(), held)) {
            return false;
        }
        return progress.buyNode(tree.id(), nodeId, node.get().cost(), Set.of());
    }

    public static Set<String> held(ClassProgress progress, ClassTree tree) {
        Set<String> held = new HashSet<>(tree.graph().roots());
        held.addAll(progress.nodes(tree.id()));
        return held;
    }

    public static int prune(ClassProgress progress, ClassTree tree) {
        int refunded = progress.refundMissing(tree.id(), tree.nodeIds());
        Set<String> kept = new HashSet<>(tree.graph().roots());
        for (String nodeId : List.copyOf(progress.nodes(tree.id()))) {
            if (rivalHeld(tree, tree.node(nodeId).orElseThrow(), kept)) {
                refunded += progress.refundNode(tree.id(), nodeId);
            } else {
                kept.add(nodeId);
            }
        }
        Set<String> connected = connectedFromRoots(progress, tree);
        for (String nodeId : List.copyOf(progress.nodes(tree.id()))) {
            if (!connected.contains(nodeId)) {
                refunded += progress.refundNode(tree.id(), nodeId);
            }
        }
        return refunded;
    }

    private static Set<String> connectedFromRoots(ClassProgress progress, ClassTree tree) {
        Set<String> connected = new HashSet<>(tree.graph().roots());
        boolean grew = true;
        while (grew) {
            grew = false;
            for (String nodeId : progress.nodes(tree.id())) {
                if (!connected.contains(nodeId) && reachable(tree, tree.node(nodeId).orElseThrow(), connected)) {
                    connected.add(nodeId);
                    grew = true;
                }
            }
        }
        return connected;
    }

    private static boolean reachable(ClassTree tree, SkillNodeDefinition node, Set<String> held) {
        return node.traits().standsAlone() || tree.graph().accessFrom(node.id()).stream().anyMatch(held::contains);
    }

    private static boolean rivalHeld(ClassTree tree, SkillNodeDefinition node, Set<String> held) {
        return node.exclusiveGroup().map(group -> tree.graph().nodes().values().stream()
                .anyMatch(other -> !other.id().equals(node.id()) && other.exclusiveGroup().filter(group::equals).isPresent()
                        && held.contains(other.id()))).orElse(false);
    }
}
