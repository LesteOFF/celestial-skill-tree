package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeLayout;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class LegacyLayoutGameTests {
    private static final long MEDIA_SEED = 20261205L;
    private static final String LEGACY_TREE = "1b6e6a2603375ccf41c3c2b9";

    private LegacyLayoutGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void legacyTreeStaysTheSame(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.NO_MODS);
            String actual = RealTree.generate(catalog, MEDIA_SEED, TreeDraw.EMPTY, TreeLayout.LEGACY).graph().orElseThrow().fingerprint();
            scenario.same(LEGACY_TREE, actual, "legacy tree for seed " + MEDIA_SEED);
        });
    }
}
