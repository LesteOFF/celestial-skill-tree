package dev.lesteoff.celestialskilltree.effects.food;

import java.util.function.DoubleSupplier;

public final class FoodQuality {
    public static final int MAX_STARS = 3;

    private FoodQuality() {
    }

    public static int roll(DoubleSupplier nextDouble, double chance, double step) {
        int stars = 0;
        double odds = chance;
        while (stars < MAX_STARS && nextDouble.getAsDouble() < odds) {
            stars++;
            odds *= step;
        }
        return stars;
    }
}
