package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.LegendaryDefinition;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

@PrefixGameTestTemplate(false)
public final class LegendaryBerserkerGuardianGameTests {
    private static final String BERSERKER = "celestialskilltree:berserker";
    private static final String GUARDIAN = "celestialskilltree:guardian";
    private static final float BASE_HIT = 4f;

    private LegendaryBerserkerGuardianGameTests() {
    }

    private static void equipLegendary(Scenario scenario, ServerPlayer player, String legendaryId) {
        Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
        LegendaryDefinition definition = catalog.legendaries().get(legendaryId);
        scenario.check(definition != null, "legendary exists: " + legendaryId);
        CompiledBuild build = CompiledBuild.compile(scenario.graph(), new PlayerSkillState(),
                Map.of(legendaryId, definition.skill().effects()));
        EffectEngine.apply(player, build);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allLegendariesLoad(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            List<LegendaryDefinition> berserker = catalog.legendariesOf(BERSERKER);
            List<LegendaryDefinition> guardian = catalog.legendariesOf(GUARDIAN);
            scenario.same(6, berserker.size(), "berserker has 6 legendaries");
            scenario.same(6, guardian.size(), "guardian has 6 legendaries");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void storeDamage(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:berserker/boiling_blood");
            Cow target = scenario.mob(EntityType.COW);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
            target.setHealth(target.getMaxHealth());
            Wolf attacker = scenario.mob(EntityType.WOLF);

            scenario.afterSpawnProtection(() -> {
                equipLegendary(scenario, player, "celestialskilltree:berserker/boiling_blood");
                Scenario.strike(player, attacker.damageSources().mobAttack(attacker), 6f);
                float boosted = Scenario.strike(target, player.damageSources().playerAttack(player), BASE_HIT);
                scenario.check(boosted > BASE_HIT + 4f, "stored damage added to next melee hit: " + boosted);

                float nextHit = Scenario.strike(target, player.damageSources().playerAttack(player), BASE_HIT);
                scenario.check(nextHit < boosted - 2f, "stored damage consumed after melee hit: " + nextHit);
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void missingHealthAttackSpeed(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:berserker/pain_feeds");
            player.setHealth(player.getMaxHealth());
            LegendaryEffects.syncPlayer(player);
            double fullSpeed = player.getAttributeValue(Attributes.ATTACK_SPEED);

            player.setHealth(player.getMaxHealth() - 10f);
            LegendaryEffects.syncPlayer(player);
            double woundedSpeed = player.getAttributeValue(Attributes.ATTACK_SPEED);
            double expected = fullSpeed * (1.0 + 5 * 0.04);
            scenario.check(Math.abs(woundedSpeed - expected) < 0.05,
                    "5 missing hearts grants +20% attack speed: expected " + expected + ", got " + woundedSpeed);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void execute(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:berserker/executioner");

            Zombie weak = scenario.mob(EntityType.ZOMBIE);
            weak.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
            weak.setHealth(10f);
            weak.hurt(player.damageSources().playerAttack(player), 1f);
            scenario.check(!weak.isAlive(), "enemy below 15% health is executed");

            WitherBoss boss = scenario.mob(EntityType.WITHER);
            boss.setHealth(10f);
            boss.hurt(player.damageSources().playerAttack(player), 1f);
            scenario.check(boss.isAlive(), "boss is immune to execute");

            ServerPlayer otherPlayer = scenario.blankPlayer();
            otherPlayer.setHealth(2f);
            otherPlayer.hurt(player.damageSources().playerAttack(player), 0.5f);
            scenario.check(otherPlayer.isAlive(), "other player is immune to execute");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void reflectDamage(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:guardian/star_thorns");
            Wolf attacker = scenario.mob(EntityType.WOLF);
            attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
            attacker.setHealth(100f);

            scenario.afterSpawnProtection(() -> {
                equipLegendary(scenario, player, "celestialskilltree:guardian/star_thorns");
                Scenario.strike(player, attacker.damageSources().mobAttack(attacker), 6f);
                scenario.check(attacker.getHealth() < 100f, "melee attacker received reflected damage, hp=" + attacker.getHealth());
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void blockAbsorption(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:guardian/shield_wall");
            Zombie attacker = scenario.mob(EntityType.ZOMBIE);
            player.setAbsorptionAmount(0f);

            LivingShieldBlockEvent event = new LivingShieldBlockEvent(player,
                    new DamageContainer(attacker.damageSources().mobAttack(attacker), 8f), true);
            NeoForge.EVENT_BUS.post(event);
            scenario.check(Math.abs(player.getAbsorptionAmount() - 8f) < 0.01f,
                    "blocked damage grants matching absorption, got " + player.getAbsorptionAmount());

            LivingShieldBlockEvent huge = new LivingShieldBlockEvent(player,
                    new DamageContainer(attacker.damageSources().mobAttack(attacker), 500f), true);
            NeoForge.EVENT_BUS.post(huge);
            float cap = player.getMaxHealth() * 0.5f;
            scenario.check(Math.abs(player.getAbsorptionAmount() - cap) < 0.01f,
                    "shield absorption capped at 0.5x max health (" + cap + "), got " + player.getAbsorptionAmount());
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void taunt(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            ServerPlayer ally = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:guardian/taunting_presence");
            player.setPos(scenario.center().x, scenario.center().y, scenario.center().z);
            ally.setPos(scenario.center().x + 2, scenario.center().y, scenario.center().z);
            Zombie hostile = scenario.mob(EntityType.ZOMBIE);
            hostile.setTarget(ally);

            LegendaryEffects.syncPlayer(player);
            scenario.same(player, hostile.getTarget(), "hostile mob within 10 blocks targets taunting player");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void cappedDamageIsSafe(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            float maxHp = player.getMaxHealth();
            for (float crazy : new float[]{Float.MAX_VALUE, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NaN}) {
                float storeCap = LegendaryEffects.safeCappedDamage(crazy, maxHp, 1.0);
                float reflectCap = LegendaryEffects.safeCappedDamage(crazy, maxHp, 1.0);
                float blockCap = LegendaryEffects.safeCappedDamage(crazy, maxHp, 0.5);
                scenario.check(Float.isFinite(storeCap) && storeCap >= 0f && storeCap <= maxHp, "store safe for " + crazy);
                scenario.check(Float.isFinite(reflectCap) && reflectCap >= 0f && reflectCap <= maxHp, "reflect safe for " + crazy);
                scenario.check(Float.isFinite(blockCap) && blockCap >= 0f && blockCap <= maxHp * 0.5f, "block safe for " + crazy);
            }
            scenario.same(maxHp, LegendaryEffects.safeCappedDamage(Float.MAX_VALUE, maxHp, 1.0), "MAX_VALUE caps at 1x maxHp");
            scenario.same(maxHp * 0.5f, LegendaryEffects.safeCappedDamage(Float.MAX_VALUE, maxHp, 0.5), "MAX_VALUE caps at 0.5x maxHp");
            scenario.same(0f, LegendaryEffects.safeCappedDamage(Float.POSITIVE_INFINITY, maxHp, 1.0), "Inf becomes 0");
            scenario.same(0f, LegendaryEffects.safeCappedDamage(Float.NaN, maxHp, 1.0), "NaN becomes 0");
        });
    }
}
