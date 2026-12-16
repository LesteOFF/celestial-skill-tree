package dev.lesteoff.celestialskilltree.effects.food;

import net.minecraftforge.fml.ModList;

public final class OwnQuality {
    private static final String QUALITY_FOOD = "quality_food";

    private OwnQuality() {
    }

    public static boolean deferredToQualityFood() {
        return ModList.get().isLoaded(QUALITY_FOOD);
    }

    public static int stars(CookedFood food) {
        return deferredToQualityFood() ? 0 : food.quality();
    }
}
