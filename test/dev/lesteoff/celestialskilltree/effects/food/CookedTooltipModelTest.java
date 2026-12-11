package dev.lesteoff.celestialskilltree.effects.food;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CookedTooltipModelTest {
    private static final CookedFood.Seasoning SPICY = new CookedFood.Seasoning("spicy", "minecraft:strength", 600, 0);

    @Test
    void compactShowsStarsTierAndSeasoningIconsWithAShiftHint() {
        CookedTooltipModel model = CookedTooltipModel.of(CookedFood.of(2, List.of(SPICY)), false, 2, 1);
        assertEquals(2, model.stars());
        assertTrue(model.tierName());
        assertFalse(model.eatLine());
        assertEquals(List.of(SPICY), model.seasonings());
        assertTrue(model.hint());
    }

    @Test
    void detailsAddWhatEatingGivesAndDropTheHint() {
        CookedTooltipModel model = CookedTooltipModel.of(CookedFood.of(2, List.of(SPICY)), true, 2, 1);
        assertTrue(model.eatLine());
        assertFalse(model.hint());
    }

    @Test
    void masterworkCarriesItsTierInTheItemName() {
        assertFalse(CookedTooltipModel.of(CookedFood.of(3, List.of()), true, 4, 2).tierName());
    }

    @Test
    void seasoningsWithoutStarsShowNoStarRowAndNoEatLine() {
        CookedTooltipModel model = CookedTooltipModel.of(CookedFood.of(0, List.of(SPICY)), true, 0, 0);
        assertEquals(0, model.stars());
        assertFalse(model.tierName());
        assertFalse(model.eatLine());
        assertEquals(List.of(SPICY), model.seasonings());
    }

    @Test
    void plainUnseasonedFoodNeedsNoHint() {
        assertFalse(CookedTooltipModel.of(CookedFood.of(1, List.of()), false, 0, 0).hint());
    }
}
