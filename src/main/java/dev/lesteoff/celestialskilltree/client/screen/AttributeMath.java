package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class AttributeMath {
    private AttributeMath() {
    }

    public static double compute(Attribute attr, double base, Collection<AttributeModifier> mods) {
        double v = base;
        for (AttributeModifier modifier : mods) {
            if (modifier.getOperation() == AttributeModifier.Operation.ADDITION) {
                v += modifier.getAmount();
            }
        }
        double r = v;
        for (AttributeModifier modifier : mods) {
            if (modifier.getOperation() == AttributeModifier.Operation.MULTIPLY_BASE) {
                r += v * modifier.getAmount();
            }
        }
        for (AttributeModifier modifier : mods) {
            if (modifier.getOperation() == AttributeModifier.Operation.MULTIPLY_TOTAL) {
                r *= 1.0 + modifier.getAmount();
            }
        }
        return attr.sanitizeValue(r);
    }

    public static double withoutTree(AttributeInstance instance) {
        List<AttributeModifier> keep = new ArrayList<>();
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (!modifier.getName().startsWith(CelestialSkillTree.MODID + ":")) {
                keep.add(modifier);
            }
        }
        return compute(instance.getAttribute(), instance.getBaseValue(), keep);
    }

    public static double withReplaced(AttributeInstance instance, Collection<AttributeModifier> replacements) {
        List<AttributeModifier> all = new ArrayList<>(replacements);
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (replacements.stream().noneMatch(r -> r.getId().equals(modifier.getId()))) {
                all.add(modifier);
            }
        }
        return compute(instance.getAttribute(), instance.getBaseValue(), all);
    }
}
