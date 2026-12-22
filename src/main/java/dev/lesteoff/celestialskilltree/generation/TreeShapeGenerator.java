package dev.lesteoff.celestialskilltree.generation;

import dev.lesteoff.celestialskilltree.generation.Canvas.Segment;
import dev.lesteoff.celestialskilltree.generation.TreeShape.Link;
import dev.lesteoff.celestialskilltree.generation.TreeShape.LinkKind;
import dev.lesteoff.celestialskilltree.graph.Vec2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

public final class TreeShapeGenerator {
    public static final int MAX_KEYSTONES = 100;
    public static final int MIN_LEVELS = 3;
    public static final int MAX_LEVELS = 5;
    public static final int MOON_LENGTH = 3;
    private static final String INNER = "inner";
    private static final double LEVEL_SHARE_OF_BUDGET = 0.6;
    public static final int STAIR_SLOTS = 2;
    public static final int MIN_ARC_SLOTS = 12;
    public static final int GATE_SPAN = TreeDrawer.MINORS_BETWEEN_NOTABLES + 1;
    private static final int NOTABLE_STRIDE = GATE_SPAN;
    private static final double MOON_STEP = 65;
    private static final int MIN_MOON_GAP = 3;
    private static final int MIN_GATE_GAP = 2;
    private static final int GATE_DRAW_ATTEMPTS = 16;
    private static final double MIN_CLIMB_RATIO = 0.85;
    private static final double MAX_CLIMB_RATIO = 1.15;
    private static final double GATE_LIFT = 60;
    private static final double PORTAL_STEM = 90;
    private static final double PORTAL_DISTANCE = 170;
    private static final long SEED_SPREAD = 31;
    private static final double KEYSTONE_DISTANCE = 130;
    private static final double KEYSTONE_ROW_STEP = 120;
    private static final double KEYSTONE_SPACING = 100;

    record PortalPair(int first, int second) {
        boolean joins(int classIndex) {
            return first == classIndex || second == classIndex;
        }
    }

    private record GatePlan(int[] edges, int walkDistance) {
    }

    private static final class Builder {
        final int index;
        final long seed;
        final Random random;
        final List<Link> links = new ArrayList<>();
        final List<Slot> stairs = new ArrayList<>();
        final List<Slot> arrivals = new ArrayList<>();
        final List<Slot> gates = new ArrayList<>();
        final List<Integer> gateEdges = new ArrayList<>();
        final List<ClassShape.Moon> moons = new ArrayList<>();
        final List<Slot> keystones = new ArrayList<>();
        final List<Slot> portals = new ArrayList<>();
        final List<Integer> portalAnchors = new ArrayList<>();
        int portalLevel = -1;
        List<List<Slot>> arcs = new ArrayList<>();
        List<Slot> inner = new ArrayList<>();
        int[] lengths;
        Wheel wheel;
        Slot hub;

        Builder(int index, long seed, Wheel wheel) {
            this.index = index;
            this.seed = seed;
            this.wheel = wheel;
            this.random = new Random(seed * SEED_SPREAD + index);
        }

        double angle(int level, int position) {
            return wheel.arcAngle(level, position, lengths[level]);
        }

        ClassShape build() {
            return new ClassShape(index, hub, List.copyOf(inner), List.copyOf(arcs.stream().map(List::copyOf).toList()), List.copyOf(arrivals),
                    List.copyOf(gates), List.copyOf(gateEdges), List.copyOf(moons), List.copyOf(stairs), List.copyOf(keystones), List.copyOf(portals));
        }
    }

    private TreeShapeGenerator() {
    }

