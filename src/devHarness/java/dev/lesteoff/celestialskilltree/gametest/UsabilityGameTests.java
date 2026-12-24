package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

@PrefixGameTestTemplate(false)
public final class UsabilityGameTests {
    private static final String BOILING_BLOOD = "berserker/boiling_blood";
    private static final String CHILL_ON_THE_POWER_KEY = "{'type':'trigger','trigger':'celestialskilltree:on_boon_key','cooldown_ticks':600,"
            + "'action':{'type':'area_effect','amount':3,'effect':'minecraft:slowness','duration_ticks':60,'amplifier':1}}";
    private static final int FRAGMENTS = 10;
    private static final int ROOM_LEFT = 4;

    private UsabilityGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sneakingSpendsTheStackUpToTheLimit(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.player();
            PlayerSkillState state = ModAttachments.state(player);
            int limit = ServerConfig.POINT_LIMIT.get();
            LedgerService.grant(state, limit - state.totalPoints() - ROOM_LEFT, limit, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STAR_FRAGMENT.get(), FRAGMENTS));
            player.getMainHandItem().use(scenario.level(), player, InteractionHand.MAIN_HAND);
            scenario.same(FRAGMENTS - 1, player.getMainHandItem().getCount(), "standing spends one fragment");
            player.setShiftKeyDown(true);
            player.getMainHandItem().use(scenario.level(), player, InteractionHand.MAIN_HAND);
            scenario.same(limit, state.totalPoints(), "sneaking fills the points up to the limit");
            scenario.same(FRAGMENTS - ROOM_LEFT, player.getMainHandItem().getCount(), "the fragments over the limit stay in the hand");
            scenario.check(state.ledgerHolds(), "ledger invariant");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = "hidden_power")
    public static void aPowerThatHitsNobodyKeepsItsCooldown(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            player.setPos(scenario.center());
            MediumBugGameTests.equip(scenario, player, MediumBugGameTests.effects(CHILL_ON_THE_POWER_KEY));
            Triggers.fire(player, Triggers.ON_BOON_KEY, null);
            Zombie first = scenario.mob(EntityType.ZOMBIE);
            Triggers.fire(player, Triggers.ON_BOON_KEY, null);
            scenario.check(first.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the power is still ready after hitting nobody");
            first.removeAllEffects();
            Triggers.fire(player, Triggers.ON_BOON_KEY, null);
            scenario.check(!first.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the power recharges after hitting somebody");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void storedDamageIsCountedOnTheScreen(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            scenario.afterSpawnProtection(() -> {
                CombatBugGameTests.equipLegendary(scenario, player, BOILING_BLOOD);
                scenario.same(Map.of(), LegendaryEffects.counters(player), "counters before any blow");
                Scenario.strike(player, enemy.damageSources().mobAttack(enemy), 5f);
                scenario.check(LegendaryEffects.counters(player).getOrDefault("store_damage", "").startsWith("+"),
                        "the stored damage is counted: " + LegendaryEffects.counters(player));
                LegendaryEffects.consumeStoredMeleeDamage(player, 1f);
                scenario.same(Map.of(), LegendaryEffects.counters(player), "counters after spending the damage");
            });
        });
    }
}
