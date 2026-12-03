package dev.lesteoff.celestialskilltree.progression;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassProgressTest {
    private static final String SUMMONER = "summoner";
    private static final String MAGE = "mage";

    private static ClassProgress activeSummonerWithPoints(int points) {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(10);
        progress.unlock(SUMMONER, 10);
        progress.activate(SUMMONER, 1);
        progress.addPoints(SUMMONER, points);
        return progress;
    }

    @Test
    void unlockSpendsEssenceOnce() {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(10);
        assertTrue(progress.unlock(SUMMONER, 10));
        assertEquals(0, progress.essence());
        progress.addEssence(10);
        assertFalse(progress.unlock(SUMMONER, 10));
        assertEquals(10, progress.essence());
    }

    @Test
    void unlockFailsWithoutEssence() {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(5);
        assertFalse(progress.unlock(SUMMONER, 10));
        assertEquals(5, progress.essence());
        assertFalse(progress.isUnlocked(SUMMONER));
    }

    @Test
    void activateRequiresUnlock() {
        ClassProgress progress = new ClassProgress();
        assertFalse(progress.activate(SUMMONER, 1));
        assertTrue(progress.active().isEmpty());
    }

    @Test
    void activateSwapsWhenLimitFull() {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(20);
        progress.unlock(SUMMONER, 10);
        progress.unlock(MAGE, 10);
        progress.activate(SUMMONER, 1);
        assertTrue(progress.activate(MAGE, 1));
        assertEquals(List.of(MAGE), progress.active());
    }

    @Test
    void deactivateRemovesClass() {
        ClassProgress progress = activeSummonerWithPoints(0);
        progress.deactivate(SUMMONER);
        assertFalse(progress.isActive(SUMMONER));
    }

    @Test
    void buyNodeRequiresPrerequisitesAndPoints() {
        ClassProgress progress = activeSummonerWithPoints(5);
        assertFalse(progress.buyNode(SUMMONER, "b", 2, Set.of("a")));
        assertTrue(progress.buyNode(SUMMONER, "a", 2, Set.of()));
        assertTrue(progress.buyNode(SUMMONER, "b", 2, Set.of("a")));
        assertEquals(1, progress.points(SUMMONER));
        assertFalse(progress.buyNode(SUMMONER, "c", 2, Set.of()));
        assertFalse(progress.buyNode(SUMMONER, "a", 0, Set.of()));
    }

    @Test
    void buyNodeRejectedWhenClassInactive() {
        ClassProgress progress = activeSummonerWithPoints(5);
        progress.deactivate(SUMMONER);
        assertFalse(progress.buyNode(SUMMONER, "a", 1, Set.of()));
        assertEquals(5, progress.points(SUMMONER));
    }

    @Test
    void trimActiveKeepsTheNewestWithinTheLimit() {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(20);
        progress.unlock(SUMMONER, 10);
        progress.unlock(MAGE, 10);
        progress.activate(SUMMONER, 2);
        progress.activate(MAGE, 2);
        assertTrue(progress.trimActive(1));
        assertEquals(List.of(MAGE), progress.active());
        assertFalse(progress.trimActive(1));
    }

    @Test
    void refundNodeReturnsItsPaidCost() {
        ClassProgress progress = activeSummonerWithPoints(5);
        progress.buyNode(SUMMONER, "a", 2, Set.of());
        assertEquals(2, progress.refundNode(SUMMONER, "a"));
        assertEquals(5, progress.points(SUMMONER));
        assertEquals(0, progress.refundNode(SUMMONER, "a"));
    }

    @Test
    void markMilestoneOnlyOnce() {
        ClassProgress progress = new ClassProgress();
        assertTrue(progress.markMilestone("a"));
        assertFalse(progress.markMilestone("a"));
    }

    @Test
    void refundMissingReturnsPointsOfRemovedNodes() {
        ClassProgress progress = activeSummonerWithPoints(5);
        progress.buyNode(SUMMONER, "a", 2, Set.of());
        progress.buyNode(SUMMONER, "gone", 3, Set.of());
        assertEquals(3, progress.refundMissing(SUMMONER, Set.of("a")));
        assertEquals(Set.of("a"), progress.nodes(SUMMONER));
        assertEquals(3, progress.points(SUMMONER));
    }

    @Test
    void speciesGrantsCount() {
        ClassProgress progress = new ClassProgress();
        assertEquals(0, progress.speciesGrants("minecraft:zombie"));
        progress.countSpeciesGrant("minecraft:zombie");
        assertEquals(1, progress.speciesGrants("minecraft:zombie"));
    }

    @Test
    void restoreKeepsEveryField() {
        ClassProgress progress = activeSummonerWithPoints(5);
        progress.buyNode(SUMMONER, "a", 2, Set.of());
        progress.markMilestone("b");
        progress.countSpeciesGrant("minecraft:zombie");
        ClassProgress copy = new ClassProgress(progress.essence(), progress.awardedMilestones(), progress.unlocked(),
                progress.active(), progress.allPoints(), progress.allPaidNodes(), progress.allSpeciesGrants());
        assertEquals(progress.essence(), copy.essence());
        assertEquals(progress.active(), copy.active());
        assertEquals(Set.of(SUMMONER), copy.unlocked());
        assertEquals(3, copy.points(SUMMONER));
        assertEquals(Set.of("a"), copy.nodes(SUMMONER));
        assertFalse(copy.markMilestone("b"));
        assertEquals(1, copy.speciesGrants("minecraft:zombie"));
        copy.buyNode(SUMMONER, "b", 1, Set.of());
        assertEquals(Set.of("a"), progress.nodes(SUMMONER));
    }
}
