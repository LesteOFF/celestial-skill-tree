package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.AttunementEvents;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

@PrefixGameTestTemplate(false)
public final class AttributeGameTests {
    private static final float HIT = 4f;
    private static final double TARGET_HEALTH = 1000;
    private static final double HALF = 0.5;
    private static final double QUARTER = 0.25;
    private static final double CERTAIN = 1.0;
    private static final String RECKLESS_FURY = "berserker/reckless_fury";
    private static final double STRONG_HEALTH = 1_000;
    private static final float KILLING_BLOW = 1_000_000f;
    private static final List<EntityType<? extends Monster>> STRONG_TYPES =
            List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.SKELETON, EntityType.SPIDER);
    private static final String HEPHAESTUS = "hephaestus_tools";
    private static final String SILENT_GEAR = "silentgear";
    private static final String HEPHAESTUS_BUILDER = "com.titammods.hephaestus_tools.tools.nbt.ToolStack";
    private static final String HEPHAESTUS_MATERIAL = "com.titammods.hephaestus_tools.materials.MaterialId";
    private static final String SILENT_GEAR_PARTS = "net.silentchaos512.gear.setup.gear.PartTypes";
    private static final String SILENT_GEAR_RESOURCE = "net.silentchaos512.gear.api.util.DataResource";
    private static final double DOUBLED = 1.0;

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

    private static void attuned(Runnable body) {
        ServerConfig.ATTUNEMENT_ENABLED.set(true);
        try {
            body.run();
        } finally {
            ServerConfig.ATTUNEMENT_ENABLED.set(false);
        }
    }

    private static void killStrongMonsters(Scenario scenario, ServerPlayer player) {
        STRONG_TYPES.forEach(type -> {
            Mob monster = scenario.mob(type);
            monster.getAttribute(Attributes.MAX_HEALTH).setBaseValue(STRONG_HEALTH);
            monster.setHealth(1f);
            Scenario.strike(monster, player.damageSources().playerAttack(player), KILLING_BLOW);
            scenario.check(monster.isDeadOrDying(), type + " dies");
        });
    }

    private static double modifierSum(ServerPlayer player, boolean dealt) {
        return EffectEngine.build(player).damage().stream().map(CompiledBuild.Keyed::effect)
                .filter(modifier -> modifier.dealt() == dealt).mapToDouble(modifier -> modifier.amount()).sum();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void killingStrongMonstersRaisesTheTreeButNotItsDrawbacks(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            scenario.learn(player, "berserker/hub", RECKLESS_FURY);
            double bonus = modifierSum(player, true);
            double drawback = modifierSum(player, false);
            scenario.check(bonus > 0 && drawback > 0, "the build has a bonus and a drawback");
            attuned(() -> {
                killStrongMonsters(scenario, player);
                double factor = AttunementEvents.of(player).percentOffense();
                scenario.atLeast(3, factor, "factor after four strong types");
                scenario.near(bonus * factor, modifierSum(player, true), "bonus after");
                scenario.near(drawback, modifierSum(player, false), "drawback after");
            });
            EffectEngine.refresh(player);
            scenario.near(bonus, modifierSum(player, true), "bonus with attunement off");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void miningSpeedReachesModularPickaxesOnlyOnStone(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            if (ModList.get().isLoaded(HEPHAESTUS)) {
                Object iron = Reflection.callStatic(HEPHAESTUS_MATERIAL, "of", HEPHAESTUS, "iron");
                expectPickaxeGain(scenario, (ItemStack) Reflection.callStatic(HEPHAESTUS_BUILDER, "createTool",
                        item(HEPHAESTUS, "pickaxe"), List.of(iron, iron, iron)));
            }
            if (ModList.get().isLoaded(SILENT_GEAR)) {
                expectPickaxeGain(scenario, ironSilentGearPickaxe());
            }
            expectPickaxeGain(scenario, new ItemStack(Items.IRON_PICKAXE));
        });
    }

    private static ItemStack ironSilentGearPickaxe() {
        Item pickaxe = item(SILENT_GEAR, "pickaxe").getItem();
        Object mainPart = Reflection.call(Reflection.staticField(SILENT_GEAR_PARTS, "MAIN"), "get");
        Object iron = Reflection.callStatic(SILENT_GEAR_RESOURCE, "material", SILENT_GEAR + ":iron");
        Optional<?> head = (Optional<?>) Reflection.call(mainPart, "makeCompoundPart", Reflection.call(pickaxe, "getGearType"), iron);
        return (ItemStack) Reflection.call(pickaxe, "construct", List.of(head.orElseThrow()));
    }

    private static void expectPickaxeGain(Scenario scenario, ItemStack pickaxe) {
        ServerPlayer miner = scenario.blankPlayer();
        miner.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        scenario.near(2, speedGain(miner, Blocks.STONE.defaultBlockState()), pickaxe + " gain on stone");
        scenario.near(1, speedGain(miner, Blocks.DIRT.defaultBlockState()), pickaxe + " gain on dirt");
    }

    private static float speedGain(ServerPlayer miner, BlockState state) {
        Scenario.set(miner, ModAttributes.MINING_SPEED, 0);
        float plain = miner.getDigSpeed(state, null);
        Scenario.set(miner, ModAttributes.MINING_SPEED, DOUBLED);
        return miner.getDigSpeed(state, null) / plain;
    }

    private static ItemStack item(String mod, String name) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(mod, name)));
    }
}
