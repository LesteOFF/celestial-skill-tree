package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.generation.LayoutApplier;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class LayoutOverrideGameTests {
    private static final long SEED = 7_919L;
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

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 1200)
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
}
