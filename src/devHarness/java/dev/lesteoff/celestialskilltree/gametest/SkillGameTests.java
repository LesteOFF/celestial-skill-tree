package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.graph.Vec2;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.progression.Allocation;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.ProgressionService;
import dev.lesteoff.celestialskilltree.progression.RefundService;
import dev.lesteoff.celestialskilltree.progression.RejectReason;
import dev.lesteoff.celestialskilltree.progression.RespecService;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import dev.lesteoff.celestialskilltree.server.PlayerExperience;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@PrefixGameTestTemplate(false)
public final class SkillGameTests {
    private static final String GUARDIAN_HUB = "guardian/hub";
    private static final String GATEKEEPER = "guardian/gatekeeper";
    private static final String BASTION = "guardian/bastion";
    private static final String BERSERKER_HUB = "berserker/hub";
    private static final String CONTROLLED_RAGE = "berserker/controlled_rage";
    private static final String BLIND_RAGE = "berserker/blind_rage";
    private static final int FIRST_POINT_COST = 100;

    private record ClassRoute(String hub, String target, Holder<Attribute> attribute, double minimumGain) {
    }

    private static final List<ClassRoute> CLASS_ROUTES = List.of(
            new ClassRoute("duelist/hub", "duelist/measured_cut", ModAttributes.CRIT_CHANCE, 0.03),
            new ClassRoute(GUARDIAN_HUB, GATEKEEPER, Attributes.MAX_HEALTH, 6.0),
            new ClassRoute("arcanist/hub", "arcanist/steady_hand", ModAttributes.POTION_DURATION, 0.15),
            new ClassRoute("marksman/hub", "marksman/eagle_eye", ModAttributes.LONG_RANGE_DAMAGE, 0.10),
            new ClassRoute("artificer/hub", "artificer/rich_seams", ModAttributes.MINING_SPEED, 0.15),
            new ClassRoute("berserker/hub", "berserker/skull_splitter", ModAttributes.HEAVY_WEAPON_DAMAGE, 0.10));
    private static final String CLASS_A = "celestialskilltree:a";
    private static final String ROOT = "celestialskilltree:a_root";
    private static final String ORIGINAL = "celestialskilltree:a_original";
    private static final String MIRROR = "celestialskilltree:a_mirror";
    private static final String BEYOND = "celestialskilltree:a_beyond";
    private static final int ROOT_COST = 1;
    private static final int ORIGINAL_COST = 2;
    private static final int BEYOND_COST = 3;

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
                double before = Scenario.treeValue(player, route.attribute());
                scenario.learn(player, route.hub(), route.target());
                scenario.atLeast(before + route.minimumGain(), Scenario.treeValue(player, route.attribute()),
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
            Tag saved = StateCodecs.STATE.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
            PlayerSkillState loaded = StateCodecs.STATE.parse(NbtOps.INSTANCE, saved).getOrThrow();
            scenario.same(state.allocations(), loaded.allocations(), "allocations");
            scenario.same(state.availablePoints(), loaded.availablePoints(), "available points");
            scenario.same(state.stateRevision(), loaded.stateRevision(), "state revision");
            scenario.same(state.startingRoot(), loaded.startingRoot(), "starting root");
            scenario.same(state.sign(), loaded.sign(), "birth sign");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void buyingAMirrorOwnsTheOriginal(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SkillGraphSnapshot graph = assembled(scenario, mirrorOf(ORIGINAL));
            PlayerSkillState state = richPlayer();
            scenario.check(AllocationService.confirm(graph, state, List.of(ROOT, MIRROR)).ok(), "root and mirror allocate");
            scenario.check(state.isAllocated(ORIGINAL), "the original is owned");
            scenario.check(!state.isAllocated(MIRROR), "the mirror id is never stored");
        });
    }

    private static SkillGraphSnapshot assembled(Scenario scenario, HandTree.HandNode mirror) {
        ValidationReport report = new ValidationReport();
        Optional<SkillGraphSnapshot> graph = HandTreeAssembler.assemble(tree(mirror), KnownIds.PERMISSIVE, report);
        scenario.check(!report.hasErrors(), "the mirror tree assembles: " + report.errors());
        return graph.orElseThrow();
    }

    private static HandTree tree(HandTree.HandNode mirror, HandTree.HandNode... extra) {
        List<HandTree.HandNode> nodes = new ArrayList<>(List.of(
                node(ROOT, "root", new Vec2(0, 0), ROOT_COST, Optional.empty()),
                node(ORIGINAL, "minor", new Vec2(40, 0), ORIGINAL_COST, Optional.empty()),
                node(BEYOND, "minor", new Vec2(200, 40), BEYOND_COST, Optional.empty()),
                mirror));
        nodes.addAll(List.of(extra));
        List<HandTree.HandLink> links = new ArrayList<>(List.of(
                link(ROOT, ORIGINAL),
                link(MIRROR, BEYOND)));
        for (HandTree.HandNode added : extra) {
            links.add(link(BEYOND, added.id()));
        }
        return new HandTree(HandTree.VERSION, List.of(new HandTree.HandClass(CLASS_A, "Class A", 0x336699,
                "celestialskilltree:textures/skill_icons/a.png")), nodes, links, List.of(), Optional.empty());
    }

    private static HandTree.HandNode mirrorOf(String original) {
        return node(MIRROR, "minor", new Vec2(160, 0), 0, Optional.of(original));
    }

    private static HandTree.HandNode node(String id, String kind, Vec2 position, int cost, Optional<String> mirrorOf) {
        return new HandTree.HandNode(id, kind, Optional.of(CLASS_A), position, id, "", "celestialskilltree:textures/skill_icons/a.png",
                cost, 1, new JsonArray(), 1.0, Optional.empty(), Optional.empty(), Optional.empty(), false, 1.0, new JsonObject(),
                mirrorOf);
    }

    private static HandTree.HandLink link(String a, String b) {
        return new HandTree.HandLink(a, b, "path", List.of(), false);
    }

    private static PlayerSkillState richPlayer() {
        PlayerSkillState state = new PlayerSkillState();
        LedgerService.grant(state, 10, 100, true);
        return state;
    }
}
