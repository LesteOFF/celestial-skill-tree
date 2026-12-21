package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.PetInheritance;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.LegendaryDefinition;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

@PrefixGameTestTemplate(false)
public final class LegendaryArcanistArtificerColonistGameTests {
    private static final String ARCANIST = "celestialskilltree:arcanist";
    private static final String ARTIFICER = "celestialskilltree:artificer";
    private static final String COLONIST = "celestialskilltree:colonist";

    private LegendaryArcanistArtificerColonistGameTests() {
    }

    private static void equipLegendary(Scenario scenario, ServerPlayer player, String legendaryId) {
        Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
        LegendaryDefinition definition = catalog.legendaries().get(legendaryId);
        scenario.check(definition != null, "legendary exists: " + legendaryId);
        CompiledBuild build = CompiledBuild.compile(scenario.graph(), new PlayerSkillState(),
                Map.of(legendaryId, definition.skill().effects()));
        EffectEngine.apply(player, build);
    }

    private static void equipEffects(Scenario scenario, ServerPlayer player, Map<String, List<SkillEffect>> extras) {
        CompiledBuild build = CompiledBuild.compile(scenario.graph(), new PlayerSkillState(), extras);
        EffectEngine.apply(player, build);
    }

    private static void drinkPotion(ServerPlayer player, ItemStack potion) {
        PotionContents contents = potion.get(DataComponents.POTION_CONTENTS);
        if (contents != null) {
            contents.forEachEffect(effect -> {
                if (effect.getEffect().value().isInstantenous()) {
                    effect.getEffect().value().applyInstantenousEffect(player, player, player, effect.getAmplifier(), 1.0);
                } else {
                    player.addEffect(new MobEffectInstance(effect));
                }
            });
        }
        NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, potion, 0, new ItemStack(Items.GLASS_BOTTLE)));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allArcanistArtificerColonistLegendariesLoad(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            scenario.same(6, catalog.legendariesOf(ARCANIST).size(), "arcanist has 6 legendaries");
            scenario.same(6, catalog.legendariesOf(ARTIFICER).size(), "artificer has 6 legendaries");
            scenario.same(6, catalog.legendariesOf(COLONIST).size(), "colonist has 6 legendaries");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void perpetualPotion(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:arcanist/perpetual_brew");
            ItemStack swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
            drinkPotion(player, swiftness);
            MobEffectInstance speed = player.getEffect(MobEffects.MOVEMENT_SPEED);
            scenario.check(speed != null && speed.isInfiniteDuration(),
                    "perpetual brew makes potion effect infinite until death: " + speed);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void potionAmplify(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:arcanist/double_dose");
            ItemStack strength = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
            drinkPotion(player, strength);
            MobEffectInstance effect = player.getEffect(MobEffects.DAMAGE_BOOST);
            scenario.check(effect != null && effect.getAmplifier() == 1,
                    "double dose upgrades Strength I (0) to Strength II (1), got: " + effect);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void cleanse(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:arcanist/cleansing_draught");
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
            scenario.check(player.hasEffect(MobEffects.POISON), "player starts poisoned");

            ItemStack swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
            drinkPotion(player, swiftness);

            scenario.check(!player.hasEffect(MobEffects.POISON), "cleanse removes Poison");
            scenario.check(!player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "cleanse removes Slowness");
            scenario.check(LegendaryEffects.isCleanseImmune(player), "cleanse grants immunity window");

            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
            scenario.check(!player.hasEffect(MobEffects.WEAKNESS), "harmful effect blocked during cleanse immunity");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void noDurabilityLoss(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
            ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
            player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
            player.setItemSlot(EquipmentSlot.CHEST, chestplate);

            equipLegendary(scenario, player, "celestialskilltree:artificer/unbreakable");
            pickaxe.hurtAndBreak(10, player.serverLevel(), player, item -> { });
            chestplate.hurtAndBreak(10, player, EquipmentSlot.CHEST);
            scenario.same(0, pickaxe.getDamageValue(), "pickaxe loses 0 durability with unbreakable");
            scenario.same(0, chestplate.getDamageValue(), "chestplate loses 0 durability with unbreakable");

            EffectEngine.apply(player, CompiledBuild.EMPTY);
            pickaxe.hurtAndBreak(5, player.serverLevel(), player, item -> { });
            scenario.same(5, pickaxe.getDamageValue(), "without unbreakable pickaxe takes normal durability damage");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void breakStreak(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:artificer/overdrive");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            BlockPos pos = helper.absolutePos(Scenario.CENTER);
            BlockState stone = Blocks.STONE.defaultBlockState();

            PlayerEvent.BreakSpeed beforeEvent = new PlayerEvent.BreakSpeed(player, stone, 8f, pos);
            NeoForge.EVENT_BUS.post(beforeEvent);
            float baseSpeed = beforeEvent.getNewSpeed();

            for (int i = 0; i < 19; i++) {
                NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(helper.getLevel(), pos, stone, player));
            }
            scenario.check(!LegendaryEffects.hasOverdrive(player), "19 breaks do not trigger overdrive yet");

            NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(helper.getLevel(), pos, stone, player));
            scenario.check(LegendaryEffects.hasOverdrive(player), "20th consecutive break triggers overdrive");

            PlayerEvent.BreakSpeed afterEvent = new PlayerEvent.BreakSpeed(player, stone, 8f, pos);
            NeoForge.EVENT_BUS.post(afterEvent);
            scenario.check(Math.abs(afterEvent.getNewSpeed() - baseSpeed * 2f) < 0.05f,
                    "overdrive doubles mining speed: " + baseSpeed + " -> " + afterEvent.getNewSpeed());
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void repairHeld(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:artificer/repair_spark");
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            sword.setDamageValue(200);
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);

            Cow victim = scenario.mob(EntityType.COW);
            victim.setHealth(1f);
            victim.hurt(player.damageSources().playerAttack(player), 20f);

            int expectedRepair = (int) Math.round(sword.getMaxDamage() * 0.05);
            scenario.same(200 - expectedRepair, sword.getDamageValue(),
                    "killing a mob repairs 5% of held sword (" + expectedRepair + " durability)");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void petInheritanceFull(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = scenario.blankPlayer();
            Wolf wolf = scenario.mob(EntityType.WOLF);
            wolf.tame(owner);
            double baseAttack = wolf.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double baseHealth = wolf.getMaxHealth();

            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            LegendaryDefinition boundPack = catalog.legendaries().get("celestialskilltree:colonist/bound_pack");
            scenario.check(boundPack != null, "bound_pack exists");
            equipEffects(scenario, owner, Map.of(
                    "celestialskilltree:colonist/bound_pack", boundPack.skill().effects(),
                    "test:combat_stats", List.of(
                            new SkillEffect.Attribute("minecraft:generic.attack_damage", "add_value", 10.0),
                            new SkillEffect.Attribute("minecraft:generic.max_health", "add_value", 20.0))));

            PetInheritance.inherit(wolf, owner);
            double attackGain = wolf.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) - baseAttack;
            double healthGain = wolf.getMaxHealth() - baseHealth;
            scenario.check(Math.abs(attackGain - 10.0) < 0.05, "wolf inherits 100% attack damage (+10), got +" + attackGain);
            scenario.check(Math.abs(healthGain - 20.0) < 0.05, "wolf inherits 100% max health (+20), got +" + healthGain);
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void twinBirth(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer breeder = scenario.blankPlayer();
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            LegendaryDefinition definition = catalog.legendaries().get("celestialskilltree:colonist/twin_births");
            scenario.check(definition != null, "twin_births exists");
            equipEffects(scenario, breeder, Map.of("test:twin", List.of(new SkillEffect.Special("twin_birth", 1.0, 0.0, 0))));

            Cow mother = scenario.mob(EntityType.COW);
            Cow father = scenario.mob(EntityType.COW);
            Cow firstCalf = scenario.mob(EntityType.COW);
            firstCalf.setBaby(true);
            mother.setInLove(breeder);
            int before = helper.getLevel().getEntitiesOfClass(Cow.class, mother.getBoundingBox().inflate(8), Cow::isBaby).size();
            NeoForge.EVENT_BUS.post(new BabyEntitySpawnEvent(mother, father, firstCalf));
            int after = helper.getLevel().getEntitiesOfClass(Cow.class, mother.getBoundingBox().inflate(8), Cow::isBaby).size();
            scenario.same(before + 1, after, "twin_birth spawns an extra baby calf");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void doubleCook(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer cook = scenario.blankPlayer();
            equipLegendary(scenario, cook, "celestialskilltree:colonist/master_chef");
            cook.getInventory().clearContent();

            ItemStack cooked = new ItemStack(Items.COOKED_BEEF, 2);
            FoodProperties baseFood = cooked.get(DataComponents.FOOD);
            int baseNutrition = baseFood.nutrition();
            float baseSaturation = baseFood.saturation();

            cooked.onCraftedBy(helper.getLevel(), cook, cooked.getCount());

            FoodProperties boosted = cooked.get(DataComponents.FOOD);
            scenario.check(boosted.nutrition() > baseNutrition, "master chef boosts nutrition: " + baseNutrition + " -> " + boosted.nutrition());
            scenario.check(boosted.saturation() > baseSaturation, "master chef boosts saturation: " + baseSaturation + " -> " + boosted.saturation());

            int extraInInventory = cook.getInventory().countItem(Items.COOKED_BEEF);
            scenario.same(2, extraInInventory, "master chef doubles cooked stack by placing 2 extra beef in inventory");

            cooked.onCraftedBy(helper.getLevel(), cook, cooked.getCount());
            scenario.same(2, cook.getInventory().countItem(Items.COOKED_BEEF), "second craft call does not double again");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void arcanistArtificerColonistPassiveLegendaries(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:arcanist/philosophers_draught");
            player.setHealth(4f);
            drinkPotion(player, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
            scenario.check(player.getHealth() >= player.getMaxHealth() - 0.1f, "philosophers draught heals to full health");

            equipLegendary(scenario, player, "celestialskilltree:colonist/hearty_meals");
            Triggers.fire(player, "on_eat", null);
            scenario.check(player.hasEffect(MobEffects.ABSORPTION) && player.getEffect(MobEffects.ABSORPTION).getAmplifier() == 2,
                    "hearty meals grants Absorption III");
            scenario.check(player.hasEffect(MobEffects.REGENERATION) && player.getEffect(MobEffects.REGENERATION).getAmplifier() == 1,
                    "hearty meals grants Regeneration II");

            equipLegendary(scenario, player, "celestialskilltree:colonist/gaias_step");
            BlockPos cropPos = Scenario.CENTER.east(3);
            helper.setBlock(cropPos.below(), Blocks.FARMLAND);
            helper.setBlock(cropPos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 0));
            player.setPos(helper.absolutePos(Scenario.CENTER).getX(), helper.absolutePos(Scenario.CENTER).getY(),
                    helper.absolutePos(Scenario.CENTER).getZ());
            Triggers.fire(player, Triggers.ON_HARVEST, null);
            scenario.check(helper.getBlockState(cropPos).getValue(CropBlock.AGE) > 0, "gaias step grows crops within radius 8");
        });
    }
}