    public static TreeShape generate(ShapeRequest request, long seed) {
        Wheel wheel = new Wheel(request.classes().size());
        List<PortalPair> portalPairs = request.portals() ? portalPairs(wheel.classCount()) : List.of();
        int[] portalCounts = IntStream.range(0, request.classes().size())
                .map(classIndex -> (int) portalPairs.stream().filter(pair -> pair.joins(classIndex)).count()).toArray();
        int levels = request.arcLevels() != ShapeRequest.AUTOMATIC_LEVELS ? request.arcLevels() : IntStream.range(0, request.classes().size())
                .map(index -> levelCount(wheel, request.classes().get(index), portalCounts[index])).max().orElse(MIN_LEVELS);
        if (request.capped() && request.arcLevels() == ShapeRequest.AUTOMATIC_LEVELS) {
            levels = levelsUnderCap(wheel, request, portalCounts, levels);
        }
        int[] lengths = new int[levels];
        for (int index = 0; index < request.classes().size(); index++) {
            int[] wanted = arcLengths(wheel, levels, request.classes().get(index), portalCounts[index]);
            for (int level = 0; level < levels; level++) {
                lengths[level] = Math.max(lengths[level], wanted[level]);
            }
        }
        int[] moonCaps = new int[request.classes().size()];
        Arrays.fill(moonCaps, Integer.MAX_VALUE);
        TreeShape shape = assemble(wheel, request, portalPairs, portalCounts, lengths, moonCaps, seed);
        if (!request.capped()) {
            return shape;
        }
        int floor = levels * MIN_ARC_SLOTS;
        while (true) {
            int[] excess = shape.classes().stream().mapToInt(found -> found.skillCount() - request.skillCap()).toArray();
            int worst = Arrays.stream(excess).max().orElse(0);
            int arcs = Arrays.stream(lengths).sum();
            if (worst <= 0) {
                return shape;
            }
            if (arcs > floor) {
                lengths = shrunk(wheel, lengths, Math.max(floor, arcs - Math.max(1, worst / 2)));
            } else if (!fewerMoons(shape, excess, moonCaps)) {
                return shape;
            }
            shape = assemble(wheel, request, portalPairs, portalCounts, lengths, moonCaps, seed);
        }
    }

    private static boolean fewerMoons(TreeShape shape, int[] excess, int[] moonCaps) {
        boolean changed = false;
        for (ClassShape found : shape.classes()) {
            int moons = found.moons().size();
            if (excess[found.index()] > 0 && moons > 0) {
                moonCaps[found.index()] = Math.max(0, moons - (excess[found.index()] + MOON_LENGTH - 1) / MOON_LENGTH);
                changed = true;
            }
        }
        return changed;
    }

    private static TreeShape assemble(Wheel wheel, ShapeRequest request, List<PortalPair> portalPairs, int[] portalCounts, int[] lengths,
                                      int[] moonCaps, long seed) {
        Canvas canvas = new Canvas();
        List<Builder> builders = new ArrayList<>();
        for (int index = 0; index < request.classes().size(); index++) {
            Builder builder = new Builder(index, seed, wheel);
            buildStructure(wheel, builder, request.classes().get(index), portalCounts[index], lengths, request.layout(), canvas);
            builders.add(builder);
        }
        for (int index = 0; index < builders.size(); index++) {
            ShapeRequest.ClassBudget budget = request.classes().get(index);
            Builder builder = builders.get(index);
            placeMoons(wheel, builder, withAtMost(moonsPerLevel(builder, budget), moonCaps[index]), canvas);
        }
        List<Link> links = new ArrayList<>();
        builders.forEach(builder -> links.addAll(builder.links));
        linkBridges(builders, links);
        linkPortals(builders, portalPairs, links);
        return new TreeShape(builders.stream().map(Builder::build).toList(), List.copyOf(links));
    }

    static List<PortalPair> portalPairs(int classCount) {
        int half = classCount / 2;
        List<PortalPair> pairs = new ArrayList<>();
        for (int index = 0; index < half; index++) {
            pairs.add(new PortalPair(index, index + half));
        }
        return pairs;
    }

    static int levelCount(Wheel wheel, ShapeRequest.ClassBudget budget, int portalCount) {
        int chosen = MIN_LEVELS;
        for (int levels = MIN_LEVELS; levels <= MAX_LEVELS; levels++) {
            if (fixedSlots(wheel, levels, portalCount) <= levelBudget(budget, levels, portalCount)) {
                chosen = levels;
            }
        }
        return chosen;
    }

