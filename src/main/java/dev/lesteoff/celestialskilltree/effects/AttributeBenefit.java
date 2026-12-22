package dev.lesteoff.celestialskilltree.effects;

import java.util.Set;

public final class AttributeBenefit {
    private static final Set<String> LOWER_IS_BETTER = Set.of(
            "celestialskilltree:burning_time", "celestialskilltree:fall_damage_multiplier");
    private static final Set<String> NEUTRAL = Set.of("forge:entity_gravity");

    private AttributeBenefit() {
    }

    public static double benefit(String attributeId, double amount) {
        return LOWER_IS_BETTER.contains(attributeId) ? -amount : amount;
    }

    public static boolean higherIsBetter(String attributeId) {
        return !LOWER_IS_BETTER.contains(attributeId) && !NEUTRAL.contains(attributeId);
    }
}
