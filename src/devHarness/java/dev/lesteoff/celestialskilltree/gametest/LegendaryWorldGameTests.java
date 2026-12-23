package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.GeneratedTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.LegendaryDrawer;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeExtras;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

@PrefixGameTestTemplate(false)
public final class LegendaryWorldGameTests {
    private static final String BATCH = "legendary_world";
    private static final long SEED = 7_919L;

    private LegendaryWorldGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void oldWorldStaysTheSame(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = LegendaryLayoutGameTests.catalogWithLegendaries();
            TreeGenerator.Result baseline = TreeGenerator.generate(RealTree.TREE, catalog, SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.LEGACY, TreeExtras.NONE);
            CompoundTag oldTag = new CompoundTag();
            oldTag.putString("tree_draw", DrawJson.write(baseline.draw()));
            WorldSkillData loaded = WorldSkillData.loadFromTag(oldTag, scenario.server().registryAccess());
            scenario.check(!loaded.treeExtras(), "old world without tree_extras tag reads false");
            TreeExtras extras = GeneratedTree.extrasFor(loaded);
            scenario.same(TreeExtras.NONE, extras, "old world produces TreeExtras.NONE");
            SkillGraphSnapshot graph = TreeGenerator.generate(RealTree.TREE, catalog, SEED, loaded.treeDraw().draw(),
                    TreeLimits.NONE, TreeLayout.LEGACY, extras).graph().orElseThrow();
            scenario.same(baseline.graph().orElseThrow().fingerprint(), graph.fingerprint(), "old world tree stays identical");
            scenario.check(graph.nodes().values().stream().noneMatch(node -> node.type() == NodeType.LEGENDARY || node.type() == NodeType.STAR),
                    "no legendary or star in old world");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void extrasNeverMoveAnExistingTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = LegendaryLayoutGameTests.catalogWithLegendaries();
            long luckySeed = luckySeed(catalog);
            TreeGenerator.Result plain = generate(catalog, luckySeed, TreeDraw.EMPTY, TreeExtras.NONE);
            TreeGenerator.Result upgraded = generate(catalog, luckySeed, plain.draw(), new TreeExtras(true, true));
            scenario.same(nodePositions(plain.graph().orElseThrow()), basePositions(upgraded.graph().orElseThrow()),
                    "adding legendaries keeps every skill in place");

            TreeGenerator.Result lucky = generate(catalog, luckySeed, TreeDraw.EMPTY, new TreeExtras(true, true));
            scenario.check(lucky.draw().shortcutClass().isPresent(), "new lucky world still gets the shortcut");
            TreeGenerator.Result disabled = generate(catalog, luckySeed, lucky.draw(), TreeExtras.NONE);
            TreeGenerator.Result enabledAgain = generate(catalog, luckySeed, disabled.draw(), new TreeExtras(true, true));
            Map<String, Vec2> luckyPositions = basePositions(lucky.graph().orElseThrow());
            scenario.same(luckyPositions, basePositions(disabled.graph().orElseThrow()), "turning legendaries off keeps the shortcut");
            scenario.same(luckyPositions, basePositions(enabledAgain.graph().orElseThrow()), "turning them on again keeps the shortcut");
        });
    }

    private static long luckySeed(Catalog catalog) {
        List<String> sectors = List.copyOf(catalog.classes().keySet());
        return LongStream.rangeClosed(1, 5_000).filter(seed -> LegendaryDrawer.shortcutClass(sectors, seed).isPresent())
                .findFirst().orElseThrow();
    }

    private static TreeGenerator.Result generate(Catalog catalog, long seed, TreeDraw previous, TreeExtras extras) {
        return TreeGenerator.generate(RealTree.TREE, catalog, seed, previous, TreeLimits.NONE, TreeLayout.SEEDED, extras);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void newWorldGetsLegendaries(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            WorldSkillData fresh = new WorldSkillData();
            scenario.check(fresh.treeExtras(), "fresh world starts with treeExtras true");
            Catalog catalog = LegendaryLayoutGameTests.catalogWithLegendaries();
            SkillGraphSnapshot graph = TreeGenerator.generate(RealTree.TREE, catalog, SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, GeneratedTree.extrasFor(fresh)).graph().orElseThrow();
            scenario.check(graph.nodes().values().stream().anyMatch(node -> node.type() == NodeType.LEGENDARY),
                    "new seeded world has legendaries");
            scenario.check(graph.nodes().values().stream().anyMatch(node -> node.type() == NodeType.STAR),
                    "new seeded world has Star of World");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void pinnedWorldGetsLegendaries(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            WorldSkillData fresh = new WorldSkillData();
            Catalog catalog = LegendaryLayoutGameTests.catalogWithLegendaries();
            SkillGraphSnapshot graph = TreeGenerator.generate(RealTree.TREE, catalog, SEED, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.PINNED, GeneratedTree.extrasFor(fresh)).graph().orElseThrow();
            scenario.check(graph.nodes().values().stream().anyMatch(node -> node.type() == NodeType.LEGENDARY),
                    "new pinned world has legendaries");
            scenario.check(graph.nodes().values().stream().anyMatch(node -> node.type() == NodeType.STAR),
                    "new pinned world has Star of World");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void commandAddsOnlyExtras(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            MinecraftServer server = scenario.server();
            WorldSkillData data = WorldSkillData.of(server);
            boolean previousExtras = data.treeExtras();
            TreeDraw previousDraw = data.treeDraw().draw();
            try {
                data.setTreeExtras(false);
                data.setTreeDraw(TreeDraw.EMPTY);
                GeneratedTree.generateFor(server);
                SkillGraphSnapshot before = SkillTreeManager.graph().orElseThrow();
                Map<String, Vec2> beforePositions = nodePositions(before);
                Set<String> beforeConnections = connectionIds(before);
                scenario.check(before.nodes().values().stream().noneMatch(node -> node.type() == NodeType.STAR),
                        "old server world starts without star");

                CommandSourceStack owner = server.createCommandSourceStack().withPermission(4);
                server.getCommands().performPrefixedCommand(owner, "celestialskilltree legendaries confirm");

                scenario.check(data.treeExtras(), "command enabled tree_extras");
                SkillGraphSnapshot after = SkillTreeManager.graph().orElseThrow();
                scenario.check(after.nodes().values().stream().anyMatch(node -> node.type() == NodeType.STAR),
                        "star added by command");
                scenario.same(beforePositions, basePositions(after), "server base positions preserved after command");
                scenario.same(beforeConnections, baseConnections(after), "server base connections preserved after command");

                Catalog catalog = LegendaryLayoutGameTests.catalogWithLegendaries();
                TreeGenerator.Result oldGen = TreeGenerator.generate(RealTree.TREE, catalog, SEED, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.LEGACY, TreeExtras.NONE);
                TreeGenerator.Result upgraded = TreeGenerator.generate(RealTree.TREE, catalog, SEED, oldGen.draw(),
                        TreeLimits.NONE, TreeLayout.LEGACY, new TreeExtras(true, true));
                SkillGraphSnapshot oldGraph = oldGen.graph().orElseThrow();
                SkillGraphSnapshot upgradedGraph = upgraded.graph().orElseThrow();
                scenario.same(nodePositions(oldGraph), basePositions(upgradedGraph), "upgraded legacy keeps all base positions");
                scenario.same(connectionIds(oldGraph), baseConnections(upgradedGraph), "upgraded legacy keeps all base connections");
                scenario.check(upgradedGraph.nodes().values().stream().anyMatch(node -> node.type() == NodeType.LEGENDARY),
                        "upgraded legacy gains legendaries");
                scenario.check(upgradedGraph.nodes().values().stream().anyMatch(node -> node.type() == NodeType.STAR),
                        "upgraded legacy gains star");
            } finally {
                data.setTreeExtras(previousExtras);
                data.setTreeDraw(previousDraw);
                GeneratedTree.generateFor(server);
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = BATCH)
    public static void disabledLegendaryIsRefunded(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            boolean previousSetting = ServerConfig.LEGENDARIES_ENABLED.get();
            try {
                Catalog catalog = LegendaryLayoutGameTests.catalogWithLegendaries();
                WorldSkillData data = new WorldSkillData();
                TreeGenerator.Result withLegendaries = TreeGenerator.generate(RealTree.TREE, catalog, SEED, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, GeneratedTree.extrasFor(data));
                SkillGraphSnapshot graphWith = withLegendaries.graph().orElseThrow();
                SkillNodeDefinition legendary = graphWith.nodes().values().stream()
                        .filter(node -> node.type() == NodeType.LEGENDARY)
                        .findFirst().orElseThrow();
                Sector sector = graphWith.sectors().stream()
                        .filter(found -> found.id().equals(legendary.sector()))
                        .findFirst().orElseThrow();

                PlayerSkillState state = new PlayerSkillState();
                LedgerService.grant(state, 2000, 3000, false);
                scenario.check(AllocationService.confirm(graphWith, state, List.of(sector.root())).ok(), "learn hub");
                scenario.check(LegendaryPurchase.learn(graphWith, state, legendary), "learn legendary with every keystone");
                scenario.check(state.isAllocated(legendary.id()), "legendary is allocated");
                int paid = state.allocations().get(legendary.id()).paidCost();

                ServerConfig.LEGENDARIES_ENABLED.set(false);
                TreeExtras disabledExtras = GeneratedTree.extrasFor(data);
                scenario.check(!disabledExtras.legendaries(), "legendaries disabled in TreeExtras");
                SkillGraphSnapshot graphWithout = TreeGenerator.generate(RealTree.TREE, catalog, SEED, withLegendaries.draw(),
                        TreeLimits.NONE, TreeLayout.SEEDED, disabledExtras).graph().orElseThrow();
                scenario.check(!graphWithout.contains(legendary.id()), "legendary removed from graph");

                Reconciler.Report report = Reconciler.reconcile(state, graphWithout, Map.of());
                scenario.check(!state.isAllocated(legendary.id()), "legendary removed from player state");
                scenario.check(report.removed().contains(legendary.id()), "legendary listed in removed");
                scenario.same(paid, report.refunded(), "legendary cost refunded");
                scenario.check(state.ledgerHolds(), "ledger holds after legendary refund");
            } finally {
                ServerConfig.LEGENDARIES_ENABLED.set(previousSetting);
            }
        });
    }

    private static Map<String, Vec2> nodePositions(SkillGraphSnapshot graph) {
        Map<String, Vec2> positions = new HashMap<>();
        graph.nodes().values().forEach(node -> positions.put(node.id(), node.position()));
        return positions;
    }

    private static Map<String, Vec2> basePositions(SkillGraphSnapshot graph) {
        Map<String, Vec2> positions = new HashMap<>();
        for (SkillNodeDefinition node : graph.nodes().values()) {
            if (node.type() != NodeType.LEGENDARY && node.type() != NodeType.STAR) {
                positions.put(node.id(), node.position());
            }
        }
        return positions;
    }

    private static Set<String> connectionIds(SkillGraphSnapshot graph) {
        return graph.connections().stream().map(SkillConnection::id).collect(Collectors.toSet());
    }

    private static Set<String> baseConnections(SkillGraphSnapshot graph) {
        return graph.connections().stream()
                .filter(connection -> !isExtra(graph, connection.a()) && !isExtra(graph, connection.b()))
                .map(SkillConnection::id)
                .collect(Collectors.toSet());
    }

    private static boolean isExtra(SkillGraphSnapshot graph, String id) {
        SkillNodeDefinition node = graph.nodes().get(id);
        return node != null && (node.type() == NodeType.LEGENDARY || node.type() == NodeType.STAR);
    }
}
