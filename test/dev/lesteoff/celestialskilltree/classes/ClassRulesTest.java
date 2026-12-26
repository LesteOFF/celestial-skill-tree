package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassRulesTest {
    private static final ClassTree TREE = ClassCatalogsTest.summoner();
    private static final String ROOT = TREE.graph().roots().getFirst();

    private static ClassProgress active(int points) {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(TREE.unlockCost());
        ClassRules.unlock(progress, TREE);
        progress.activate(TREE.id(), 1);
        progress.addPoints(TREE.id(), points);
        return progress;
    }

    private static String nextToRoot() {
        return TREE.graph().nodes().values().stream().filter(node -> !node.isRoot() && TREE.graph().accessFrom(node.id()).contains(ROOT))
                .map(SkillNodeDefinition::id).sorted().findFirst().orElseThrow();
    }

    private static String nextTo(String held, Set<String> excluded) {
        return TREE.graph().nodes().values().stream()
                .filter(node -> !node.isRoot() && !excluded.contains(node.id()) && TREE.graph().accessFrom(node.id()).contains(held)
                        && !TREE.graph().accessFrom(node.id()).contains(ROOT))
                .map(SkillNodeDefinition::id).sorted().findFirst().orElseThrow();
    }

    private static List<SkillNodeDefinition> exclusivePair() {
        return TREE.graph().nodes().values().stream().filter(node -> node.exclusiveGroup().isPresent()).sorted(
                java.util.Comparator.comparing(SkillNodeDefinition::id)).limit(2).toList();
    }

    @Test
    void theRootIsHeldForFreeAndItsNeighboursCanBeBought() {
        ClassProgress progress = active(5);
        assertFalse(ClassRules.buy(progress, TREE, ROOT));
        assertTrue(ClassRules.buy(progress, TREE, nextToRoot()));
    }

    @Test
    void buyRejectedWithoutPoints() {
        ClassProgress progress = active(0);
        assertFalse(ClassRules.buy(progress, TREE, nextToRoot()));
        assertTrue(progress.nodes(TREE.id()).isEmpty());
    }

    @Test
    void buyRejectedWhenNotConnected() {
        String first = nextToRoot();
        assertFalse(ClassRules.buy(active(50), TREE, nextTo(first, Set.of())));
    }

    @Test
    void buyRejectedForUnknownNode() {
        assertFalse(ClassRules.buy(active(5), TREE, "ghost"));
    }

    @Test
    void buyAcceptsAPathFromTheRoot() {
        ClassProgress progress = active(50);
        String first = nextToRoot();
        assertTrue(ClassRules.buy(progress, TREE, first));
        assertTrue(ClassRules.buy(progress, TREE, nextTo(first, Set.of())));
    }

    @Test
    void exclusiveNodesBlockEachOther() {
        List<SkillNodeDefinition> pair = exclusivePair();
        ClassProgress progress = active(500);
        progress.buyNode(TREE.id(), pair.get(0).id(), 0, Set.of());
        Set<String> held = ClassRules.held(progress, TREE);
        assertTrue(held.contains(pair.get(0).id()));
        ClassProgress probe = progress.copy();
        TREE.graph().accessFrom(pair.get(1).id()).forEach(neighbour -> probe.buyNode(TREE.id(), neighbour, 0, Set.of()));
        assertFalse(ClassRules.buy(probe, TREE, pair.get(1).id()));
    }

    @Test
    void pruneRefundsNodesThatLostTheirPathToTheRoot() {
        ClassProgress progress = active(50);
        String first = nextToRoot();
        String second = nextTo(first, Set.of());
        ClassRules.buy(progress, TREE, first);
        ClassRules.buy(progress, TREE, second);
        int before = progress.points(TREE.id());
        progress.refundNode(TREE.id(), first);
        assertTrue(ClassRules.prune(progress, TREE) > 0);
        assertTrue(progress.nodes(TREE.id()).isEmpty());
        assertTrue(progress.points(TREE.id()) > before);
    }

    @Test
    void pruneRefundsTheLaterOfTwoExclusiveNodes() {
        List<SkillNodeDefinition> pair = exclusivePair();
        ClassProgress progress = active(0);
        pair.forEach(node -> progress.buyNode(TREE.id(), node.id(), 0, Set.of()));
        ClassRules.prune(progress, TREE);
        assertTrue(progress.nodes(TREE.id()).size() <= 1);
    }

    @Test
    void pruneKeepsAValidBuild() {
        ClassProgress progress = active(50);
        String first = nextToRoot();
        String second = nextTo(first, Set.of());
        ClassRules.buy(progress, TREE, first);
        ClassRules.buy(progress, TREE, second);
        assertEquals(0, ClassRules.prune(progress, TREE));
        assertEquals(Set.of(first, second), progress.nodes(TREE.id()));
    }

    @Test
    void unlockRejectedWithoutEssence() {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(TREE.unlockCost() - 1);
        assertFalse(ClassRules.unlock(progress, TREE));
    }

    @Test
    void canBuyDoesNotChangeState() {
        ClassProgress progress = active(5);
        assertTrue(ClassRules.canBuy(progress, TREE, nextToRoot()));
        assertEquals(5, progress.points(TREE.id()));
    }
}
