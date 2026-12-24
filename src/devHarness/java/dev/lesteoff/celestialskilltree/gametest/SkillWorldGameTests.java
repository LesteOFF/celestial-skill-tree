package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.ExtraEffects;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.graph.CommunityTier;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SignService;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.server.CommunityTree;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@PrefixGameTestTemplate(false)
public final class SkillWorldGameTests {
    private static final String SKY_BATCH = "skill_world_sky";
    private static final String CONFIG_BATCH = "skill_world_config";
    private static final String COMMUNITY_BATCH = "skill_world_community";
    private static final String SLOW_THE_TARGET = "'action':{'type':'target_effect','effect':'minecraft:slowness','duration_ticks':60,'amplifier':0}}";
    private static final long NOON = 6_000;
    private static final long MIDNIGHT = 18_000;
    private static final int BLOCK_READY_TICKS = 6;
    private static final int CONDITION_REFRESH_TICKS = 10;
    private static final int LATE_BLOCK_TICKS = 30;
    private static final float BLOW = 4f;

    private SkillWorldGameTests() {
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theFirstHitTriggersOncePerEnemy(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, "{'type':'trigger','trigger':'on_first_hit'," + SLOW_THE_TARGET);
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            Scenario.strike(enemy, player.damageSources().playerAttack(player), 1f);
            scenario.check(enemy.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the first hit fires the trigger");
            enemy.removeAllEffects();
            Scenario.strike(enemy, player.damageSources().playerAttack(player), 1f);
            scenario.check(!enemy.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the second hit on the same enemy does not");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aRootedCreatureCannotMoveButStillFights(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            double damage = enemy.getAttributeValue(Attributes.ATTACK_DAMAGE);
            enemy.addEffect(new MobEffectInstance(rooted(), 60));
            scenario.near(0, enemy.getAttributeValue(Attributes.MOVEMENT_SPEED), "speed while rooted");
            scenario.near(0, enemy.getAttributeValue(Attributes.JUMP_STRENGTH), "jump while rooted");
            scenario.near(damage, enemy.getAttributeValue(Attributes.ATTACK_DAMAGE), "attack damage while rooted");
            enemy.removeAllEffects();
            scenario.check(enemy.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "it walks again afterwards");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void bonusDamageStartsWhenTheTargetIsWeak(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, "{'type':'damage_modifier','direction':'dealt','scope':'melee','amount':1,"
                    + "'condition':{'type':'target_health_below','fraction':0.5}}");
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            float healthy = Scenario.strike(enemy, player.damageSources().playerAttack(player), 2f);
            enemy.setHealth(enemy.getMaxHealth() * 0.4f);
            float weak = Scenario.strike(enemy, player.damageSources().playerAttack(player), 2f);
            scenario.check(weak > healthy * 1.8f, "a weak target takes about double: " + healthy + " then " + weak);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void potionsAndWornToolsMeetTheirConditions(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            player.removeAllEffects();
            String twoPotions = "{'type':'beneficial_effects_at_least','amount':2}";
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            scenario.check(!holds(player, twoPotions), "a harmful effect does not count as a second potion");
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200));
            scenario.check(holds(player, twoPotions), "two good potions count");

            String almostBroken = "{'type':'held_durability_below','fraction':0.25}";
            ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
            player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
            scenario.check(!holds(player, almostBroken), "a new pickaxe is not almost broken");
            pickaxe.setDamageValue(pickaxe.getMaxDamage() - 5);
            scenario.check(holds(player, almostBroken), "a worn pickaxe is almost broken");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            scenario.check(!holds(player, almostBroken), "an item without durability is never almost broken");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void standingStillCountsSecondsUntilThePlayerWalks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            player.setPos(scenario.center());
            player.setNoGravity(true);
            tick(player, CONDITION_REFRESH_TICKS);
            String still = "{'type':'standing_still','seconds':2}";
            scenario.check(!holds(player, still), "not still yet");
            scenario.after(60, () -> {
                scenario.check(holds(player, still), "still after three seconds");
                player.setPos(scenario.center().add(0, 0, 1));
                scenario.check(!holds(player, still), "walking ends it at once");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = SKY_BATCH)
    public static void theClockAndTheRainMeetTheirConditions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long before = level.getDayTime();
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            String night = "{'type':'time_of_day','time':'night'}";
            String day = "{'type':'time_of_day','time':'day'}";
            String rain = "{'type':'raining'}";
            level.setDayTime(NOON);
            boolean dayAtNoon = holds(player, day) && !holds(player, night);
            level.setDayTime(MIDNIGHT);
            boolean nightAtMidnight = holds(player, night) && !holds(player, day);
            level.setDayTime(before);
            boolean dry = !holds(player, rain);
            level.setRainLevel(1f);
            boolean wet = holds(player, rain);
            level.setRainLevel(0f);
            scenario.check(dayAtNoon, "noon is day");
            scenario.check(nightAtMidnight, "midnight is night");
            scenario.check(dry && wet, "rain is noticed only while it rains");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = CONFIG_BATCH)
    public static void arrowsCritUpToTheirOwnLimit(GameTestHelper helper) {
        double configured = ServerConfig.CAP_PROJECTILE_CRIT_CHANCE.get();
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Scenario.set(player, ModAttributes.CRIT_CHANCE, 1);
            try {
                ServerConfig.CAP_PROJECTILE_CRIT_CHANCE.set(0.0);
                float plain = shoot(scenario, player);
                ServerConfig.CAP_PROJECTILE_CRIT_CHANCE.set(1.0);
                float critical = shoot(scenario, player);
                scenario.check(critical > plain * 1.3f, "a critical arrow hurts more: " + plain + " then " + critical);
            } finally {
                ServerConfig.CAP_PROJECTILE_CRIT_CHANCE.set(configured);
            }
        });
    }

