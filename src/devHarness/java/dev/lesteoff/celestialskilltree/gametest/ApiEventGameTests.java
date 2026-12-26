package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import dev.lesteoff.celestialskilltree.effects.summon.SoulMarks;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@PrefixGameTestTemplate(false)
public final class ApiEventGameTests {    private static final int ADMIN = 4;

    private ApiEventGameTests() {
    }

    private static <E extends Event & ICancellableEvent> void whileCancelling(Class<E> type, Runnable body) {
        Scenario.whileListening(type, event -> event.setCanceled(true), body);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void cancellingAllySummoningSummonsNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3, "minecraft:zombie");
            whileCancelling(SkillEvents.AllySummoning.class,
                    () -> scenario.check(Allies.summon(player).isEmpty(), "the summon is refused"));
            scenario.same(0L, (long) Allies.of(player).size(), "allies");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void cancellingSoulExtractingLearnsNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            whileCancelling(SkillEvents.SoulExtracting.class, () -> slayWithAFullMark(scenario, player));
            scenario.check(ModAttachments.souls(player).souls().isEmpty(), "a cancelled extraction learns nothing");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void anExtractedSoulIsReported(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            List<String> extracted = new ArrayList<>();
            Scenario.whileListening(SkillEvents.SoulExtracted.class, event -> {
                if (event.getPlayer() == player) {
                    extracted.add(event.getSpecies());
                }
            }, () -> slayWithAFullMark(scenario, player));
            scenario.same(List.of("minecraft:zombie"), extracted, "reported extractions");
        });
    }

    private static void slayWithAFullMark(Scenario scenario, ServerPlayer player) {
        Zombie victim = scenario.mob(EntityType.ZOMBIE);
        scenario.check(SoulMarks.mark(player, victim), "the mark takes hold");
        SoulMarks.advance(player, 1);
        Scenario.strike(victim, player.damageSources().playerAttack(player), 10_000f);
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
