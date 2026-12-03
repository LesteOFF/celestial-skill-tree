package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.progression.ClassProgress;

public final class ClassPointRewards {
    private ClassPointRewards() {
    }

    public static int awardIfActive(ClassProgress progress, String classId, String species, int base, double decay, int floor) {
        if (!progress.isActive(classId)) {
            return 0;
        }
        int granted = Math.max(floor, (int) Math.round(base * Math.pow(decay, progress.speciesGrants(species))));
        progress.countSpeciesGrant(species);
        progress.addPoints(classId, granted);
        return granted;
    }
}
