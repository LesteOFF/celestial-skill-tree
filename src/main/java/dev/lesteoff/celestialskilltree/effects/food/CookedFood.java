package dev.lesteoff.celestialskilltree.effects.food;

import dev.lesteoff.celestialskilltree.graph.SkillEffect;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.function.BinaryOperator;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public record CookedFood(int quality, List<Seasoning> seasonings) {
    private static final Comparator<Seasoning> STRENGTH = Comparator.comparingInt(Seasoning::amplifier).thenComparingInt(Seasoning::durationTicks);

    public record Seasoning(String id, String effect, int durationTicks, int amplifier) {
        static Seasoning of(SkillEffect.Seasoning skill) {
            return new Seasoning(skill.id(), skill.effect(), skill.durationTicks(), skill.amplifier());
        }

        public Seasoning lasting(double factor) {
            return new Seasoning(id, effect, (int) Math.round(durationTicks * factor), amplifier);
        }
    }

    public static CookedFood of(int quality, Collection<Seasoning> seasonings) {
        return new CookedFood(quality, seasonings.stream().sorted(Comparator.comparing(Seasoning::id)).toList());
    }

    public static List<Seasoning> pick(List<SkillEffect.Seasoning> available, Predicate<String> foodIsInTag, int slots) {
        return available.stream()
                .filter(seasoning -> seasoning.itemTag().map(foodIsInTag::test).orElse(true))
                .map(Seasoning::of)
                .collect(Collectors.toMap(Seasoning::id, seasoning -> seasoning, BinaryOperator.maxBy(STRENGTH), TreeMap::new))
                .values().stream()
                .limit(Math.max(0, slots))
                .toList();
    }
}
