package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

@PrefixGameTestTemplate(false)
public final class ApiEventGameTests {    private static final int ADMIN = 4;

    private ApiEventGameTests() {
    }

    private static <E extends Event> void whileListening(Class<E> type, Consumer<E> listener, Runnable body) {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, listener);
        try {
            body.run();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }

    private static <E extends Event> void whileCancelling(Class<E> type, Runnable body) {
        whileListening(type, event -> event.setCanceled(true), body);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void cancellingStarFallingSpawnsNoStar(GameTestHelper helper) {
        Scenario.run(helper, scenario -> whileCancelling(SkillEvents.StarFalling.class,
                () -> scenario.check(FallingStar.spawnNear(scenario.player()).isEmpty(), "no star falls")));
    }

    private static void command(ServerPlayer player, String command) {
        CommandSourceStack source = player.createCommandSourceStack().withPermission(ADMIN).withSuppressedOutput();
        player.server.getCommands().performPrefixedCommand(source, command);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void adminModifiersFillPointsPickSignsAndWalkPaths(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            PlayerSkillState state = ModAttachments.state(player);
            command(player, "celestialskilltree player @s points set max");
            scenario.same(ServerConfig.POINT_LIMIT.get().intValue(), state.totalPoints(), "points set max fills up to the limit");
            command(player, "celestialskilltree player @s sign set random");
            scenario.check(state.sign().filter(SkillTreeManager.sortedSignIds()::contains).isPresent(), "sign set random picks a sign");
            command(player, "celestialskilltree player @s node unlock random 3 grant_cost");
            scenario.check(state.allocations().size() >= 3, "unlock random learns at least the asked number of skills");
            String far = scenario.graph().ids().stream().sorted()
                    .filter(id -> PathFinder.route(scenario.graph(), state, List.of(), id)
                            .filter(route -> route.valid() && route.newNodes().size() > 1).isPresent())
                    .findFirst().orElseThrow();
            command(player, "celestialskilltree player @s node unlock " + far + " path grant_cost");
            scenario.check(state.isAllocated(far), "unlock path reaches a skill several steps away");
            command(player, "celestialskilltree validate fix");
            scenario.check(state.ledgerHolds(), "the ledger holds after the modifiers");
        });
    }
}
