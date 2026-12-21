package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.generation.TreeGenerator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class TreeDrawGameTests {
    private static final long SEED = 7_919L;
    private static final String OLD_DRAW = "[{\"class\":\"celestialskilltree:colonist\",\"trunk\":[\"trunk\"],\"ribs\":{},\"keystones\":[]}]";

    private TreeDrawGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theRealCatalogGeneratesWithoutErrors(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            TreeGenerator.Result result = RealTree.generate(RealTree.loaded(scenario.server()), SEED, TreeDraw.EMPTY);
            scenario.check(result.graph().isPresent() && !result.report().hasErrors(), "errors: " + result.report().errors());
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
}
