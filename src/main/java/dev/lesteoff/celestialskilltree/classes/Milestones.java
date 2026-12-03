package dev.lesteoff.celestialskilltree.classes;

import dev.lesteoff.celestialskilltree.progression.ClassProgress;

import java.util.List;
import java.util.Optional;

public final class Milestones {
    private static final String SEPARATOR = ":";
    private static final int FIELDS = 3;

    public record Milestone(int points, double fraction, int essence) {
        boolean reachedBy(int spent, int allocated, int totalNodes) {
            return totalNodes > 0 && spent >= points && (double) allocated / totalNodes >= fraction;
        }

        public String key() {
            return points + SEPARATOR + fraction;
        }

        public boolean awardedIn(ClassProgress progress) {
            return progress.awardedMilestones().contains(key());
        }
    }

    private Milestones() {
    }

    public static int award(List<Milestone> all, ClassProgress progress, int spent, int allocated, int totalNodes) {
        return all.stream()
                .filter(milestone -> milestone.reachedBy(spent, allocated, totalNodes) && progress.markMilestone(milestone.key()))
                .mapToInt(milestone -> {
                    progress.addEssence(milestone.essence());
                    return milestone.essence();
                })
                .sum();
    }

    public static Optional<Milestone> next(List<Milestone> all, ClassProgress progress) {
        return all.stream().filter(milestone -> !milestone.awardedIn(progress)).findFirst();
    }

    public static Milestone parse(String entry) {
        String[] parts = entry.split(SEPARATOR);
        return new Milestone(Integer.parseInt(parts[0].trim()), Double.parseDouble(parts[1].trim()), Integer.parseInt(parts[2].trim()));
    }

    public static boolean isValid(String entry) {
        try {
            Milestone milestone = parse(entry);
            return entry.split(SEPARATOR).length == FIELDS && milestone.points() >= 0 && milestone.essence() >= 0
                    && milestone.fraction() >= 0 && milestone.fraction() <= 1;
        } catch (RuntimeException invalid) {
            return false;
        }
    }
}