    private static double levelBudget(ShapeRequest.ClassBudget budget, int levels, int portalCount) {
        int spacedNotables = NOTABLE_STRIDE * (budget.arcNotables() + levels);
        return Math.max(budget.skills() * LEVEL_SHARE_OF_BUDGET, framing(levels, portalCount) + spacedNotables)
                + NOTABLE_STRIDE * budget.leftOutLastTime();
    }

    private static int fixedSlots(Wheel wheel, int levels, int portalCount) {
        int arcs = IntStream.range(0, levels).map(wheel::arcCapacity).sum();
        return framing(levels, portalCount) + arcs;
    }

    private static int framing(int levels, int portalCount) {
        return 1 + STAIR_SLOTS + STAIR_SLOTS * (levels - 1) + portalCount;
    }

    static int[] arcLengths(Wheel wheel, int levels, ShapeRequest.ClassBudget budget, int portalCount) {
        int room = (int) levelBudget(budget, levels, portalCount) - framing(levels, portalCount);
        int full = IntStream.range(0, levels).map(wheel::arcCapacity).sum();
        double ratio = Math.min(1, (double) room / full);
        return IntStream.range(0, levels)
                .map(level -> Math.min(wheel.arcCapacity(level), Math.max(MIN_ARC_SLOTS, (int) Math.floor(wheel.arcCapacity(level) * ratio))))
                .toArray();
    }

    private static int fixedSkills(Wheel wheel, int levels, ShapeRequest.ClassBudget budget, int portalCount) {
        int climbs = levels + 1;
        int gates = levels - 1;
        return 1 + wheel.capacityAt(wheel.innerRadius()) + STAIR_SLOTS * climbs + portalCount + gates + keystoneCount(budget);
    }

    private static int roomUnderCap(Wheel wheel, ShapeRequest request, int index, int portalCount, int levels) {
        return request.skillCap() - fixedSkills(wheel, levels, request.classes().get(index), portalCount);
    }

    private static int tightestRoom(Wheel wheel, ShapeRequest request, int[] portalCounts, int levels) {
        return IntStream.range(0, request.classes().size()).map(index -> roomUnderCap(wheel, request, index, portalCounts[index], levels))
                .min().orElse(0);
    }

    private static int levelsUnderCap(Wheel wheel, ShapeRequest request, int[] portalCounts, int levels) {
        int chosen = levels;
        while (chosen > MIN_LEVELS && tightestRoom(wheel, request, portalCounts, chosen) < chosen * MIN_ARC_SLOTS) {
            chosen--;
        }
        return chosen;
    }

    private static int[] shrunk(Wheel wheel, int[] lengths, int total) {
        int[] capped = lengths.clone();
        while (Arrays.stream(capped).sum() > total) {
            int fullest = IntStream.range(0, capped.length).filter(level -> capped[level] > MIN_ARC_SLOTS).boxed()
                    .max(Comparator.comparingDouble(level -> (double) capped[level] / wheel.arcCapacity(level))).orElseThrow();
            capped[fullest]--;
        }
        return capped;
    }

    private static int[] withAtMost(int[] wanted, int total) {
        int[] kept = wanted.clone();
        while (Arrays.stream(kept).sum() > total) {
            int most = IntStream.range(0, kept.length).boxed().max(Comparator.comparingInt(level -> kept[level])).orElseThrow();
            kept[most]--;
        }
        return kept;
    }

    private static int keystoneCount(ShapeRequest.ClassBudget budget) {
        return Math.max(0, Math.min(MAX_KEYSTONES, budget.keystones()));
    }

