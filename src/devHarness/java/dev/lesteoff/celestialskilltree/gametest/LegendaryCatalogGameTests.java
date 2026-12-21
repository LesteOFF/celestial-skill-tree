package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.generation.LegendaryDefinition;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@PrefixGameTestTemplate(false)
public final class LegendaryCatalogGameTests {
    private static final String LEGENDARY_A = "celestialskilltree:testers/alpha";
    private static final String LEGENDARY_B = "celestialskilltree:testers/beta";
    private static final String LEGENDARY_Z = "celestialskilltree:testers/zeta";

    private LegendaryCatalogGameTests() {
    }

    private static JsonObject legendaryJson(String name) {
        return JsonParser.parseString("""
                {"class": "%s", "name": "%s", "text": "Plain description.", "effects": [
                  {"type": "attribute", "attribute": "minecraft:generic.max_health", "operation": "add_value", "amount": 2.0}]}"""
                .formatted(CatalogFixtures.CLASS, name)).getAsJsonObject();
    }

    private static Catalog parse(Map<String, JsonElement> legendaries) {
        CatalogSources raw = new CatalogSources(
                Map.of(CatalogFixtures.CLASS, CatalogFixtures.classFile()),
                Map.of(CatalogFixtures.THEME, CatalogFixtures.themeWith(CatalogFixtures.attributeNotable("sample"))),
                Map.of(),
                legendaries,
                Optional.empty());
        CatalogParser.Outcome outcome = new CatalogParser(McKnownIds.INSTANCE).parse(raw.availableWith(mod -> false));
        return outcome.catalog().orElseThrow(() -> new IllegalStateException(outcome.report().issues().toString()));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legendaryDefaultsCostToFive(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject withCost = legendaryJson("skill.testers.beta");
            withCost.addProperty("cost", 8);
            Catalog catalog = parse(Map.of(LEGENDARY_A, legendaryJson("skill.testers.alpha"), LEGENDARY_B, withCost));
            LegendaryDefinition defaulted = catalog.legendaries().get(LEGENDARY_A);
            LegendaryDefinition custom = catalog.legendaries().get(LEGENDARY_B);
            scenario.check(defaulted != null && custom != null, "both legendaries parsed");
            scenario.same(LegendaryDefinition.DEFAULT_COST, defaulted.cost(), "default cost");
            scenario.same(5, defaulted.cost(), "default cost is five");
            scenario.same(8, custom.cost(), "custom cost");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legendaryFrameDefaultsToKeystoneAndSurvivesHandTrees(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject framed = legendaryJson("skill.testers.beta");
            framed.addProperty("frame", "legendary_testers_beta");
            Catalog catalog = parse(Map.of(LEGENDARY_A, legendaryJson("skill.testers.alpha"), LEGENDARY_B, framed));
            scenario.same("keystone", catalog.legendaries().get(LEGENDARY_A).frame(), "default frame");
            scenario.same("legendary_testers_beta", catalog.legendaries().get(LEGENDARY_B).frame(), "custom frame");
            scenario.check(HandTreeJson.isShape("legendary_testers_beta"), "hand trees accept a legendary frame");
            scenario.check(!HandTreeJson.isShape("legendary_Bad Name"), "hand trees reject an unsafe frame");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legendaryNeedsItsMod(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            JsonObject needsMod = legendaryJson("skill.testers.beta");
            needsMod.addProperty("requires_mod", "mod_que_nao_existe");
            Catalog catalog = parse(Map.of(LEGENDARY_A, legendaryJson("skill.testers.alpha"), LEGENDARY_B, needsMod));
            List<String> ids = catalog.legendariesOf(CatalogFixtures.CLASS).stream().map(LegendaryDefinition::id).toList();
            scenario.same(List.of(LEGENDARY_A), ids, "only available legendary kept");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legendariesSortedById(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = parse(Map.of(
                    LEGENDARY_Z, legendaryJson("skill.testers.zeta"),
                    LEGENDARY_A, legendaryJson("skill.testers.alpha"),
                    LEGENDARY_B, legendaryJson("skill.testers.beta")));
            List<String> ids = catalog.legendariesOf(CatalogFixtures.CLASS).stream().map(LegendaryDefinition::id).toList();
            scenario.same(List.of(LEGENDARY_A, LEGENDARY_B, LEGENDARY_Z), ids, "sorted alphabetically by id");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void nodeTypesParse(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.same(NodeType.LEGENDARY, NodeType.parse("legendary"), "legendary parses");
            scenario.same(NodeType.STAR, NodeType.parse("star"), "star parses");
            scenario.same(5, NodeType.LEGENDARY.defaultCost(), "legendary default cost");
            scenario.same(5, NodeType.STAR.defaultCost(), "star default cost");
        });
    }
}
