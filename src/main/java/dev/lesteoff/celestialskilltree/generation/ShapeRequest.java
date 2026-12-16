package dev.lesteoff.celestialskilltree.generation;

import java.util.List;

public record ShapeRequest(List<ClassBudget> classes, boolean portals, int arcLevels, int skillCap) {
    public static final int AUTOMATIC_LEVELS = 0;
    public static final int NO_CAP = 0;

    public ShapeRequest(List<ClassBudget> classes, boolean portals) {
        this(classes, portals, AUTOMATIC_LEVELS);
    }

    public ShapeRequest(List<ClassBudget> classes, boolean portals, int arcLevels) {
        this(classes, portals, arcLevels, NO_CAP);
    }

    boolean capped() {
        return skillCap != NO_CAP;
    }

    public record ClassBudget(int skills, int keystones, int[] moonsByTier, int arcNotables, int leftOutLastTime) {
    }
}
