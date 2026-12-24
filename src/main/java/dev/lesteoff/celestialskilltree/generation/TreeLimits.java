package dev.lesteoff.celestialskilltree.generation;

import java.util.OptionalInt;

public record TreeLimits(OptionalInt skillsPerSector, OptionalInt rings) {
    public static final TreeLimits NONE = new TreeLimits(OptionalInt.empty(), OptionalInt.empty());
    public static final int INNER_RINGS = 1;
    public static final int MIN_RINGS = TreeShapeGenerator.MIN_LEVELS + INNER_RINGS;
    public static final int MAX_RINGS = TreeShapeGenerator.MAX_LEVELS + INNER_RINGS;

    public TreeLimits {
        rings = rings.isPresent() ? OptionalInt.of(Math.max(MIN_RINGS, rings.getAsInt())) : rings;
    }

    public boolean isNone() {
        return skillsPerSector.isEmpty() && rings.isEmpty();
    }

    int arcLevels() {
        return rings.isPresent() ? rings.getAsInt() - INNER_RINGS : ShapeRequest.AUTOMATIC_LEVELS;
    }
}
