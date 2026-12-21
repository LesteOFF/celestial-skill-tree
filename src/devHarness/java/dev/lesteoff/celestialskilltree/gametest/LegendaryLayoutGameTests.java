package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.generation.LegendaryDrawer;
import dev.lesteoff.celestialskilltree.generation.TreeAssembler;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeExtras;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.Sector;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

@PrefixGameTestTemplate(false)
public final class LegendaryLayoutGameTests {
    private static final List<String> SECTORS = List.of(
            "celestialskilltree:sector_a",
            "celestialskilltree:sector_b",
            "celestialskilltree:sector_c",
            "celestialskilltree:sector_d");

    private LegendaryLayoutGameTests() {
    }

    static Catalog catalogWithLegendaries() {
        Map<String, JsonElement> classes = new TreeMap<>();
        Map<String, JsonElement> themes = new TreeMap<>();
        Map<String, JsonElement> keystones = new TreeMap<>();
        Map<String, JsonElement> legendaries = new TreeMap<>();
        for (String sector : SECTORS) {
            classes.put(sector, CatalogFixtures.classFile());
            for (int t = 0; t < 6; t++) {
                String themeId = sector + "/theme_" + t;
                JsonObject theme = CatalogFixtures.themeWith(
                        CatalogFixtures.attributeNotable("n_" + t),
                        CatalogFixtures.conditionalNotable("c_" + t));
                theme.addProperty("class", sector);
                themes.put(themeId, theme);
            }
            for (int k = 0; k < 3; k++) {
                String keystoneId = sector + "/ks_" + k;
                keystones.put(keystoneId, keystoneJson(sector, "skill.test.ks_" + k));
            }
            for (int l = 0; l < 6; l++) {
                String legendaryId = sector + "/leg_" + l;
                legendaries.put(legendaryId, legendaryJson(sector, "skill.test.leg_" + l));
            }
        }
        CatalogSources sources = new CatalogSources(classes, themes, keystones, legendaries, Optional.empty());
        CatalogParser.Outcome outcome = new CatalogParser(McKnownIds.INSTANCE).parse(sources);
        return outcome.catalog().orElseThrow(() -> new IllegalStateException(outcome.report().issues().toString()));
    }

    private static JsonObject keystoneJson(String classId, String name) {
        return JsonParser.parseString("""
                {"class": "%s", "name": "%s", "text": "Keystone text.", "effects": [
                  {"type": "attribute", "attribute": "minecraft:generic.max_health", "operation": "add_value", "amount": 2.0}]}"""
                .formatted(classId, name)).getAsJsonObject();
    }

    private static JsonObject legendaryJson(String classId, String name) {
        return JsonParser.parseString("""
                {"class": "%s", "name": "%s", "text": "Legendary text.", "effects": [
                  {"type": "attribute", "attribute": "minecraft:generic.max_health", "operation": "add_value", "amount": 4.0}]}"""
                .formatted(classId, name)).getAsJsonObject();
    }

