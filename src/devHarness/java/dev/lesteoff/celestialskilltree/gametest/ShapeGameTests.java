package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.ClassShape;
import dev.lesteoff.celestialskilltree.generation.ShapeRequest;
import dev.lesteoff.celestialskilltree.generation.Slot;
import dev.lesteoff.celestialskilltree.generation.TreeShape;
import dev.lesteoff.celestialskilltree.generation.TreeShape.LinkKind;
import dev.lesteoff.celestialskilltree.generation.TreeShapeGenerator;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class ShapeGameTests {
    static final List<Long> SEEDS = LongStream.rangeClosed(0, 20).map(seed -> seed * 7_919L).boxed().toList();
    private static final int CLASSES = 7;
    private static final int SKILLS = 120;
    private static final int KEYSTONES = 5;
    private static final int[] MOONS_BY_TIER = {2, 4, 2};
    private static final int ARC_NOTABLES = 10;
    private static final int CROWDED_ARC_NOTABLES = 30;
    private static final int INNER_LEVEL = -1;

    private ShapeGameTests() {
    }

    static TreeShape shape(long seed) {
        List<ShapeRequest.ClassBudget> budgets = new ArrayList<>(Collections.nCopies(CLASSES,
                new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, ARC_NOTABLES, 0)));
        budgets.set(0, new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, CROWDED_ARC_NOTABLES, 0));
        return TreeShapeGenerator.generate(new ShapeRequest(budgets, true), seed);
    }

    private static double radius(Slot slot) {
        return Math.hypot(slot.position().x(), slot.position().y());
    }

    private static void eachShape(GameTestHelper helper, BiConsumer<Scenario, TreeShape> check) {
        Scenario.run(helper, scenario -> SEEDS.forEach(seed -> check.accept(scenario, shape(seed))));
    }

    private static Map<String, Vec2> positions(TreeShape shape) {
        Map<String, Vec2> positions = new HashMap<>();
        shape.slots().forEach(slot -> positions.put(slot.key(), slot.position()));
        return positions;
    }

    private static List<LayoutRules.Edge> edges(TreeShape shape, Set<LinkKind> kinds) {
        return shape.links().stream().filter(link -> kinds.contains(link.kind())).map(link -> new LayoutRules.Edge(link.a(), link.b())).toList();
    }

    private static int indexOn(List<Slot> arc, Slot slot) {
        return arc.indexOf(slot);
    }

    @GameTest(template = Scenario.EMPTY)
    public static void everySlotIsReachableFromItsHub(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> {
            List<LayoutRules.Edge> inside = edges(shape, Set.of(LinkKind.PATH, LinkKind.RING));
            for (ClassShape owner : shape.classes()) {
                Set<String> reached = LayoutRules.reachable(owner.hub().key(), inside);
                Set<String> missing = owner.slots().stream().map(Slot::key).filter(key -> !reached.contains(key)).collect(Collectors.toSet());
                scenario.check(missing.isEmpty(), "unreachable from " + owner.hub().key() + ": " + missing);
            }
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void noTwoSlotsCloserThanSixty(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> {
            List<String> close = LayoutRules.tooClose(positions(shape));
            scenario.check(close.isEmpty(), "slots too close: " + close);
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void noLinkPassesOverAnotherSlot(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> {
            List<String> over = LayoutRules.linksOverNodes(positions(shape), edges(shape, Set.of(LinkKind.PATH, LinkKind.RING, LinkKind.BRIDGE)));
            scenario.check(over.isEmpty(), "links over slots: " + over);
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void levelsStayBetweenThreeAndFive(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> shape.classes().forEach(owner ->
                scenario.check(owner.levels() >= 3 && owner.levels() <= 5, "levels: " + owner.levels())));
    }

    @GameTest(template = Scenario.EMPTY)
    public static void eachLevelBelowTheLastHasOneGateWithTwoRingNeighboursAndAStairUp(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> {
            List<LayoutRules.Edge> rings = edges(shape, Set.of(LinkKind.RING));
            List<LayoutRules.Edge> paths = edges(shape, Set.of(LinkKind.PATH));
            for (ClassShape owner : shape.classes()) {
                scenario.same(owner.levels() - 1, owner.gates().size(), "gates in class " + owner.index());
                for (int level = 0; level < owner.gates().size(); level++) {
                    String gate = owner.gates().get(level).key();
                    long ringNeighbours = rings.stream().filter(edge -> edge.a().equals(gate) || edge.b().equals(gate)).count();
                    scenario.same(2, ringNeighbours, "ring neighbours of " + gate);
                    String arrival = owner.arrivals().get(level + 1).key();
                    Set<String> upward = LayoutRules.reachable(gate, paths);
                    scenario.check(upward.contains(arrival), "a stair climbs from " + gate + " to " + arrival);
                }
            }
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void aCrowdedClassGivesEveryClassTheSameFullRings(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> {
            List<Integer> lengths = shape.classes().get(0).arcs().stream().map(List::size).toList();
            shape.classes().forEach(owner -> scenario.same(lengths, owner.arcs().stream().map(List::size).toList(),
                    "ring lengths of class " + owner.index()));
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void anInnerRingWithoutGatesJoinsTheHubsBelowTheFirstArc(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> {
            List<LayoutRules.Edge> bridges = edges(shape, Set.of(LinkKind.BRIDGE));
            shape.classes().forEach(owner -> {
                scenario.check(!owner.inner().isEmpty(), "class " + owner.index() + " has an inner ring");
                owner.inner().forEach(slot -> scenario.check(radius(owner.hub()) < radius(slot) && radius(slot) < radius(owner.arcs().get(0).get(0)),
                        slot.key() + " sits between the hub and the first arc"));
                Set<String> inner = owner.inner().stream().map(Slot::key).collect(Collectors.toSet());
                scenario.check(owner.gates().stream().noneMatch(gate -> shape.links().stream()
                        .anyMatch(link -> (link.a().equals(gate.key()) || link.b().equals(gate.key())) && (inner.contains(link.a()) || inner.contains(link.b())))), "no gate on the inner ring");
                scenario.check(bridges.stream().anyMatch(bridge -> inner.contains(bridge.a()) || inner.contains(bridge.b())),
                        "the inner ring of class " + owner.index() + " is bridged");
            });
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void moonsGrowAwayFromTheHub(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> shape.classes().forEach(owner -> owner.moons().forEach(moon ->
                scenario.check(radius(moon.tip()) > radius(moon.anchor()), moon.tip().key() + " grows outward"))));
    }

    @GameTest(template = Scenario.EMPTY)
    public static void everyClassHasAtMostOnePortal(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> shape.classes().forEach(owner ->
                scenario.check(owner.portals().size() <= 1, "class " + owner.index() + " has " + owner.portals().size() + " portals")));
    }

    @GameTest(template = Scenario.EMPTY)
    public static void gateIsAtLeastTwoArcSlotsFromTheStairBelow(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> shape.classes().forEach(owner -> {
            for (int level = 0; level < owner.gates().size(); level++) {
                List<Slot> arc = owner.arcs().get(level);
                int arrival = indexOn(arc, owner.arrivals().get(level));
                int distance = owner.gateNeighbours(level).stream().mapToInt(slot -> Math.abs(indexOn(arc, slot) - arrival)).min().orElseThrow();
                scenario.check(distance >= 2, "gate " + owner.gates().get(level).key() + " is " + distance + " slots from the stair");
            }
        }));
    }

    @GameTest(template = Scenario.EMPTY)
    public static void moonsAreThreeArcSlotsApartAndNeverOnAGateOrStair(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> shape.classes().forEach(owner -> {
            scenario.check(!owner.moons().isEmpty(), "class " + owner.index() + " has moons");
            for (ClassShape.Moon moon : owner.moons()) {
                List<Slot> arc = owner.arcs().get(moon.level());
                int at = indexOn(arc, moon.anchor());
                scenario.same(3, moon.branch().size(), "moon length");
                scenario.check(!owner.gates().contains(moon.anchor()) && !owner.arrivals().contains(moon.anchor()),
                        "moon " + moon.anchor().key() + " grows from a gate or a stair");
                owner.moons().stream().filter(other -> other != moon && other.level() == moon.level()).forEach(other ->
                        scenario.check(Math.abs(indexOn(arc, other.anchor()) - at) >= 3, "moons too close: " + moon.anchor().key()));
            }
        }));
    }

    @GameTest(template = Scenario.EMPTY)
    public static void everyLevelIsBridgedToTheNextSector(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> {
            Map<String, Integer> levelOf = new HashMap<>();
            shape.classes().forEach(owner -> {
                owner.inner().forEach(slot -> levelOf.put(slot.key(), INNER_LEVEL));
                for (int level = 0; level < owner.levels(); level++) {
                    int current = level;
                    owner.arcs().get(level).forEach(slot -> levelOf.put(slot.key(), current));
                }
            });
            List<LayoutRules.Edge> bridges = edges(shape, Set.of(LinkKind.BRIDGE));
            int rings = 1 + shape.classes().stream().mapToInt(ClassShape::levels).min().orElse(0);
            scenario.same((long) rings * shape.classes().size(), bridges.size(), "one bridge per ring between neighbours");
            bridges.forEach(edge -> scenario.check(levelOf.get(edge.a()).equals(levelOf.get(edge.b())), "bridge joins one level: " + edge));
        });
    }

    @GameTest(template = Scenario.EMPTY)
    public static void sameSeedSameShape(GameTestHelper helper) {
        Scenario.run(helper, scenario -> SEEDS.forEach(seed -> {
            TreeShape first = shape(seed);
            TreeShape second = shape(seed);
            scenario.check(first.slots().equals(second.slots()) && first.links().equals(second.links()), "seed " + seed + " is stable");
        }));
    }
}
