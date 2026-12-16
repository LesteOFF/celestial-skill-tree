package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.editor.EffectRecipes;
import dev.lesteoff.celestialskilltree.graph.EffectParser;
import dev.lesteoff.celestialskilltree.graph.JsonFields;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class EffectRecipeGameTests {
    private EffectRecipeGameTests() {
    }

    @GameTest(template = Scenario.EMPTY)
    public static void everyEffectRecipeIsAValidEffect(GameTestHelper helper) {
        EffectParser parser = new EffectParser(McKnownIds.INSTANCE);
        for (String id : EffectRecipes.ids()) {
            ValidationReport report = new ValidationReport();
            boolean parsed = parser.parse(new JsonFields(EffectRecipes.effect(id), "recipe", "", report)).isPresent();
            helper.assertTrue(parsed && !report.hasErrors(), id + " is a valid effect: " + report.errors());
        }
        helper.succeed();
    }
}
