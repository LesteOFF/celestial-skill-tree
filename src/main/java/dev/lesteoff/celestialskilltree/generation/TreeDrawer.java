package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Placement;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Role;
import dev.lesteoff.celestialskilltree.graph.NodeType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

final class TreeDrawer {
    private static final long SEED_SPREAD = 31;
    private static final int MOON_MINORS = TreeShapeGenerator.MOON_LENGTH - 1;
    static final int MINORS_BETWEEN_NOTABLES = 2;

    record Candidate(ThemeDefinition theme, NotableDefinition notable, int level) {
        Placement placement() {
            return Placement.notable(theme.id(), notable.id());
        }

        String key() {
            return theme.id() + "|" + notable.id();
        }
    }

    private final ClassPool pool;
    private final ClassShape shape;
    private final Random random;
    private final Map<String, Slot> slotsByKey = new LinkedHashMap<>();
    private final Map<String, List<Slot>> arcOfSlot = new HashMap<>();
    private final Set<String> besideAGate = new HashSet<>();
    private final Map<String, Placement> placed = new LinkedHashMap<>();
    private final Set<String> usedNotables = new HashSet<>();
    private final MinorDeck deck;

    private TreeDrawer(ClassPool pool, ClassShape shape, int maxCopies, long seed) {
        this.pool = pool;
        this.shape = shape;
        this.random = new Random(seed * SEED_SPREAD + pool.definition().id().hashCode());
        shape.slots().forEach(slot -> slotsByKey.put(slot.key(), slot));
        shape.arcs().forEach(arc -> arc.forEach(slot -> arcOfSlot.put(slot.key(), arc)));
        for (int level = 0; level < shape.gates().size(); level++) {
            shape.gateNeighbours(level).forEach(slot -> besideAGate.add(slot.key()));
        }
        this.deck = new MinorDeck(pool, maxCopies, random);
    }

    static int minorSlots(ClassShape shape) {
        return shape.skillCount() - 1 - shape.keystones().size() - shape.gates().size() - shape.moons().size();
    }

    static List<String> leftOutNotables(ClassPool pool, ClassDraw draw) {
        return leftOut(pool, draw, notable -> true);
    }

    static int notablesWithoutRoom(ClassPool pool, ClassDraw draw) {
        return leftOut(pool, draw, notable -> !notable.traits().amplifiesNeighbours()).size();
    }

    static long lostSlots(ClassShape shape, ClassDraw saved) {
        Set<String> keys = new HashSet<>();
        shape.slots().forEach(slot -> keys.add(slot.key()));
        return saved.placements().keySet().stream().filter(key -> !keys.contains(keyIn(shape, key))).count();
    }

    private static List<String> leftOut(ClassPool pool, ClassDraw draw, Predicate<NotableDefinition> counted) {
        Set<String> placed = new HashSet<>();
        draw.placements().values().stream().filter(placement -> placement.role() != Role.MINOR).forEach(placement -> placement.notable()
                .ifPresent(notable -> placed.add(placement.theme().orElse("") + "/" + notable)));
        return pool.themes().stream().flatMap(theme -> theme.notables().stream().filter(counted).map(notable -> theme.id() + "/" + notable.id()))
                .filter(key -> !placed.contains(key)).sorted().toList();
    }

    static int arcNotables(ClassPool pool) {
        int notables = (int) pool.themes().stream().flatMap(theme -> theme.notables().stream())
                .filter(notable -> !notable.traits().amplifiesNeighbours()).count();
        return notables - Arrays.stream(moonsByTier(pool)).sum();
    }

    static int[] moonsByTier(ClassPool pool) {
        int[] byTier = new int[NotableDefinition.MAX_TIER];
        pool.themes().forEach(theme -> theme.notables().stream().filter(notable -> isPlainNotable(notable)).findFirst()
                .ifPresent(notable -> byTier[notable.tier() - 1]++));
        return byTier;
    }

