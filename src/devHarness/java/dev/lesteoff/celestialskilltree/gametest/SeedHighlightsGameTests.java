package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.SeedHighlights;
import dev.lesteoff.celestialskilltree.client.SeedHighlights.Highlight;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Function;

@PrefixGameTestTemplate(false)
public final class SeedHighlightsGameTests {
    private static final long NARUKAA = WorldOptions.parseSeed("Narukaa").orElseThrow();
    private static final long LESTEOFF = WorldOptions.parseSeed("LesteOFF").orElseThrow();
    private static final Function<String, String> SHORT_NAME = id -> id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;

    private SeedHighlightsGameTests() {
    }

    private static SkillGraphSnapshot tree(Catalog catalog, long seed, TreeLayout layout) {
        return RealTree.generate(catalog, seed, TreeDraw.EMPTY, layout).graph().orElseThrow();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void pairHasThreeHighlightsWithTheSameRegions(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            SkillGraphSnapshot a = tree(catalog, NARUKAA, TreeLayout.SEEDED);
            SkillGraphSnapshot b = tree(catalog, LESTEOFF, TreeLayout.SEEDED);
            List<Highlight> fromA = SeedHighlights.between(a, b, SHORT_NAME);
            List<Highlight> fromB = SeedHighlights.between(b, a, SHORT_NAME);
            scenario.same(SeedHighlights.COUNT, fromA.size(), "highlights from A");
            scenario.same(SeedHighlights.COUNT, fromB.size(), "highlights from B");
            for (int index = 0; index < SeedHighlights.COUNT; index++) {
                Highlight first = fromA.get(index);
                Highlight second = fromB.get(index);
                scenario.same(first.kind(), second.kind(), "kind at " + index);
                scenario.near(first.minX(), second.minX(), "minX at " + index);
                scenario.near(first.minY(), second.minY(), "minY at " + index);
                scenario.near(first.maxX(), second.maxX(), "maxX at " + index);
                scenario.near(first.maxY(), second.maxY(), "maxY at " + index);
            }
        });
    }
}
