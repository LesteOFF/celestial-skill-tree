package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.Holdings;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

@PrefixGameTestTemplate(false)
public final class LayoutGameTests {
    private LayoutGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void blackHoleSealsOnlyRingNeighbours(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = MiniGraph.blackHoleRow(SkillConnection.RING_STYLE);
            Holdings held = Holdings.of(graph, MiniGraph.holding(MiniGraph.HUB, MiniGraph.LEFT, MiniGraph.HOLE));
            scenario.check(held.amplifierSealing(MiniGraph.RIGHT).isPresent(), "the other ring neighbour is sealed");
            scenario.check(held.amplifierSealing(MiniGraph.STAIR).isEmpty(), "the stair is not sealed");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void oldWorldPlayerKeepsReachableNodesAndGetsTheRestBack(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = MiniGraph.blackHoleRow(SkillConnection.RING_STYLE);
            PlayerSkillState state = MiniGraph.holding(MiniGraph.HUB, MiniGraph.LEFT, "mini/gone");
            int before = state.availablePoints() + paid(state);
            Reconciler.Report report = Reconciler.reconcile(state, graph, Map.of());
            scenario.same(before, state.availablePoints() + paid(state), "points before and after");
            scenario.check(report.removed().contains("mini/gone") && state.isAllocated(MiniGraph.LEFT), "the reachable node stays");
            scenario.check(SkillService.treeChangedMessage(report).map(Component::getContents)
                    .filter(contents -> contents instanceof TranslatableContents translatable
                            && translatable.getKey().equals("message.celestialskilltree.tree_changed")).isPresent(), "the player is told");
            scenario.check(Language.getInstance().has("message.celestialskilltree.tree_changed"), "the message has a text");
        });
    }

    private static int paid(PlayerSkillState state) {
        return state.allocations().values().stream().mapToInt(Allocation::paidCost).sum();
    }
}
