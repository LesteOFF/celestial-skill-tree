package dev.lesteoff.celestialskilltree.generation;

import java.util.List;
import java.util.Optional;

public record SpecializationProfile(String id, String classId, String nameKey, String descriptionKey, List<String> themes,
                                    Optional<List<String>> notables, boolean requiresNotable) {
    public SpecializationProfile {
        themes = themes.stream().distinct().sorted().toList();
        notables = notables.map(ids -> ids.stream().distinct().sorted().toList());
    }
}