    static ClassDraw draw(ClassPool pool, ClassShape shape, int maxCopies, long seed, Optional<ClassDraw> previous) {
        TreeDrawer drawer = new TreeDrawer(pool, shape, maxCopies, seed);
        Optional<ClassDraw> saved = previous.map(drawer::withCopyNumbers);
        saved.ifPresent(drawer::keep);
        drawer.placeGates();
        drawer.placeGateNeighbours();
        saved.ifPresent(drawer::keepMinorsBesideGates);
        drawer.placeMoons();
        drawer.placeLeftoverNotables();
        drawer.placeMajors();
        drawer.fillMinors();
        List<String> keystones = drawKeystones(pool, shape.keystones().size(), drawer.random,
                previous.map(ClassDraw::keystones).orElse(List.of()));
        return new ClassDraw(pool.definition().id(), Map.copyOf(drawer.placed), keystones);
    }

    private static boolean isPlainNotable(NotableDefinition notable) {
        return notable.kind() == NodeType.NOTABLE && !notable.traits().amplifiesNeighbours();
    }

    private List<Candidate> candidates() {
        List<Candidate> all = new ArrayList<>();
        int[] tierTwoOrder = {0};
        pool.themes().stream().sorted(Comparator.comparing(ThemeDefinition::id)).forEach(theme -> theme.notables().forEach(notable -> {
            int order = notable.tier() == NotableDefinition.DEFAULT_TIER ? tierTwoOrder[0]++ : 0;
            all.add(new Candidate(theme, notable, ClassShape.levelOfTier(notable.tier(), shape.levels(), order)));
        }));
        return all.stream().filter(candidate -> !usedNotables.contains(candidate.key())).toList();
    }

    private Optional<Candidate> candidate(Placement placement) {
        return placement.theme().filter(theme -> placement.role() != Role.MINOR).flatMap(pool::theme).flatMap(theme -> placement.notable()
                .flatMap(id -> theme.notables().stream().filter(notable -> notable.id().equals(id)).findFirst())
                .map(notable -> new Candidate(theme, notable, 0)));
    }

    private ClassDraw withCopyNumbers(ClassDraw previous) {
        return lostSlots(shape, previous) == 0 ? previous : MinorCopies.numberedAsSaved(previous);
    }

    private void keep(ClassDraw saved) {
        saved.placements().forEach((key, placement) -> {
            Slot slot = slotsByKey.get(keyIn(shape, key));
            if (slot != null && fitsSlot(slot, placement)) {
                put(slot, placement);
            }
        });
    }

    private void keepMinorsBesideGates(ClassDraw saved) {
        saved.placements().forEach((key, placement) -> {
            Slot slot = slotsByKey.get(keyIn(shape, key));
            if (slot != null && besideAGate.contains(slot.key()) && free(slot) && isKnownMinor(placement)) {
                put(slot, placement);
            }
        });
    }

    private boolean isKnownMinor(Placement placement) {
        return placement.role() == Role.MINOR && placement.theme()
                .filter(skill -> skill.equals(TreeDraw.TRUNK_SKILL) || pool.theme(skill).isPresent()).isPresent();
    }

    private static String keyIn(ClassShape shape, String savedKey) {
        return shape.index() + savedKey.substring(Math.max(0, savedKey.indexOf('/')));
    }

    private boolean fitsSlot(Slot slot, Placement placement) {
        boolean gateSlot = slot.kind() == SlotKind.GATE;
        return switch (placement.role()) {
            case GATE -> gateSlot && (placement.isGenerated() || candidate(placement).filter(found -> found.notable().traits().amplifiesNeighbours())
                    .filter(found -> !usedNotables.contains(found.key())).isPresent());
            case NOTABLE -> !gateSlot && roomForNotable(slot) && candidate(placement).filter(found -> !found.notable().traits().amplifiesNeighbours())
                    .filter(found -> !usedNotables.contains(found.key()))
                    .filter(found -> slot.kind() != SlotKind.MOON_TIP || isPlainNotable(found.notable()) || found.notable().kind() == NodeType.MAJOR).isPresent();
            case MINOR -> !gateSlot && !besideAGate.contains(slot.key()) && isKnownMinor(placement);
        };
    }

    private void put(Slot slot, Placement placement) {
        placed.put(slot.key(), placement);
        candidate(placement).ifPresent(found -> usedNotables.add(found.key()));
        if (placement.role() == Role.MINOR) {
            placement.theme().ifPresent(deck::reserve);
        }
    }

    private boolean free(Slot slot) {
        return !placed.containsKey(slot.key());
    }

