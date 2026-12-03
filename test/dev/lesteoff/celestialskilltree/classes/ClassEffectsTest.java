package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassEffectsTest {
    private static final ClassTree TREE = ClassCatalogsTest.summoner();
    private static final String ROOT = TREE.graph().roots().getFirst();
    private static final Function<String, Optional<ClassTree>> TREES = id -> Optional.ofNullable(Map.of(TREE.id(), TREE).get(id));

    private static ClassProgress unlocked() {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(TREE.unlockCost());
        ClassRules.unlock(progress, TREE);
        return progress;
    }

    private static boolean givesSummonCap(List<SkillEffect> effects) {
        return effects.stream().anyMatch(effect -> effect instanceof SkillEffect.Attribute attribute
                && attribute.attribute().equals("celestialskilltree:summon_cap"));
    }

    @Test
    void inactiveClassContributesNothing() {
        assertTrue(ClassEffects.of(unlocked(), TREES).isEmpty());
    }

    @Test
    void activeClassGivesTheRootForFree() {
        ClassProgress progress = unlocked();
        progress.activate(TREE.id(), 1);
        Map<String, List<SkillEffect>> sources = ClassEffects.of(progress, TREES);
        assertEquals(Set.of("class/summoner/" + ROOT), sources.keySet());
        assertTrue(givesSummonCap(sources.get("class/summoner/" + ROOT)));
    }

    @Test
    void boughtNodesAddTheirEffects() {
        ClassProgress progress = unlocked();
        progress.activate(TREE.id(), 1);
        SkillNodeDefinition withEffects = TREE.graph().nodes().values().stream()
                .filter(node -> !node.isRoot() && !node.effects().isEmpty()).findFirst().orElseThrow();
        progress.buyNode(TREE.id(), withEffects.id(), 0, Set.of());
        assertTrue(ClassEffects.of(progress, TREES).containsKey("class/summoner/" + withEffects.id()));
    }

    @Test
    void deactivatingDropsEveryEffect() {
        ClassProgress progress = unlocked();
        progress.activate(TREE.id(), 1);
        progress.deactivate(TREE.id());
        assertTrue(ClassEffects.of(progress, TREES).isEmpty());
    }

    @Test
    void amplifierBoostsItsHeldNeighbours() {
        SkillNodeDefinition amplifier = TREE.graph().nodes().values().stream()
                .filter(node -> node.traits().amplifiesNeighbours()).findFirst().orElseThrow();
        SkillNodeDefinition neighbour = TREE.graph().neighbours(amplifier.id()).stream().map(TREE::node).flatMap(Optional::stream)
                .filter(node -> !node.isRoot() && node.effects().stream().anyMatch(effect -> effect instanceof SkillEffect.Attribute))
                .findFirst().orElseThrow();
        ClassProgress progress = unlocked();
        progress.activate(TREE.id(), 1);
        progress.buyNode(TREE.id(), neighbour.id(), 0, Set.of());
        double plain = amount(ClassEffects.of(progress, TREES).get("class/summoner/" + neighbour.id()));
        progress.buyNode(TREE.id(), amplifier.id(), 0, Set.of());
        double boosted = amount(ClassEffects.of(progress, TREES).get("class/summoner/" + neighbour.id()));
        assertEquals(plain * amplifier.traits().neighbourMultiplier(), boosted, 1e-9);
    }

    private static double amount(List<SkillEffect> effects) {
        return effects.stream().filter(effect -> effect instanceof SkillEffect.Attribute)
                .mapToDouble(effect -> ((SkillEffect.Attribute) effect).amount()).findFirst().orElseThrow();
    }
}
