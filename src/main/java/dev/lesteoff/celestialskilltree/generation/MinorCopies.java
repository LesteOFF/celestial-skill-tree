package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Placement;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Role;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class MinorCopies {
    private static final List<String> RUNS_IN_ORDER = List.of("inner", "arc", "gate", "stair_inner", "stair", "portal_stem", "moon");
    private static final Comparator<String> SAVED_ORDER = Comparator.comparingInt(MinorCopies::runOf)
            .thenComparing(MinorCopies::numbersIn, Arrays::compare);

    private MinorCopies() {
    }

    static TreeDraw numbered(TreeShape shape, TreeDraw draw) {
        Map<String, ClassShape> shapes = new HashMap<>();
        for (int index = 0; index < shape.classes().size(); index++) {
            shapes.put(draw.classes().get(index).classId(), shape.classes().get(index));
        }
        return new TreeDraw(draw.classes().stream().map(drawn -> numbered(shapes.get(drawn.classId()), drawn)).toList(),
                draw.shortcutClass(), draw.star(), draw.specializations());
    }

    static ClassDraw numbered(ClassShape shape, ClassDraw draw) {
        return numbered(shape.slots().stream().map(Slot::key).toList(), draw);
    }

    static ClassDraw numberedAsSaved(ClassDraw draw) {
        return numbered(draw.placements().keySet().stream().sorted(SAVED_ORDER).toList(), draw);
    }

    private static ClassDraw numbered(List<String> keysInOrder, ClassDraw draw) {
        Map<String, Placement> placements = new HashMap<>(draw.placements());
        Set<Placement> taken = new HashSet<>();
        placements.values().stream().filter(placement -> placement.copy().isPresent()).forEach(taken::add);
        for (String key : keysInOrder) {
            Placement placement = placements.get(key);
            if (placement != null && placement.role() == Role.MINOR && placement.copy().isEmpty()) {
                placements.put(key, nextFree(placement.theme().orElseThrow(), taken));
            }
        }
        return new ClassDraw(draw.classId(), Map.copyOf(placements), draw.keystones(), draw.legendaries());
    }

    private static Placement nextFree(String skill, Set<Placement> taken) {
        int copy = 1;
        while (!taken.add(Placement.minor(skill, copy))) {
            copy++;
        }
        return Placement.minor(skill, copy);
    }

    private static int runOf(String key) {
        String slot = key.substring(key.indexOf('/') + 1);
        for (String run : RUNS_IN_ORDER) {
            if (slot.startsWith(run)) {
                return RUNS_IN_ORDER.indexOf(run);
            }
        }
        return RUNS_IN_ORDER.size();
    }

    private static int[] numbersIn(String key) {
        return Arrays.stream(key.substring(key.indexOf('/') + 1).split("_")).filter(part -> part.matches("\\d+"))
                .mapToInt(Integer::parseInt).toArray();
    }
}