    private static void buildStructure(Wheel wheel, Builder builder, ShapeRequest.ClassBudget budget, int portalCount, int[] lengths,
                                       TreeLayout layout, Canvas canvas) {
        int levels = lengths.length;
        builder.hub = new Slot(builder.index + "/hub", SlotKind.HUB, wheel.at(builder.index, wheel.hubRadius(), 0));
        builder.inner = buildInnerRing(wheel, builder.index);
        builder.lengths = lengths.clone();
        builder.arcs = buildArcs(wheel, builder.index, builder.lengths);
        Slot innerArrival = climb(wheel, builder, builder.hub, wheel.hubRadius(), 0, builder.inner, wheel.innerRadius(), INNER);
        double innerAngle = wheel.angleAt(wheel.innerRadius(), builder.inner.indexOf(innerArrival), builder.inner.size());
        Slot arrival = climb(wheel, builder, innerArrival, wheel.innerRadius(), innerAngle, builder.arcs.get(0), wheel.arcRadius(0), "0");
        builder.arrivals.add(arrival);
        linkArcs(builder);
        int[] chosenEdges = chooseGateEdges(wheel, builder, arrival, layout);
        for (int level = 0; level < levels - 1; level++) {
            List<Slot> arc = builder.arcs.get(level);
            int edge = chosenEdges[level];
            double angle = gateAngle(builder, level, edge);
            double radius = wheel.arcRadius(level) + GATE_LIFT;
            Slot gate = new Slot(builder.index + "/gate_" + level, SlotKind.GATE, wheel.at(builder.index, radius, angle));
            builder.links.add(new Link(arc.get(edge).key(), gate.key(), LinkKind.RING));
            builder.links.add(new Link(gate.key(), arc.get(edge + GATE_SPAN).key(), LinkKind.RING));
            builder.gates.add(gate);
            builder.gateEdges.add(edge);
            arrival = climb(wheel, builder, gate, radius, angle, builder.arcs.get(level + 1), wheel.arcRadius(level + 1), String.valueOf(level + 1));
            builder.arrivals.add(arrival);
        }
        addToCanvas(builder, canvas);
        buildPortals(wheel, builder, portalCount, layout, canvas);
        buildCrown(wheel, builder, keystoneCount(budget), canvas);
    }

    private static int[] chooseGateEdges(Wheel wheel, Builder builder, Slot firstArrival, TreeLayout layout) {
        int initialSide = builder.random.nextBoolean() ? 1 : -1;
        GatePlan legacy = planLegacyGates(wheel, builder, firstArrival, initialSide);
        if (!layout.seededPaths()) {
            return legacy.edges();
        }
        int fixed = fixedClimbCost(builder.arcs.size());
        int legacyCost = fixed + legacy.walkDistance();
        for (int attempt = 0; attempt < GATE_DRAW_ATTEMPTS; attempt++) {
            GatePlan candidate = planSeededGates(wheel, builder, firstArrival);
            double ratio = (double) (fixed + candidate.walkDistance()) / legacyCost;
            if (ratio >= MIN_CLIMB_RATIO && ratio <= MAX_CLIMB_RATIO) {
                return candidate.edges();
            }
        }
        return legacy.edges();
    }

    private static GatePlan planLegacyGates(Wheel wheel, Builder builder, Slot firstArrival, int initialSide) {
        int levels = builder.arcs.size();
        int[] edges = new int[levels - 1];
        int walk = 0;
        int side = initialSide;
        Slot arrival = firstArrival;
        for (int level = 0; level < levels - 1; level++) {
            List<Slot> arc = builder.arcs.get(level);
            int arrivalIndex = arc.indexOf(arrival);
            int edge = gateEdge(arc, arrivalIndex, side);
            side = edge > arrivalIndex ? -1 : 1;
            edges[level] = edge;
            walk += gateDistance(arrivalIndex, edge);
            arrival = nextArrival(wheel, builder, level, edge);
        }
        return new GatePlan(edges, walk);
    }

    private static GatePlan planSeededGates(Wheel wheel, Builder builder, Slot firstArrival) {
        int levels = builder.arcs.size();
        int[] edges = new int[levels - 1];
        int walk = 0;
        Slot arrival = firstArrival;
        for (int level = 0; level < levels - 1; level++) {
            List<Slot> arc = builder.arcs.get(level);
            int arrivalIndex = arc.indexOf(arrival);
            int edge = seededGateEdge(arc, arrivalIndex, builder.random);
            edges[level] = edge;
            walk += gateDistance(arrivalIndex, edge);
            arrival = nextArrival(wheel, builder, level, edge);
        }
        return new GatePlan(edges, walk);
    }

