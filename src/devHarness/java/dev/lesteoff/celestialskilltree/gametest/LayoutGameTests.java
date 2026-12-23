package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.LayoutApplier;
import dev.lesteoff.celestialskilltree.generation.LayoutOverrides;
import dev.lesteoff.celestialskilltree.generation.LayoutParser;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.Holdings;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.Reconciler;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;

@PrefixGameTestTemplate(false)
public final class LayoutGameTests {
    private static final long SEED = 7_919L;
    private static final double NUDGE = 0.5;
    private static final long MEDIA_SEED = 20261205L;
    private static final String LEGACY_TREE = "0f38c1e87daffc7c509d853d";
    private static final String OLD_DRAW = "[{\"class\":\"celestialskilltree:colonist\",\"trunk\":[\"trunk\"],\"ribs\":{},\"keystones\":[]}]";
    private static final List<Long> WORLD_SEEDS = List.of(7_919L, -4_172_391_872L);
    private static final int SMALLER_TREE = 110;
    private static final int NEAR_THE_ASKED_SIZE = 12;
    private static final double LONGEST_STEP_ALONG_AN_ORBIT = 200;
    private static final String HIDDEN = "celestialskilltree:hidden";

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

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legacyTreeStaysTheSame(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            String actual = RealTree.generate(catalog, MEDIA_SEED, TreeDraw.EMPTY, TreeLayout.LEGACY).graph().orElseThrow().fingerprint();
            scenario.same(LEGACY_TREE, actual, "legacy tree for seed " + MEDIA_SEED);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void oldSaveLoadsAsLegacy(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            CompoundTag tag = new CompoundTag();
            tag.putString("tree_draw", "{\"classes\":[]}");
            WorldSkillData loaded = WorldSkillData.loadFromTag(tag, scenario.server().registryAccess());
            scenario.same(WorldSkillData.LEGACY_LAYOUT, loaded.treeLayout(), "old save layout version");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void drawRoundTripsAndOldDrawsAreDiscarded(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeDraw draw = RealTree.generate(RealTree.loaded(scenario.server()), SEED, TreeDraw.EMPTY).draw();
            DrawJson.Read read = DrawJson.read(DrawJson.write(draw));
            scenario.check(!read.discarded() && read.draw().equals(draw), "the draw survives a round trip");
            DrawJson.Read old = DrawJson.read(OLD_DRAW);
            scenario.check(old.discarded() && old.draw().equals(TreeDraw.EMPTY), "the old format is discarded");
        });
    }

    private static TreeLimits skills(int size) {
        return new TreeLimits(OptionalInt.of(size), OptionalInt.empty());
    }

    private static long skills(SkillGraphSnapshot graph, String sector) {
        return graph.nodes().values().stream().filter(node -> node.sector().equals(sector) && node.type() != NodeType.PORTAL).count();
    }

    private static long largest(SkillGraphSnapshot graph) {
        return graph.sectors().stream().filter(sector -> !sector.id().equals(HIDDEN)).mapToLong(sector -> skills(graph, sector.id())).max().orElse(0);
    }

    private static List<String> gapsAlongTheOrbits(SkillGraphSnapshot graph) {
        return graph.connections().stream().filter(connection -> !connection.isPortal())
                .filter(connection -> !graph.nodes().get(connection.a()).traits().amplifiesNeighbours()
                        && !graph.nodes().get(connection.b()).traits().amplifiesNeighbours())
                .filter(connection -> connection.isRing() || !graph.nodes().get(connection.a()).sector().equals(graph.nodes().get(connection.b()).sector()))
                .filter(connection -> graph.nodes().get(connection.a()).position().distanceTo(graph.nodes().get(connection.b()).position())
                        > LONGEST_STEP_ALONG_AN_ORBIT)
                .map(connection -> connection.a() + " " + connection.b()).toList();
    }

    private static SkillGraphSnapshot graph(TreeGenerator.Result result) {
        return result.graph().orElseThrow(() -> new IllegalStateException(result.report().errors().toString()));
    }

    private static boolean essential(SkillNodeDefinition node) {
        return node.type() == NodeType.KEYSTONE || node.type() == NodeType.ROOT || node.type() == NodeType.PORTAL
                || node.traits().amplifiesNeighbours() && !node.id().contains("/gate_");
    }

    private static void keepsTheEssentials(Scenario scenario, SkillGraphSnapshot full, SkillGraphSnapshot smaller, String label) {
        full.nodes().values().stream().filter(LayoutGameTests::essential)
                .forEach(node -> scenario.check(smaller.contains(node.id()), label + ": " + node.id() + " stays"));
        smaller.sectors().stream().filter(sector -> !sector.id().equals(HIDDEN)).forEach(sector -> scenario.check(
                smaller.nodes().values().stream().anyMatch(node -> node.sector().equals(sector.id())
                        && (node.type() == NodeType.NOTABLE || node.type() == NodeType.MAJOR) && !node.traits().amplifiesNeighbours()),
                label + ": " + sector.id() + " keeps notables"));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 2400)
    public static void aSizeLimitReallyShrinksNewAndExistingWorlds(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            for (long seed : WORLD_SEEDS) {
                TreeGenerator.Result full = RealTree.generate(catalog, seed, TreeDraw.EMPTY);
                SkillGraphSnapshot fresh = graph(RealTree.generate(catalog, seed, TreeDraw.EMPTY, skills(SMALLER_TREE)));
                SkillGraphSnapshot reopened = graph(RealTree.generate(catalog, seed, full.draw(), skills(SMALLER_TREE)));
                Map<String, Long> sizes = new TreeMap<>();
                fresh.sectors().forEach(sector -> sizes.put(sector.id(), skills(fresh, sector.id())));
                CelestialSkillTree.LOGGER.info("[tree size test] seed {} full {} asked {} got {}", seed, largest(graph(full)), SMALLER_TREE, sizes);
                scenario.check(largest(fresh) <= SMALLER_TREE, "seed " + seed + " new world: " + sizes);
                scenario.check(largest(fresh) >= SMALLER_TREE - NEAR_THE_ASKED_SIZE, "seed " + seed + " stays near the asked size: " + sizes);
                scenario.check(gapsAlongTheOrbits(fresh).isEmpty(), "seed " + seed + " orbits without gaps: " + gapsAlongTheOrbits(fresh));
                scenario.check(RealLayoutGameTests.layoutProblems(fresh).isEmpty(), "seed " + seed + ": " + RealLayoutGameTests.layoutProblems(fresh));
                scenario.check(largest(reopened) <= SMALLER_TREE, "seed " + seed + " existing world: " + largest(reopened));
                keepsTheEssentials(scenario, graph(full), fresh, "seed " + seed);
            }
        });
    }
}
