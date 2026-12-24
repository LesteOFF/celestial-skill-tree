package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class TreeTrimmer {
    record Trim(Catalog catalog, String removed) {
    }

    private record Owned(ThemeDefinition theme, NotableDefinition notable) {
        String key() {
            return theme.id() + "/" + notable.id();
        }

        boolean isStrongMinor() {
            return notable.kind() == NodeType.MAJOR;
        }

        boolean isPlain() {
            return notable.kind() == NodeType.NOTABLE && !notable.traits().amplifiesNeighbours();
        }
    }

    private TreeTrimmer() {
    }

    public static List<String> dropOrder(Catalog catalog, String classId) {
        List<String> order = new ArrayList<>();
        Optional<Trim> next = withoutNext(catalog, classId);
        while (next.isPresent()) {
            order.add(next.get().removed());
            next = withoutNext(next.get().catalog(), classId);
        }
        return order;
    }

    static Optional<Trim> withoutNext(Catalog catalog, String classId) {
        List<Owned> all = catalog.themesOf(classId).stream()
                .flatMap(theme -> theme.notables().stream().map(notable -> new Owned(theme, notable))).toList();
        return nextStrongMinor(all).or(() -> nextPlainNotable(all)).map(owned -> new Trim(without(catalog, owned), owned.key()));
    }

    private static Optional<Owned> nextStrongMinor(List<Owned> all) {
        return all.stream().filter(Owned::isStrongMinor)
                .min(Comparator.comparing((Owned owned) -> !repeatsAnAttribute(owned, all))
                        .thenComparingInt(owned -> owned.theme().weight())
                        .thenComparing(Owned::key));
    }

    private static Optional<Owned> nextPlainNotable(List<Owned> all) {
        return all.stream().filter(Owned::isPlain).filter(owned -> keptInTheme(owned, all) > 1)
                .min(Comparator.comparingLong((Owned owned) -> -keptInTheme(owned, all))
                        .thenComparingInt(owned -> owned.theme().weight())
                        .thenComparing(Owned::key));
    }

    private static long keptInTheme(Owned owned, List<Owned> all) {
        return all.stream().filter(other -> other.theme().id().equals(owned.theme().id()) && other.isPlain()).count();
    }

    private static boolean repeatsAnAttribute(Owned owned, List<Owned> all) {
        Set<String> mine = attributes(owned.notable());
        return all.stream().filter(other -> other != owned).anyMatch(other -> !Collections.disjoint(mine, attributes(other.notable())));
    }

    private static Set<String> attributes(NotableDefinition notable) {
        return notable.skill().effects().stream().filter(SkillEffect.Attribute.class::isInstance)
                .map(effect -> ((SkillEffect.Attribute) effect).attribute()).collect(Collectors.toSet());
    }

    private static Catalog without(Catalog catalog, Owned owned) {
        Map<String, ThemeDefinition> themes = new TreeMap<>(catalog.themes());
        ThemeDefinition theme = owned.theme();
        themes.put(theme.id(), new ThemeDefinition(theme.id(), theme.classId(), theme.weight(), theme.minor(),
                theme.notables().stream().filter(notable -> notable != owned.notable()).toList()));
        return new Catalog(catalog.classes(), themes, catalog.keystones(), catalog.legendaries(), catalog.rules(), catalog.specializations());
    }
}