    private void placeGates() {
        List<Candidate> blackHoles = candidates().stream().filter(candidate -> candidate.notable().traits().amplifiesNeighbours())
                .sorted(Comparator.comparing(candidate -> CatalogEntryParser.notableNodeId(candidate.theme().id(), candidate.notable().id())))
                .toList();
        int next = 0;
        for (Slot gate : shape.gates()) {
            if (free(gate)) {
                put(gate, next < blackHoles.size() ? Placement.gate(blackHoles.get(next).theme().id(), blackHoles.get(next).notable().id())
                        : Placement.generatedGate());
                next++;
            }
        }
    }

    private void placeGateNeighbours() {
        for (int level = 0; level < shape.gates().size(); level++) {
            int gateLevel = level;
            for (Slot slot : shape.gateNeighbours(level)) {
                if (free(slot) && roomForNotable(slot)) {
                    pickNotable(gateLevel, candidate -> isPlainNotable(candidate.notable()))
                            .or(() -> pickNotable(gateLevel, candidate -> candidate.notable().kind() == NodeType.MAJOR))
                            .or(this::takeBackAKeptArcNotable)
                            .ifPresent(found -> put(slot, found.placement()));
                }
            }
        }
    }

    private Optional<Candidate> takeBackAKeptArcNotable() {
        Optional<String> kept = placed.entrySet().stream()
                .filter(entry -> arcOfSlot.containsKey(entry.getKey()) && !besideAGate.contains(entry.getKey()))
                .filter(entry -> candidate(entry.getValue()).filter(found -> !found.notable().traits().amplifiesNeighbours()).isPresent())
                .map(Map.Entry::getKey).sorted().findFirst();
        return kept.flatMap(key -> {
            Placement placement = placed.remove(key);
            return candidate(placement).map(found -> {
                usedNotables.remove(found.key());
                return found;
            });
        });
    }

    private Optional<Candidate> pickNotable(int level, Predicate<Candidate> accepted) {
        List<Candidate> eligible = candidates().stream().filter(accepted).toList();
        List<Candidate> onLevel = eligible.stream().filter(candidate -> candidate.level() == level).toList();
        List<Candidate> choices = onLevel.isEmpty() ? nearestLevel(eligible, level) : onLevel;
        return choices.isEmpty() ? Optional.empty() : Optional.of(take(new ArrayList<>(choices), random, candidate -> candidate.theme().weight()));
    }

    private static List<Candidate> nearestLevel(List<Candidate> eligible, int level) {
        int closest = eligible.stream().mapToInt(candidate -> Math.abs(candidate.level() - level)).min().orElse(0);
        return eligible.stream().filter(candidate -> Math.abs(candidate.level() - level) == closest).toList();
    }

    private void placeMoons() {
        Set<String> themesWithMoon = new HashSet<>();
        shape.moons().stream().filter(moon -> !free(moon.tip())).forEach(moon ->
                placed.get(moon.tip().key()).theme().ifPresent(themesWithMoon::add));
        for (ClassShape.Moon moon : shape.moons()) {
            if (free(moon.tip())) {
                pickNotable(moon.level(), candidate -> isPlainNotable(candidate.notable()) && !themesWithMoon.contains(candidate.theme().id()))
                        .or(() -> pickNotable(moon.level(), candidate -> candidate.notable().kind() == NodeType.MAJOR))
                        .ifPresent(found -> {
                            themesWithMoon.add(found.theme().id());
                            put(moon.tip(), found.placement());
                        });
            }
            Optional<String> theme = Optional.ofNullable(placed.get(moon.tip().key())).flatMap(Placement::theme);
            theme.ifPresent(id -> moon.branch().subList(0, MOON_MINORS).stream().filter(this::free)
                    .forEach(slot -> put(slot, Placement.minor(id))));
        }
    }

    private void placeLeftoverNotables() {
        for (Candidate candidate : candidates().stream().filter(found -> isPlainNotable(found.notable())).toList()) {
            freeArcSlot(candidate.level()).ifPresent(slot -> put(slot, candidate.placement()));
        }
    }

    private void placeMajors() {
        for (Candidate candidate : candidates().stream().filter(found -> found.notable().kind() == NodeType.MAJOR).toList()) {
            freeArcSlot(candidate.level()).ifPresent(slot -> put(slot, candidate.placement()));
        }
    }

