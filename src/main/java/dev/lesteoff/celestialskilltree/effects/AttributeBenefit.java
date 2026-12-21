package dev.lesteoff.celestialskilltree.effects;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;

import java.util.Optional;

public final class AttributeBenefit {
    private AttributeBenefit() {
    }

    public static double benefit(String attributeId, double amount) {
        return lowerIsBetter(attributeId) ? -amount : amount;
    }

    private static boolean lowerIsBetter(String attributeId) {
        return Optional.ofNullable(ResourceLocation.tryParse(attributeId))
                .flatMap(BuiltInRegistries.ATTRIBUTE::getOptional)
                .map(attribute -> attribute.getStyle(true) == Attribute.Sentiment.NEGATIVE.getStyle(true))
                .orElse(false);
    }
}
