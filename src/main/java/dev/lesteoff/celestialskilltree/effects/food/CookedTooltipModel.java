package dev.lesteoff.celestialskilltree.effects.food;

import java.util.List;

public record CookedTooltipModel(int stars, boolean tierName, boolean eatLine, double heal, int food,
                                 List<CookedFood.Seasoning> seasonings, boolean hint) {
    public static CookedTooltipModel of(CookedFood cooked, boolean expanded, double heal, int food) {
        int stars = cooked.quality();
        boolean hasDetails = !cooked.seasonings().isEmpty() || heal > 0 || food > 0;
        return new CookedTooltipModel(stars, stars > 0 && stars < FoodQuality.MAX_STARS, expanded && (heal > 0 || food > 0), heal, food,
                cooked.seasonings(), !expanded && hasDetails);
    }
}
