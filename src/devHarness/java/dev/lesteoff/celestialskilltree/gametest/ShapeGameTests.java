package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.ClassShape;
import dev.lesteoff.celestialskilltree.generation.ShapeRequest;
import dev.lesteoff.celestialskilltree.generation.Slot;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.generation.TreeShape;
import dev.lesteoff.celestialskilltree.generation.TreeShape.LinkKind;
import dev.lesteoff.celestialskilltree.generation.TreeShapeGenerator;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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

@PrefixGameTestTemplate(false)
public final class ShapeGameTests {
    static final List<Long> SEEDS = LongStream.rangeClosed(0, 20).map(seed -> seed * 7_919L).boxed().toList();
    private static final int CLASSES = 7;
    private static final int SKILLS = 120;
    private static final int KEYSTONES = 5;
    private static final int[] MOONS_BY_TIER = {2, 4, 2};
    private static final int ARC_NOTABLES = 10;
    private static final int CROWDED_ARC_NOTABLES = 30;

    private ShapeGameTests() {
    }

    static TreeShape shape(long seed) {
        return shape(seed, TreeLayout.SEEDED);
    }

    static TreeShape shape(long seed, TreeLayout layout) {
        return TreeShapeGenerator.generate(new ShapeRequest(standardBudgets(), true, ShapeRequest.AUTOMATIC_LEVELS, ShapeRequest.NO_CAP, layout), seed);
    }

    private static List<ShapeRequest.ClassBudget> standardBudgets() {
        List<ShapeRequest.ClassBudget> budgets = new ArrayList<>(Collections.nCopies(CLASSES,
                new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, ARC_NOTABLES, 0)));
        budgets.set(0, new ShapeRequest.ClassBudget(SKILLS, KEYSTONES, MOONS_BY_TIER, CROWDED_ARC_NOTABLES, 0));
        return budgets;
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

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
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

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void noLinkPassesOverAnotherSlot(GameTestHelper helper) {
        eachShape(helper, (scenario, shape) -> {
            List<String> over = LayoutRules.linksOverNodes(positions(shape), edges(shape, Set.of(LinkKind.PATH, LinkKind.RING, LinkKind.BRIDGE)));
            scenario.check(over.isEmpty(), "links over slots: " + over);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sameSeedSameShape(GameTestHelper helper) {
        Scenario.run(helper, scenario -> SEEDS.forEach(seed -> {
            TreeShape first = shape(seed);
            TreeShape second = shape(seed);
            scenario.check(first.slots().equals(second.slots()) && first.links().equals(second.links()), "seed " + seed + " is stable");
        }));
    }
}
