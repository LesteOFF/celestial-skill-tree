package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.graph.NodeTraits;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public final class ClassEffects {
    private ClassEffects() {
    }

    public static Map<String, List<SkillEffect>> of(ClassProgress progress) {
        return of(progress, ClassTrees::get);
    }

    public static Map<String, List<SkillEffect>> of(ClassProgress progress, Function<String, Optional<ClassTree>> trees) {
        Map<String, List<SkillEffect>> sources = new LinkedHashMap<>();
        for (String classId : progress.active()) {
            trees.apply(classId).ifPresent(tree -> {
                Set<String> held = ClassRules.held(progress, tree);
                held.stream().sorted().forEach(nodeId -> tree.node(nodeId).ifPresent(node -> add(sources, tree, node, held)));
            });
        }
        return sources;
    }

    private static void add(Map<String, List<SkillEffect>> sources, ClassTree tree, SkillNodeDefinition node, Set<String> held) {
        if (node.effects().isEmpty()) {
            return;
        }
        double factor = amplification(tree, node, held);
        sources.put("class/" + tree.id() + "/" + node.id(), node.effects().stream()
                .map(effect -> factor == NodeTraits.NO_MULTIPLIER ? effect : CompiledBuild.scaled(effect, factor)).toList());
    }

    private static double amplification(ClassTree tree, SkillNodeDefinition node, Set<String> held) {
        return tree.graph().neighbours(node.id()).stream().filter(held::contains)
                .map(tree::node).flatMap(Optional::stream)
                .mapToDouble(neighbour -> neighbour.traits().neighbourMultiplier())
                .reduce(NodeTraits.NO_MULTIPLIER, Math::max);
    }
}
