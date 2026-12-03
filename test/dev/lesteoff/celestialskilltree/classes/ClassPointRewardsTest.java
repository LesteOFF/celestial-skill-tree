package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClassPointRewardsTest {
    private static final String ZOMBIE = "minecraft:zombie";
    private static final String SKELETON = "minecraft:skeleton";

    private static ClassProgress activeSummoner() {
        ClassProgress progress = new ClassProgress();
        progress.addEssence(10);
        progress.unlock("summoner", 10);
        progress.activate("summoner", 1);
        return progress;
    }

    @Test
    void firstGrantIsBase() {
        ClassProgress progress = activeSummoner();
        assertEquals(3, ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 3, 0.5, 0));
        assertEquals(3, progress.points("summoner"));
    }

    @Test
    void repeatedSpeciesDecaysToFloor() {
        ClassProgress progress = activeSummoner();
        assertEquals(4, ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 4, 0.5, 1));
        assertEquals(2, ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 4, 0.5, 1));
        assertEquals(1, ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 4, 0.5, 1));
        assertEquals(1, ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 4, 0.5, 1));
    }

    @Test
    void zeroFloorStopsFarming() {
        ClassProgress progress = activeSummoner();
        for (int i = 0; i < 20; i++) {
            ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 1, 0.85, 0);
        }
        assertEquals(0, ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 1, 0.85, 0));
    }

    @Test
    void otherSpeciesUnaffected() {
        ClassProgress progress = activeSummoner();
        ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 4, 0.5, 0);
        ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 4, 0.5, 0);
        assertEquals(4, ClassPointRewards.awardIfActive(progress, "summoner", SKELETON, 4, 0.5, 0));
    }

    @Test
    void nothingWhenSummonerInactive() {
        ClassProgress progress = activeSummoner();
        progress.deactivate("summoner");
        assertEquals(0, ClassPointRewards.awardIfActive(progress, "summoner", ZOMBIE, 4, 0.5, 0));
        assertEquals(0, progress.points("summoner"));
        assertEquals(0, progress.speciesGrants(ZOMBIE));
    }
}
