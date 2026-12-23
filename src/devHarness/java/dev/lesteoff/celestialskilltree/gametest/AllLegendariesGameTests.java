package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.PetInheritance;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.LegendaryDefinition;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.IntStream;

@PrefixGameTestTemplate(false)
public final class AllLegendariesGameTests {
    private static final String ID_PREFIX = "celestialskilltree:";
    private static final String MAGIC_REQUIRED_PROPERTY = "celestialskilltree.legendaries.magic";
    private static final String IRONS = "irons_spellbooks";
    private static final String ARS = "ars_nouveau";
    private static final String ARS_API = "com.hollingsworth.arsnouveau.";
    private static final int ARS_MAX_MANA = 1000;
    private static final int TICKS = 200;
    private static final float BASE_HIT = 4f;
    private static final float HEAVY_HIT = 16f;
    private static final double SKY_HEIGHT = 100.0;
    private static final double CAVE_HEIGHT = -10.0;
    private static final double FAR_SHOT = 40.0;
    private static final double NEAR_SHOT = 5.0;
    private static final int TWIN_TRIALS = 20;
    private static final int RECAST_TRIALS = 200;

    private static final Map<String, Consumer<Case>> CASES = new LinkedHashMap<>();

    static {
        CASES.put("arcanist/alchemists_ward", AllLegendariesGameTests::alchemistsWard);
        CASES.put("arcanist/cleansing_draught", AllLegendariesGameTests::cleansingDraught);
        CASES.put("arcanist/double_dose", AllLegendariesGameTests::doubleDose);
        CASES.put("arcanist/perpetual_brew", AllLegendariesGameTests::perpetualBrew);
        CASES.put("arcanist/philosophers_draught", AllLegendariesGameTests::philosophersDraught);
        CASES.put("arcanist/potion_master", AllLegendariesGameTests::potionMaster);
        CASES.put("artificer/deep_delver", AllLegendariesGameTests::deepDelver);
        CASES.put("artificer/miners_fortune", AllLegendariesGameTests::minersFortune);
        CASES.put("artificer/overdrive", AllLegendariesGameTests::overdrive);
        CASES.put("artificer/repair_spark", AllLegendariesGameTests::repairSpark);
        CASES.put("artificer/treasure_sense", AllLegendariesGameTests::treasureSense);
        CASES.put("artificer/unbreakable", AllLegendariesGameTests::unbreakable);
        CASES.put("berserker/bloodlust", AllLegendariesGameTests::bloodlust);
        CASES.put("berserker/boiling_blood", AllLegendariesGameTests::boilingBlood);
        CASES.put("berserker/executioner", AllLegendariesGameTests::executioner);
        CASES.put("berserker/pain_feeds", AllLegendariesGameTests::painFeeds);
        CASES.put("berserker/rage_burst", AllLegendariesGameTests::rageBurst);
        CASES.put("berserker/undying_rage", AllLegendariesGameTests::undyingRage);
        CASES.put("colonist/bound_pack", AllLegendariesGameTests::boundPack);
        CASES.put("colonist/fisher_king", AllLegendariesGameTests::fisherKing);
        CASES.put("colonist/gaias_step", AllLegendariesGameTests::gaiasStep);
        CASES.put("colonist/hearty_meals", AllLegendariesGameTests::heartyMeals);
        CASES.put("colonist/master_chef", AllLegendariesGameTests::masterChef);
        CASES.put("colonist/twin_births", AllLegendariesGameTests::twinBirths);
        CASES.put("duelist/blade_dancer", AllLegendariesGameTests::bladeDancer);
        CASES.put("duelist/dance_of_blades", AllLegendariesGameTests::danceOfBlades);
        CASES.put("duelist/final_flourish", AllLegendariesGameTests::finalFlourish);
        CASES.put("duelist/first_blood", AllLegendariesGameTests::firstBlood);
        CASES.put("duelist/momentum", AllLegendariesGameTests::momentum);
        CASES.put("duelist/riposte", AllLegendariesGameTests::riposte);
        CASES.put("guardian/fortress", AllLegendariesGameTests::fortress);
        CASES.put("guardian/iron_will", AllLegendariesGameTests::ironWill);
        CASES.put("guardian/last_bastion", AllLegendariesGameTests::lastBastion);
        CASES.put("guardian/shield_wall", AllLegendariesGameTests::shieldWall);
        CASES.put("guardian/star_thorns", AllLegendariesGameTests::starThorns);
        CASES.put("guardian/taunting_presence", AllLegendariesGameTests::tauntingPresence);
        CASES.put("mage/arcane_surge", AllLegendariesGameTests::arcaneSurge);
        CASES.put("mage/endless_well", AllLegendariesGameTests::endlessWell);
        CASES.put("mage/leyline", AllLegendariesGameTests::leyline);
        CASES.put("mage/mana_shield", AllLegendariesGameTests::manaShield);
        CASES.put("mage/spell_siphon", AllLegendariesGameTests::spellSiphon);
        CASES.put("mage/twin_cast", AllLegendariesGameTests::twinCast);
        CASES.put("marksman/deadeye_mark", AllLegendariesGameTests::deadeyeMark);
        CASES.put("marksman/eagle_eye", AllLegendariesGameTests::eagleEye);
        CASES.put("marksman/frost_arrow", AllLegendariesGameTests::frostArrow);
        CASES.put("marksman/hunters_rush", AllLegendariesGameTests::huntersRush);
        CASES.put("marksman/piercing_light", AllLegendariesGameTests::piercingLight);
        CASES.put("marksman/ricochet", AllLegendariesGameTests::ricochet);
    }

    private AllLegendariesGameTests() {
    }

    private record Case(GameTestHelper helper, Scenario scenario, ServerPlayer player, String id) {
        void equip() {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            LegendaryDefinition definition = catalog.legendaries().get(id);
            scenario.check(definition != null, id + ": legendary exists in the catalog");
            CompiledBuild build = CompiledBuild.compile(scenario.graph(), new PlayerSkillState(),
                    Map.of(id, definition.skill().effects()));
            EffectEngine.apply(player, build);
        }

        void afterSpawnProtection(Runnable body) {
            scenario.afterSpawnProtection(() -> {
                equip();
                body.run();
            });
        }

        void ok(boolean condition, String message) {
            scenario.check(condition, id + ": " + message);
        }

        Zombie zombie() {
            return scenario.mob(EntityType.ZOMBIE);
        }

        Cow cow() {
            return scenario.mob(EntityType.COW);
        }

        Cow toughCow() {
            Cow cow = cow();
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
            cow.setHealth(cow.getMaxHealth());
            return cow;
        }

        Zombie toughZombie() {
            Zombie zombie = zombie();
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
            zombie.setHealth(zombie.getMaxHealth());
            return zombie;
        }

        float hurtPlayerBy(Zombie attacker, float amount) {
            return Scenario.strike(player, attacker.damageSources().mobAttack(attacker), amount);
        }

        void kill(LivingEntity victim) {
            victim.setHealth(1f);
            victim.hurt(player.damageSources().playerAttack(player), 20f);
        }

        void standAtCenter() {
            Vec3 center = scenario.center();
            player.setPos(center.x, center.y, center.z);
        }

        BlockPos centerBlock() {
            return helper.absolutePos(Scenario.CENTER);
        }
    }

