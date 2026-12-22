package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.TreeDraw.ClassDraw;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Placement;
import dev.lesteoff.celestialskilltree.generation.TreeDraw.Role;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import net.minecraft.util.Mth;

import java.util.*;

public final class SectorSpecializer {
    private record Block(List<Slot> slots, String id, int tier, int cost) {
    }

    private final ClassPool pool;
    private final SectorSlots slots;
    private final SpecializationProfile profile;
    private final Map<String, Integer> distance = new HashMap<>();
    private final Map<String, Integer> tie = new HashMap<>();
    private final Map<String, Object> effects = new HashMap<>();

    private SectorSpecializer(ClassPool pool, SectorSlots slots, SpecializationProfile profile, long seed) {
        this.pool = pool;
        this.slots = slots;
        this.profile = profile;
        var random = new Random(seed ^ profile.id().hashCode());
        slots.adjustable.forEach(key -> tie.put(key, random.nextInt()));
        pool.themes().forEach(theme -> {
            var list = theme.minor().effects();
            effects.put(theme.id(), !list.isEmpty() && list.get(0) instanceof SkillEffect.Attribute a ? a.attribute() : list);
        });
    }

    public static ClassDraw propose(ClassPool pool, ClassShape shape, ClassDraw covered, SpecializationProfile profile,
                                    TreeRules rules, long seed, Set<String> lockedSlots) {
        return propose(pool, shape, new SectorSlots(shape, covered, lockedSlots, List.of()), profile, rules, seed);
    }

    static ClassDraw propose(ClassPool pool, ClassShape shape, SectorSlots slots, SpecializationProfile profile,
                             TreeRules rules, long seed) {
        var proposal = new SectorSpecializer(pool, slots, profile, seed);
        proposal.distances(shape);
        proposal.approachNotable(shape);
        var themes = new ArrayList<>(profile.themes());
        Collections.shuffle(themes, new Random(seed ^ profile.id().hashCode()));
        int identities = pool.themes().size() + 1;
        int total = slots.counts.values().stream().mapToInt(Integer::intValue).sum();
        int ordinary = identities - themes.size();
        int capacity = rules.maxCopiesPerSkill() * ordinary + rules.maxSpecializedCopies() * themes.size();
        int limit = Math.max(rules.maxSpecializedCopies(), Mth.positiveCeilDiv(total, identities));
        int floor = total <= capacity ? 1 : Math.min(total / identities,
                (total - rules.maxSpecializedCopies() * themes.size()) / ordinary);
        for (int round = 0; round < 2; round++) {
            for (String theme : themes) {
                if (slots.count(theme) < limit) proposal.addCopy(theme, floor);
            }
        }
        themes.forEach(proposal::bringForward);
        return slots.result();
    }

    private void bringForward(String theme) {
        int nearest = slots.placed.entrySet().stream().filter(entry -> Placement.minor(theme).equals(entry.getValue()))
                .mapToInt(entry -> distance.getOrDefault(entry.getKey(), 100)).min().orElse(100);
        if (nearest <= 8) return;
        var origins = slots.adjustable.stream().filter(key -> slots.theme(key).equals(theme))
                .sorted(Comparator.comparingInt((String key) -> -distance.getOrDefault(key, 100))).toList();
        var targets = slots.adjustable.stream().filter(key -> !profile.themes().contains(slots.theme(key)))
                .filter(key -> !TreeDraw.TRUNK_SKILL.equals(slots.theme(key)) && distance.getOrDefault(key, 100) < nearest)
                .filter(key -> !slots.repeats(key, theme))
                .sorted(Comparator.comparingInt((String key) -> score(key, theme)).thenComparingInt(tie::get)).toList();
        for (String target : targets) {
            for (String origin : origins) {
                if (!slots.repeats(origin, slots.theme(target))) {
                    slots.placed.put(origin, slots.placed.put(target, slots.placed.get(origin)));
                    return;
                }
            }
        }
    }

