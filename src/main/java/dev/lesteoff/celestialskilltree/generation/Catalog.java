package dev.lesteoff.celestialskilltree.generation;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

public record Catalog(Map<String, ClassDefinition> classes, Map<String, ThemeDefinition> themes,
                      Map<String, KeystoneDefinition> keystones, Map<String, LegendaryDefinition> legendaries,
                      TreeRules rules, Map<String, SpecializationProfile> specializations) {
    public Catalog(Map<String, ClassDefinition> classes, Map<String, ThemeDefinition> themes,
                   Map<String, KeystoneDefinition> keystones, Map<String, LegendaryDefinition> legendaries,
                   TreeRules rules) {
        this(classes, themes, keystones, legendaries, rules, Map.of());
    }

    public List<ThemeDefinition> themesOf(String classId) {
        return themes.values().stream().filter(theme -> theme.classId().equals(classId)).toList();
    }

    public List<KeystoneDefinition> keystonesOf(String classId) {
        return keystones.values().stream().filter(keystone -> keystone.classId().equals(classId)).toList();
    }

    public List<LegendaryDefinition> legendariesOf(String classId) {
        return legendaries.values().stream()
                .filter(legendary -> legendary.classId().equals(classId))
                .sorted(Comparator.comparing(LegendaryDefinition::id))
                .toList();
    }
}
