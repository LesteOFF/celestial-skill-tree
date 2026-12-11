package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.generation.LayoutApplier;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class LayoutOverrideGameTests {
    private static final long SEED = 7_919L;
    private static final String MISSING = "celestialskilltree:arcanist/never_existed";
    private static final double NUDGE = 0.5;

    private LayoutOverrideGameTests() {
    }

    private static SkillGraphSnapshot generated(Scenario scenario) {
        return RealTree.graph(RealTree.loaded(scenario.server()), SEED);
    }

    private static SkillNodeDefinition first(SkillGraphSnapshot graph, NodeType type) {
        return graph.nodes().values().stream().filter(node -> node.type() == type && !node.traits().amplifiesNeighbours())
                .findFirst().orElseThrow();
    }

    private static LayoutOverrides parse(String json, ValidationReport report) {
        return LayoutParser.parse(JsonParser.parseString(json).getAsJsonObject(), McKnownIds.INSTANCE, RealTree.TREE, report);
    }

    private static String pair(String a, String b) {
        return "{\"a\":\"" + a + "\",\"b\":\"" + b + "\"}";
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void aPinnedNotableKeepsItsPosition(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = generated(scenario);
            SkillNodeDefinition notable = first(graph, NodeType.NOTABLE);
            Vec2 pin = new Vec2(notable.position().x() + NUDGE, notable.position().y() - NUDGE);
            ValidationReport report = new ValidationReport();
            LayoutOverrides overrides = parse("{\"pins\":{\"" + notable.id() + "\":[" + pin.x() + "," + pin.y() + "]}}", report);
            SkillGraphSnapshot applied = LayoutApplier.apply(graph, overrides, report);
            scenario.check(!report.hasErrors(), "no errors: " + report.errors());
            scenario.same(pin, applied.node(notable.id()).orElseThrow().position(), "the pinned position");
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void aPinForAMissingNodeIsIgnoredWithAWarning(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = generated(scenario);
            ValidationReport report = new ValidationReport();
            SkillGraphSnapshot applied = LayoutApplier.apply(graph, parse("{\"pins\":{\"" + MISSING + "\":[1,2]}}", report), report);
            scenario.check(!report.hasErrors(), "no errors: " + report.errors());
            scenario.check(report.warnings().stream().anyMatch(issue -> issue.message().contains(MISSING)), "warns: " + report.warnings());
            scenario.same(graph.fingerprint(), applied.fingerprint(), "the tree is unchanged");
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void anAddedLinkJoinsTwoNodes(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = generated(scenario);
            SkillNodeDefinition notable = first(graph, NodeType.NOTABLE);
            String hub = notable.sector() + "/hub";
            scenario.check(!graph.neighbours(hub).contains(notable.id()), "not joined before");
            ValidationReport report = new ValidationReport();
            String json = "{\"added_links\":[{\"a\":\"" + hub + "\",\"b\":\"" + notable.id() + "\",\"style\":\"path\"}]}";
            SkillGraphSnapshot applied = LayoutApplier.apply(graph, parse(json, report), report);
            scenario.check(!report.hasErrors(), "no errors: " + report.errors());
            scenario.check(applied.neighbours(hub).contains(notable.id()), "joined after");
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void aRemovedLinkThatStrandsNodesIsRejectedAndTheTreeStaysAsGenerated(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = generated(scenario);
            SkillNodeDefinition leaf = graph.nodes().values().stream().filter(node -> !node.isRoot() && node.type() != NodeType.PORTAL)
                    .filter(node -> graph.neighbours(node.id()).size() == 1).findFirst().orElseThrow();
            String only = graph.neighbours(leaf.id()).get(0);
            ValidationReport report = new ValidationReport();
            SkillGraphSnapshot applied = LayoutApplier.apply(graph, parse("{\"removed_links\":[" + pair(leaf.id(), only) + "]}", report),
                    report);
            scenario.check(report.hasErrors(), "rejected");
            scenario.check(report.errors().stream().anyMatch(issue -> issue.message().contains(leaf.id()) && issue.message().contains(only)),
                    "names the link: " + report.errors());
            scenario.same(graph.fingerprint(), applied.fingerprint(), "the tree stays as generated");
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void aLooseNodeIsReachableAndGivesItsEffect(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = generated(scenario);
            String sector = graph.sectors().get(0).id();
            String hub = graph.sectors().get(0).root();
            Vec2 near = graph.node(hub).orElseThrow().position();
            String id = sector + "/loose_test";
            String node = "{\"id\":\"" + id + "\",\"sector\":\"" + sector + "\",\"kind\":\"notable\",\"position\":[" + near.x() + ","
                    + (near.y() + 60) + "],\"name\":\"Loose\",\"icon\":\"minecraft:diamond\",\"effects\":[{\"type\":\"attribute\","
                    + "\"attribute\":\"minecraft:generic.armor\",\"operation\":\"add_value\",\"amount\":2}]}";
            String json = "{\"loose_nodes\":[" + node + "],\"added_links\":[{\"a\":\"" + hub + "\",\"b\":\"" + id + "\",\"style\":\"path\"}]}";
            ValidationReport report = new ValidationReport();
            SkillGraphSnapshot applied = LayoutApplier.apply(graph, parse(json, report), report);
            scenario.check(!report.hasErrors(), "no errors: " + report.errors());
            scenario.check(applied.neighbours(hub).contains(id), "reachable from the hub");
            List<SkillEffect> effects = applied.node(id).orElseThrow().effects();
            scenario.check(effects.size() == 1 && effects.get(0) instanceof SkillEffect.Attribute attribute
                    && attribute.attribute().equals("minecraft:generic.armor") && attribute.amount() == 2, "gives its effect: " + effects);
        });
    }

    @GameTest(template = Scenario.EMPTY, timeoutTicks = 1200)
    public static void aRemovedRingLinkBesideAGateKeepsTheBlackHoleRuleConsistent(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = generated(scenario);
            Optional<Map.Entry<String, String>> ring = graph.nodes().values().stream().filter(node -> node.traits().amplifiesNeighbours())
                    .flatMap(node -> graph.connections().stream().filter(SkillConnection::isRing)
                            .flatMap(link -> link.otherEnd(node.id()).stream().map(other -> Map.entry(node.id(), other))))
                    .findFirst();
            scenario.check(ring.isPresent(), "the tree has a black hole on a ring");
            String blackHole = ring.get().getKey();
            String sealed = ring.get().getValue();
            scenario.check(graph.amplifies(blackHole, sealed), "amplified before");
            ValidationReport report = new ValidationReport();
            SkillGraphSnapshot applied = LayoutApplier.apply(graph, parse("{\"removed_links\":[" + pair(blackHole, sealed) + "]}", report),
                    report);
            boolean kept = applied.fingerprint().equals(graph.fingerprint());
            scenario.check(kept == report.hasErrors(), "either applied cleanly or rejected with errors: " + report.errors());
            scenario.same(applied.amplifiedNeighbours(blackHole).contains(sealed), applied.amplifies(blackHole, sealed),
                    "amplifies follows the final graph");
            scenario.check(kept || !applied.neighbours(blackHole).contains(sealed), "the removed ring link is gone");
        });
    }
}
