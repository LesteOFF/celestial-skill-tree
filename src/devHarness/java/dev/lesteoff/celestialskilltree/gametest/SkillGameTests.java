package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.ProgressionService;
import dev.lesteoff.celestialskilltree.progression.RefundService;
import dev.lesteoff.celestialskilltree.progression.RejectReason;
import dev.lesteoff.celestialskilltree.progression.RespecService;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import dev.lesteoff.celestialskilltree.server.PlayerExperience;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

@PrefixGameTestTemplate(false)
public final class SkillGameTests {
    private static final String GUARDIAN_HUB = "guardian/hub";
    private static final String GATEKEEPER = "guardian/gatekeeper";
    private static final String BASTION = "guardian/bastion";
    private static final String BERSERKER_HUB = "berserker/hub";
    private static final String CONTROLLED_RAGE = "berserker/controlled_rage";
    private static final String BLIND_RAGE = "berserker/blind_rage";
    private static final int FIRST_POINT_COST = 100;

    private record ClassRoute(String hub, String target, Supplier<Attribute> attribute, double minimumGain) {
    }

    private static final List<ClassRoute> CLASS_ROUTES = List.of(
            new ClassRoute("duelist/hub", "duelist/measured_cut", ModAttributes.CRIT_CHANCE, 0.03),
            new ClassRoute(GUARDIAN_HUB, GATEKEEPER, () -> Attributes.MAX_HEALTH, 6.0),
            new ClassRoute("arcanist/hub", "arcanist/steady_hand", ModAttributes.POTION_DURATION, 0.15),
            new ClassRoute("marksman/hub", "marksman/eagle_eye", ModAttributes.LONG_RANGE_DAMAGE, 0.10),
            new ClassRoute("artificer/hub", "artificer/rich_seams", ModAttributes.MINING_SPEED, 0.15),
            new ClassRoute("berserker/hub", "berserker/skull_splitter", ModAttributes.HEAVY_WEAPON_DAMAGE, 0.10));

    private SkillGameTests() {
    }

    private static ProgressionService.PurchaseResult buyPoint(ServerPlayer player, PlayerSkillState state) {
        ProgressionService.PurchaseResult result = ProgressionService.purchasePoint(state, Scenario.experience(player),
                ProgressionService.Settings.DEFAULT);
        if (result.ok()) {
            PlayerExperience.set(player, result.newXpTotal());
        }
        return result;
    }

    private static List<String> learnedOrder(PlayerSkillState state) {
        return state.orderedAllocations().stream().map(Allocation::nodeId).toList();
    }

