package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.LegendaryDefinition;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

@PrefixGameTestTemplate(false)
public final class LegendaryDuelistMarksmanGameTests {
    private static final String DUELIST = "celestialskilltree:duelist";
    private static final String MARKSMAN = "celestialskilltree:marksman";
    private static final float BASE_HIT = 4f;

    private LegendaryDuelistMarksmanGameTests() {
    }

    private static void equipLegendary(Scenario scenario, ServerPlayer player, String legendaryId) {
        Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
        LegendaryDefinition definition = catalog.legendaries().get(legendaryId);
        scenario.check(definition != null, "legendary exists: " + legendaryId);
        CompiledBuild build = CompiledBuild.compile(scenario.graph(), new PlayerSkillState(),
                Map.of(legendaryId, definition.skill().effects()));
        EffectEngine.apply(player, build);
    }

    private static Cow toughCow(Scenario scenario) {
        Cow cow = scenario.mob(EntityType.COW);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
        cow.setHealth(cow.getMaxHealth());
        return cow;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allDuelistMarksmanLegendariesLoad(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            scenario.same(6, catalog.legendariesOf(DUELIST).size(), "duelist has 6 legendaries");
            scenario.same(6, catalog.legendariesOf(MARKSMAN).size(), "marksman has 6 legendaries");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void firstHitCrit(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:duelist/first_blood");
            Cow first = toughCow(scenario);
            Cow second = toughCow(scenario);

            float hitOne = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
            float hitTwo = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
            float secondTargetFirst = Scenario.strike(second, player.damageSources().playerAttack(player), BASE_HIT);

            scenario.check(Math.abs(hitOne - BASE_HIT * 3f) < 0.05f, "first hit deals 3x damage: " + hitOne);
            scenario.check(Math.abs(hitTwo - BASE_HIT) < 0.05f, "second hit on same target deals normal damage: " + hitTwo);
            scenario.check(Math.abs(secondTargetFirst - BASE_HIT * 3f) < 0.05f, "first hit on new target deals 3x damage: " + secondTargetFirst);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void dodgeStacks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:duelist/dance_of_blades");
            double baseCritDamage = player.getAttributeValue(ModAttributes.CRIT_DAMAGE);
            Wolf attacker = scenario.mob(EntityType.WOLF);

            scenario.afterSpawnProtection(() -> {
                equipLegendary(scenario, player, "celestialskilltree:duelist/dance_of_blades");
                for (int i = 0; i < 7; i++) {
                    LegendaryEffects.onPlayerDodge(player);
                }
                double cappedCritDamage = player.getAttributeValue(ModAttributes.CRIT_DAMAGE);
                scenario.check(Math.abs((cappedCritDamage - baseCritDamage) - 0.75) < 0.01,
                        "dodge stacks cap at 5 x 15% = +75%, got +" + (cappedCritDamage - baseCritDamage));

                Scenario.strike(player, attacker.damageSources().mobAttack(attacker), 4f);
                double afterHit = player.getAttributeValue(ModAttributes.CRIT_DAMAGE);
                scenario.check(Math.abs(afterHit - baseCritDamage) < 0.01,
                        "taking damage resets dodge stacks, got +" + (afterHit - baseCritDamage));
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void targetStreak(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:duelist/momentum");
            Cow first = toughCow(scenario);
            Cow second = toughCow(scenario);

            float hit1 = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
            float hit2 = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
            float hit3 = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
            float switched = Scenario.strike(second, player.damageSources().playerAttack(player), BASE_HIT);

            scenario.check(hit2 > hit1 + 0.3f, "second consecutive hit increases damage: " + hit1 + " -> " + hit2);
            scenario.check(hit3 > hit2 + 0.3f, "third consecutive hit increases damage: " + hit2 + " -> " + hit3);
            scenario.check(Math.abs(switched - hit1) < 0.05f, "switching target resets momentum: " + switched);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void momentumIsCapped(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:duelist/momentum");
            Cow target = toughCow(scenario);

            float last = 0f;
            for (int hit = 0; hit < 16; hit++) {
                last = Scenario.strike(target, player.damageSources().playerAttack(player), BASE_HIT);
            }
            scenario.check(Math.abs(last - BASE_HIT * 2f) < 0.05f,
                    "momentum caps at +100% damage (" + (BASE_HIT * 2f) + "), got " + last);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void piercingArrows(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:marksman/piercing_light");

            Arrow arrow = new Arrow(scenario.level(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            arrow.setPos(scenario.center());
            scenario.level().addFreshEntity(arrow);
            scenario.track(arrow);
            scenario.check(arrow.getPierceLevel() >= 100, "arrow has full piercing level: " + arrow.getPierceLevel());

            ItemStack inventoryArrows = new ItemStack(Items.ARROW, 5);
            LivingGetProjectileEvent ammoEvent = new LivingGetProjectileEvent(player, new ItemStack(Items.BOW), inventoryArrows);
            NeoForge.EVENT_BUS.post(ammoEvent);
            ammoEvent.getProjectileItemStack().shrink(1);
            scenario.same(5, inventoryArrows.getCount(), "arrows in inventory are not consumed");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void ricochet(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:marksman/ricochet");

            Zombie first = scenario.mob(EntityType.ZOMBIE);
            Zombie second = scenario.mob(EntityType.ZOMBIE);
            first.setPos(scenario.center().x, scenario.center().y, scenario.center().z);
            second.setPos(scenario.center().x + 5.0, scenario.center().y, scenario.center().z);
            first.setHealth(1f);

            Arrow arrow = new Arrow(scenario.level(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            arrow.setPos(first.getEyePosition());
            scenario.level().addFreshEntity(arrow);
            scenario.track(arrow);

            first.hurt(scenario.level().damageSources().arrow(arrow, player), 20f);
            scenario.check(!first.isAlive(), "first zombie died");

            List<Arrow> bounced = scenario.level().getEntitiesOfClass(Arrow.class, first.getBoundingBox().inflate(12.0),
                    candidate -> candidate != arrow && candidate.getOwner() == player);
            scenario.check(!bounced.isEmpty(), "ricochet spawned a new arrow toward nearby enemy");
            bounced.forEach(scenario::track);
            scenario.same(1, bounced.get(0).getPersistentData().getInt("celestialskilltree_ricochet"), "bounce count incremented");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void markTarget(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer marksman = scenario.blankPlayer();
            ServerPlayer ally = scenario.blankPlayer();
            equipLegendary(scenario, marksman, "celestialskilltree:marksman/deadeye_mark");

            Cow target = toughCow(scenario);
            Arrow headshot = new Arrow(scenario.level(), marksman, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            headshot.setPos(target.getX(), target.getEyeY(), target.getZ());
            scenario.level().addFreshEntity(headshot);
            scenario.track(headshot);

            Scenario.strike(target, scenario.level().damageSources().arrow(headshot, marksman), BASE_HIT);
            float allyDamage = Scenario.strike(target, ally.damageSources().playerAttack(ally), BASE_HIT);
            scenario.check(Math.abs(allyDamage - BASE_HIT * 1.5f) < 0.05f,
                    "marked target takes +50% damage from any source (" + (BASE_HIT * 1.5f) + "), got " + allyDamage);
        });
    }
}
