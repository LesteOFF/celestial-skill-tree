package dev.lesteoff.celestialskilltree.generation;

import java.util.List;

public record SpecializationDraw(String profileId, List<String> themes, List<String> notables) {
    public SpecializationDraw {
        themes = List.copyOf(themes);
        notables = List.copyOf(notables);
    }

    static SpecializationDraw of(SpecializationProfile profile) {
        return new SpecializationDraw(profile.id(), profile.themes(), profile.notables().orElseThrow());
    }
}
