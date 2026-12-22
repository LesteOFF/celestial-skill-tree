package dev.lesteoff.celestialskilltree.graph;

import java.util.Optional;

public record Sector(String id, String root, String nameKey, Optional<SectorSpecialization> specialization) {
    public Sector(String id, String root, String nameKey) {
        this(id, root, nameKey, Optional.empty());
    }

    public static Sector rootless(String id, String nameKey) {
        return new Sector(id, "", nameKey);
    }

    public boolean isRootless() {
        return root.isEmpty();
    }
}
