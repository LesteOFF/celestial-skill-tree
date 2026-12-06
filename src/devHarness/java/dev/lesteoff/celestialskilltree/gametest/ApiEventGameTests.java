package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.EliteMobs;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import dev.lesteoff.celestialskilltree.effects.summon.Extraction;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.progression.DiscoveryService;
import dev.lesteoff.celestialskilltree.progression.PathFinder;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.registry.StarFragmentItem;
import dev.lesteoff.celestialskilltree.server.FallenStars;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@PrefixGameTestTemplate(false)
public final class ApiEventGameTests {
    private static final String GUARDIAN_HUB = "guardian/hub";
    private static final String GATEKEEPER = "guardian/gatekeeper";
    private static final int ELITE_NODES = 8;
    private static final long ELITE_SEED = 42;
    private static final int ADMIN = 4;

    private ApiEventGameTests() {
    }

    private static <E extends Event> void whileListening(Class<E> type, Consumer<E> listener, Runnable body) {
        Scenario.whileListening(type, listener, body);
    }

    private static <E extends Event & ICancellableEvent> void whileCancelling(Class<E> type, Runnable body) {
        whileListening(type, event -> event.setCanceled(true), body);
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
    public static void extractionEventsCanStopOrReportARaise(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = SummonGameTests.summoner(scenario, 3);
            Zombie first = scenario.mob(EntityType.ZOMBIE);
            Scenario.strike(first, player.damageSources().playerAttack(player), 10_000f);
            whileCancelling(SkillEvents.SoulExtracting.class, () -> Extraction.raise(player));
            scenario.check(ModAttachments.souls(player).souls().isEmpty(), "a cancelled extraction raises nothing");
            List<String> extracted = new ArrayList<>();
            whileListening(SkillEvents.SoulExtracting.class, event -> event.setChance(1),
                    () -> whileListening(SkillEvents.SoulExtracted.class, event -> extracted.add(event.getSpecies()),
                            () -> Extraction.raise(player)));
            scenario.same(List.of("minecraft:zombie"), extracted, "reported extractions");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void cancellingEliteSpawningKeepsTheMonsterOrdinary(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Zombie zombie = scenario.mob(EntityType.ZOMBIE);
            whileCancelling(SkillEvents.EliteSpawning.class, () -> scenario.check(
                    !EliteMobs.empower(zombie, RandomSource.create(ELITE_SEED), ELITE_NODES), "the empowering is refused"));
            scenario.check(!EliteMobs.isElite(zombie), "the zombie stays ordinary");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void cancellingStarFallingSpawnsNoStar(GameTestHelper helper) {
        Scenario.run(helper, scenario -> whileCancelling(SkillEvents.StarFalling.class,
                () -> scenario.check(FallingStar.spawnNear(scenario.player()).isEmpty(), "no star falls")));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aFallenStarCanBeKeptAndOtherwiseReportsTheLostSkill(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = scenario.blankPlayer();
            PlayerSkillState state = scenario.learn(owner, GUARDIAN_HUB, GATEKEEPER);
            int learned = state.allocations().size();
            whileCancelling(SkillEvents.FallenStarDropping.class,
                    () -> scenario.check(FallenStars.drop(owner).isEmpty(), "no star drops while a listener cancels it"));
            scenario.same(learned, state.allocations().size(), "skills kept");
            List<String> lost = new ArrayList<>();
            whileListening(SkillEvents.NodesLost.class, event -> lost.addAll(event.getNodes()),
                    () -> scenario.track(FallenStars.drop(owner).orElseThrow()));
            scenario.same(1, lost.size(), "skills reported as lost");
            scenario.check(!state.isAllocated(lost.get(0)), "the reported skill is gone");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void redeemingAFragmentReportsTheGrantedPoint(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            List<SkillEvents.PointsGranted> grants = new ArrayList<>();
            whileListening(SkillEvents.PointsGranted.class, grants::add,
                    () -> StarFragmentItem.redeem(player, new ItemStack(ModItems.STAR_FRAGMENT.get())));
            scenario.same(1, grants.size(), "grants reported");
            scenario.same(1, grants.get(0).getPoints(), "points in the report");
            scenario.check(grants.get(0).getSource() == SkillEvents.GrantSource.ITEM, "the source is an item");
        });
    }

    private static void command(ServerPlayer player, String command) {
        CommandSourceStack source = player.createCommandSourceStack().withPermission(ADMIN).withSuppressedOutput();
        player.server.getCommands().performPrefixedCommand(source, command);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void adminCommandsSetSignsForgetDiscoveriesAndGrantPoints(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            PlayerSkillState state = ModAttachments.state(player);
            String target = "@s";
            List<String> signs = SkillTreeManager.sortedSignIds();
            command(player, "celestialskilltree player " + target + " sign set " + signs.get(0));
            scenario.same(signs.get(0), state.sign().orElse(""), "sign after sign set");
            command(player, "celestialskilltree player " + target + " sign reroll");
            scenario.check(state.sign().filter(signs.get(0)::equals).isEmpty(), "sign reroll picks another sign");
            List<SkillEvents.PointsGranted> grants = new ArrayList<>();
            whileListening(SkillEvents.PointsGranted.class, grants::add,
                    () -> command(player, "celestialskilltree player " + target + " points add 3"));
            scenario.same(3, state.availablePoints(), "points after points add");
            scenario.check(grants.size() == 1 && grants.get(0).getSource() == SkillEvents.GrantSource.COMMAND, "the grant is reported");
            command(player, "celestialskilltree player " + target + " reset discoveries");
            scenario.check(state.discoveries().isEmpty(), "discoveries after discoveries clear");
        });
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

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void unlockAllLearnsEveryReachableSkillAndKeepsTheLedger(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            PlayerSkillState state = ModAttachments.state(player);
            command(player, "celestialskilltree player @s node unlock all");
            scenario.check(state.allocations().isEmpty(), "unlock all without points or grant_cost changes nothing");
            command(player, "celestialskilltree player @s reveal all");
            scenario.same(DiscoveryService.keys(scenario.graph()).size(), state.discoveries().size(),
                    "reveal all reveals every hidden constellation");
            command(player, "celestialskilltree player @s node unlock all grant_cost");
            int learned = state.allocations().size();
            scenario.check(learned > 1, "unlock all grant_cost learns the tree");
            scenario.check(state.ledgerHolds(), "the ledger holds after unlock all");
            scenario.same(0, state.availablePoints(), "unlock all grants exactly what it spends");
            command(player, "celestialskilltree player @s node unlock all grant_cost");
            scenario.same(learned, state.allocations().size(), "a second unlock all finds nothing left");
        });
    }
}
