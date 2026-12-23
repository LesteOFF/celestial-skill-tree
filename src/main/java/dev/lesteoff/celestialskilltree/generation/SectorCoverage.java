package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;

import java.util.*;

public final class SectorCoverage {
    public record Result(ClassDraw draw, List<String> missing, boolean feasible) {
    }

    private SectorCoverage() {
    }

    public static Result cover(ClassPool pool, ClassShape shape, ClassDraw base, TreeRules rules, Set<String> lockedSlots) {
        return cover(pool, new SectorSlots(shape, base, lockedSlots, List.of()), rules);
    }

    static Result cover(ClassPool pool, SectorSlots slots, TreeRules rules) {
        var themes = pool.themes().stream().map(ThemeDefinition::id).sorted().toList();
        int cap = rules.maxCopiesPerSkill();
        List<String> missing = new ArrayList<>();
        for (String theme : themes) {
            if (slots.count(theme) != 0) continue;
            var donor = slots.adjustable.stream().filter(key -> slots.count(slots.theme(key)) > 1)
                    .min(Comparator.comparingInt((String key) -> -slots.count(slots.theme(key))).thenComparing(String::compareTo));
            donor.ifPresentOrElse(key -> slots.replace(key, theme), () -> missing.add(theme));
        }
        List<String> available = new ArrayList<>(themes);
        available.add(TreeDraw.TRUNK_SKILL);
        balance(slots, available, cap);
        var draw = slots.result();
        missing.addAll(TreeDrawer.leftOutNotables(pool, draw));
        boolean withinCap = slots.counts.values().stream().allMatch(count -> count <= cap);
        return new Result(draw, List.copyOf(missing), missing.isEmpty() && withinCap);
    }

    private static void balance(SectorSlots slots, List<String> themes, int cap) {
        while (true) {
            int minimum = themes.stream().mapToInt(slots::count).min().orElse(0);
            int threshold = minimum < cap ? cap : minimum + 1;
            var donor = slots.adjustable.stream().map(slots::theme).filter(id -> slots.count(id) > threshold)
                    .max(Comparator.comparingInt(slots::count));
            if (donor.isEmpty()) return;
            String theme = themes.stream().filter(id -> slots.count(id) == minimum)
                    .min(Comparator.comparing(id -> id.equals(TreeDraw.TRUNK_SKILL))).orElseThrow();
            String key = slots.adjustable.stream().filter(k -> slots.theme(k).equals(donor.get()))
                    .min(Comparator.comparing((String k) -> slots.repeats(k, theme))
                            .thenComparing(k -> !slots.repeats(k, donor.get()))).orElseThrow();
            slots.replace(key, theme);
        }
    }
}