    private static double gateAngle(Builder builder, int level, int edge) {
        return (builder.angle(level, edge) + builder.angle(level, edge + GATE_SPAN)) / 2;
    }

    private static int gateDistance(int arrival, int edge) {
        return Math.min(Math.abs(edge - arrival), Math.abs(edge + GATE_SPAN - arrival));
    }

    private static int fixedClimbCost(int levels) {
        return 1 + (levels + 1) * (STAIR_SLOTS + 1) + (levels - 1);
    }

    private static Slot nextArrival(Wheel wheel, Builder builder, int level, int edge) {
        double angle = gateAngle(builder, level, edge);
        double radius = wheel.arcRadius(level) + GATE_LIFT;
        return arrivalOn(wheel, builder.index, radius, angle, builder.arcs.get(level + 1), wheel.arcRadius(level + 1));
    }

    private static Slot arrivalOn(Wheel wheel, int classIndex, double fromRadius, double angle, List<Slot> ring, double ringRadius) {
        double step = (ringRadius - fromRadius) / (STAIR_SLOTS + 1);
        Vec2 top = wheel.at(classIndex, fromRadius + STAIR_SLOTS * step, angle);
        return ring.stream().min(Comparator.comparingDouble(slot -> slot.position().distanceTo(top))).orElseThrow();
    }

    private static List<Slot> buildInnerRing(Wheel wheel, int index) {
        int length = wheel.capacityAt(wheel.innerRadius());
        List<Slot> ring = new ArrayList<>();
        for (int position = 0; position < length; position++) {
            ring.add(new Slot(index + "/" + INNER + "_" + position, SlotKind.ARC,
                    wheel.at(index, wheel.innerRadius(), wheel.angleAt(wheel.innerRadius(), position, length))));
        }
        return ring;
    }

    private static List<List<Slot>> buildArcs(Wheel wheel, int index, int[] lengths) {
        List<List<Slot>> arcs = new ArrayList<>();
        for (int level = 0; level < lengths.length; level++) {
            List<Slot> arc = new ArrayList<>();
            for (int position = 0; position < lengths[level]; position++) {
                arc.add(new Slot(index + "/arc_" + level + "_" + position, SlotKind.ARC,
                        wheel.at(index, wheel.arcRadius(level), wheel.arcAngle(level, position, lengths[level]))));
            }
            arcs.add(arc);
        }
        return arcs;
    }

    private static Slot climb(Wheel wheel, Builder builder, Slot from, double fromRadius, double angle, List<Slot> ring, double ringRadius,
                              String ringName) {
        Slot previous = from;
        double step = (ringRadius - fromRadius) / (STAIR_SLOTS + 1);
        for (int number = 1; number <= STAIR_SLOTS; number++) {
            Slot stair = new Slot(builder.index + "/stair_" + ringName + "_" + number, SlotKind.STAIR,
                    wheel.at(builder.index, fromRadius + number * step, angle));
            builder.links.add(new Link(previous.key(), stair.key(), LinkKind.PATH));
            builder.stairs.add(stair);
            previous = stair;
        }
        Slot top = previous;
        Slot arrival = ring.stream().min(Comparator.comparingDouble(slot -> slot.position().distanceTo(top.position()))).orElseThrow();
        builder.links.add(new Link(previous.key(), arrival.key(), LinkKind.PATH));
        return arrival;
    }

    private static List<Integer> validGateEdges(List<Slot> arc, int arrival) {
        return IntStream.range(1, arc.size() - 1 - GATE_SPAN).boxed()
                .filter(edge -> arrival < edge - MIN_GATE_GAP + 1 || arrival > edge + GATE_SPAN + MIN_GATE_GAP - 1)
                .toList();
    }

