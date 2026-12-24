package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;

import java.util.ArrayList;
import java.util.List;

public final class LegendaryPurchase {
    private LegendaryPurchase() {
    }

    public static boolean learn(SkillGraphSnapshot graph, PlayerSkillState state, SkillNodeDefinition legendary) {
        List<String> targets = new ArrayList<>(legendary.requirements().allOf());
        legendary.requirements().anyOf().stream().findFirst().ifPresent(targets::add);
        targets.add(legendary.id());
        return targets.stream().allMatch(target -> state.isAllocated(target) || learnRoute(graph, state, target));
    }

    private static boolean learnRoute(SkillGraphSnapshot graph, PlayerSkillState state, String target) {
        return PathFinder.route(graph, state, List.of(), target).filter(PathFinder.Route::valid)
                .map(route -> AllocationService.confirm(graph, state, route.newNodes()).ok())
                .orElse(false);
    }
}
