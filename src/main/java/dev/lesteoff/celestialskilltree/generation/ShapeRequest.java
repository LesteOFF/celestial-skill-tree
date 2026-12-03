package dev.lesteoff.celestialskilltree.generation;

import java.util.Collections;
import java.util.List;

public record ShapeRequest(List<ClassBudget> classes, boolean portals, int wheelSlices) {
    public record ClassBudget(int skills, int keystones) {
    }

    public ShapeRequest(List<ClassBudget> classes, boolean portals) {
        this(classes, portals, 0);
    }

    int slices() {
        return Math.max(classes.size(), wheelSlices);
    }

    public static ShapeRequest uniform(int classCount, int skillsPerClass, int keystonesPerClass, boolean portals) {
        return new ShapeRequest(Collections.nCopies(classCount, new ClassBudget(skillsPerClass, keystonesPerClass)), portals);
    }
}