    private static void run(GameTestHelper helper, String path) {
        Consumer<Case> body = CASES.get(path);
        Scenario.run(helper, scenario -> {
            scenario.check(body != null, path + ": has a test case");
            Case legendary = new Case(helper, scenario, scenario.blankPlayer(), ID_PREFIX + path);
            body.accept(legendary);
        });
    }

    private static int amplifier(LivingEntity entity, Holder<MobEffect> effect) {
        MobEffectInstance active = entity.getEffect(effect);
        return active == null ? -1 : active.getAmplifier();
    }

    private static void drink(ServerPlayer player, ItemStack potion) {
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

    private static void eat(ServerPlayer player, ItemStack meal) {
        NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Start(player, meal, 32));
        NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, meal, 0, ItemStack.EMPTY));
    }

    private static void fish(Case c) {
        FishingHook hook = new FishingHook(c.player(), c.scenario().level(), 0, 0);
        NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook));
    }

    private static void breakStone(Case c) {
        c.player().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(c.scenario().level(), c.centerBlock(), Blocks.STONE.defaultBlockState(), c.player()));
    }

    private static Arrow arrowFrom(Case c, Vec3 origin, boolean fullCharge) {
        Arrow arrow = new Arrow(c.scenario().level(), c.player(), new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        arrow.setPos(origin);
        arrow.setCritArrow(fullCharge);
        c.scenario().level().addFreshEntity(arrow);
        return c.scenario().track(arrow);
    }

    private static float shoot(Case c, Arrow arrow, LivingEntity victim) {
        return Scenario.strike(victim, c.scenario().level().damageSources().arrow(arrow, c.player()), BASE_HIT);
    }

    private static boolean magicLoaded(String mod) {
        return ModList.get().isLoaded(mod);
    }

    private static Object arsManaCap(ServerPlayer player) {
        return Reflection.callStatic(ARS_API + "setup.registry.CapabilityRegistry", "getMana", player);
    }

    private static void setArsMana(ServerPlayer player, double mana) {
        Object cap = arsManaCap(player);
        Reflection.call(cap, "setMaxMana", ARS_MAX_MANA);
        Reflection.call(cap, "setMana", mana);
    }

    private static double arsMana(ServerPlayer player) {
        return (double) Reflection.call(arsManaCap(player), "getCurrentMana");
    }

    private static boolean castArsSelfHeal(ServerPlayer player) {
        Object self = Reflection.staticField(ARS_API + "common.spell.method.MethodSelf", "INSTANCE");
        Object heal = Reflection.staticField(ARS_API + "common.spell.effect.EffectHeal", "INSTANCE");
        Object spell = Reflection.construct(ARS_API + "api.spell.Spell", List.of(self, heal));
        Object caster = Reflection.callStatic(ARS_API + "api.spell.wrapped_caster.LivingCaster", "from", player);
        Object context = Reflection.construct(ARS_API + "api.spell.SpellContext", player.level(), spell, player, caster);
        Object resolver = Reflection.construct(ARS_API + "api.spell.SpellResolver", context);
        return (boolean) Reflection.call(resolver, "onCast", ItemStack.EMPTY, player.level());
    }

    private static void emptyIronsMana(ServerPlayer player) {
        if (magicLoaded(IRONS)) {
            Reflection.call(ironsMagicData(player), "setMana", 0f);
        }
    }

    private static Object ironsMagicData(ServerPlayer player) {
        return Reflection.callStatic("io.redspace.ironsspellbooks.api.magic.MagicData", "getPlayerMagicData", player);
    }

    private static void alchemistsWard(Case c) {
        c.afterSpawnProtection(() -> {
            ServerPlayer player = c.player();
            Zombie attacker = c.zombie();
            player.setHealth(player.getMaxHealth());
            c.hurtPlayerBy(attacker, HEAVY_HIT);
            c.ok(player.hasEffect(MobEffects.FIRE_RESISTANCE), "falling under 30% health grants Fire Resistance");
            c.ok(amplifier(player, MobEffects.REGENERATION) == 2, "grants Regeneration III");
            c.ok(amplifier(player, MobEffects.ABSORPTION) == 1, "grants Absorption II");

            player.removeAllEffects();
            player.setHealth(player.getMaxHealth());
            c.hurtPlayerBy(attacker, HEAVY_HIT);
            c.ok(!player.hasEffect(MobEffects.FIRE_RESISTANCE), "the 60 second cooldown holds");
        });
    }

    private static void cleansingDraught(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
        c.ok(player.hasEffect(MobEffects.POISON), "starts poisoned");
        drink(player, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        c.ok(!player.hasEffect(MobEffects.POISON), "removes Poison");
        c.ok(!player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "removes Slowness");
        c.ok(LegendaryEffects.isCleanseImmune(player), "grants the immunity window");
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
        c.ok(!player.hasEffect(MobEffects.WEAKNESS), "blocks harmful effects inside the window");
    }

    private static void doubleDose(Case c) {
        c.equip();
        drink(c.player(), PotionContents.createItemStack(Items.POTION, Potions.STRENGTH));
        c.ok(amplifier(c.player(), MobEffects.DAMAGE_BOOST) == 1, "Strength I becomes Strength II");
    }

    private static void perpetualBrew(Case c) {
        c.equip();
        drink(c.player(), PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        MobEffectInstance speed = c.player().getEffect(MobEffects.MOVEMENT_SPEED);
        c.ok(speed != null && speed.isInfiniteDuration(), "the potion effect never runs out: " + speed);
    }

    private static void philosophersDraught(Case c) {
        c.equip();
        c.player().setHealth(4f);
        drink(c.player(), PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        c.ok(c.player().getHealth() >= c.player().getMaxHealth() - 0.1f, "drinking a potion heals to full: " + c.player().getHealth());
    }

    private static void potionMaster(Case c) {
        c.equip();
        drink(c.player(), PotionContents.createItemStack(Items.POTION, Potions.STRENGTH));
        c.ok(amplifier(c.player(), MobEffects.REGENERATION) == 1, "grants Regeneration II");
        c.ok(amplifier(c.player(), MobEffects.MOVEMENT_SPEED) == 0, "grants Speed I");
    }

    private static void deepDelver(Case c) {
        ServerPlayer player = c.player();
        Vec3 center = c.scenario().center();
        player.setPos(center.x, SKY_HEIGHT, center.z);
        c.equip();
        c.ok(!player.hasEffect(MobEffects.NIGHT_VISION), "no Night Vision on the surface");
        c.scenario().near(0.0, EffectEngine.attributeValue(player, ModAttributes.MINING_SPEED), "no mining speed on the surface");

        player.setPos(center.x, CAVE_HEIGHT, center.z);
        EffectEngine.updateConditionals(player);
        c.ok(player.hasEffect(MobEffects.NIGHT_VISION), "Night Vision below Y 0");
        c.scenario().near(0.5, EffectEngine.attributeValue(player, ModAttributes.MINING_SPEED), "mining speed +50% below Y 0");
    }

    private static void minersFortune(Case c) {
        c.equip();
        long before = Scenario.experience(c.player());
        breakStone(c);
        c.scenario().same(2, Scenario.experience(c.player()) - before, "breaking a block grants 2 experience points");
        c.ok(amplifier(c.player(), MobEffects.DIG_SPEED) == 2, "grants Haste III");
    }

    private static void overdrive(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        BlockPos pos = c.centerBlock();
        BlockState stone = Blocks.STONE.defaultBlockState();
        PlayerEvent.BreakSpeed before = new PlayerEvent.BreakSpeed(player, stone, 8f, pos);
        NeoForge.EVENT_BUS.post(before);
        for (int count = 0; count < 19; count++) {
            NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(c.scenario().level(), pos, stone, player));
        }
        c.ok(!LegendaryEffects.hasOverdrive(player), "19 breaks do not start Overdrive");
        NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(c.scenario().level(), pos, stone, player));
        c.ok(LegendaryEffects.hasOverdrive(player), "the 20th break starts Overdrive");
        PlayerEvent.BreakSpeed after = new PlayerEvent.BreakSpeed(player, stone, 8f, pos);
        NeoForge.EVENT_BUS.post(after);
        c.ok(Math.abs(after.getNewSpeed() - before.getNewSpeed() * 2f) < 0.05f,
                "Overdrive doubles mining speed: " + before.getNewSpeed() + " -> " + after.getNewSpeed());
    }

    private static void repairSpark(Case c) {
        c.equip();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(200);
        c.player().setItemInHand(InteractionHand.MAIN_HAND, sword);
        c.kill(c.cow());
        int repaired = (int) Math.round(sword.getMaxDamage() * 0.05);
        c.scenario().same(200 - repaired, sword.getDamageValue(), "a kill repairs 5% of the held sword");
    }

    private static void treasureSense(Case c) {
        c.equip();
        long beforeBreak = Scenario.experience(c.player());
        breakStone(c);
        c.scenario().same(4, Scenario.experience(c.player()) - beforeBreak, "breaking a block grants 4 experience points");
        c.ok(amplifier(c.player(), MobEffects.LUCK) == 1, "breaking a block grants Luck II");

        c.player().removeAllEffects();
        long beforeFish = Scenario.experience(c.player());
        fish(c);
        c.scenario().same(6, Scenario.experience(c.player()) - beforeFish, "fishing grants 6 experience points");
        c.ok(amplifier(c.player(), MobEffects.LUCK) == 1, "fishing grants Luck II");
    }

    private static void unbreakable(Case c) {
        ServerPlayer player = c.player();
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
        c.equip();
        pickaxe.hurtAndBreak(10, player.serverLevel(), player, item -> { });
        chestplate.hurtAndBreak(10, player, EquipmentSlot.CHEST);
        c.scenario().same(0, pickaxe.getDamageValue(), "tools lose no durability");
        c.scenario().same(0, chestplate.getDamageValue(), "armor loses no durability");
        EffectEngine.apply(player, CompiledBuild.EMPTY);
        pickaxe.hurtAndBreak(5, player.serverLevel(), player, item -> { });
        c.scenario().same(5, pickaxe.getDamageValue(), "without the legendary tools wear out normally");
    }

    private static void bloodlust(Case c) {
        c.equip();
        c.kill(c.cow());
        c.ok(amplifier(c.player(), MobEffects.DAMAGE_BOOST) == 1, "a kill grants Strength II");
        c.ok(amplifier(c.player(), MobEffects.MOVEMENT_SPEED) == 1, "a kill grants Speed II");
    }

    private static void boilingBlood(Case c) {
        Cow target = c.toughCow();
        Zombie attacker = c.zombie();
        c.afterSpawnProtection(() -> {
            c.hurtPlayerBy(attacker, 6f);
            float boosted = Scenario.strike(target, c.player().damageSources().playerAttack(c.player()), BASE_HIT);
            c.ok(boosted > BASE_HIT + 4f, "the damage taken is added to the next melee hit: " + boosted);
            float next = Scenario.strike(target, c.player().damageSources().playerAttack(c.player()), BASE_HIT);
            c.ok(next < boosted - 2f, "the stored damage is spent after one hit: " + next);
        });
    }

    private static void executioner(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        Zombie weak = c.zombie();
        weak.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        weak.setHealth(10f);
        weak.hurt(player.damageSources().playerAttack(player), 1f);
        c.ok(!weak.isAlive(), "an enemy under 15% health is executed");

        WitherBoss boss = c.scenario().mob(EntityType.WITHER);
        boss.setHealth(10f);
        boss.hurt(player.damageSources().playerAttack(player), 1f);
        c.ok(boss.isAlive(), "bosses are immune");

        ServerPlayer other = c.scenario().blankPlayer();
        other.setHealth(2f);
        other.hurt(player.damageSources().playerAttack(player), 0.5f);
        c.ok(other.isAlive(), "players are immune");
    }

    private static void painFeeds(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        player.setHealth(player.getMaxHealth());
        LegendaryEffects.syncPlayer(player);
        double full = player.getAttributeValue(Attributes.ATTACK_SPEED);
        player.setHealth(player.getMaxHealth() - 10f);
        LegendaryEffects.syncPlayer(player);
        double wounded = player.getAttributeValue(Attributes.ATTACK_SPEED);
        c.ok(Math.abs(wounded - full * 1.2) < 0.05, "5 missing hearts give +20% attack speed: " + full + " -> " + wounded);
    }

    private static void rageBurst(Case c) {
        Zombie bystander = c.toughZombie();
        Zombie attacker = c.zombie();
        c.afterSpawnProtection(() -> {
            c.standAtCenter();
            c.player().setHealth(c.player().getMaxHealth());
            float before = bystander.getHealth();
            c.hurtPlayerBy(attacker, HEAVY_HIT);
            c.ok(bystander.getHealth() < before, "the burst hurts nearby enemies: " + before + " -> " + bystander.getHealth());
            c.ok(amplifier(c.player(), MobEffects.DAMAGE_RESISTANCE) == 2, "grants Resistance III");
        });
    }

    private static void undyingRage(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        player.setHealth(10f);
        c.kill(c.cow());
        c.ok(Math.abs(player.getHealth() - 10f) < 0.1f, "no heal above 30% health: " + player.getHealth());
        player.setHealth(4f);
        c.kill(c.cow());
        c.ok(Math.abs(player.getHealth() - 10f) < 0.1f, "a kill under 30% heals 30% of max health: " + player.getHealth());
    }

    private static void boundPack(Case c) {
        ServerPlayer owner = c.player();
        Wolf wolf = c.scenario().mob(EntityType.WOLF);
        wolf.tame(owner);
        double baseAttack = wolf.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double baseHealth = wolf.getMaxHealth();
        Catalog catalog = RealTree.catalog(c.scenario().server(), RealTree.EVERY_MOD);
        LegendaryDefinition definition = catalog.legendaries().get(c.id());
        c.ok(definition != null, "exists in the catalog");
        CompiledBuild build = CompiledBuild.compile(c.scenario().graph(), new PlayerSkillState(), Map.of(
                c.id(), definition.skill().effects(),
                "test:combat_stats", List.of(
                        new SkillEffect.Attribute("minecraft:generic.attack_damage", "add_value", 10.0),
                        new SkillEffect.Attribute("minecraft:generic.max_health", "add_value", 20.0))));
        EffectEngine.apply(owner, build);
        PetInheritance.inherit(wolf, owner);
        double attackGain = wolf.getAttributeValue(Attributes.ATTACK_DAMAGE) - baseAttack;
        double healthGain = wolf.getMaxHealth() - baseHealth;
        c.ok(Math.abs(attackGain - 10.0) < 0.05, "the pet inherits 100% of attack damage: +" + attackGain);
        c.ok(Math.abs(healthGain - 20.0) < 0.05, "the pet inherits 100% of max health: +" + healthGain);
    }

    private static void fisherKing(Case c) {
        c.equip();
        c.player().setHealth(10f);
        fish(c);
        c.ok(Math.abs(c.player().getHealth() - 14f) < 0.1f, "a catch heals 2 hearts: " + c.player().getHealth());
        c.ok(amplifier(c.player(), MobEffects.LUCK) == 1, "a catch grants Luck II");
    }

    private static void gaiasStep(Case c) {
        c.equip();
        c.standAtCenter();
        BlockPos crop = Scenario.CENTER.east(3);
        c.helper().setBlock(crop.below(), Blocks.FARMLAND);
        c.helper().setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 0));
        Triggers.fire(c.player(), Triggers.ON_HARVEST, null);
        c.ok(c.helper().getBlockState(crop).getValue(CropBlock.AGE) > 0, "a harvest grows crops around the player");
    }

    private static void heartyMeals(Case c) {
        c.equip();
        eat(c.player(), new ItemStack(Items.COOKED_BEEF));
        c.ok(amplifier(c.player(), MobEffects.ABSORPTION) == 2, "eating grants Absorption III");
        c.ok(amplifier(c.player(), MobEffects.REGENERATION) == 1, "eating grants Regeneration II");
    }

    private static void masterChef(Case c) {
        c.equip();
        ServerPlayer cook = c.player();
        cook.getInventory().clearContent();
        ItemStack cooked = new ItemStack(Items.COOKED_BEEF, 2);
        FoodProperties base = cooked.get(DataComponents.FOOD);
        cooked.onCraftedBy(c.scenario().level(), cook, cooked.getCount());
        FoodProperties boosted = cooked.get(DataComponents.FOOD);
        c.ok(boosted.nutrition() > base.nutrition(), "nutrition goes up: " + base.nutrition() + " -> " + boosted.nutrition());
        c.ok(boosted.saturation() > base.saturation(), "saturation goes up: " + base.saturation() + " -> " + boosted.saturation());
        c.scenario().same(2, cook.getInventory().countItem(Items.COOKED_BEEF), "the cooked stack is doubled");
        cooked.onCraftedBy(c.scenario().level(), cook, cooked.getCount());
        c.scenario().same(2, cook.getInventory().countItem(Items.COOKED_BEEF), "the same stack is not doubled twice");
    }

    private static void twinBirths(Case c) {
        c.equip();
        Cow mother = c.cow();
        Cow father = c.cow();
        Cow calf = c.cow();
        calf.setBaby(true);
        mother.setInLove(c.player());
        int before = babies(c, mother);
        for (int birth = 0; birth < TWIN_TRIALS; birth++) {
            NeoForge.EVENT_BUS.post(new BabyEntitySpawnEvent(mother, father, calf));
        }
        int extra = babies(c, mother) - before;
        c.ok(extra > 0 && extra < TWIN_TRIALS, "about half of " + TWIN_TRIALS + " births bring a twin, got " + extra);
    }

    private static int babies(Case c, Cow near) {
        return c.scenario().level().getEntitiesOfClass(Cow.class, near.getBoundingBox().inflate(8), Cow::isBaby).size();
    }

    private static void bladeDancer(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        Zombie target = c.toughZombie();
        player.setSprinting(false);
        Triggers.fire(player, "on_crit", target);
        c.ok(!player.hasEffect(MobEffects.MOVEMENT_SPEED), "a crit while walking does nothing");
        player.setSprinting(true);
        Triggers.fire(player, "on_crit", target);
        c.ok(amplifier(player, MobEffects.MOVEMENT_SPEED) == 2, "a crit while sprinting grants Speed III");
        c.ok(amplifier(player, MobEffects.JUMP) == 1, "a crit while sprinting grants Jump Boost II");
    }

    private static void danceOfBlades(Case c) {
        Zombie attacker = c.zombie();
        c.afterSpawnProtection(() -> {
            double base = c.player().getAttributeValue(ModAttributes.CRIT_DAMAGE);
            for (int dodge = 0; dodge < 7; dodge++) {
                LegendaryEffects.onPlayerDodge(c.player());
            }
            double capped = c.player().getAttributeValue(ModAttributes.CRIT_DAMAGE);
            c.ok(Math.abs((capped - base) - 0.75) < 0.01, "dodge stacks cap at 5 x 15%: +" + (capped - base));
            c.hurtPlayerBy(attacker, BASE_HIT);
            double reset = c.player().getAttributeValue(ModAttributes.CRIT_DAMAGE);
            c.ok(Math.abs(reset - base) < 0.01, "taking damage resets the stacks: +" + (reset - base));
        });
    }

    private static void finalFlourish(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        Zombie target = c.toughZombie();
        player.setHealth(5f);
        Triggers.fire(player, Triggers.ON_COMBO_FINISHER, target);
        c.ok(amplifier(target, MobEffects.WEAKNESS) == 2, "the target gets Weakness III");
        c.ok(amplifier(target, MobEffects.MOVEMENT_SLOWDOWN) == 3, "the target gets Slowness IV");
        c.ok(Math.abs(player.getHealth() - 13f) < 0.1f, "the finisher heals 4 hearts: " + player.getHealth());
    }

    private static void firstBlood(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        Cow first = c.toughCow();
        Cow second = c.toughCow();
        float hitOne = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
        float hitTwo = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
        float newTarget = Scenario.strike(second, player.damageSources().playerAttack(player), BASE_HIT);
        c.ok(Math.abs(hitOne - BASE_HIT * 3f) < 0.05f, "the first hit deals 3x: " + hitOne);
        c.ok(Math.abs(hitTwo - BASE_HIT) < 0.05f, "the second hit on the same target is normal: " + hitTwo);
        c.ok(Math.abs(newTarget - BASE_HIT * 3f) < 0.05f, "the first hit on a new target deals 3x: " + newTarget);
    }

    private static void momentum(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        Cow first = c.toughCow();
        Cow second = c.toughCow();
        float hit1 = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
        float hit2 = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
        float hit3 = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
        float switched = Scenario.strike(second, player.damageSources().playerAttack(player), BASE_HIT);
        c.ok(hit2 > hit1 + 0.3f, "the second hit grows: " + hit1 + " -> " + hit2);
        c.ok(hit3 > hit2 + 0.3f, "the third hit grows: " + hit2 + " -> " + hit3);
        c.ok(Math.abs(switched - hit1) < 0.05f, "switching target resets it: " + switched);
        float last = 0f;
        for (int hit = 0; hit < 16; hit++) {
            last = Scenario.strike(first, player.damageSources().playerAttack(player), BASE_HIT);
        }
        c.ok(Math.abs(last - BASE_HIT * 2f) < 0.05f, "the bonus caps at +100%: " + last);
    }

    private static void riposte(Case c) {
        Zombie attacker = c.zombie();
        c.afterSpawnProtection(() -> {
            c.player().getAttribute(ModAttributes.DODGE_CHANCE).setBaseValue(1.0);
            float taken = c.hurtPlayerBy(attacker, HEAVY_HIT);
            c.ok(taken == 0f, "the hit was dodged: " + taken);
            c.ok(amplifier(c.player(), MobEffects.DAMAGE_BOOST) == 3, "a dodge grants Strength IV");
            c.ok(amplifier(c.player(), MobEffects.MOVEMENT_SPEED) == 1, "a dodge grants Speed II");
        });
    }

    private static void fortress(Case c) {
        ServerPlayer player = c.player();
        player.setShiftKeyDown(false);
        c.equip();
        c.scenario().near(0.0, EffectEngine.attributeValue(player, ModAttributes.DAMAGE_REDUCTION), "no reduction while standing");
        c.ok(!player.hasEffect(MobEffects.REGENERATION), "no Regeneration while standing");
        player.setShiftKeyDown(true);
        EffectEngine.updateConditionals(player);
        c.scenario().near(0.4, EffectEngine.attributeValue(player, ModAttributes.DAMAGE_REDUCTION), "-40% damage taken while sneaking");
        c.ok(player.hasEffect(MobEffects.REGENERATION), "Regeneration while sneaking");
    }

    private static void ironWill(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        Zombie attacker = c.zombie();
        player.setHealth(10f);
        NeoForge.EVENT_BUS.post(new LivingShieldBlockEvent(player, new DamageContainer(attacker.damageSources().mobAttack(attacker), 4f), true));
        c.ok(Math.abs(player.getHealth() - 12f) < 0.1f, "a block heals 1 heart: " + player.getHealth());
        c.ok(player.hasEffect(MobEffects.ABSORPTION), "a block grants Absorption");
    }

    private static void lastBastion(Case c) {
        Zombie attacker = c.zombie();
        c.afterSpawnProtection(() -> {
            ServerPlayer player = c.player();
            player.setHealth(5f);
            c.hurtPlayerBy(attacker, 100f);
            c.ok(player.isAlive() && player.getHealth() > 0f, "a fatal blow is survived: " + player.getHealth());
            c.ok(Math.abs(player.getHealth() - 1f) < 0.1f, "left at 1 health: " + player.getHealth());
            c.ok(amplifier(player, MobEffects.DAMAGE_RESISTANCE) == 3, "grants Resistance IV");
            c.ok(amplifier(player, MobEffects.ABSORPTION) == 1, "grants Absorption II");
        });
    }

    private static void shieldWall(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        Zombie attacker = c.zombie();
        player.setAbsorptionAmount(0f);
        NeoForge.EVENT_BUS.post(new LivingShieldBlockEvent(player, new DamageContainer(attacker.damageSources().mobAttack(attacker), 8f), true));
        c.ok(Math.abs(player.getAbsorptionAmount() - 8f) < 0.01f, "blocked damage becomes absorption: " + player.getAbsorptionAmount());
        NeoForge.EVENT_BUS.post(new LivingShieldBlockEvent(player, new DamageContainer(attacker.damageSources().mobAttack(attacker), 500f), true));
        float cap = player.getMaxHealth() * 0.5f;
        c.ok(Math.abs(player.getAbsorptionAmount() - cap) < 0.01f, "absorption caps at half of max health (" + cap + "): " + player.getAbsorptionAmount());
    }

    private static void starThorns(Case c) {
        Zombie attacker = c.zombie();
        attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        attacker.setHealth(100f);
        c.afterSpawnProtection(() -> {
            c.hurtPlayerBy(attacker, 6f);
            c.ok(attacker.getHealth() < 100f, "the melee attacker takes damage back: " + attacker.getHealth());
            float maxHealth = c.player().getMaxHealth();
            for (float crazy : new float[]{Float.MAX_VALUE, Float.POSITIVE_INFINITY, Float.NaN}) {
                float capped = LegendaryEffects.safeCappedDamage(crazy, maxHealth, 1.0);
                c.ok(Float.isFinite(capped) && capped >= 0f && capped <= maxHealth, "reflected damage stays finite for " + crazy);
            }
        });
    }

    private static void tauntingPresence(Case c) {
        c.equip();
        ServerPlayer ally = c.scenario().blankPlayer();
        Vec3 center = c.scenario().center();
        c.standAtCenter();
        ally.setPos(center.x + 2, center.y, center.z);
        Zombie hostile = c.zombie();
        hostile.setTarget(ally);
        LegendaryEffects.syncPlayer(c.player());
        c.scenario().same(c.player(), hostile.getTarget(), "a hostile mob within 10 blocks switches to the taunting player");
    }

    private static void arcaneSurge(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        if (magicLoaded(IRONS)) {
            Object magicData = ironsMagicData(player);
            Reflection.call(magicData, "setMana", 20f);
            Reflection.call(magicData, "setMana", 0f);
        } else {
            Triggers.fire(player, Triggers.ON_MANA_EMPTY, null);
        }
        c.ok(amplifier(player, MobEffects.REGENERATION) == 2, "running out of mana grants Regeneration III");
        c.ok(amplifier(player, MobEffects.MOVEMENT_SPEED) == 1, "running out of mana grants Speed II");
        c.ok(amplifier(player, MobEffects.DAMAGE_RESISTANCE) == 1, "running out of mana grants Resistance II");

        if (magicLoaded(ARS)) {
            player.removeAllEffects();
            ModAttachments.cooldowns(player).clear();
            setArsMana(player, ARS_MAX_MANA);
            castArsSelfHeal(player);
            double cost = ARS_MAX_MANA - arsMana(player);
            player.removeAllEffects();
            ModAttachments.cooldowns(player).clear();
            setArsMana(player, cost);
            c.ok(castArsSelfHeal(player), "the cast that spends the last " + cost + " mana goes through");
            c.ok(arsMana(player) <= 0.01, "the mana is empty: " + arsMana(player));
            c.ok(amplifier(player, MobEffects.REGENERATION) == 2, "a real Ars Nouveau cast that empties the mana grants Regeneration III");
            c.ok(amplifier(player, MobEffects.DAMAGE_RESISTANCE) == 1, "a real Ars Nouveau cast that empties the mana grants Resistance II");
        }
    }

    private static void endlessWell(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        c.ok(!LegendaryEffects.shouldRefundMana(player), "1st cast spends mana");
        c.ok(!LegendaryEffects.shouldRefundMana(player), "2nd cast spends mana");
        c.ok(!LegendaryEffects.shouldRefundMana(player), "3rd cast spends mana");
        c.ok(LegendaryEffects.shouldRefundMana(player), "4th cast is free");
        c.ok(!LegendaryEffects.shouldRefundMana(player), "5th cast spends mana again");

        if (magicLoaded(IRONS)) {
            LegendaryEffects.forget(player.getUUID());
            c.equip();
            Object spell = Reflection.callStatic("io.redspace.ironsspellbooks.api.registry.SpellRegistry", "getSpell", "irons_spellbooks:magic_missile");
            Object school = Reflection.call(spell, "getSchoolType");
            Object castSource = Reflection.staticField("io.redspace.ironsspellbooks.api.spells.CastSource", "SPELLBOOK");
            for (int cast = 1; cast <= 4; cast++) {
                Event event = (Event) Reflection.construct("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent",
                        player, "irons_spellbooks:magic_missile", 1, 40, school, castSource);
                NeoForge.EVENT_BUS.post(event);
                c.scenario().same(cast == 4 ? 0 : 40, (int) Reflection.call(event, "getManaCost"), "Iron's Spells cast #" + cast + " mana cost");
            }
            c.ok(!OptionalEvents.disabled().contains(IRONS), "the Iron's Spells integration stays enabled");
        }
        if (magicLoaded(ARS)) {
            LegendaryEffects.forget(player.getUUID());
            c.equip();
            Object spell = Reflection.construct("com.hollingsworth.arsnouveau.api.spell.Spell");
            Object context = Reflection.callStatic("com.hollingsworth.arsnouveau.api.spell.SpellContext", "fromEntity", spell, player, ItemStack.EMPTY);
            for (int cast = 1; cast <= 4; cast++) {
                Event event = (Event) Reflection.construct("com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent$Post", context, 30);
                NeoForge.EVENT_BUS.post(event);
                c.scenario().same(cast == 4 ? 0 : 30, (int) Reflection.field(event, "currentCost"), "Ars Nouveau cast #" + cast + " mana cost");
            }
            LegendaryEffects.forget(player.getUUID());
            c.equip();
            List<Double> spent = new ArrayList<>();
            for (int cast = 1; cast <= 4; cast++) {
                setArsMana(player, ARS_MAX_MANA);
                c.ok(castArsSelfHeal(player), "real Ars Nouveau cast #" + cast + " goes through");
                spent.add(ARS_MAX_MANA - arsMana(player));
            }
            c.ok(spent.get(0) > 0 && spent.get(1) > 0 && spent.get(2) > 0 && spent.get(3) == 0.0,
                    "real Ars Nouveau casts spend, spend, spend, then nothing: " + spent);
            c.ok(!OptionalEvents.disabled().contains(ARS), "the Ars Nouveau integration stays enabled");
        }
    }

    private static void leyline(Case c) {
        c.afterSpawnProtection(() -> {
            ServerPlayer player = c.player();
            LegendaryEffects.tickLeyline(player);
            c.ok(!LegendaryEffects.inLeyline(player), "starts inactive");
            c.scenario().afterSpawnProtection(() -> {
                LegendaryEffects.tickLeyline(player);
                c.ok(LegendaryEffects.inLeyline(player), "standing still for 40 ticks opens the leyline");
                c.scenario().near(0.3, LegendaryEffects.leylineMagicDamageBonus(player), "+30% magic damage");
                Cow target = c.toughCow();
                float magicHit = Scenario.strike(target, player.damageSources().indirectMagic(player, player), 10f);
                c.ok(Math.abs(magicHit - 13f) < 0.1f, "a magic hit deals +30% inside the leyline: " + magicHit);

                if (magicLoaded(IRONS)) {
                    BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse("irons_spellbooks:mana_regen")).ifPresent(attribute -> {
                        AttributeInstance instance = player.getAttribute(attribute);
                        c.ok(instance != null && instance.getValue() >= instance.getBaseValue() * 1.99, "Iron's Spells mana regen doubles");
                        List<AttributeModifier> before = List.copyOf(instance.getModifiers());
                        LegendaryEffects.tickLeyline(player);
                        List<AttributeModifier> after = List.copyOf(instance.getModifiers());
                        c.ok(IntStream.range(0, before.size()).allMatch(i -> before.get(i) == after.get(i)),
                                "standing in the circle does not send the bonus again");
                    });
                }
                if (magicLoaded(ARS)) {
                    Event event = (Event) Reflection.construct("com.hollingsworth.arsnouveau.api.event.ManaRegenCalcEvent", player, 10.0);
                    NeoForge.EVENT_BUS.post(event);
                    c.ok(Math.abs((double) Reflection.call(event, "getRegen") - 20.0) < 0.01, "Ars Nouveau mana regen doubles");
                }

                player.setPos(player.getX() + 10.0, player.getY(), player.getZ());
                LegendaryEffects.tickLeyline(player);
                c.ok(!LegendaryEffects.inLeyline(player), "leaving the circle closes the leyline");
                c.ok(LegendaryEffects.leylineMagicDamageBonus(player) == 0.0, "the magic bonus goes away outside");
            });
        });
    }

    private static void manaShield(Case c) {
        Zombie attacker = c.zombie();
        c.afterSpawnProtection(() -> {
            ServerPlayer player = c.player();
            if (magicLoaded(ARS)) {
                emptyIronsMana(player);
                setArsMana(player, 100.0);
                player.setHealth(player.getMaxHealth());
                float taken = c.hurtPlayerBy(attacker, 10f);
                c.ok(Math.abs(taken - 5f) < 0.1f, "with Ars Nouveau mana half of the damage is taken: " + taken);
                c.ok(Math.abs(arsMana(player) - 95.0) < 0.1, "5 Ars Nouveau mana was spent: " + arsMana(player));
            }
            if (magicLoaded(IRONS)) {
                if (magicLoaded(ARS)) {
                    setArsMana(player, 0.0);
                }
                Object magicData = ironsMagicData(player);
                Reflection.call(magicData, "setMana", 100f);
                player.setHealth(player.getMaxHealth());
                float taken = c.hurtPlayerBy(attacker, 10f);
                c.ok(Math.abs(taken - 5f) < 0.1f, "half of the damage is taken: " + taken);
                c.ok(Math.abs((float) Reflection.call(magicData, "getMana") - 95f) < 0.1f, "5 Iron's Spells mana was spent");
                Reflection.call(magicData, "setMana", 3f);
                player.setHealth(player.getMaxHealth());
                float partial = c.hurtPlayerBy(attacker, 10f);
                c.ok(Math.abs(partial - 7f) < 0.1f, "only the available mana absorbs: " + partial);
                c.ok((float) Reflection.call(magicData, "getMana") <= 0.01f, "the mana pool was drained");
                return;
            }
            AtomicReference<Double> pool = new AtomicReference<>(100.0);
            LegendaryEffects.registerManaProvider("legendary_probe", new LegendaryEffects.ManaProvider() {
                @Override
                public double getMana(ServerPlayer target) {
                    return target == player ? pool.get() : 0.0;
                }

                @Override
                public double consumeMana(ServerPlayer target, double amount) {
                    if (target != player || amount <= 0.0) {
                        return 0.0;
                    }
                    double used = Math.min(pool.get(), amount);
                    pool.set(pool.get() - used);
                    return used;
                }
            });
            try {
                player.setHealth(player.getMaxHealth());
                float taken = c.hurtPlayerBy(attacker, 10f);
                c.ok(Math.abs(taken - 5f) < 0.1f, "half of the damage is taken: " + taken);
                c.ok(Math.abs(pool.get() - 95.0) < 0.1, "5 mana was spent: " + pool.get());
                pool.set(3.0);
                player.setHealth(player.getMaxHealth());
                float partial = c.hurtPlayerBy(attacker, 10f);
                c.ok(Math.abs(partial - 7f) < 0.1f, "only the available mana absorbs: " + partial);
                pool.set(100.0);
                c.ok(Float.isNaN(LegendaryEffects.absorbDamageWithMana(player, Float.NaN)), "NaN damage is ignored");
                c.ok(Float.isFinite(LegendaryEffects.absorbDamageWithMana(player, Float.MAX_VALUE)), "huge damage stays finite");
                c.ok(100.0 - pool.get() <= player.getMaxHealth() + 0.01, "mana spent per hit is capped by max health");
            } finally {
                LegendaryEffects.unregisterManaProvider("legendary_probe");
            }
        });
    }

    private static void spellSiphon(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        player.setHealth(10f);
        Cow target = c.toughCow();
        if (magicLoaded(IRONS)) {
            Object spell = Reflection.callStatic("io.redspace.ironsspellbooks.api.registry.SpellRegistry", "getSpell", "irons_spellbooks:magic_missile");
            Object damageSource = Reflection.callStatic("io.redspace.ironsspellbooks.damage.SpellDamageSource", "source", player, spell);
            Event event = (Event) Reflection.construct("io.redspace.ironsspellbooks.api.events.SpellDamageEvent", target, 5f, damageSource);
            NeoForge.EVENT_BUS.post(event);
        } else {
            Triggers.fire(player, Triggers.ON_SPELL_RESOLVE, target);
        }
        c.ok(player.getHealth() >= 13.9f, "a spell that lands heals 2 hearts: " + player.getHealth());
        c.ok(amplifier(player, MobEffects.ABSORPTION) == 1, "grants Absorption II");

        if (magicLoaded(ARS)) {
            player.removeAllEffects();
            setArsMana(player, ARS_MAX_MANA);
            castArsSelfHeal(player);
            c.ok(amplifier(player, MobEffects.ABSORPTION) == 1, "a real Ars Nouveau spell that resolves grants Absorption II");
        }
    }

    private static void twinCast(Case c) {
        c.equip();
        ServerPlayer player = c.player();
        int recasts = 0;
        for (int cast = 0; cast < RECAST_TRIALS; cast++) {
            if (LegendaryEffects.tryStartRecast(player)) {
                recasts++;
                c.ok(LegendaryEffects.isRecasting(player), "the player is marked as recasting");
                c.ok(!LegendaryEffects.tryStartRecast(player), "a recast cannot recast");
                LegendaryEffects.endRecast(player);
            }
        }
        c.ok(recasts >= 10 && recasts <= 80, "about 20% of " + RECAST_TRIALS + " casts repeat, got " + recasts);

        if (magicLoaded(IRONS)) {
            CompiledBuild certain = CompiledBuild.compile(c.scenario().graph(), new PlayerSkillState(),
                    Map.of("test:recast", List.of(new SkillEffect.Special("recast_spell", 1.0, 0.0, 0))));
            EffectEngine.apply(player, certain);
            Object magicData = ironsMagicData(player);
            Reflection.call(magicData, "setMana", 100f);
            Object spell = Reflection.callStatic("io.redspace.ironsspellbooks.api.registry.SpellRegistry", "getSpell", "irons_spellbooks:magic_missile");
            Object school = Reflection.call(spell, "getSchoolType");
            Object castSource = Reflection.staticField("io.redspace.ironsspellbooks.api.spells.CastSource", "SPELLBOOK");
            int before = missiles(c);
            Event event = (Event) Reflection.construct("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent",
                    player, "irons_spellbooks:magic_missile", 1, 20, school, castSource);
            NeoForge.EVENT_BUS.post(event);
            c.ok(missiles(c) > before, "the recast spawned a second magic missile");
            c.ok(Math.abs((float) Reflection.call(magicData, "getMana") - 100f) < 0.01f, "the recast spent no mana");
            c.ok(!OptionalEvents.disabled().contains(IRONS), "the Iron's Spells integration stays enabled");
        }
        if (magicLoaded(ARS)) {
            EffectEngine.apply(player, CompiledBuild.EMPTY);
            float single = arsHealGain(player);
            CompiledBuild certain = CompiledBuild.compile(c.scenario().graph(), new PlayerSkillState(),
                    Map.of("test:recast", List.of(new SkillEffect.Special("recast_spell", 1.0, 0.0, 0))));
            EffectEngine.apply(player, certain);
            float twice = arsHealGain(player);
            c.ok(single > 0f && Math.abs(twice - single * 2f) < 0.6f,
                    "a real Ars Nouveau heal resolves twice with a certain recast: " + single + " -> " + twice);
        }
    }

    private static float arsHealGain(ServerPlayer player) {
        player.setHealth(2f);
        setArsMana(player, ARS_MAX_MANA);
        castArsSelfHeal(player);
        return player.getHealth() - 2f;
    }

    private static int missiles(Case c) {
        return c.scenario().level().getEntitiesOfClass(Entity.class, c.player().getBoundingBox().inflate(16),
                entity -> entity.getType().toString().contains("magic_missile")).size();
    }

    private static void deadeyeMark(Case c) {
        c.equip();
        ServerPlayer ally = c.scenario().blankPlayer();
        Cow target = c.toughCow();
        Arrow headshot = arrowFrom(c, new Vec3(target.getX(), target.getEyeY(), target.getZ()), false);
        shoot(c, headshot, target);
        float allyDamage = Scenario.strike(target, ally.damageSources().playerAttack(ally), BASE_HIT);
        c.ok(Math.abs(allyDamage - BASE_HIT * 1.5f) < 0.05f, "a marked target takes +50% from anyone: " + allyDamage);
    }

    private static void eagleEye(Case c) {
        c.equip();
        Vec3 center = c.scenario().center();
        Zombie far = c.toughZombie();
        c.player().setHealth(10f);
        shoot(c, arrowFrom(c, center.add(FAR_SHOT, 0, 0), true), far);
        c.ok(far.hasEffect(MobEffects.GLOWING), "a full-charge shot from far away makes the target Glow");
        c.ok(amplifier(far, MobEffects.MOVEMENT_SLOWDOWN) == 4, "the target gets Slowness V");
        c.ok(Math.abs(c.player().getHealth() - 14f) < 0.1f, "the shooter heals 2 hearts: " + c.player().getHealth());

        Zombie near = c.toughZombie();
        shoot(c, arrowFrom(c, center.add(NEAR_SHOT, 0, 0), true), near);
        c.ok(!near.hasEffect(MobEffects.GLOWING), "a close shot does nothing");
    }

    private static void frostArrow(Case c) {
        c.equip();
        Vec3 center = c.scenario().center();
        Zombie victim = c.toughZombie();
        Zombie bystander = c.toughZombie();
        bystander.setPos(center.x + 2, center.y, center.z);
        shoot(c, arrowFrom(c, center.add(NEAR_SHOT, 0, 0), true), victim);
        c.ok(amplifier(victim, MobEffects.MOVEMENT_SLOWDOWN) == 3, "the target gets Slowness IV");
        c.ok(amplifier(bystander, MobEffects.MOVEMENT_SLOWDOWN) == 3, "enemies within 4 blocks get Slowness IV");
    }

    private static void huntersRush(Case c) {
        c.equip();
        c.player().setHealth(10f);
        Zombie victim = c.zombie();
        Arrow arrow = arrowFrom(c, c.scenario().center().add(NEAR_SHOT, 0, 0), false);
        victim.hurt(c.scenario().level().damageSources().arrow(arrow, c.player()), 100f);
        c.ok(!victim.isAlive(), "the arrow killed the zombie");
        c.ok(amplifier(c.player(), MobEffects.MOVEMENT_SPEED) == 2, "an arrow kill grants Speed III");
        c.ok(amplifier(c.player(), MobEffects.DAMAGE_BOOST) == 1, "an arrow kill grants Strength II");
        c.ok(Math.abs(c.player().getHealth() - 16f) < 0.1f, "an arrow kill heals 3 hearts: " + c.player().getHealth());
    }

    private static void piercingLight(Case c) {
        c.equip();
        Arrow arrow = arrowFrom(c, c.scenario().center(), false);
        c.ok(arrow.getPierceLevel() >= 100, "arrows pierce everything: " + arrow.getPierceLevel());
        ItemStack inventoryArrows = new ItemStack(Items.ARROW, 5);
        LivingGetProjectileEvent ammo = new LivingGetProjectileEvent(c.player(), new ItemStack(Items.BOW), inventoryArrows);
        NeoForge.EVENT_BUS.post(ammo);
        ammo.getProjectileItemStack().shrink(1);
        c.scenario().same(5, inventoryArrows.getCount(), "shooting does not use up arrows");
    }

    private static void ricochet(Case c) {
        c.equip();
        Vec3 center = c.scenario().center();
        Zombie first = c.zombie();
        Zombie second = c.zombie();
        first.setPos(center.x, center.y, center.z);
        second.setPos(center.x + 5.0, center.y, center.z);
        first.setHealth(1f);
        Arrow arrow = arrowFrom(c, first.getEyePosition(), false);
        first.hurt(c.scenario().level().damageSources().arrow(arrow, c.player()), 20f);
        c.ok(!first.isAlive(), "the first zombie died");
        List<Arrow> bounced = c.scenario().level().getEntitiesOfClass(Arrow.class, first.getBoundingBox().inflate(12.0),
                candidate -> candidate != arrow && candidate.getOwner() == c.player());
        c.ok(!bounced.isEmpty(), "a new arrow flew toward the next enemy");
        bounced.forEach(c.scenario()::track);
        c.scenario().same(1, bounced.get(0).getPersistentData().getInt("celestialskilltree_ricochet"), "the bounce was counted");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void everyLegendaryHasATest(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            Set<String> inCatalog = new TreeSet<>();
            catalog.legendaries().keySet().forEach(id -> inCatalog.add(id.substring(ID_PREFIX.length())));
            scenario.same(48, inCatalog.size(), "the catalog has 48 legendaries");
            scenario.same(inCatalog, new TreeSet<>(CASES.keySet()), "every legendary in the catalog has a test case");
            long testMethods = Arrays.stream(AllLegendariesGameTests.class.getDeclaredMethods())
                    .filter(AllLegendariesGameTests::isLegendaryTest).count();
            scenario.same(CASES.size(), testMethods, "every test case has its own game test");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void magicModsAreLoadedWhenRequired(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            if (!Boolean.getBoolean(MAGIC_REQUIRED_PROPERTY)) {
                return;
            }
            scenario.check(magicLoaded(IRONS), "Iron's Spells 'n Spellbooks is loaded in the magic run");
            scenario.check(magicLoaded(ARS), "Ars Nouveau is loaded in the magic run");
        });
    }

    private static boolean isLegendaryTest(Method method) {
        return method.isAnnotationPresent(GameTest.class)
                && !Set.of("everyLegendaryHasATest", "magicModsAreLoadedWhenRequired").contains(method.getName());
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void arcanistAlchemistsWard(GameTestHelper helper) {
        run(helper, "arcanist/alchemists_ward");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void arcanistCleansingDraught(GameTestHelper helper) {
        run(helper, "arcanist/cleansing_draught");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void arcanistDoubleDose(GameTestHelper helper) {
        run(helper, "arcanist/double_dose");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void arcanistPerpetualBrew(GameTestHelper helper) {
        run(helper, "arcanist/perpetual_brew");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void arcanistPhilosophersDraught(GameTestHelper helper) {
        run(helper, "arcanist/philosophers_draught");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void arcanistPotionMaster(GameTestHelper helper) {
        run(helper, "arcanist/potion_master");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void artificerDeepDelver(GameTestHelper helper) {
        run(helper, "artificer/deep_delver");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void artificerMinersFortune(GameTestHelper helper) {
        run(helper, "artificer/miners_fortune");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void artificerOverdrive(GameTestHelper helper) {
        run(helper, "artificer/overdrive");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void artificerRepairSpark(GameTestHelper helper) {
        run(helper, "artificer/repair_spark");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void artificerTreasureSense(GameTestHelper helper) {
        run(helper, "artificer/treasure_sense");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void artificerUnbreakable(GameTestHelper helper) {
        run(helper, "artificer/unbreakable");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void berserkerBloodlust(GameTestHelper helper) {
        run(helper, "berserker/bloodlust");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void berserkerBoilingBlood(GameTestHelper helper) {
        run(helper, "berserker/boiling_blood");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void berserkerExecutioner(GameTestHelper helper) {
        run(helper, "berserker/executioner");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void berserkerPainFeeds(GameTestHelper helper) {
        run(helper, "berserker/pain_feeds");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void berserkerRageBurst(GameTestHelper helper) {
        run(helper, "berserker/rage_burst");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void berserkerUndyingRage(GameTestHelper helper) {
        run(helper, "berserker/undying_rage");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void colonistBoundPack(GameTestHelper helper) {
        run(helper, "colonist/bound_pack");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void colonistFisherKing(GameTestHelper helper) {
        run(helper, "colonist/fisher_king");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void colonistGaiasStep(GameTestHelper helper) {
        run(helper, "colonist/gaias_step");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void colonistHeartyMeals(GameTestHelper helper) {
        run(helper, "colonist/hearty_meals");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void colonistMasterChef(GameTestHelper helper) {
        run(helper, "colonist/master_chef");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void colonistTwinBirths(GameTestHelper helper) {
        run(helper, "colonist/twin_births");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void duelistBladeDancer(GameTestHelper helper) {
        run(helper, "duelist/blade_dancer");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void duelistDanceOfBlades(GameTestHelper helper) {
        run(helper, "duelist/dance_of_blades");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void duelistFinalFlourish(GameTestHelper helper) {
        run(helper, "duelist/final_flourish");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void duelistFirstBlood(GameTestHelper helper) {
        run(helper, "duelist/first_blood");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void duelistMomentum(GameTestHelper helper) {
        run(helper, "duelist/momentum");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void duelistRiposte(GameTestHelper helper) {
        run(helper, "duelist/riposte");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void guardianFortress(GameTestHelper helper) {
        run(helper, "guardian/fortress");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void guardianIronWill(GameTestHelper helper) {
        run(helper, "guardian/iron_will");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void guardianLastBastion(GameTestHelper helper) {
        run(helper, "guardian/last_bastion");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void guardianShieldWall(GameTestHelper helper) {
        run(helper, "guardian/shield_wall");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void guardianStarThorns(GameTestHelper helper) {
        run(helper, "guardian/star_thorns");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void guardianTauntingPresence(GameTestHelper helper) {
        run(helper, "guardian/taunting_presence");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void mageArcaneSurge(GameTestHelper helper) {
        run(helper, "mage/arcane_surge");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void mageEndlessWell(GameTestHelper helper) {
        run(helper, "mage/endless_well");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void mageLeyline(GameTestHelper helper) {
        run(helper, "mage/leyline");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void mageManaShield(GameTestHelper helper) {
        run(helper, "mage/mana_shield");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void mageSpellSiphon(GameTestHelper helper) {
        run(helper, "mage/spell_siphon");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void mageTwinCast(GameTestHelper helper) {
        run(helper, "mage/twin_cast");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void marksmanDeadeyeMark(GameTestHelper helper) {
        run(helper, "marksman/deadeye_mark");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void marksmanEagleEye(GameTestHelper helper) {
        run(helper, "marksman/eagle_eye");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void marksmanFrostArrow(GameTestHelper helper) {
        run(helper, "marksman/frost_arrow");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void marksmanHuntersRush(GameTestHelper helper) {
        run(helper, "marksman/hunters_rush");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void marksmanPiercingLight(GameTestHelper helper) {
        run(helper, "marksman/piercing_light");
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = TICKS)
    public static void marksmanRicochet(GameTestHelper helper) {
        run(helper, "marksman/ricochet");
    }
}