    private static RefundService.Plan refund(Scenario scenario, ServerPlayer player, String nodeId) {
        RefundService.Plan plan = RefundService.apply(scenario.graph(), ModAttachments.state(player), nodeId, true);
        EffectEngine.refresh(player);
        return plan;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void buyingAPointDebitsLevelBarAndTotalTogether(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            for (long start : new long[]{100, 352, 1507, 5000}) {
                PlayerExperience.set(player, start);
                scenario.same(start, Scenario.experience(player), "balance after setting " + start);
                scenario.check(buyPoint(player, new PlayerSkillState()).ok(), "purchase from " + start);
                scenario.same(start - FIRST_POINT_COST, Scenario.experience(player), "balance after buying from " + start);
                scenario.same(start - FIRST_POINT_COST, player.totalExperience, "total experience after buying from " + start);
            }
            PlayerExperience.set(player, FIRST_POINT_COST - 1);
            scenario.check(!buyPoint(player, new PlayerSkillState()).ok(), "one XP short must not buy a point");
            scenario.same(FIRST_POINT_COST - 1, Scenario.experience(player), "a refused purchase takes nothing");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void everyClassRouteAppliesItsAttribute(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            for (ClassRoute route : CLASS_ROUTES) {
                ServerPlayer player = scenario.blankPlayer();
                double before = Scenario.treeValue(player, route.attribute().get());
                scenario.learn(player, route.hub(), route.target());
                scenario.atLeast(before + route.minimumGain(), Scenario.treeValue(player, route.attribute().get()),
                        route.hub() + " -> " + route.target());
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void learningOneKeystoneOfAnExclusivePairShutsOutTheOther(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            PlayerSkillState state = scenario.learn(player, BERSERKER_HUB, CONTROLLED_RAGE);
            AllocationService.BatchResult partner = AllocationService.confirm(scenario.graph(), state, List.of(Scenario.id(BLIND_RAGE)));
            scenario.check(!partner.ok(), "Blind Rage is refused once Controlled Rage is learned");
            scenario.same(Optional.of(RejectReason.EXCLUSIVE_CONFLICT), partner.rejection().map(AllocationService.Rejection::reason),
                    "why Blind Rage is refused");
            scenario.check(!state.isAllocated(Scenario.id(BLIND_RAGE)), "Blind Rage stays unlearned");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aFullResetRefundsEverythingAndKeepsTheBirthSign(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            double healthBefore = player.getMaxHealth();
            int signModifiers = Scenario.treeModifiers(player);
            PlayerSkillState state = scenario.learn(player, GUARDIAN_HUB, BASTION);
            player.setHealth(player.getMaxHealth());
            int spent = state.activeSpentPoints();
            int available = state.availablePoints();
            int purchased = state.purchasedPoints();
            RespecService.Preview reset = RespecService.resetAll(state);
            EffectEngine.refresh(player);
            scenario.same(spent, reset.refund(), "points refunded by the reset");
            scenario.same(available + spent, state.availablePoints(), "available points after the reset");
            scenario.same(purchased, state.purchasedPoints(), "the price curve does not restart");
            scenario.check(state.allocations().isEmpty() && state.startingRoot().isEmpty(), "the build is empty");
            scenario.check(state.sign().isPresent(), "the birth sign survives the reset");
            scenario.same(signModifiers, Scenario.treeModifiers(player), "only the birth sign's modifiers remain");
            scenario.near(healthBefore, player.getMaxHealth(), "max health after the reset");
            scenario.check(player.getHealth() <= player.getMaxHealth(), "health is clamped to the new maximum");
            scenario.check(state.ledgerHolds(), "ledger invariant");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void refundingNextToTheHubTakesTheWholeBranch(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            PlayerSkillState state = scenario.learn(player, GUARDIAN_HUB, BASTION);
            List<String> order = learnedOrder(state);
            scenario.check(order.size() >= 3, "the fixture route is long enough: " + order);
            String hub = order.get(0);
            int refundable = state.availablePoints() + state.activeSpentPoints();
            RefundService.Plan plan = refund(scenario, player, order.get(1));
            scenario.check(plan.ok() && plan.chained(), "the hub-adjacent skill takes its branch along");
            scenario.same(Set.of(hub), state.allocations().keySet(), "skills still learned");
            scenario.same(refundable, state.availablePoints(), "every paid point is back");
            scenario.same(Optional.of(hub), state.startingRoot(), "the starting hub is kept");
            ServerPlayer hubOnly = scenario.blankPlayer();
            scenario.learn(hubOnly, GUARDIAN_HUB);
            scenario.same(Scenario.treeModifiers(hubOnly), Scenario.treeModifiers(player), "modifiers left");
            scenario.near(hubOnly.getMaxHealth(), player.getMaxHealth(), "max health back to the hub-only value");
            scenario.check(player.getHealth() <= player.getMaxHealth(), "health is clamped to the new maximum");
            scenario.check(!refund(scenario, player, order.get(order.size() - 1)).ok(), "a replayed refund is rejected");
            scenario.same(refundable, state.availablePoints(), "balance after the replay");
            scenario.check(state.ledgerHolds(), "ledger invariant");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theBuildSurvivesBeingSaved(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            PlayerSkillState state = scenario.learn(player, "marksman/hub", "marksman/patient_aim");
            Tag saved = StateCodecs.STATE.encodeStart(NbtOps.INSTANCE, state).getOrThrow(false, error -> { });
            PlayerSkillState loaded = StateCodecs.STATE.parse(NbtOps.INSTANCE, saved).getOrThrow(false, error -> { });
            scenario.same(state.allocations(), loaded.allocations(), "allocations");
            scenario.same(state.availablePoints(), loaded.availablePoints(), "available points");
            scenario.same(state.stateRevision(), loaded.stateRevision(), "state revision");
            scenario.same(state.startingRoot(), loaded.startingRoot(), "starting root");
            scenario.same(state.sign(), loaded.sign(), "birth sign");
        });
    }
}
