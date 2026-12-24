package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.graph.Ids;
import dev.lesteoff.celestialskilltree.effects.AttributeBenefit;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.text.EffectPhrases;
import dev.lesteoff.celestialskilltree.text.PhraseRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.PercentageAttribute;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public final class SkillTexts {
    public record EffectLine(EffectPhrases.Tone tone, MutableComponent text) {
    }

    private static final PhraseRenderer RENDERER = new PhraseRenderer(new PhraseRenderer.Lookup() {
        @Override
        public String translate(String key, String fallback) {
            return Language.getInstance().getOrDefault(key, fallback);
        }

        @Override
        public String attributeName(String id) {
            return BuiltInRegistries.ATTRIBUTE.getOptional(ResourceLocation.parse(id))
                    .map(attribute -> translate(attribute.getDescriptionId(), id))
                    .orElseGet(() -> translate("attribute.name." + id.replace(':', '.'), id));
        }

        @Override
        public String mobEffectName(String id) {
            return BuiltInRegistries.MOB_EFFECT.getOptional(ResourceLocation.parse(id))
                    .map(effect -> translate(effect.getDescriptionId(), id)).orElse(id);
        }
    });

    private SkillTexts() {
    }

    public static MutableComponent name(SkillNodeDefinition node) {
        return Component.translatable(node.nameKey());
    }

    public static MutableComponent description(SkillNodeDefinition node) {
        return node.descriptionKey().isEmpty() ? exactEffects(node) : Component.translatable(node.descriptionKey());
    }

    public static MutableComponent description(SkillNodeDefinition node, double strength) {
        if (!node.descriptionKey().isEmpty()) {
            return Component.translatable(node.descriptionKey());
        }
        List<SkillEffect> scaled = node.effects().stream().map(effect -> CompiledBuild.scaled(effect, strength)).toList();
        return Component.literal(RENDERER.sentence(EffectPhrases.describe(scaled, SkillTexts::isFraction)));
    }

    public static Optional<MutableComponent> numbersBehindPlainText(SkillNodeDefinition node) {
        boolean plainTextHidesNumbers = !node.descriptionKey().isEmpty() && !node.effects().isEmpty();
        return plainTextHidesNumbers ? Optional.of(exactEffects(node)) : Optional.empty();
    }

    public static List<EffectLine> effectLines(SkillNodeDefinition node) {
        List<EffectLine> lines = node.effects().stream().map(effect -> new EffectLine(tone(effect),
                Component.literal(RENDERER.line(EffectPhrases.describe(effect, SkillTexts::isFraction))))).toList();
        if (!node.ranked()) {
            return lines;
        }
        List<EffectLine> topRank = node.effects().stream().filter(SkillEffect.Seasoning.class::isInstance)
                .map(effect -> ((SkillEffect.Seasoning) effect).atRank(node.maxRank()))
                .map(seasoning -> new EffectLine(EffectPhrases.tone(seasoning), GuiText.of("at_rank", node.maxRank(),
                        RENDERER.line(EffectPhrases.describe(seasoning, SkillTexts::isFraction))))).toList();
        return Stream.concat(lines.stream(), topRank.stream()).toList();
    }

    private static EffectPhrases.Tone tone(SkillEffect effect) {
        return switch (effect) {
            case SkillEffect.Attribute attribute -> signed(AttributeBenefit.benefit(attribute.attribute(), attribute.amount()));
            case SkillEffect.ConditionalAttribute conditional -> signed(AttributeBenefit.benefit(conditional.attribute(), conditional.amount()));
            default -> EffectPhrases.tone(effect);
        };
    }

    private static EffectPhrases.Tone signed(double benefit) {
        return benefit < 0 ? EffectPhrases.Tone.COST : EffectPhrases.Tone.GAIN;
    }

    public static EffectLine effectLine(SkillEffect effect) {
        return new EffectLine(tone(effect), Component.literal(RENDERER.line(EffectPhrases.describe(effect, SkillTexts::isFraction))));
    }

    private static MutableComponent exactEffects(SkillNodeDefinition node) {
        return effectsSentence(node.effects());
    }

    static MutableComponent effectsSentence(List<SkillEffect> effects) {
        return Component.literal(RENDERER.sentence(EffectPhrases.describe(effects, SkillTexts::isFraction)));
    }

    private static boolean isFraction(String attributeId) {
        boolean ownAttribute = Ids.namespace(attributeId).equals(CelestialSkillTree.MODID);
        return ownAttribute || BuiltInRegistries.ATTRIBUTE.getOptional(ResourceLocation.parse(attributeId))
                .filter(PercentageAttribute.class::isInstance).isPresent();
    }
}
