package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public final class SeedHighlights {
    public static final int COUNT = 3;

    private static final String KIND_NEIGHBORS = "neighbors";
    private static final String KIND_PORTAL = "portal";
    private static final String KIND_WAY_UP = "way_up";
    private static final double HUB_MARGIN = 240;
    private static final double NODE_MARGIN = 160;
    private static final double MIN_CENTER_DISTANCE = 300;
    private static final double DESTINATION_CHANGE_WEIGHT = 10_000;
    private static final double POSITION_EPSILON = 1.0;
    private static final double ANGLE_EPSILON = 1e-6;
    private static final int MAX_PER_KIND = 2;

    public record Highlight(String kind, String label, double minX, double minY, double maxX, double maxY) {
    }

    private record Candidate(String key, double weight, Highlight highlight) {
        double centerX() {
            return (highlight.minX() + highlight.maxX()) / 2;
        }

        double centerY() {
            return (highlight.minY() + highlight.maxY()) / 2;
        }

        boolean farEnoughFrom(Candidate other) {
            return Math.hypot(centerX() - other.centerX(), centerY() - other.centerY()) >= MIN_CENTER_DISTANCE;
        }
    }

    private SeedHighlights() {
    }

    public static List<Highlight> between(SkillGraphSnapshot shown, SkillGraphSnapshot other, Function<String, String> className) {
        List<Sector> shownSectors = orderedSectors(shown);
        List<Sector> otherSectors = orderedSectors(other);
        Optional<Candidate> neighbors = neighborsCandidate(shown, other, shownSectors, otherSectors);
        List<Candidate> remaining = new ArrayList<>();
        int slices = Math.min(shownSectors.size(), otherSectors.size());
        for (int slice = 0; slice < slices; slice++) {
            portalCandidate(shown, other, shownSectors.get(slice), otherSectors.get(slice), slice, className).ifPresent(remaining::add);
            remaining.addAll(wayUpCandidates(shown, other, shownSectors.get(slice), otherSectors.get(slice), slice));
        }
        remaining.sort(Comparator.comparingDouble(Candidate::weight).reversed().thenComparing(Candidate::key));
        List<Candidate> chosen = select(neighbors, remaining);
        if (chosen.size() < COUNT) {
            return List.of();
        }
        return chosen.stream().map(Candidate::highlight).toList();
    }

    private static List<Candidate> select(Optional<Candidate> neighbors, List<Candidate> remaining) {
        List<Candidate> chosen = new ArrayList<>();
        Map<String, Integer> counts = new HashMap<>();
        neighbors.ifPresent(candidate -> {
            chosen.add(candidate);
            counts.put(candidate.highlight().kind(), 1);
        });
        pickCandidates(remaining, chosen, counts, 1);
        pickCandidates(remaining, chosen, counts, MAX_PER_KIND);
        return chosen;
    }

    private static void pickCandidates(List<Candidate> remaining, List<Candidate> chosen, Map<String, Integer> counts, int maxPerKind) {
        for (Candidate candidate : remaining) {
            if (chosen.size() >= COUNT) {
                return;
            }
            if (chosen.contains(candidate)) {
                continue;
            }
            String kind = candidate.highlight().kind();
            if (counts.getOrDefault(kind, 0) >= maxPerKind) {
                continue;
            }
            if (chosen.stream().allMatch(candidate::farEnoughFrom)) {
                chosen.add(candidate);
                counts.merge(kind, 1, Integer::sum);
            }
        }
    }

    private static Optional<Candidate> neighborsCandidate(SkillGraphSnapshot shown, SkillGraphSnapshot other,
                                                          List<Sector> shownSectors, List<Sector> otherSectors) {
        List<String> shownOrder = shownSectors.stream().map(Sector::id).toList();
        List<String> otherOrder = otherSectors.stream().map(Sector::id).toList();
        if (shownOrder.equals(otherOrder) || shownSectors.isEmpty()) {
            return Optional.empty();
        }
        List<Vec2> hubs = new ArrayList<>();
        shownSectors.forEach(sector -> shown.node(sector.root()).ifPresent(node -> hubs.add(node.position())));
        otherSectors.forEach(sector -> other.node(sector.root()).ifPresent(node -> hubs.add(node.position())));
        Highlight box = boxOf(KIND_NEIGHBORS, "DIFFERENT NEIGHBORS", hubs, HUB_MARGIN);
        return Optional.of(new Candidate(KIND_NEIGHBORS, Double.POSITIVE_INFINITY, box));
    }

    private static Optional<Candidate> portalCandidate(SkillGraphSnapshot shown, SkillGraphSnapshot other,
                                                       Sector shownSector, Sector otherSector, int slice,
                                                       Function<String, String> className) {
        Optional<SkillNodeDefinition> shownPortal = portalOf(shown, shownSector.id());
        Optional<SkillNodeDefinition> otherPortal = portalOf(other, otherSector.id());
        if (shownPortal.isEmpty() || otherPortal.isEmpty()) {
            return Optional.empty();
        }
        Optional<String> shownDest = shown.portalDestination(shownPortal.get().id()).flatMap(shown::node).map(SkillNodeDefinition::sector);
        Optional<String> otherDest = other.portalDestination(otherPortal.get().id()).flatMap(other::node).map(SkillNodeDefinition::sector);
        if (shownDest.isEmpty() || otherDest.isEmpty()) {
            return Optional.empty();
        }
        double distance = shownPortal.get().position().distanceTo(otherPortal.get().position());
        boolean destChanged = !shownDest.get().equals(otherDest.get());
        if (!destChanged && distance <= POSITION_EPSILON) {
            return Optional.empty();
        }
        double weight = (destChanged ? DESTINATION_CHANGE_WEIGHT : 0) + distance;
        String label = "PORTAL TO " + className.apply(shownDest.get()).toUpperCase(Locale.ROOT);
        Highlight box = boxOf(KIND_PORTAL, label, List.of(shownPortal.get().position(), otherPortal.get().position()), NODE_MARGIN);
        return Optional.of(new Candidate(KIND_PORTAL + ":" + slice, weight, box));
    }

    private static List<Candidate> wayUpCandidates(SkillGraphSnapshot shown, SkillGraphSnapshot other,
                                                   Sector shownSector, Sector otherSector, int slice) {
        List<SkillNodeDefinition> shownGates = gatesOf(shown, shownSector.id());
        List<SkillNodeDefinition> otherGates = gatesOf(other, otherSector.id());
        List<Candidate> candidates = new ArrayList<>();
        int count = Math.min(shownGates.size(), otherGates.size());
        for (int level = 0; level < count; level++) {
            Vec2 first = shownGates.get(level).position();
            Vec2 second = otherGates.get(level).position();
            double distance = first.distanceTo(second);
            if (distance > POSITION_EPSILON) {
                Highlight box = boxOf(KIND_WAY_UP, "NEW WAY UP", List.of(first, second), NODE_MARGIN);
                candidates.add(new Candidate(KIND_WAY_UP + ":" + slice + ":" + level, distance, box));
            }
        }
        return candidates;
    }

    private static List<Sector> orderedSectors(SkillGraphSnapshot graph) {
        return graph.sectors().stream()
                .filter(sector -> !sector.isRootless() && graph.node(sector.root()).isPresent())
                .sorted(Comparator.comparingDouble(sector -> clockwiseAngle(graph.node(sector.root()).orElseThrow().position())))
                .toList();
    }

    private static double clockwiseAngle(Vec2 position) {
        double angle = Math.atan2(position.y(), position.x()) + Math.PI / 2;
        return angle < -ANGLE_EPSILON ? angle + 2 * Math.PI : angle;
    }

    private static Optional<SkillNodeDefinition> portalOf(SkillGraphSnapshot graph, String sectorId) {
        return graph.nodes().values().stream()
                .filter(node -> node.type() == NodeType.PORTAL && node.sector().equals(sectorId))
                .findFirst();
    }

    private static List<SkillNodeDefinition> gatesOf(SkillGraphSnapshot graph, String sectorId) {
        return graph.nodes().values().stream()
                .filter(node -> node.sector().equals(sectorId) && node.traits().amplifiesNeighbours())
                .sorted(Comparator.comparingDouble(node -> Math.hypot(node.position().x(), node.position().y())))
                .toList();
    }

    private static Highlight boxOf(String kind, String label, List<Vec2> points, double margin) {
        double minX = points.stream().mapToDouble(Vec2::x).min().orElse(0) - margin;
        double minY = points.stream().mapToDouble(Vec2::y).min().orElse(0) - margin;
        double maxX = points.stream().mapToDouble(Vec2::x).max().orElse(0) + margin;
        double maxY = points.stream().mapToDouble(Vec2::y).max().orElse(0) + margin;
        return new Highlight(kind, label, minX, minY, maxX, maxY);
    }
}
