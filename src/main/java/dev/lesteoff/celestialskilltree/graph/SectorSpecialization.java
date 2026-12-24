package dev.lesteoff.celestialskilltree.graph;

import java.util.List;

public record SectorSpecialization(String nameKey, String descriptionKey, List<String> nodeIds) {
    public SectorSpecialization {
        nodeIds = List.copyOf(nodeIds);
    }
}
