package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class AttributeGameTests {
    private static final float HIT = 4f;
    private static final double TARGET_HEALTH = 1000;
    private static final double HALF = 0.5;
    private static final double QUARTER = 0.25;
    private static final double CERTAIN = 1.0;

    private AttributeGameTests() {
    }

    private static Cow target(Scenario scenario) {
        Cow target = scenario.mob(EntityType.COW);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TARGET_HEALTH);
        target.setHealth(target.getMaxHealth());
        return target;
    }

    private static float meleeDamage(ServerPlayer attacker, Cow target) {
        target.setHealth(target.getMaxHealth());
        return Scenario.strike(target, attacker.damageSources().playerAttack(attacker), HIT);
    }

    private static void hold(ServerPlayer player, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void damageReductionCutsEveryHit(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer tank = scenario.blankPlayer();
            DamageSource theVoid = scenario.level().damageSources().fellOutOfWorld();
            scenario.near(HIT, Scenario.strike(tank, theVoid, HIT), "damage taken without reduction");
            Scenario.set(tank, ModAttributes.DAMAGE_REDUCTION, HALF);
            scenario.near(HIT * HALF, Scenario.strike(tank, theVoid, HIT), "damage taken with 50% reduction");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aTreeCriticalMultipliesMeleeDamage(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer duelist = scenario.blankPlayer();
            Cow target = target(scenario);
            float plain = meleeDamage(duelist, target);
            Scenario.set(duelist, ModAttributes.CRIT_CHANCE, CERTAIN);
            Scenario.set(duelist, ModAttributes.CRIT_DAMAGE, CERTAIN);
            scenario.near(plain * 2, meleeDamage(duelist, target), "damage of a certain critical with +100% critical damage");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void weaponBonusesFollowTheHeldWeaponClass(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer fighter = scenario.blankPlayer();
            Scenario.set(fighter, ModAttributes.HEAVY_WEAPON_DAMAGE, HALF);
            Scenario.set(fighter, ModAttributes.LIGHT_WEAPON_DAMAGE, QUARTER);
            Cow target = target(scenario);
            float bareHanded = meleeDamage(fighter, target);
            hold(fighter, Items.IRON_AXE);
            scenario.near(bareHanded * (1 + HALF), meleeDamage(fighter, target), "damage with a heavy weapon");
            hold(fighter, Items.IRON_SWORD);
            scenario.near(bareHanded * (1 + QUARTER), meleeDamage(fighter, target), "damage with a light weapon");
        });
    }
}
