package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@PrefixGameTestTemplate(false)
public final class CombatBugGameTests {
    private static final String MOMENTUM = "duelist/momentum";
    private static final String BOILING_BLOOD = "berserker/boiling_blood";
    private static final int PLENTY_OF_HEALTH = 500;
    private static final double PRESERVATION_CAP = 0.9;

    private CombatBugGameTests() {
    }

    static void equipLegendary(Scenario scenario, ServerPlayer player, String path) {
        MediumBugGameTests.equip(scenario, player, RealTree.catalog(scenario.server(), RealTree.EVERY_MOD).legendaries()
                .get(Scenario.id(path)).skill().effects());
    }

    private static List<SkillEffect> onTrigger(String trigger, String action) {
        return MediumBugGameTests.effects("{'type':'trigger','trigger':'" + trigger + "','cooldown_ticks':0,'action':" + action + "}");
    }

    private static Zombie toughZombie(Scenario scenario) {
        Zombie zombie = scenario.mob(EntityType.ZOMBIE);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(PLENTY_OF_HEALTH);
        zombie.setHealth(PLENTY_OF_HEALTH);
        return zombie;
    }

    private static float hitWithoutWaiting(LivingEntity victim, DamageSource source, float amount) {
        float before = victim.getHealth();
        victim.hurt(source, amount);
        return before - victim.getHealth();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aSweepKeepsMomentumOnTheMainTarget(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Zombie main = toughZombie(scenario);
            Zombie swept = toughZombie(scenario);
            DamageSource blow = player.damageSources().playerAttack(player);
            equipLegendary(scenario, player, MOMENTUM);
            float first = Scenario.strike(main, blow, 5f);
            Scenario.strike(swept, blow, 1f);
            scenario.nextTick(() -> {
                float second = Scenario.strike(main, blow, 5f);
                Scenario.strike(swept, blow, 1f);
                scenario.near(first * 1.1, second, "second swing on the main target");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void clicksWithoutDamageSpendNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            clicksThatDealNoDamageBuildNoMomentum(scenario);
            aClickThatDealsNoDamageKeepsFirstBlood(scenario);
        });
    }

    private static void clicksThatDealNoDamageBuildNoMomentum(Scenario scenario) {
        ServerPlayer player = scenario.blankPlayer();
        Zombie target = toughZombie(scenario);
        DamageSource blow = player.damageSources().playerAttack(player);
        equipLegendary(scenario, player, MOMENTUM);
        float first = Scenario.strike(target, blow, 5f);
        for (int click = 0; click < 10; click++) {
            scenario.near(0, hitWithoutWaiting(target, blow, 5f), "damage of click " + click);
        }
        scenario.near(first * 1.1, Scenario.strike(target, blow, 5f), "the next real hit is only the second one");
    }

    private static void aClickThatDealsNoDamageKeepsFirstBlood(Scenario scenario) {
        ServerPlayer player = scenario.blankPlayer();
        Zombie target = toughZombie(scenario);
        Scenario.strike(target, target.damageSources().generic(), 10f);
        equipLegendary(scenario, player, "duelist/first_blood");
        DamageSource blow = player.damageSources().playerAttack(player);
        scenario.near(0, hitWithoutWaiting(target, blow, 1f), "damage while protected");
        float first = Scenario.strike(target, blow, 5f);
        float second = Scenario.strike(target, blow, 5f);
        scenario.check(first > second, "First Blood is still there for the first real hit: " + first + " and " + second);
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void aDodgeProtectsLikeAHit(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Slime slime = scenario.mob(EntityType.SLIME);
            DamageSource touch = slime.damageSources().mobAttack(slime);
            scenario.afterSpawnProtection(() -> {
                Scenario.set(player, ModAttributes.DODGE_CHANCE, 1.0);
                while (Scenario.strike(player, touch, 2f) > 0) {
                    player.setHealth(player.getMaxHealth());
                }
                Scenario.set(player, ModAttributes.DODGE_CHANCE, 0.0);
                player.setHealth(player.getMaxHealth());
                scenario.near(0, hitWithoutWaiting(player, touch, 2f), "damage right after the dodge");
                scenario.check(hitWithoutWaiting(player, touch, 6f) > 0, "a stronger blow still gets through");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void manaShieldOnlyChargesDamageThatLands(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            double[] spent = {0};
            scenario.afterSpawnProtection(() -> {
                LegendaryEffects.registerManaProvider("combat_bug_probe", new LegendaryEffects.ManaProvider() {
                    @Override
                    public double getMana(ServerPlayer target) {
                        return target == player ? PLENTY_OF_HEALTH : 0;
                    }

                    @Override
                    public double consumeMana(ServerPlayer target, double amount) {
                        spent[0] += amount;
                        return amount;
                    }
                });
                try {
                    equipLegendary(scenario, player, "mage/mana_shield");
                    Scenario.strike(player, player.damageSources().lava(), 4f);
                    double once = spent[0];
                    for (int tick = 0; tick < 5; tick++) {
                        hitWithoutWaiting(player, player.damageSources().lava(), 4f);
                    }
                    scenario.near(once, spent[0], "mana spent while the last hit still protects");
                } finally {
                    LegendaryEffects.unregisterManaProvider("combat_bug_probe");
                }
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void manaRunsOutBelowFivePercent(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            MediumBugGameTests.equip(scenario, player, onTrigger(Triggers.ON_MANA_EMPTY,
                    "{'type':'self_effect','effect':'minecraft:luck','duration_ticks':100,'amplifier':0}"));
            Triggers.fireIfManaRanOut(player, 50, 7, 100);
            scenario.check(!player.hasEffect(MobEffects.LUCK), "7% is not empty");
            Triggers.fireIfManaRanOut(player, 4, 3, 100);
            scenario.check(!player.hasEffect(MobEffects.LUCK), "it was already empty");
            Triggers.fireIfManaRanOut(player, 50, 4, 100);
            scenario.check(player.hasEffect(MobEffects.LUCK), "4% counts as empty");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void anExecutionHealsFromTheHealthItTook(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "berserker/executioner");
            Scenario.set(player, ModAttributes.LIFESTEAL, 0.5);
            Zombie target = scenario.mob(EntityType.ZOMBIE);
            target.setHealth(2f);
            player.setHealth(5f);
            Scenario.strike(target, player.damageSources().playerAttack(player), 1f);
            scenario.check(target.isDeadOrDying(), "the target is executed");
            scenario.near(5 + 2 * EffectEngine.attributeValue(player, ModAttributes.LIFESTEAL), player.getHealth(), "health after lifesteal");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void anOldExecutionNeverKillsLater(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "berserker/executioner");
            Zombie target = scenario.mob(EntityType.ZOMBIE);
            target.setHealth(2f);
            scenario.check(LegendaryEffects.checkExecute(player, target), "the target can be executed");
            target.setHealth(target.getMaxHealth());
            scenario.nextTick(() -> {
                Scenario.strike(target, player.damageSources().playerAttack(player), 1f);
                scenario.check(target.isAlive(), "a healed target survives the next hit");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void tauntingLeavesCalmNeutralMobsAlone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            player.setPos(scenario.center());
            ZombifiedPiglin calm = scenario.mob(EntityType.ZOMBIFIED_PIGLIN);
            ZombifiedPiglin angry = scenario.mob(EntityType.ZOMBIFIED_PIGLIN);
            Zombie zombie = scenario.mob(EntityType.ZOMBIE);
            angry.setRemainingPersistentAngerTime(400);
            equipLegendary(scenario, player, "guardian/taunting_presence");
            scenario.check(calm.getTarget() == null, "a calm zombified piglin stays calm");
            scenario.check(angry.getTarget() == player, "an angry one is drawn to the player");
            scenario.check(zombie.getTarget() == player, "a zombie is drawn to the player");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void endlessPotionsRunOutWithoutTheSkill(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "arcanist/perpetual_brew");
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION));
            ItemStack potion = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
            int normalDuration = potion.get(DataComponents.POTION_CONTENTS).getAllEffects().iterator().next().getDuration();
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, potion, 0, new ItemStack(Items.GLASS_BOTTLE)));
            scenario.check(player.getEffect(MobEffects.MOVEMENT_SPEED).isInfiniteDuration(), "endless with the skill");
            EffectEngine.apply(player, CompiledBuild.EMPTY);
            scenario.same(normalDuration, player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration(), "duration without the skill");
            scenario.check(player.getEffect(MobEffects.NIGHT_VISION).isInfiniteDuration(), "endless effects from elsewhere stay");
        });
    }

    public static void failingSpell() {
        throw new IllegalArgumentException("a spell of another mod failed");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void anErrorInAnotherModKeepsTheIntegration(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            String owner = CombatBugGameTests.class.getName();
            for (int cast = 0; cast < 50; cast++) {
                OptionalEvents.guard("combat_bug_error", () -> Reflection.callStatic(owner, "failingSpell"));
            }
            scenario.check(!OptionalEvents.isDisabled("combat_bug_error"), "an error inside the other mod keeps the integration on");
            OptionalEvents.guard("combat_bug_version", () -> Reflection.callStatic(owner, "removedMethod"));
            scenario.check(OptionalEvents.isDisabled("combat_bug_version"), "a missing method turns the integration off");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void aBossKilledByPoisonPaysTheFighters(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer fighter = scenario.player();
            ServerPlayer bystander = scenario.player();
            Warden boss = scenario.mob(EntityType.WARDEN);
            Scenario.strike(boss, fighter.damageSources().playerAttack(fighter), 5f);
            boss.die(boss.damageSources().magic());
            scenario.same((long) ServerConfig.BOSS_FRAGMENTS.get(), fighter.getInventory().countItem(ModItems.STAR_FRAGMENT.get()), "fragments of the fighter");
            scenario.same(0, bystander.getInventory().countItem(ModItems.STAR_FRAGMENT.get()), "fragments of a bystander");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void shieldWallLetsGoldenHeartsExpire(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "guardian/shield_wall");
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 3));
            LegendaryEffects.onShieldBlock(player, 2f);
            scenario.near(16, player.getAbsorptionAmount(), "absorption while the apple lasts");
            player.removeEffect(MobEffects.ABSORPTION);
            scenario.near(2, player.getAbsorptionAmount(), "absorption after the apple");
            LegendaryEffects.onShieldBlock(player, 8f);
            LegendaryEffects.onShieldBlock(player, 1f);
            scenario.near(8, player.getAbsorptionAmount(), "a weak block keeps what a strong one gave");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void hurtingYourselfNeverTargetsYou(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            scenario.afterSpawnProtection(() -> {
                MediumBugGameTests.equip(scenario, player, onTrigger("on_hurt", "{'type':'ignite_target','duration_ticks':100}"));
                Scenario.strike(player, player.damageSources().explosion(player, player), 2f);
                scenario.check(player.getRemainingFireTicks() <= 0, "your own explosion does not set you on fire");
                Scenario.strike(player, enemy.damageSources().mobAttack(enemy), 2f);
                scenario.check(enemy.getRemainingFireTicks() > 0, "an enemy still burns");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void storedDamageEndsWithDeath(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Zombie enemy = scenario.mob(EntityType.ZOMBIE);
            scenario.afterSpawnProtection(() -> {
                equipLegendary(scenario, player, BOILING_BLOOD);
                Scenario.strike(player, enemy.damageSources().mobAttack(enemy), 5f);
                ServerPlayer respawned = scenario.respawn(player);
                equipLegendary(scenario, respawned, BOILING_BLOOD);
                scenario.near(3, LegendaryEffects.consumeStoredMeleeDamage(respawned, 3f), "first blow after respawning");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void toolPreservationSavesTheLastUse(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Scenario.set(player, ModAttributes.TOOL_PRESERVATION, PRESERVATION_CAP);
            int saved = 0;
            for (int block = 0; block < 100; block++) {
                ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
                pickaxe.setDamageValue(pickaxe.getMaxDamage() - 1);
                player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
                NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(scenario.level(), player.blockPosition(), Blocks.STONE.defaultBlockState(), player));
                pickaxe.hurtAndBreak(1, scenario.level(), player, item -> { });
                saved += pickaxe.isEmpty() ? 0 : 1;
            }
            scenario.check(saved > 60 && saved < 100, "about 90 of 100 pickaxes survive their last use: " + saved);
        });
    }
}
