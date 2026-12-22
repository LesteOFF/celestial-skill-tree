package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.NodeType;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;

public final class SpecializationPicker {
    private SpecializationPicker() {
    }

    public static Optional<SpecializationProfile> pick(ClassPool pool, Catalog catalog, long effectiveSeed) {
        var candidates = eligible(pool, catalog);
        if (candidates.isEmpty()) return Optional.empty();
        Random random = new Random(effectiveSeed ^ ("specialization/" + pool.definition().id()).hashCode());
        return Optional.of(candidates.get(random.nextInt(candidates.size())));
    }

    public static List<SpecializationProfile> eligible(ClassPool pool, Catalog catalog) {
        return catalog.specializations().values().stream()
                .filter(profile -> pool.definition().id().equals(profile.classId()))
                .sorted(Comparator.comparing(SpecializationProfile::id))
                .map(profile -> filter(pool, profile))
                .filter(profile -> profile.themes().size() >= 3)
                .filter(profile -> !profile.requiresNotable() || !profile.notables().orElseThrow().isEmpty())
                .toList();
    }

    private static SpecializationProfile filter(ClassPool pool, SpecializationProfile profile) {
        var themes = pool.themes().stream().filter(theme -> profile.themes().contains(theme.id())).toList();
        var notables = themes.stream().flatMap(theme -> theme.notables().stream()
                        .filter(n -> n.kind() == NodeType.NOTABLE && !n.traits().amplifiesNeighbours())
                        .map(n -> theme.id() + "/" + n.id()))
                .filter(id -> profile.notables().map(list -> list.contains(id)).orElse(true)).toList();
        return new SpecializationProfile(profile.id(), profile.classId(), profile.nameKey(), profile.descriptionKey(),
                themes.stream().map(ThemeDefinition::id).toList(), Optional.of(notables), profile.requiresNotable());
    }
}
