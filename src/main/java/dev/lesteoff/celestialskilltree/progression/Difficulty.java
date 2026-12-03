package dev.lesteoff.celestialskilltree.progression;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Difficulty {
    public static final double ORDINARY_HEALTH = 20;
    public static final double ORDINARY_DAMAGE = 4;
    public static final int REMEMBERED_TYPES = 32;
    private static final int STRONGEST_TYPES = 4;
    private static final double LARGEST_SAMPLE = 1e9;
    private static final double TYPICAL_PERCENTILE = 0.75;

    private final Track health;
    private final Track damage;

    public Difficulty() {
        this(List.of(), List.of());
    }

    public Difficulty(List<Sample> healthSamples, List<Sample> damageSamples) {
        health = new Track(ORDINARY_HEALTH, healthSamples);
        damage = new Track(ORDINARY_DAMAGE, damageSamples);
    }

    public record Sample(String type, double value) {
    }

    public Track health() {
        return health;
    }

    public Track damage() {
        return damage;
    }

    public static double typicalRatio(Collection<Double> vanilla, Collection<Double> installed) {
        if (vanilla.isEmpty() || installed.isEmpty()) {
            return 1;
        }
        double ordinary = typical(vanilla);
        return ordinary <= 0 ? 1 : Math.max(1, typical(installed) / ordinary);
    }

    private static double typical(Collection<Double> values) {
        List<Double> sorted = values.stream().sorted().toList();
        return sorted.get((int) ((sorted.size() - 1) * TYPICAL_PERCENTILE));
    }

    public static final class Track {
        private final double ordinary;
        private final Map<String, Double> byType = new LinkedHashMap<>();

        private Track(double ordinary, List<Sample> samples) {
            this.ordinary = ordinary;
            samples.forEach(sample -> record(sample.type(), sample.value()));
        }

        public void record(String type, double value) {
            if (!Double.isFinite(value) || value <= 0) {
                return;
            }
            double sample = Math.min(value, LARGEST_SAMPLE);
            Double known = byType.remove(type);
            byType.put(type, known == null ? sample : Math.sqrt(known * sample));
            if (byType.size() > REMEMBERED_TYPES) {
                byType.remove(byType.keySet().iterator().next());
            }
        }

        public double ordinary() {
            return ordinary;
        }

        public List<Sample> samples() {
            return byType.entrySet().stream().map(entry -> new Sample(entry.getKey(), entry.getValue())).toList();
        }

        public double doublings(double floorRatio) {
            List<Double> strongest = new ArrayList<>(byType.values().stream().map(value -> Math.max(floorRatio, value / ordinary))
                    .sorted(Comparator.reverseOrder()).limit(STRONGEST_TYPES).toList());
            strongest.addAll(Collections.nCopies(STRONGEST_TYPES - strongest.size(), floorRatio));
            return strongest.stream().mapToDouble(ratio -> log2(Math.max(1, ratio))).sum() / STRONGEST_TYPES;
        }

        private static double log2(double value) {
            return Math.log(value) / Math.log(2);
        }
    }
}
