package dev.lesteoff.celestialskilltree.generation;

import java.util.List;

public record ShapeRequest(List<ClassBudget> classes, boolean portals, int arcLevels, int skillCap, TreeLayout layout, int wheelSlices) {
    public static final int AUTOMATIC_LEVELS = 0;
    public static final int NO_CAP = 0;

    public ShapeRequest(List<ClassBudget> classes, boolean portals, int arcLevels, int skillCap, TreeLayout layout) {
        this(classes, portals, arcLevels, skillCap, layout, TreeRules.ONE_SLICE_PER_CLASS);
    }

    public ShapeRequest(List<ClassBudget> classes, boolean portals) {
        this(classes, portals, AUTOMATIC_LEVELS);
    }

    public ShapeRequest(List<ClassBudget> classes, boolean portals, int arcLevels) {
        this(classes, portals, arcLevels, NO_CAP);
    }

    public ShapeRequest(List<ClassBudget> classes, boolean portals, int arcLevels, int skillCap) {
        this(classes, portals, arcLevels, skillCap, TreeLayout.SEEDED);
    }

    boolean capped() {
        return skillCap != NO_CAP;
    }

    int slices() {
        return Math.max(classes.size(), wheelSlices);
    }

    public record ClassBudget(int skills, int keystones, int[] moonsByTier, int arcNotables, int leftOutLastTime) {
    }
}