    private static int gateEdge(List<Slot> arc, int arrival, int side) {
        int ideal = arrival + side * Math.max(MIN_GATE_GAP, arc.size() / 4);
        return validGateEdges(arc, arrival).stream()
                .min(Comparator.comparingInt((Integer edge) -> Integer.signum(edge - arrival) == side ? 0 : 1)
                        .thenComparingInt(edge -> Math.abs(edge - ideal)))
                .orElseThrow(() -> new IllegalStateException("an arc of " + arc.size() + " slots has no room for a gate"));
    }

    private static int seededGateEdge(List<Slot> arc, int arrival, Random random) {
        List<Integer> valid = validGateEdges(arc, arrival);
        if (valid.isEmpty()) {
            throw new IllegalStateException("an arc of " + arc.size() + " slots has no room for a gate");
        }
        List<Integer> left = valid.stream().filter(edge -> edge < arrival).toList();
        List<Integer> right = valid.stream().filter(edge -> edge > arrival).toList();
        List<Integer> candidates;
        if (!left.isEmpty() && !right.isEmpty()) {
            candidates = random.nextBoolean() ? right : left;
        } else {
            candidates = !left.isEmpty() ? left : right;
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    private static void linkArcs(Builder builder) {
        List<List<Slot>> rings = new ArrayList<>(builder.arcs);
        rings.add(builder.inner);
        for (List<Slot> arc : rings) {
            for (int position = 1; position < arc.size(); position++) {
                builder.links.add(new Link(arc.get(position - 1).key(), arc.get(position).key(), LinkKind.RING));
            }
        }
    }

    private static void addToCanvas(Builder builder, Canvas canvas) {
        List<Slot> slots = new ArrayList<>(List.of(builder.hub));
        slots.addAll(builder.inner);
        builder.arcs.forEach(slots::addAll);
        slots.addAll(builder.gates);
        slots.addAll(builder.stairs);
        canvas.add(slots.stream().map(Slot::position).toList(), segments(builder.links, slots));
    }

    private static List<Segment> segments(List<Link> links, List<Slot> slots) {
        List<Segment> segments = new ArrayList<>();
        for (Link link : links) {
            Slot a = slots.stream().filter(slot -> slot.key().equals(link.a())).findFirst().orElseThrow();
            Slot b = slots.stream().filter(slot -> slot.key().equals(link.b())).findFirst().orElseThrow();
            segments.add(new Segment(a.position(), b.position()));
        }
        return segments;
    }

    private static List<Integer> reserved(Builder builder, int level) {
        List<Slot> arc = builder.arcs.get(level);
        List<Integer> taken = new ArrayList<>(List.of(0, arc.size() - 1, arc.indexOf(builder.arrivals.get(level))));
        if (level < builder.gateEdges.size()) {
            int edge = builder.gateEdges.get(level);
            IntStream.rangeClosed(edge, edge + GATE_SPAN).forEach(taken::add);
        }
        return taken;
    }

    private static void buildPortals(Wheel wheel, Builder builder, int portalCount, TreeLayout layout, Canvas canvas) {
        int levels = builder.arcs.size();
        int level = layout.seededPaths() && levels >= MIN_LEVELS
                ? 1 + builder.random.nextInt(levels - 2)
                : (levels - 1) / 2;
        builder.portalLevel = level;
        List<Slot> arc = builder.arcs.get(level);
        List<Integer> candidates = portalCandidates(builder, level, layout);
        for (int number = 0; number < portalCount; number++) {
            for (int position : candidates) {
                if (builder.portalAnchors.contains(position)) {
                    continue;
                }
                double angle = builder.angle(level, position);
                String suffix = number == 0 ? "" : "_" + (number + 1);
                Slot stem = new Slot(builder.index + "/portal_stem" + suffix, SlotKind.STAIR,
                        wheel.at(builder.index, wheel.arcRadius(level) + PORTAL_STEM, angle));
                Slot portal = new Slot(builder.index + "/portal" + suffix, SlotKind.PORTAL,
                        wheel.at(builder.index, wheel.arcRadius(level) + PORTAL_DISTANCE, angle));
                Slot anchor = arc.get(position);
                List<Segment> drawn = List.of(new Segment(anchor.position(), stem.position()), new Segment(stem.position(), portal.position()));
                if (canvas.fits(List.of(stem.position(), portal.position()), drawn)) {
                    canvas.add(List.of(stem.position(), portal.position()), drawn);
                    builder.links.add(new Link(anchor.key(), stem.key(), LinkKind.PATH));
                    builder.links.add(new Link(stem.key(), portal.key(), LinkKind.PATH));
                    builder.stairs.add(stem);
                    builder.portals.add(portal);
                    builder.portalAnchors.add(position);
                    break;
                }
            }
        }
    }

    private static List<Integer> portalCandidates(Builder builder, int level, TreeLayout layout) {
        List<Slot> arc = builder.arcs.get(level);
        List<Integer> reserved = reserved(builder, level);
        List<Integer> free = new ArrayList<>(IntStream.range(0, arc.size()).boxed()
                .filter(position -> !reserved.contains(position)).toList());
        if (layout.seededPaths()) {
            Collections.shuffle(free, builder.random);
            return free;
        }
        double gateAngle = builder.angle(level, builder.gateEdges.get(level));
        free.sort(Comparator.comparingDouble(position -> Math.abs(builder.angle(level, position) + gateAngle / 2)));
        return free;
    }

    private static void buildCrown(Wheel wheel, Builder builder, int count, Canvas canvas) {
        int last = builder.arcs.size() - 1;
        List<Slot> arc = builder.arcs.get(last);
        int placed = 0;
        for (int row = 0; placed < count; row++) {
            double radius = wheel.arcRadius(last) + KEYSTONE_DISTANCE + row * KEYSTONE_ROW_STEP;
            int capacity = Math.max(1, (int) ((2 * wheel.halfAngle() * radius - KEYSTONE_SPACING) / KEYSTONE_SPACING));
            int inRow = Math.min(capacity, count - placed);
            double shift = row % 2 == 0 ? 0 : 0.5;
            for (int cell = 0; cell < inRow; cell++) {
                double angle = (cell - (inRow - 1) / 2.0 + shift) * KEYSTONE_SPACING / radius;
                Slot keystone = new Slot(builder.index + "/keystone_" + (++placed), SlotKind.KEYSTONE, wheel.at(builder.index, radius, angle));
                Slot anchor = arc.stream().min(Comparator.comparingDouble(slot -> slot.position().distanceTo(keystone.position()))).orElseThrow();
                builder.links.add(new Link(anchor.key(), keystone.key(), LinkKind.PATH));
                builder.keystones.add(keystone);
                canvas.add(List.of(keystone.position()), List.of(new Segment(anchor.position(), keystone.position())));
            }
        }
    }

    private static int[] moonsPerLevel(Builder builder, ShapeRequest.ClassBudget budget) {
        int levels = builder.arcs.size();
        int[] wanted = new int[levels];
        int[] byTier = budget.moonsByTier();
        wanted[0] += byTier[0];
        wanted[levels - 1] += byTier[2];
        for (int order = 0; order < byTier[1] + budget.leftOutLastTime(); order++) {
            wanted[ClassShape.levelOfTier(2, levels, order)]++;
        }
        return wanted;
    }

    private static void placeMoons(Wheel wheel, Builder builder, int[] wanted, Canvas canvas) {
        int levels = builder.arcs.size();
        List<List<Integer>> anchors = new ArrayList<>();
        for (int level = 0; level < levels; level++) {
            anchors.add(new ArrayList<>());
        }
        for (int home = 0; home < levels; home++) {
            int missing = wanted[home];
            int from = home;
            List<Integer> order = IntStream.range(0, Math.max(1, levels - 1)).boxed()
                    .sorted(Comparator.comparingInt(level -> Math.abs(level - from))).toList();
            for (int level : order) {
                missing -= placeMoonsOn(wheel, builder, level, missing, anchors.get(level), canvas);
            }
        }
    }

    private static int placeMoonsOn(Wheel wheel, Builder builder, int level, int count, List<Integer> anchors, Canvas canvas) {
        List<Slot> arc = builder.arcs.get(level);
        List<Integer> blocked = new ArrayList<>(reserved(builder, level));
        if (level == builder.portalLevel) {
            blocked.addAll(builder.portalAnchors);
        }
        List<Integer> candidates = new ArrayList<>(IntStream.range(1, arc.size() - 1).boxed().filter(position -> !blocked.contains(position)).toList());
        candidates.sort(Comparator.comparingLong(position -> moonRank(builder, level, position)));
        int placed = 0;
        for (int position : candidates) {
            if (placed >= count) {
                break;
            }
            if (anchors.stream().anyMatch(other -> Math.abs(other - position) < MIN_MOON_GAP)) {
                continue;
            }
            if (tryMoon(wheel, builder, level, position, canvas)) {
                anchors.add(position);
                placed++;
            }
        }
        return placed;
    }

    private static long moonRank(Builder builder, int level, int position) {
        return new Random((builder.seed * SEED_SPREAD + builder.index) * SEED_SPREAD * SEED_SPREAD + level * SEED_SPREAD + position).nextLong();
    }

    private static boolean tryMoon(Wheel wheel, Builder builder, int level, int position, Canvas canvas) {
        Slot anchor = builder.arcs.get(level).get(position);
        double angle = builder.angle(level, position);
        List<Slot> branch = new ArrayList<>();
        for (int step = 1; step <= MOON_LENGTH; step++) {
            SlotKind kind = step == MOON_LENGTH ? SlotKind.MOON_TIP : SlotKind.MOON;
            branch.add(new Slot(builder.index + "/moon_" + level + "_" + position + "_" + step, kind,
                    wheel.at(builder.index, wheel.arcRadius(level) + step * MOON_STEP, angle)));
        }
        List<Segment> drawn = new ArrayList<>();
        Slot previous = anchor;
        for (Slot slot : branch) {
            drawn.add(new Segment(previous.position(), slot.position()));
            previous = slot;
        }
        List<Vec2> points = branch.stream().map(Slot::position).toList();
        if (!canvas.fits(points, drawn)) {
            return false;
        }
        canvas.add(points, drawn);
        previous = anchor;
        for (Slot slot : branch) {
            builder.links.add(new Link(previous.key(), slot.key(), LinkKind.PATH));
            previous = slot;
        }
        builder.moons.add(new ClassShape.Moon(level, anchor, List.copyOf(branch)));
        return true;
    }

    private static void linkBridges(List<Builder> builders, List<Link> links) {
        if (builders.size() < 2) {
            return;
        }
        for (int index = 0; index < builders.size(); index++) {
            Builder current = builders.get(index);
            Builder next = builders.get((index + 1) % builders.size());
            links.add(new Link(current.inner.get(current.inner.size() - 1).key(), next.inner.get(0).key(), LinkKind.BRIDGE));
            int shared = Math.min(current.arcs.size(), next.arcs.size());
            for (int level = 0; level < shared; level++) {
                List<Slot> here = current.arcs.get(level);
                links.add(new Link(here.get(here.size() - 1).key(), next.arcs.get(level).get(0).key(), LinkKind.BRIDGE));
            }
        }
    }

    private static void linkPortals(List<Builder> builders, List<PortalPair> pairs, List<Link> links) {
        int[] used = new int[builders.size()];
        for (PortalPair pair : pairs) {
            List<Slot> first = builders.get(pair.first()).portals;
            List<Slot> second = builders.get(pair.second()).portals;
            if (used[pair.first()] < first.size() && used[pair.second()] < second.size()) {
                links.add(new Link(first.get(used[pair.first()]++).key(), second.get(used[pair.second()]++).key(), LinkKind.PORTAL));
            }
        }
    }
}