    private Optional<Slot> freeArcSlot(int wantedLevel) {
        List<Integer> levels = new ArrayList<>();
        for (int level = 0; level < shape.levels(); level++) {
            levels.add(level);
        }
        levels.sort(Comparator.comparingInt(level -> Math.abs(level - wantedLevel)));
        for (int level : levels) {
            List<Slot> open = shape.arcs().get(level).stream()
                    .filter(slot -> free(slot) && roomForNotable(slot) && !shape.arrivals().contains(slot)).toList();
            if (!open.isEmpty()) {
                return Optional.of(open.get(random.nextInt(open.size())));
            }
        }
        return Optional.empty();
    }

    private boolean roomForNotable(Slot slot) {
        List<Slot> arc = arcOfSlot.get(slot.key());
        if (arc == null) {
            return true;
        }
        int position = arc.indexOf(slot);
        if (position == 0 || position == arc.size() - 1) {
            return false;
        }
        for (int near = position - MINORS_BETWEEN_NOTABLES; near <= position + MINORS_BETWEEN_NOTABLES; near++) {
            if (near != position && near >= 0 && near < arc.size() && takenByANotable(arc.get(near), slot)) {
                return false;
            }
        }
        return true;
    }

    private boolean takenByANotable(Slot near, Slot wanted) {
        boolean reservedForAGate = besideAGate.contains(near.key()) && !besideAGate.contains(wanted.key());
        return reservedForAGate || Optional.ofNullable(placed.get(near.key())).filter(there -> there.role() == Role.NOTABLE).isPresent();
    }

    private void fillMinors() {
        List<List<Slot>> runs = new ArrayList<>();
        runs.add(shape.inner());
        shape.arcs().forEach(runs::add);
        runs.add(shape.stairs());
        shape.moons().forEach(moon -> runs.add(moon.branch()));
        boolean trunkGiven = !placed.containsKey(shape.stairs().get(0).key());
        for (List<Slot> run : runs) {
            List<Slot> open = run.stream().filter(this::free).toList();
            Map<Integer, String> wanted = new HashMap<>();
            if (run == shape.stairs() && trunkGiven) {
                wanted.put(0, TreeDraw.TRUNK_SKILL);
            }
            for (int position = 0; position < open.size(); position++) {
                int at = position;
                neighbourTheme(run, open.get(position)).ifPresent(theme -> wanted.putIfAbsent(at, theme));
            }
            List<String> skills = deck.varied(open.size(), wanted, List.of(), List.of());
            for (int position = 0; position < open.size(); position++) {
                placed.put(open.get(position).key(), Placement.minor(skills.get(position)));
            }
        }
    }

    private Optional<String> neighbourTheme(List<Slot> run, Slot slot) {
        int at = run.indexOf(slot);
        for (int neighbour : List.of(at - 1, at + 1)) {
            if (neighbour >= 0 && neighbour < run.size()) {
                Optional<Placement> there = Optional.ofNullable(placed.get(run.get(neighbour).key()));
                if (there.filter(placement -> placement.role() == Role.NOTABLE).isPresent()) {
                    return there.flatMap(Placement::theme);
                }
            }
        }
        return Optional.empty();
    }

    private static List<String> drawKeystones(ClassPool pool, int count, Random random, List<String> previous) {
        List<KeystoneDefinition> unused = new ArrayList<>(pool.keystones());
        unused.sort(Comparator.comparing(KeystoneDefinition::id));
        String[] chosen = new String[count];
        for (int position = 0; position < Math.min(count, previous.size()); position++) {
            String before = previous.get(position);
            if (unused.removeIf(keystone -> keystone.id().equals(before))) {
                chosen[position] = before;
            }
        }
        for (int position = 0; position < count; position++) {
            if (chosen[position] == null) {
                chosen[position] = take(unused, random, KeystoneDefinition::weight).id();
            }
        }
        return List.of(chosen);
    }

    private static <T> T take(List<T> candidates, Random random, ToIntFunction<T> weight) {
        int roll = random.nextInt(candidates.stream().mapToInt(weight).sum());
        for (int index = 0; index < candidates.size(); index++) {
            roll -= weight.applyAsInt(candidates.get(index));
            if (roll < 0) {
                return candidates.remove(index);
            }
        }
        throw new IllegalStateException("weights changed while drawing");
    }
}
