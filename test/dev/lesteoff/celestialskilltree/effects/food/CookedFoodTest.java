package dev.lesteoff.celestialskilltree.effects.food;

import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CookedFoodTest {
    private static final CookedFood.Seasoning SPICY = new CookedFood.Seasoning("spicy", "minecraft:strength", 600, 0);
    private static final CookedFood.Seasoning HEARTY = new CookedFood.Seasoning("hearty", "minecraft:absorption", 600, 0);
    private static final List<SkillEffect.Seasoning> AVAILABLE = List.of(
            new SkillEffect.Seasoning("spicy", "minecraft:strength", 600, 0, Optional.empty()),
            new SkillEffect.Seasoning("sea", "minecraft:water_breathing", 600, 0, Optional.of("minecraft:fishes")),
            new SkillEffect.Seasoning("comforting", "minecraft:regeneration", 200, 0, Optional.empty()),
            new SkillEffect.Seasoning("spicy", "minecraft:strength", 600, 0, Optional.empty()));

    private static List<String> ids(List<CookedFood.Seasoning> seasonings) {
        return seasonings.stream().map(CookedFood.Seasoning::id).toList();
    }

    @Test
    void sameSeasoningsInAnyOrderMakeEqualFood() {
        assertEquals(CookedFood.of(2, List.of(SPICY, HEARTY)), CookedFood.of(2, List.of(HEARTY, SPICY)));
    }

    @Test
    void pickRespectsTagsSlotsAndIdOrder() {
        assertEquals(List.of("comforting", "spicy"), ids(CookedFood.pick(AVAILABLE, tag -> false, 2)));
        assertEquals(List.of("comforting", "sea"), ids(CookedFood.pick(AVAILABLE, tag -> true, 2)));
        assertEquals(List.of("comforting", "sea", "spicy"), ids(CookedFood.pick(AVAILABLE, tag -> true, 3)));
        assertEquals(List.of(), ids(CookedFood.pick(AVAILABLE, tag -> true, 0)));
    }

    @Test
    void aStrongerVersionOfASeasoningReplacesTheWeakerOneInsteadOfTakingASecondSlot() {
        List<SkillEffect.Seasoning> both = List.of(
                new SkillEffect.Seasoning("spicy", "minecraft:strength", 600, 0, Optional.empty()),
                new SkillEffect.Seasoning("spicy", "minecraft:strength", 400, 1, Optional.empty()),
                new SkillEffect.Seasoning("comforting", "minecraft:regeneration", 200, 0, Optional.empty()));
        assertEquals(List.of(new CookedFood.Seasoning("comforting", "minecraft:regeneration", 200, 0),
                new CookedFood.Seasoning("spicy", "minecraft:strength", 400, 1)), CookedFood.pick(both, tag -> false, 2));
    }

    @Test
    void theSecondRankOfASeasoningRaisesItsLevelOrDoublesAnEffectWithoutLevels() {
        SkillEffect.Seasoning spicy = new SkillEffect.Seasoning("spicy", "minecraft:strength", 600, 0, Optional.empty());
        assertEquals(spicy, spicy.atRank(1));
        assertEquals(new SkillEffect.Seasoning("spicy", "minecraft:strength", 400, 1, Optional.empty()), spicy.atRank(2));
        SkillEffect.Seasoning warming = new SkillEffect.Seasoning("warming", "minecraft:fire_resistance", 600, 0, Optional.empty());
        assertEquals(new SkillEffect.Seasoning("warming", "minecraft:fire_resistance", 1200, 0, Optional.empty()), warming.atRank(2));
    }

    @Test
    void aLongerSeasoningKeepsItsLevel() {
        assertEquals(new CookedFood.Seasoning("spicy", "minecraft:strength", 750, 0), SPICY.lasting(1.25));
    }
}