    private static float shoot(Scenario scenario, ServerPlayer player) {
        Zombie enemy = scenario.mob(EntityType.ZOMBIE);
        Arrow arrow = scenario.track(new Arrow(scenario.level(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)));
        return Scenario.strike(enemy, player.damageSources().arrow(arrow, player), BLOW);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void onlyAFreshlyRaisedShieldIsAPerfectBlock(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equip(scenario, player, "{'type':'trigger','trigger':'on_perfect_block'," + SLOW_THE_TARGET);
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            player.setPos(enemy.position().add(0, 0, -1.5));
            player.setYRot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
            scenario.afterSpawnProtection(() -> {
                scenario.check(slowedByBlocking(player, enemy, BLOCK_READY_TICKS), "a shield raised just in time slows the attacker");
                scenario.check(!slowedByBlocking(player, enemy, LATE_BLOCK_TICKS), "a shield held up for long does not");
            });
        });
    }

    private static boolean slowedByBlocking(ServerPlayer player, Zombie enemy, int raisedTicks) {
        enemy.removeAllEffects();
        player.stopUsingItem();
        player.startUsingItem(InteractionHand.MAIN_HAND);
        tick(player, raisedTicks);
        Scenario.strike(player, enemy.damageSources().mobAttack(enemy), BLOW);
        return enemy.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void anAllyEffectReachesFriendsAndSkipsOpponents(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            ServerPlayer friend = scenario.blankPlayer();
            ServerPlayer opponent = scenario.blankPlayer();
            List.of(player, friend, opponent).forEach(near -> near.setPos(scenario.center()));
            player.setLastHurtByMob(opponent);
            equip(scenario, player, "{'type':'trigger','trigger':'celestialskilltree:on_boon_key','cooldown_ticks':20,"
                    + "'action':{'type':'ally_effect','amount':4,'effect':'minecraft:absorption','duration_ticks':60,'amplifier':0}}");
            Triggers.fire(player, Triggers.ON_BOON_KEY, null);
            scenario.check(player.hasEffect(MobEffects.ABSORPTION), "the player shares it with themselves");
            scenario.check(friend.hasEffect(MobEffects.ABSORPTION), "a friend nearby gets it");
            scenario.check(!opponent.hasEffect(MobEffects.ABSORPTION), "whoever just hit the player does not");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void twoSectorsAreAMilestone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.check(!earned(learner(scenario), "two_sectors"), "one sector is not enough");
            scenario.check(earned(learner(scenario, "guardian/hub"), "two_sectors"), "two sectors earn it");
        });
    }

    private static ServerPlayer learner(Scenario scenario, String... targets) {
        ServerPlayer player = scenario.blankPlayer();
        PlayerSkillState state = scenario.learn(player, "berserker/hub", targets);
        SkillEvents.post(new SkillEvents.NodesLearned(player, List.copyOf(state.allocations().keySet())));
        return player;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, batch = COMMUNITY_BATCH)
    public static void aFinishedCommunityTreeIsAMilestone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.communityProgress(Map.of());
            scenario.check(!earned(scenario.player(), "community_complete"), "an empty community tree earns nothing");
            scenario.communityProgress(CommunityTree.stars().stream().collect(Collectors.toMap(CommunityTier::id, CommunityTier::xpRequired)));
            scenario.check(earned(scenario.player(), "community_complete"), "everybody online earns the finished tree");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theBirthSignDoublesWithTwentyFiveSkills(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            SignService.set(ModAttachments.state(player), SkillTreeManager.sortedSignIds().getFirst());
            double alone = signStrength(player);
            learnNearby(scenario, player, SignService.SKILLS_PER_LEVEL);
            scenario.check(alone > 0, "the sign gives something");
            scenario.near(2 * alone, signStrength(player), "sign bonus with 25 skills");
        });
    }

    private static double signStrength(ServerPlayer player) {
        PlayerSkillState state = ModAttachments.state(player);
        return ExtraEffects.signEffects(SkillTreeManager.sign(state.sign().orElseThrow()).orElseThrow(), state).stream()
                .filter(SkillEffect.Attribute.class::isInstance).map(SkillEffect.Attribute.class::cast)
                .mapToDouble(bonus -> Math.abs(bonus.amount())).sum();
    }

    private static void learnNearby(Scenario scenario, ServerPlayer player, int wanted) {
        PlayerSkillState state = scenario.learn(player, "berserker/hub");
        Set<String> tried = new HashSet<>();
        Deque<String> frontier = new ArrayDeque<>(scenario.graph().neighbours(Scenario.id("berserker/hub")));
        while (state.allocations().size() < wanted && !frontier.isEmpty()) {
            String next = frontier.poll();
            if (tried.add(next) && AllocationService.confirm(scenario.graph(), state, List.of(next)).ok()) {
                frontier.addAll(scenario.graph().neighbours(next));
            }
        }
        scenario.same(wanted, state.allocations().size(), "skills learned");
    }

    private static void tick(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            player.doTick();
        }
    }

    private static boolean earned(ServerPlayer player, String path) {
        AdvancementHolder advancement = player.server.getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, path));
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static Holder<MobEffect> rooted() {
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(Scenario.id("rooted"))).orElseThrow();
    }

    private static void equip(Scenario scenario, ServerPlayer player, String effect) {
        MediumBugGameTests.equip(scenario, player, MediumBugGameTests.effects(effect));
    }

    private static boolean holds(ServerPlayer player, String condition) {
        String effect = "{'type':'conditional_attribute','attribute':'minecraft:generic.luck','operation':'add_value','amount':1,'condition':"
                + condition + "}";
        SkillEffect.ConditionalAttribute parsed = (SkillEffect.ConditionalAttribute) MediumBugGameTests.effects(effect).getFirst();
        return EffectEngine.holds(player, parsed.condition(), null);
    }
}
