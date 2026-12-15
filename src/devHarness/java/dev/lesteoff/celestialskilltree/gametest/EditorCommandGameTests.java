package dev.lesteoff.celestialskilltree.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CelestialSkillTree.MODID)
@PrefixGameTestTemplate(false)
public final class EditorCommandGameTests {
    private EditorCommandGameTests() {
    }

    @GameTest(template = Scenario.EMPTY)
    public static void theEditorCommandNeedsTheOwnerLevel(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            CommandSourceStack visitor = scenario.player().createCommandSourceStack().withPermission(0);
            boolean refused;
            try {
                scenario.server().getCommands().getDispatcher().execute(CelestialSkillTree.MODID + " editor", visitor);
                refused = false;
            } catch (CommandSyntaxException expected) {
                refused = true;
            }
            scenario.check(refused, "a player without the owner level cannot open the editor");
        });
    }
}