    private void distances(ClassShape shape) {
        var queue = new ArrayDeque<String>();
        queue.add(shape.hub().key());
        distance.put(queue.getFirst(), 0);
        if (!slots.neighbours.containsKey(shape.hub().key())) {
            for (int i = 0; i < shape.arrivals().size(); i++) {
                String key = shape.arrivals().get(i).key();
                distance.put(key, (i + 1) * 5);
                queue.add(key);
            }
        }
        while (!queue.isEmpty()) {
            String key = queue.remove();
            for (String next : slots.neighbours.getOrDefault(key, Set.of())) {
                if (distance.putIfAbsent(next, distance.get(key) + 1) == null) queue.add(next);
            }
        }
    }

    private void addCopy(String theme, int floor) {
        slots.adjustable.stream().filter(key -> !profile.themes().contains(slots.theme(key)))
                .filter(key -> slots.count(slots.theme(key)) > floor)
                .filter(key -> !slots.repeats(key, theme))
                .min(Comparator.comparingInt((String key) -> -slots.count(slots.theme(key)))
                        .thenComparingInt(key -> score(key, theme)).thenComparingInt(tie::get))
                .ifPresent(key -> slots.replace(key, theme));
    }

    private int score(String key, String theme) {
        int score = distance.getOrDefault(key, 100);
        for (String near : slots.neighbours.getOrDefault(key, Set.of())) {
            var p = slots.placed.get(near);
            if (p == null || p.theme().isEmpty()) continue;
            if (p.role() == Role.NOTABLE && selected(notableKey(p))) score -= 3;
            if (p.role() == Role.MINOR && Objects.equals(effects.get(theme), effects.get(slots.theme(near)))) score += 4;
        }
        return score;
    }

    private boolean selected(String key) {
        return profile.notables().orElse(List.of()).contains(key);
    }

    static String notableKey(Placement placement) {
        return placement.theme().orElseThrow() + "/" + placement.notable().orElseThrow();
    }

    private void approachNotable(ClassShape shape) {
        List<Block> blocks = new ArrayList<>();
        shape.arcs().forEach(arc -> arc.forEach(slot -> addBlock(blocks, List.of(slot))));
        shape.moons().forEach(moon -> addBlock(blocks, moon.branch()));
        blocks.sort(Comparator.comparingInt(Block::cost).thenComparing(Block::id));
        var first = blocks.stream().filter(block -> selected(block.id())).findFirst();
        if (first.isEmpty()) return;
        Block source = first.get();
        for (Block target : blocks) {
            if (target.cost() >= source.cost()) break;
            if (target.tier() == source.tier() && target.slots().size() == source.slots().size()
                    && compatible(source, target) && compatible(target, source)) {
                for (int i = 0; i < source.slots().size(); i++) {
                    String a = source.slots().get(i).key();
                    String b = target.slots().get(i).key();
                    slots.placed.put(a, slots.placed.put(b, slots.placed.get(a)));
                }
                return;
            }
        }
    }

    private boolean compatible(Block source, Block target) {
        if (source.slots().size() == 1) return true;
        String theme = slots.theme(source.slots().get(0).key());
        return !slots.repeats(target.slots().get(0).key(), theme);
    }

    private void addBlock(List<Block> blocks, List<Slot> block) {
        if (block.stream().anyMatch(slot -> slots.locked.contains(slot.key()))) return;
        String key = block.get(block.size() - 1).key();
        var p = slots.placed.get(key);
        if (p == null || p.role() != Role.NOTABLE) return;
        pool.theme(slots.theme(key)).stream().flatMap(theme -> theme.notables().stream())
                .filter(n -> n.id().equals(p.notable().orElseThrow()) && n.kind() == NodeType.NOTABLE)
                .filter(n -> !n.traits().amplifiesNeighbours() && !n.traits().standsAlone())
                .forEach(n -> blocks.add(new Block(block, notableKey(p), n.tier(), distance.getOrDefault(key, 100))));
    }
}
