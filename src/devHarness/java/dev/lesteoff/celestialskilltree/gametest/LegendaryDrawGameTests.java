package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.LegendaryDrawer;
import dev.lesteoff.celestialskilltree.generation.StarDraw;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeExtras;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.generation.TreeLimits;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@PrefixGameTestTemplate(false)
public final class LegendaryDrawGameTests {
    private static final List<String> SECTORS = List.of(
            "celestialskilltree:sector_a",
            "celestialskilltree:sector_b",
            "celestialskilltree:sector_c",
            "celestialskilltree:sector_d");
    private static final int SAMPLE_SEEDS = 20_000;
    private static final long BASE_SEED = 7_919L;

    private LegendaryDrawGameTests() {
    }

    private static Catalog syntheticCatalog() {
        Map<String, JsonElement> classes = new TreeMap<>();
        Map<String, JsonElement> themes = new TreeMap<>();
        Map<String, JsonElement> legendaries = new TreeMap<>();
        for (String sector : SECTORS) {
            classes.put(sector, CatalogFixtures.classFile());
            String themeId = sector + "/sample";
            JsonObject theme = CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("sample"));
            theme.addProperty("class", sector);
            themes.put(themeId, theme);
            for (int index = 0; index < 6; index++) {
                String id = sector + "/leg_" + index;
                legendaries.put(id, legendaryJson(sector, "skill.test." + index));
            }
        }
        CatalogSources sources = new CatalogSources(classes, themes, Map.of(), legendaries, Optional.empty());
        CatalogParser.Outcome outcome = new CatalogParser(McKnownIds.INSTANCE).parse(sources);
        return outcome.catalog().orElseThrow(() -> new IllegalStateException(outcome.report().issues().toString()));
    }

    private static JsonObject legendaryJson(String classId, String name) {
        return JsonParser.parseString("""
                {"class": "%s", "name": "%s", "text": "Plain description.", "effects": [
                  {"type": "attribute", "attribute": "minecraft:generic.max_health", "operation": "add_value", "amount": 2.0}]}"""
                .formatted(classId, name)).getAsJsonObject();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sameSeedSameLegendaries(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = syntheticCatalog();
            Map<String, List<String>> first = LegendaryDrawer.draw(catalog, SECTORS, BASE_SEED, TreeDraw.EMPTY);
            Map<String, List<String>> second = LegendaryDrawer.draw(catalog, SECTORS, BASE_SEED, TreeDraw.EMPTY);
            scenario.same(first, second, "same seed draws identical legendaries");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void oneLegendaryPerSectorWithoutLuck(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = syntheticCatalog();
            long nonLuckySeed = -1;
            for (long seed = 1; seed <= 500; seed++) {
                Map<String, List<String>> drawn = LegendaryDrawer.draw(catalog, SECTORS, seed, TreeDraw.EMPTY);
                if (drawn.values().stream().allMatch(list -> list.size() == 1)) {
                    nonLuckySeed = seed;
                    break;
                }
            }
            scenario.check(nonLuckySeed > 0, "found a non-lucky seed");
            Map<String, List<String>> drawn = LegendaryDrawer.draw(catalog, SECTORS, nonLuckySeed, TreeDraw.EMPTY);
            for (String sector : SECTORS) {
                scenario.same(1, drawn.get(sector).size(), sector + " gets one legendary");
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void luckFrequencies(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = syntheticCatalog();
            int worldsWithTwoOrMore = 0;
            int worldsWithThree = 0;
            int worldsWithShortcut = 0;
            for (long seed = 0; seed < SAMPLE_SEEDS; seed++) {
                Map<String, List<String>> drawn = LegendaryDrawer.draw(catalog, SECTORS, seed, TreeDraw.EMPTY);
                int maxInSector = drawn.values().stream().mapToInt(List::size).max().orElse(0);
                if (maxInSector >= 2) {
                    worldsWithTwoOrMore++;
                }
                if (maxInSector >= 3) {
                    worldsWithThree++;
                }
                if (LegendaryDrawer.shortcutClass(SECTORS, seed).isPresent()) {
                    worldsWithShortcut++;
                }
            }
            double twoRate = (double) worldsWithTwoOrMore / SAMPLE_SEEDS;
            double threeRate = (double) worldsWithThree / SAMPLE_SEEDS;
            double shortcutRate = (double) worldsWithShortcut / SAMPLE_SEEDS;
            scenario.check(twoRate >= 0.085 && twoRate <= 0.115, "2+ legendaries rate out of bounds: " + twoRate);
            scenario.check(threeRate >= 0.0010 && threeRate <= 0.0045, "3 legendaries rate out of bounds: " + threeRate);
            scenario.check(shortcutRate >= 0.007 && shortcutRate <= 0.013, "shortcut rate out of bounds: " + shortcutRate);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void noRepeatInSector(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = syntheticCatalog();
            for (long seed = 0; seed < SAMPLE_SEEDS; seed++) {
                Map<String, List<String>> drawn = LegendaryDrawer.draw(catalog, SECTORS, seed, TreeDraw.EMPTY);
                for (Map.Entry<String, List<String>> entry : drawn.entrySet()) {
                    Set<String> unique = new HashSet<>(entry.getValue());
                    scenario.same(entry.getValue().size(), unique.size(), "no duplicate legendary in " + entry.getKey() + " for seed " + seed);
                }
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void drawJsonRoundTrip(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeDraw.ClassDraw classDraw = new TreeDraw.ClassDraw(
                    SECTORS.get(0),
                    Map.of("slot_0", TreeDraw.Placement.minor(TreeDraw.TRUNK_SKILL)),
                    List.of("celestialskilltree:k1"),
                    List.of("celestialskilltree:sector_a/leg_0", "celestialskilltree:sector_a/leg_1"));
            StarDraw star = new StarDraw(List.of(
                    new StarDraw.StarBonus("minecraft:generic.attack_damage", 0.08),
                    new StarDraw.StarBonus("minecraft:generic.movement_speed", 0.05)));
            TreeDraw original = new TreeDraw(List.of(classDraw), Optional.of(SECTORS.get(0)), Optional.of(star));
            DrawJson.Read roundTripped = DrawJson.read(DrawJson.write(original));
            scenario.check(!roundTripped.discarded(), "new format not discarded");
            scenario.same(original, roundTripped.draw(), "tree draw with extras round trips");

            String legacyV2 = """
                    {"version":2,"classes":[{"class":"celestialskilltree:sector_a","placements":{"slot_0":"minor:trunk"},"keystones":["celestialskilltree:k1"]}]}""";
            DrawJson.Read legacy = DrawJson.read(legacyV2);
            scenario.check(!legacy.discarded(), "legacy v2 format not discarded");
            scenario.same(List.of(), legacy.draw().classes().get(0).legendaries(), "legacy legendaries empty");
            scenario.same(Optional.empty(), legacy.draw().shortcutClass(), "legacy shortcut empty");
            scenario.same(Optional.empty(), legacy.draw().star(), "legacy star empty");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void extrasDoNotMoveTheTree(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.loaded(scenario.server());
            long seed = nonShortcutSeed(catalog);
            SkillGraphSnapshot plain = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, TreeExtras.NONE).graph().orElseThrow();
            SkillGraphSnapshot withExtras = TreeGenerator.generate(RealTree.TREE, catalog, seed, TreeDraw.EMPTY,
                    TreeLimits.NONE, TreeLayout.SEEDED, new TreeExtras(true, true)).graph().orElseThrow();

            Map<String, Vec2> plainPositions = basePositions(plain);
            Map<String, Vec2> extrasPositions = basePositions(withExtras);
            scenario.same(plainPositions, extrasPositions, "existing node positions stay identical");
            scenario.same(baseConnections(plain), baseConnections(withExtras), "existing connections stay identical");
        });
    }

    private static long nonShortcutSeed(Catalog catalog) {
        List<String> ids = catalog.classes().keySet().stream().sorted().toList();
        for (long seed = BASE_SEED; seed < BASE_SEED + 1000; seed++) {
            if (LegendaryDrawer.shortcutClass(ids, seed).isEmpty()) {
                return seed;
            }
        }
        return BASE_SEED;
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
