package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.FallenStarItem;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import dev.lesteoff.celestialskilltree.registry.StarFragmentItem;
import dev.lesteoff.celestialskilltree.server.FallenStars;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@PrefixGameTestTemplate(false)
public final class WorldGameTests {
    private static final String GUARDIAN_HUB = "guardian/hub";
    private static final String GATEKEEPER = "guardian/gatekeeper";
    private static final Vec3 STAR_TRAJECTORY = new Vec3(0.4, -0.8, 0.4);
    private static final double STAR_HEIGHT = 10.0;

    private WorldGameTests() {
    }

    private static int fragments(ServerPlayer player) {
        return player.getInventory().countItem(ModItems.STAR_FRAGMENT.get());
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aStarFragmentGrantsOnePointUpToTheLimit(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            PlayerSkillState state = ModAttachments.state(player);
            int limit = ServerConfig.POINT_LIMIT.get();
            ItemStack fragments = new ItemStack(ModItems.STAR_FRAGMENT.get(), 2);
            scenario.check(StarFragmentItem.redeem(player, fragments), "the first fragment is redeemed");
            scenario.same(1, state.availablePoints(), "points after one fragment");
            scenario.same(1, fragments.getCount(), "fragments left");
            LedgerService.grant(state, limit - state.totalPoints(), limit, false);
            scenario.check(!StarFragmentItem.redeem(player, fragments), "nothing is redeemed at the point limit");
            scenario.same(limit, state.totalPoints(), "points at the limit");
            scenario.same(1, fragments.getCount(), "fragments left at the limit");
            scenario.check(state.ledgerHolds(), "ledger invariant");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aFallingStarLandsAsAFragment(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            FallingStar star = scenario.track(FallingStar.launch(scenario.level(), scenario.center().add(0, STAR_HEIGHT, 0), STAR_TRAJECTORY));
            scenario.check(star.isAlive() && star.getDeltaMovement().y < 0, "the star falls from above");
            ItemEntity landed = scenario.track(star.land());
            scenario.check(star.isRemoved(), "the star is gone once it lands");
            scenario.check(landed.getItem().is(ModItems.STAR_FRAGMENT.get()), "it leaves a star fragment");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void learningASkillEarnsTheFirstSkillAdvancement(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            AdvancementHolder firstSkill = scenario.server().getAdvancements()
                    .get(ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "first_skill"));
            scenario.check(firstSkill != null, "the first skill advancement is loaded");
            scenario.check(!player.getAdvancements().getOrStartProgress(firstSkill).isDone(), "a blank player has not earned it");
            PlayerSkillState state = scenario.learn(player, GUARDIAN_HUB);
            SkillEvents.post(new SkillEvents.NodesLearned(player, List.copyOf(state.allocations().keySet())));
            scenario.check(player.getAdvancements().getOrStartProgress(firstSkill).isDone(), "learning a skill earns it");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aBossPaysFragmentsOnlyOnTheFirstKill(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer killer = scenario.player();
            for (int kill = 0; kill < 2; kill++) {
                scenario.mob(EntityType.WARDEN).die(killer.damageSources().playerAttack(killer));
            }
            int reward = ServerConfig.BOSS_FRAGMENTS.get();
            scenario.same(reward, fragments(killer), "fragments after killing two wardens");
            scenario.check(EntityType.WARDEN.is(ModTags.NEVER_CONSTELLATED), "bosses are never Constellated");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aFallenStarReturnsTheSkillToItsOwner(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = scenario.blankPlayer();
            PlayerSkillState state = scenario.learn(owner, GUARDIAN_HUB, GATEKEEPER);
            int learned = state.allocations().size();
            int available = state.availablePoints();
            ItemEntity star = scenario.track(FallenStars.drop(owner).orElseThrow());
            scenario.same(learned - 1, state.allocations().size(), "skills after dropping the star");
            scenario.same(available, state.availablePoints(), "the lost skill is not refunded");
            scenario.check(state.ledgerHolds(), "ledger invariant after the drop");
            scenario.check(FallenStarItem.redeem(owner, star.getItem()), "the owner takes the star back");
            scenario.same(learned, state.allocations().size(), "skills after taking it back");
            scenario.check(state.ledgerHolds(), "ledger invariant after the recovery");
        });
    }
}
