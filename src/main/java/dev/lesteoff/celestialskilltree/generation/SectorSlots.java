package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Placement;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Role;

import java.util.*;

final class SectorSlots {
    final Map<String, Placement> placed;
    final Map<String, Integer> counts = new TreeMap<>();
    final Set<String> locked;
    final List<String> adjustable;
    final Map<String, Set<String>> neighbours = new HashMap<>();
    private final ClassDraw base;

    SectorSlots(ClassShape shape, ClassDraw base, Set<String> protectedSlots, List<TreeShape.Link> links) {
        this.base = base;
        placed = new TreeMap<>(base.placements());
        locked = new HashSet<>(protectedSlots);
        if (!shape.stairs().isEmpty()) locked.add(shape.stairs().getFirst().key());
        for (int level = 0; level < shape.gates().size(); level++) {
            locked.add(shape.gates().get(level).key());
            shape.gateNeighbours(level).forEach(slot -> locked.add(slot.key()));
        }
        Set<String> fixed = new HashSet<>(locked);
        shape.moons().forEach(moon -> moon.branch().forEach(slot -> fixed.add(slot.key())));
        placed.values().stream().filter(p -> p.role() == Role.MINOR)
                .forEach(p -> counts.merge(p.theme().orElseThrow(), 1, Integer::sum));
        adjustable = placed.keySet().stream().filter(key -> !fixed.contains(key) && placed.get(key).role() == Role.MINOR).toList();
        if (links.isEmpty()) {
            connect(shape.inner());
            shape.arcs().forEach(this::connect);
            shape.moons().forEach(moon -> {
                connect(moon.branch());
                link(moon.anchor().key(), moon.branch().getFirst().key());
            });
        } else {
            Set<String> keys = new HashSet<>();
            shape.slots().forEach(slot -> keys.add(slot.key()));
            links.stream().filter(edge -> keys.contains(edge.a()) && keys.contains(edge.b()))
                    .forEach(edge -> link(edge.a(), edge.b()));
        }
    }

    private void connect(List<Slot> run) {
        for (int i = 1; i < run.size(); i++) link(run.get(i - 1).key(), run.get(i).key());
    }

    private void link(String a, String b) {
        neighbours.computeIfAbsent(a, ignored -> new TreeSet<>()).add(b);
        neighbours.computeIfAbsent(b, ignored -> new TreeSet<>()).add(a);
    }

    int count(String theme) {
        return counts.getOrDefault(theme, 0);
    }

    String theme(String key) {
        return placed.get(key).theme().orElseThrow();
    }

    boolean repeats(String key, String theme) {
        return neighbours.getOrDefault(key, Set.of()).stream().anyMatch(other -> Placement.minor(theme).equals(placed.get(other)));
    }

    void replace(String key, String theme) {
        counts.merge(theme(key), -1, Integer::sum);
        counts.merge(theme, 1, Integer::sum);
        placed.put(key, Placement.minor(theme));
    }

    ClassDraw result() {
        return new ClassDraw(base.classId(), Map.copyOf(placed), base.keystones(), base.legendaries());
    }
}