    private static Set<String> reachableFrom(SkillGraphSnapshot graph, String rootId) {
        Set<String> seen = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        seen.add(rootId);
        queue.add(rootId);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            for (String neighbour : graph.neighbours(current)) {
                if (seen.add(neighbour)) {
                    queue.add(neighbour);
                }
            }
        }
        return seen;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legendaryCountMatchesDraw(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = catalogWithLegendaries();
            for (long seed : List.of(1L, 7_919L, 42L, 1234L, 99_999L)) {
                TreeGenerator.Result result = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true));
                SkillGraphSnapshot graph = result.graph().orElseThrow(() -> new IllegalStateException(result.report().errors().toString()));
                for (TreeDraw.ClassDraw classDraw : result.draw().classes()) {
                    long count = graph.nodes().values().stream()
                            .filter(node -> node.sector().equals(classDraw.classId()) && node.type() == NodeType.LEGENDARY)
                            .count();
                    scenario.same(classDraw.legendaries().size(), (int) count,
                            "legendary count for " + classDraw.classId() + " on seed " + seed);
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legendaryNeedsEveryKeystone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            for (long seed : List.of(1L, 6L, 42L, 7_919L)) {
                TreeGenerator.Result result = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                        TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true));
                SkillGraphSnapshot graph = result.graph().orElseThrow(() -> new IllegalStateException(result.report().errors().toString()));
                for (SkillNodeDefinition legendary : graph.nodes().values()) {
                    if (legendary.type() != NodeType.LEGENDARY) {
                        continue;
                    }
                    List<SkillNodeDefinition> keystones = graph.nodes().values().stream()
                            .filter(node -> node.type() == NodeType.KEYSTONE && node.sector().equals(legendary.sector())).toList();
                    Set<String> keystoneIds = new HashSet<>(keystones.stream().map(SkillNodeDefinition::id).toList());
                    Set<String> required = new HashSet<>(legendary.requirements().allOf());
                    required.addAll(legendary.requirements().anyOf());
                    String where = legendary.id() + " on seed " + seed;
                    scenario.check(!keystoneIds.isEmpty(), "sector of " + where + " has keystones");
                    scenario.check(new HashSet<>(graph.neighbours(legendary.id())).containsAll(keystoneIds), where + " links every keystone");
                    scenario.same(keystoneIds, required, where + " requires every keystone");
                    keystones.forEach(keystone -> scenario.same(keystone.exclusiveGroup().isPresent(),
                            legendary.requirements().anyOf().contains(keystone.id()), where + " asks one of the exclusive pair: " + keystone.id()));
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legendaryIsOnTop(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = catalogWithLegendaries();
            TreeGenerator.Result result = TreeGenerator.generate(RealTree.TREE, catalog, 7_919L, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true));
            SkillGraphSnapshot graph = result.graph().orElseThrow(() -> new IllegalStateException(result.report().errors().toString()));
            for (Sector sector : graph.sectors()) {
                if (sector.isRootless()) {
                    continue;
                }
                Set<String> reachable = reachableFrom(graph, sector.root());
                List<SkillNodeDefinition> sectorNodes = graph.nodes().values().stream()
                        .filter(node -> node.sector().equals(sector.id()))
                        .toList();
                double maxNonLegendaryRadius = sectorNodes.stream()
                        .filter(node -> node.type() != NodeType.LEGENDARY)
                        .mapToDouble(node -> Math.hypot(node.position().x(), node.position().y()))
                        .max().orElse(0);
                List<SkillNodeDefinition> legendaries = sectorNodes.stream()
                        .filter(node -> node.type() == NodeType.LEGENDARY)
                        .toList();
                scenario.check(!legendaries.isEmpty(), sector.id() + " has a legendary");
                for (SkillNodeDefinition legendary : legendaries) {
                    double radius = Math.hypot(legendary.position().x(), legendary.position().y());
                    scenario.check(radius > maxNonLegendaryRadius,
                            legendary.id() + " is outermost (" + radius + " > " + maxNonLegendaryRadius + ")");
                    scenario.check(reachable.contains(legendary.id()), legendary.id() + " reachable from " + sector.root());
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void starIsAlone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = catalogWithLegendaries();
            TreeGenerator.Result result = TreeGenerator.generate(RealTree.TREE, catalog, 7_919L, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true));
            SkillGraphSnapshot graph = result.graph().orElseThrow(() -> new IllegalStateException(result.report().errors().toString()));
            List<SkillNodeDefinition> stars = graph.nodes().values().stream()
                    .filter(node -> node.type() == NodeType.STAR)
                    .toList();
            scenario.same(1, stars.size(), "one star node");
            SkillNodeDefinition star = stars.get(0);
            scenario.same(TreeAssembler.STAR_OF_WORLD_ID, star.id(), "star id");
            scenario.same(new Vec2(0, 0), star.position(), "star is centered");
            scenario.same(0, graph.neighbours(star.id()).size(), "star has zero connections");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void shortcutBringsKeystoneClose(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = catalogWithLegendaries();
            long shortcutSeed = -1;
            long plainSeed = -1;
            for (long seed = 1; seed <= 5000 && (shortcutSeed < 0 || plainSeed < 0); seed++) {
                boolean hasShortcut = LegendaryDrawer.shortcutClass(SECTORS, seed).isPresent();
                if (hasShortcut && shortcutSeed < 0) {
                    shortcutSeed = seed;
                } else if (!hasShortcut && plainSeed < 0) {
                    plainSeed = seed;
                }
            }
            scenario.check(shortcutSeed > 0 && plainSeed > 0, "found both shortcut and plain seeds");

            TreeGenerator.Result withShortcut = TreeGenerator.generate(RealTree.TREE, catalog, shortcutSeed, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true));
            SkillGraphSnapshot shortcutGraph = withShortcut.graph().orElseThrow(() -> new IllegalStateException(withShortcut.report().errors().toString()));
            String luckySector = withShortcut.draw().shortcutClass().orElseThrow();

            TreeGenerator.Result baseline = TreeGenerator.generate(RealTree.TREE, catalog, shortcutSeed, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, TreeExtras.NONE);
            SkillGraphSnapshot baselineGraph = baseline.graph().orElseThrow();

            double minKeystoneRadiusBefore = minKeystoneRadius(baselineGraph, luckySector);
            double minKeystoneRadiusAfter = minKeystoneRadius(shortcutGraph, luckySector);
            scenario.check(minKeystoneRadiusAfter < minKeystoneRadiusBefore - 200.0,
                    "shortcut moved a keystone to the inner ring (" + minKeystoneRadiusAfter + " vs " + minKeystoneRadiusBefore + ")");

            double maxOtherRadius = shortcutGraph.nodes().values().stream()
                    .filter(node -> node.sector().equals(luckySector) && node.type() != NodeType.LEGENDARY)
                    .mapToDouble(node -> Math.hypot(node.position().x(), node.position().y()))
                    .max().orElse(0);
            for (SkillNodeDefinition legendary : shortcutGraph.nodes().values().stream()
                    .filter(node -> node.sector().equals(luckySector) && node.type() == NodeType.LEGENDARY).toList()) {
                double radius = Math.hypot(legendary.position().x(), legendary.position().y());
                scenario.check(radius > maxOtherRadius, "legendary stays on top on shortcut seed");
            }

            TreeGenerator.Result noShortcut = TreeGenerator.generate(RealTree.TREE, catalog, plainSeed, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true));
            TreeGenerator.Result noShortcutBase = TreeGenerator.generate(RealTree.TREE, catalog, plainSeed, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, TreeExtras.NONE);
            SkillGraphSnapshot plainGraph = noShortcut.graph().orElseThrow();
            SkillGraphSnapshot plainBaseGraph = noShortcutBase.graph().orElseThrow();
            for (SkillNodeDefinition node : plainBaseGraph.nodes().values()) {
                if (node.type() == NodeType.KEYSTONE) {
                    scenario.same(node.position(), plainGraph.node(node.id()).orElseThrow().position(),
                            "keystone unchanged without shortcut: " + node.id());
                }
            }
        });
    }

    private static double minKeystoneRadius(SkillGraphSnapshot graph, String sectorId) {
        return graph.nodes().values().stream()
                .filter(node -> node.sector().equals(sectorId) && node.type() == NodeType.KEYSTONE)
                .mapToDouble(node -> Math.hypot(node.position().x(), node.position().y()))
                .min().orElse(Double.MAX_VALUE);
    }
}
