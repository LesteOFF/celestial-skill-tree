package dev.lesteoff.celestialskilltree.qa;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.SeedTrees;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.PetInheritance;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.gametest.Scenario;
import dev.lesteoff.celestialskilltree.generation.LegendaryDefinition;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingGetProjectileEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class LegendaryDemo {
    private static final String TAG = "legendary_demo";
    private static final String ID_PREFIX = "celestialskilltree:";
    private static final String IRONS = "irons_spellbooks";
    private static final double PROP_DISTANCE = 4.0;
    private static final double SIDE_GAP = 1.6;
    private static final double FAR_SHOT = 45.0;
    private static final double CLEANUP_RADIUS = 80.0;
    private static final float VIEW_PITCH = 12f;
    private static final float TOUGH_HEALTH = 500f;
    private static final int FOREVER = 99_999;
    private static final float BASE_HIT = 4f;
    private static final double SKY_HEIGHT = 100.0;

    private record Demo(Consumer<Stage> props, Consumer<Stage> act) {
    }

    private static final Map<String, Demo> DEMOS = new LinkedHashMap<>();

    static {
        DEMOS.put("berserker/boiling_blood", new Demo(LegendaryDemo::boilingBloodProps, LegendaryDemo::boilingBloodAct));
        DEMOS.put("berserker/executioner", new Demo(LegendaryDemo::executionerProps, LegendaryDemo::executionerAct));
        DEMOS.put("duelist/first_blood", new Demo(LegendaryDemo::twoCowsProps, LegendaryDemo::firstBloodAct));
        DEMOS.put("duelist/momentum", new Demo(LegendaryDemo::oneCowProps, LegendaryDemo::momentumAct));
        DEMOS.put("guardian/last_bastion", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::lastBastionAct));
        DEMOS.put("marksman/eagle_eye", new Demo(LegendaryDemo::oneZombieProps, LegendaryDemo::eagleEyeAct));
        DEMOS.put("marksman/frost_arrow", new Demo(LegendaryDemo::threeZombiesProps, LegendaryDemo::frostArrowAct));
        DEMOS.put("marksman/ricochet", new Demo(LegendaryDemo::twoZombiesProps, LegendaryDemo::ricochetAct));
        DEMOS.put("marksman/deadeye_mark", new Demo(LegendaryDemo::oneCowProps, LegendaryDemo::deadeyeMarkAct));
        DEMOS.put("marksman/hunters_rush", new Demo(LegendaryDemo::oneZombieProps, LegendaryDemo::huntersRushAct));
        DEMOS.put("mage/leyline", new Demo(LegendaryDemo::oneCowProps, LegendaryDemo::leylineAct));
        DEMOS.put("mage/mana_shield", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::manaShieldAct));
        DEMOS.put("mage/twin_cast", new Demo(LegendaryDemo::twinCastProps, LegendaryDemo::twinCastAct));
        DEMOS.put("mage/endless_well", new Demo(stage -> { }, LegendaryDemo::endlessWellAct));
        DEMOS.put("arcanist/double_dose", new Demo(stage -> { }, LegendaryDemo::doubleDoseAct));
        DEMOS.put("arcanist/perpetual_brew", new Demo(stage -> { }, LegendaryDemo::perpetualBrewAct));
        DEMOS.put("arcanist/cleansing_draught", new Demo(LegendaryDemo::cleansingProps, LegendaryDemo::cleansingAct));
        DEMOS.put("arcanist/alchemists_ward", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::alchemistsWardAct));
        DEMOS.put("guardian/fortress", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::fortressAct));
        DEMOS.put("arcanist/philosophers_draught", new Demo(stage -> { }, LegendaryDemo::philosophersDraughtAct));
        DEMOS.put("arcanist/potion_master", new Demo(stage -> { }, LegendaryDemo::potionMasterAct));
        DEMOS.put("artificer/deep_delver", new Demo(stage -> { }, LegendaryDemo::deepDelverAct));
        DEMOS.put("artificer/miners_fortune", new Demo(stage -> { }, LegendaryDemo::minersFortuneAct));
        DEMOS.put("artificer/overdrive", new Demo(stage -> { }, LegendaryDemo::overdriveAct));
        DEMOS.put("artificer/repair_spark", new Demo(LegendaryDemo::oneCowProps, LegendaryDemo::repairSparkAct));
        DEMOS.put("artificer/treasure_sense", new Demo(stage -> { }, LegendaryDemo::treasureSenseAct));
        DEMOS.put("artificer/unbreakable", new Demo(stage -> { }, LegendaryDemo::unbreakableAct));
        DEMOS.put("berserker/bloodlust", new Demo(LegendaryDemo::oneCowProps, LegendaryDemo::bloodlustAct));
        DEMOS.put("berserker/pain_feeds", new Demo(stage -> { }, LegendaryDemo::painFeedsAct));
        DEMOS.put("berserker/rage_burst", new Demo(LegendaryDemo::twoZombiesProps, LegendaryDemo::rageBurstAct));
        DEMOS.put("berserker/undying_rage", new Demo(LegendaryDemo::twoCowsProps, LegendaryDemo::undyingRageAct));
        DEMOS.put("colonist/bound_pack", new Demo(LegendaryDemo::boundPackProps, LegendaryDemo::boundPackAct));
        DEMOS.put("colonist/fisher_king", new Demo(stage -> { }, LegendaryDemo::fisherKingAct));
        DEMOS.put("colonist/gaias_step", new Demo(LegendaryDemo::wheatProps, LegendaryDemo::gaiasStepAct));
        DEMOS.put("colonist/hearty_meals", new Demo(stage -> { }, LegendaryDemo::heartyMealsAct));
        DEMOS.put("colonist/master_chef", new Demo(stage -> { }, LegendaryDemo::masterChefAct));
        DEMOS.put("colonist/twin_births", new Demo(LegendaryDemo::breedingProps, LegendaryDemo::twinBirthsAct));
        DEMOS.put("duelist/blade_dancer", new Demo(LegendaryDemo::oneZombieProps, LegendaryDemo::bladeDancerAct));
        DEMOS.put("duelist/dance_of_blades", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::danceOfBladesAct));
        DEMOS.put("duelist/final_flourish", new Demo(LegendaryDemo::oneZombieProps, LegendaryDemo::finalFlourishAct));
        DEMOS.put("duelist/riposte", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::riposteAct));
        DEMOS.put("guardian/iron_will", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::ironWillAct));
        DEMOS.put("guardian/shield_wall", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::shieldWallAct));
        DEMOS.put("guardian/star_thorns", new Demo(LegendaryDemo::attackerProps, LegendaryDemo::starThornsAct));
        DEMOS.put("guardian/taunting_presence", new Demo(LegendaryDemo::tauntProps, LegendaryDemo::tauntingPresenceAct));
        DEMOS.put("mage/arcane_surge", new Demo(stage -> { }, LegendaryDemo::arcaneSurgeAct));
        DEMOS.put("mage/spell_siphon", new Demo(LegendaryDemo::oneCowProps, LegendaryDemo::spellSiphonAct));
        DEMOS.put("marksman/piercing_light", new Demo(stage -> { }, LegendaryDemo::piercingLightAct));
    }

    private LegendaryDemo() {
    }

    public static List<String> paths() {
        List<String> only = List.of(System.getProperty("celestialskilltree.legendary", "").split(",")).stream()
                .map(String::trim).filter(path -> !path.isEmpty()).toList();
        return DEMOS.keySet().stream().filter(path -> only.isEmpty() || only.contains(path)).toList();
    }

    private static final class Stage {
        private final ServerPlayer player;
        private final String path;
        private final List<Entity> props = new ArrayList<>();

        Stage(ServerPlayer player, String path) {
            this.player = player;
            this.path = path;
        }

        ServerLevel level() {
            return player.serverLevel();
        }

        void say(String text) {
            player.sendSystemMessage(Component.literal("[" + path + "] " + text));
        }

        void equip(List<SkillEffect> effects) {
            CompiledBuild build = CompiledBuild.compile(SkillTreeManager.graph().orElseThrow(), new PlayerSkillState(),
                    Map.of(ID_PREFIX + path, effects));
            EffectEngine.apply(player, build);
        }

        void equipWith(String extraKey, List<SkillEffect> extra) {
            LegendaryDefinition definition = SeedTrees.catalog(player.server, mod -> true).legendaries().get(ID_PREFIX + path);
            CompiledBuild build = CompiledBuild.compile(SkillTreeManager.graph().orElseThrow(), new PlayerSkillState(),
                    Map.of(ID_PREFIX + path, definition.skill().effects(), extraKey, extra));
            EffectEngine.apply(player, build);
        }

        void equipLegendary() {
            LegendaryDefinition definition = SeedTrees.catalog(player.server, mod -> true).legendaries().get(ID_PREFIX + path);
            equip(definition.skill().effects());
        }

        Vec3 spot(double side, double distance) {
            Vec3 look = player.getLookAngle();
            Vec3 forward = new Vec3(look.x, 0, look.z);
            forward = forward.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : forward.normalize();
            Vec3 right = new Vec3(-forward.z, 0, forward.x);
            return player.position().add(forward.scale(distance)).add(right.scale(side));
        }

        <E extends Entity> E prop(EntityType<E> type, double side, double distance) {
            E entity = type.create(level());
            Vec3 at = spot(side, distance);
            entity.moveTo(at.x, at.y, at.z, player.getYRot() + 180f, 0f);
            entity.addTag(TAG);
            if (entity instanceof Mob mob) {
                mob.setNoAi(true);
                mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, FOREVER, 0, true, false));
            }
            level().addFreshEntity(entity);
            props.add(entity);
            return entity;
        }

        <E extends Mob> E tough(E mob) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TOUGH_HEALTH);
            mob.setHealth(TOUGH_HEALTH);
            return mob;
        }

        float hit(LivingEntity victim, float amount) {
            victim.invulnerableTime = 0;
            float before = victim.getHealth();
            victim.hurt(player.damageSources().playerAttack(player), amount);
            return before - victim.getHealth();
        }

        float magicHit(LivingEntity victim, float amount) {
            victim.invulnerableTime = 0;
            float before = victim.getHealth();
            victim.hurt(player.damageSources().indirectMagic(player, player), amount);
            return before - victim.getHealth();
        }

        float hurtPlayer(LivingEntity attacker, float amount) {
            player.invulnerableTime = 0;
            float before = player.getHealth();
            player.hurt(attacker.damageSources().mobAttack(attacker), amount);
            return before - player.getHealth();
        }

        Arrow arrow(Vec3 origin, boolean fullCharge) {
            Arrow arrow = new Arrow(level(), player);
            arrow.setPos(origin);
            arrow.setCritArrow(fullCharge);
            arrow.addTag(TAG);
            level().addFreshEntity(arrow);
            return arrow;
        }

        float shoot(Arrow arrow, LivingEntity victim, float amount) {
            victim.invulnerableTime = 0;
            float before = victim.getHealth();
            victim.hurt(level().damageSources().arrow(arrow, player), amount);
            return before - victim.getHealth();
        }

        String effects(LivingEntity entity) {
            String list = entity.getActiveEffects().stream()
                    .filter(effect -> !effect.isAmbient())
                    .map(effect -> effect.getEffect().getDisplayName().getString() + " " + (effect.getAmplifier() + 1)
                            + (effect.isInfiniteDuration() ? " (infinite)" : ""))
                    .collect(Collectors.joining(", "));
            return list.isEmpty() ? "no effects" : list;
        }

        void breakStone() {
            MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level(), player.blockPosition().below(), Blocks.STONE.defaultBlockState(), player));
        }

        void fish() {
            FishingHook hook = new FishingHook(player, level(), 0, 0);
            MinecraftForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook));
        }

        void eat(ItemStack meal) {
            MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Start(player, meal, 32));
            MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, meal, 0, ItemStack.EMPTY));
        }

        void drink(ItemStack potion) {
            PotionUtils.getMobEffects(potion).forEach(effect -> {
                if (effect.getEffect().isInstantenous()) {
                    effect.getEffect().applyInstantenousEffect(player, player, player, effect.getAmplifier(), 1.0);
                } else {
                    player.addEffect(new MobEffectInstance(effect));
                }
            });
            MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, potion, 0, new ItemStack(Items.GLASS_BOTTLE)));
        }
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("legendaryqa")
                .then(Commands.literal("setup").then(Commands.argument("id", StringArgumentType.greedyString())
                        .executes(context -> run(context, true))))
                .then(Commands.literal("act").then(Commands.argument("id", StringArgumentType.greedyString())
                        .executes(context -> run(context, false)))));
    }

    private static int run(CommandContext<CommandSourceStack> context, boolean setup) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        String path = StringArgumentType.getString(context, "id");
        Demo demo = DEMOS.get(path);
        if (demo == null) {
            context.getSource().sendFailure(Component.literal("no demo for " + path));
            return 0;
        }
        Stage stage = new Stage(player, path);
        if (setup) {
            reset(stage);
            stage.equipLegendary();
            demo.props().accept(stage);
            stage.say("equipped");
        } else {
            adopt(stage);
            demo.act().accept(stage);
        }
        return 1;
    }

    private static void reset(Stage stage) {
        ServerPlayer player = stage.player;
        player.setGameMode(GameType.SURVIVAL);
        Scenario.ignoreConfigFileChanges(player.server);
        ServerConfig.ATTUNEMENT_ENABLED.set(false);
        player.server.setDifficulty(Difficulty.NORMAL, true);
        stage.level().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, player.server);
        stage.level().getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(CLEANUP_RADIUS),
                entity -> entity instanceof Enemy && !entity.getTags().contains(TAG)).forEach(Entity::discard);
        stage.level().getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(CLEANUP_RADIUS),
                entity -> entity.getTags().contains(TAG) || (entity instanceof Arrow arrow && arrow.getOwner() == player)).forEach(Entity::discard);
        player.removeAllEffects();
        player.setAbsorptionAmount(0f);
        player.setHealth(player.getMaxHealth());
        player.getAttribute(ModAttributes.DODGE_CHANCE.get()).setBaseValue(0.0);
        player.setSprinting(false);
        player.setShiftKeyDown(false);
        player.getInventory().clearContent();
        ModAttachments.cooldowns(player).clear();
        LegendaryEffects.forget(player.getUUID());
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), VIEW_PITCH);
    }

    private static void adopt(Stage stage) {
        stage.level().getEntitiesOfClass(Entity.class, stage.player.getBoundingBox().inflate(CLEANUP_RADIUS),
                entity -> entity.getTags().contains(TAG) && !(entity instanceof Arrow)).stream()
                .sorted(Comparator.comparingInt(Entity::getId)).forEach(stage.props::add);
    }

    private static <E extends Entity> E first(Stage stage, Class<E> type, int index) {
        return stage.props.stream().filter(type::isInstance).map(type::cast).skip(index).findFirst().orElseThrow();
    }

    private static boolean irons() {
        return ModList.get().isLoaded(IRONS);
    }

    private static Object ironsMagic(ServerPlayer player) {
        return Reflection.callStatic("io.redspace.ironsspellbooks.api.magic.MagicData", "getPlayerMagicData", player);
    }

    private static Event ironsCast(ServerPlayer player, int cost) {
        Object spell = Reflection.callStatic("io.redspace.ironsspellbooks.api.registry.SpellRegistry", "getSpell", "irons_spellbooks:magic_missile");
        Object school = Reflection.call(spell, "getSchoolType");
        Object source = Reflection.staticField("io.redspace.ironsspellbooks.api.spells.CastSource", "SPELLBOOK");
        return (Event) Reflection.construct("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent",
                player, "irons_spellbooks:magic_missile", 1, cost, school, source);
    }

    private static void oneCowProps(Stage stage) {
        stage.tough(stage.prop(EntityType.COW, 0, PROP_DISTANCE));
    }

    private static void twoCowsProps(Stage stage) {
        stage.tough(stage.prop(EntityType.COW, -SIDE_GAP, PROP_DISTANCE));
        stage.tough(stage.prop(EntityType.COW, SIDE_GAP, PROP_DISTANCE));
    }

    private static void oneZombieProps(Stage stage) {
        stage.tough(stage.prop(EntityType.ZOMBIE, 0, PROP_DISTANCE));
    }

    private static void twoZombiesProps(Stage stage) {
        stage.prop(EntityType.ZOMBIE, -SIDE_GAP, PROP_DISTANCE);
        stage.prop(EntityType.ZOMBIE, SIDE_GAP, PROP_DISTANCE);
    }

    private static void threeZombiesProps(Stage stage) {
        stage.tough(stage.prop(EntityType.ZOMBIE, 0, PROP_DISTANCE));
        stage.tough(stage.prop(EntityType.ZOMBIE, -SIDE_GAP, PROP_DISTANCE));
        stage.tough(stage.prop(EntityType.ZOMBIE, SIDE_GAP, PROP_DISTANCE));
    }

    private static void attackerProps(Stage stage) {
        stage.tough(stage.prop(EntityType.ZOMBIE, 0, PROP_DISTANCE));
    }

    private static void boilingBloodProps(Stage stage) {
        stage.tough(stage.prop(EntityType.COW, -SIDE_GAP, PROP_DISTANCE));
        stage.tough(stage.prop(EntityType.ZOMBIE, SIDE_GAP, PROP_DISTANCE));
    }

    private static void boilingBloodAct(Stage stage) {
        Cow cow = first(stage, Cow.class, 0);
        Zombie attacker = first(stage, Zombie.class, 0);
        float taken = stage.hurtPlayer(attacker, 6f);
        float boosted = stage.hit(cow, BASE_HIT);
        float after = stage.hit(cow, BASE_HIT);
        stage.say("took " + taken + " damage; next hit " + BASE_HIT + " dealt " + boosted + "; the one after dealt " + after);
    }

    private static void executionerProps(Stage stage) {
        Zombie weak = stage.prop(EntityType.ZOMBIE, 0, PROP_DISTANCE);
        weak.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        weak.setHealth(10f);
    }

    private static void executionerAct(Stage stage) {
        Zombie weak = first(stage, Zombie.class, 0);
        stage.hit(weak, 1f);
        stage.say("hit a zombie at 10/100 health for 1 damage -> " + (weak.isAlive() ? "survived" : "executed"));
    }

    private static void firstBloodAct(Stage stage) {
        Cow a = first(stage, Cow.class, 0);
        Cow b = first(stage, Cow.class, 1);
        float one = stage.hit(a, BASE_HIT);
        float two = stage.hit(a, BASE_HIT);
        float three = stage.hit(b, BASE_HIT);
        stage.say("cow A: " + one + " then " + two + "; cow B first hit: " + three);
    }

    private static void momentumAct(Stage stage) {
        Cow cow = first(stage, Cow.class, 0);
        List<String> hits = new ArrayList<>();
        for (int hit = 0; hit < 8; hit++) {
            hits.add(String.valueOf(stage.hit(cow, BASE_HIT)));
        }
        stage.say("8 hits in a row: " + String.join(", ", hits));
    }

    private static void lastBastionAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        stage.player.setHealth(5f);
        stage.hurtPlayer(attacker, 100f);
        stage.say("took a 100 damage blow at 5 health -> " + (stage.player.isAlive() ? "alive with " + stage.player.getHealth() + " health" : "dead")
                + "; " + stage.effects(stage.player));
    }

    private static void eagleEyeAct(Stage stage) {
        Zombie target = first(stage, Zombie.class, 0);
        stage.player.setHealth(10f);
        Arrow arrow = stage.arrow(stage.spot(0, FAR_SHOT).add(0, 1, 0), true);
        stage.shoot(arrow, target, BASE_HIT);
        stage.say("full-charge shot from " + (int) FAR_SHOT + " blocks away: target has " + stage.effects(target)
                + "; shooter health " + stage.player.getHealth());
    }

    private static void frostArrowAct(Stage stage) {
        Zombie target = first(stage, Zombie.class, 0);
        Arrow arrow = stage.arrow(stage.spot(0, PROP_DISTANCE + 8), true);
        stage.shoot(arrow, target, BASE_HIT);
        stage.say("full-charge hit on the middle zombie: " + stage.props.stream().filter(Zombie.class::isInstance)
                .map(zombie -> stage.effects((Zombie) zombie)).collect(Collectors.joining(" | ")));
    }

    private static void ricochetAct(Stage stage) {
        Zombie first = first(stage, Zombie.class, 0);
        first.setHealth(1f);
        Arrow arrow = stage.arrow(first.getEyePosition(), false);
        stage.shoot(arrow, first, 20f);
        long bounced = stage.level().getEntitiesOfClass(Arrow.class, first.getBoundingBox().inflate(12.0),
                candidate -> candidate != arrow && candidate.getOwner() == stage.player).size();
        stage.say("killed one zombie with an arrow; " + bounced + " new arrow(s) flew to the other");
    }

    private static void deadeyeMarkAct(Stage stage) {
        Cow cow = first(stage, Cow.class, 0);
        Arrow headshot = stage.arrow(new Vec3(cow.getX(), cow.getEyeY(), cow.getZ()), false);
        float shot = stage.shoot(headshot, cow, BASE_HIT);
        float marked = stage.hit(cow, BASE_HIT);
        stage.say("headshot dealt " + shot + "; the next hit of " + BASE_HIT + " dealt " + marked);
    }

    private static void huntersRushAct(Stage stage) {
        Zombie victim = first(stage, Zombie.class, 0);
        victim.setHealth(1f);
        stage.player.setHealth(10f);
        stage.shoot(stage.arrow(stage.spot(0, PROP_DISTANCE + 6), false), victim, 20f);
        stage.say("arrow kill -> " + (victim.isAlive() ? "target survived" : "target died") + "; " + stage.effects(stage.player)
                + "; health " + stage.player.getHealth());
    }

    private static void leylineAct(Stage stage) {
        Cow cow = first(stage, Cow.class, 0);
        LegendaryEffects.tickLeyline(stage.player);
        boolean active = LegendaryEffects.inLeyline(stage.player);
        float magic = stage.magicHit(cow, 10f);
        stage.say("leyline " + (active ? "active" : "inactive") + "; a 10 damage magic hit dealt " + magic);
    }

    private static void manaShieldAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        if (!irons()) {
            stage.say("needs Iron's Spells 'n Spellbooks loaded to show mana");
            return;
        }
        Object magic = ironsMagic(stage.player);
        Reflection.call(magic, "setMana", 100f);
        float taken = stage.hurtPlayer(attacker, 10f);
        stage.say("10 damage blow: took " + taken + "; mana " + Reflection.call(magic, "getMana") + "/100");
    }

    private static void twinCastProps(Stage stage) {
        stage.equip(List.of(new SkillEffect.Special("recast_spell", 1.0, 0.0, 0)));
    }

    private static void twinCastAct(Stage stage) {
        if (!irons()) {
            stage.say("needs Iron's Spells 'n Spellbooks loaded to cast");
            return;
        }
        Object magic = ironsMagic(stage.player);
        Reflection.call(magic, "setMana", 100f);
        int before = missiles(stage);
        MinecraftForge.EVENT_BUS.post(ironsCast(stage.player, 20));
        stage.say("cast Magic Missile once with a certain recast: missiles " + before + " -> " + missiles(stage)
                + "; mana " + Reflection.call(magic, "getMana"));
    }

    private static int missiles(Stage stage) {
        return stage.level().getEntitiesOfClass(Entity.class, stage.player.getBoundingBox().inflate(16),
                entity -> entity.getType().toString().contains("magic_missile")).size();
    }

    private static void endlessWellAct(Stage stage) {
        if (!irons()) {
            List<Boolean> refunds = new ArrayList<>();
            for (int cast = 0; cast < 5; cast++) {
                refunds.add(LegendaryEffects.shouldRefundMana(stage.player));
            }
            stage.say("5 casts, free or not: " + refunds);
            return;
        }
        List<Object> costs = new ArrayList<>();
        for (int cast = 0; cast < 5; cast++) {
            Event event = ironsCast(stage.player, 40);
            MinecraftForge.EVENT_BUS.post(event);
            costs.add(Reflection.call(event, "getManaCost"));
        }
        stage.say("5 Magic Missile casts at 40 mana each cost: " + costs);
    }

    private static void doubleDoseAct(Stage stage) {
        stage.drink(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRENGTH));
        stage.say("drank Strength I -> " + stage.effects(stage.player));
    }

    private static void perpetualBrewAct(Stage stage) {
        stage.drink(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.SWIFTNESS));
        stage.say("drank Swiftness -> " + stage.effects(stage.player));
    }

    private static void cleansingProps(Stage stage) {
        stage.player.addEffect(new MobEffectInstance(MobEffects.POISON, 600, 0));
        stage.player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 1));
        stage.player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
    }

    private static void cleansingAct(Stage stage) {
        stage.drink(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.SWIFTNESS));
        stage.say("drank a potion while poisoned, slowed and weak -> " + stage.effects(stage.player));
    }

    private static void alchemistsWardAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        float taken = stage.hurtPlayer(attacker, 16f);
        stage.say("took " + taken + " damage, health " + stage.player.getHealth() + " -> " + stage.effects(stage.player));
    }

    private static void fortressAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        float standing = stage.hurtPlayer(attacker, 10f);
        stage.player.setHealth(stage.player.getMaxHealth());
        stage.player.setShiftKeyDown(true);
        EffectEngine.updateConditionals(stage.player);
        float sneaking = stage.hurtPlayer(attacker, 10f);
        stage.say("10 damage blow: standing took " + standing + ", sneaking took " + sneaking + "; " + stage.effects(stage.player));
    }

    private static void philosophersDraughtAct(Stage stage) {
        stage.player.setHealth(4f);
        stage.drink(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.SWIFTNESS));
        stage.say("drank a potion at 4 health -> health " + stage.player.getHealth() + "/" + stage.player.getMaxHealth());
    }

    private static void potionMasterAct(Stage stage) {
        stage.drink(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRENGTH));
        stage.say("drank Strength -> " + stage.effects(stage.player));
    }

    private static void deepDelverAct(Stage stage) {
        ServerPlayer player = stage.player;
        Vec3 home = player.position();
        player.setPos(home.x, SKY_HEIGHT, home.z);
        EffectEngine.updateConditionals(player);
        double surface = EffectEngine.attributeValue(player, ModAttributes.MINING_SPEED);
        player.setPos(home.x, home.y, home.z);
        EffectEngine.updateConditionals(player);
        double underground = EffectEngine.attributeValue(player, ModAttributes.MINING_SPEED);
        stage.say("mining speed bonus on the surface " + surface + ", below Y 0 " + underground + "; Night Vision "
                + player.hasEffect(MobEffects.NIGHT_VISION));
    }

    private static void minersFortuneAct(Stage stage) {
        stage.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        int before = stage.player.totalExperience;
        stage.breakStone();
        stage.say("broke a block: +" + (stage.player.totalExperience - before) + " experience; " + stage.effects(stage.player));
    }

    private static void overdriveAct(Stage stage) {
        ServerPlayer player = stage.player;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        BlockPos pos = player.blockPosition().below();
        BlockState stone = Blocks.STONE.defaultBlockState();
        PlayerEvent.BreakSpeed before = new PlayerEvent.BreakSpeed(player, stone, 8f, pos);
        MinecraftForge.EVENT_BUS.post(before);
        for (int count = 0; count < 20; count++) {
            stage.breakStone();
        }
        PlayerEvent.BreakSpeed after = new PlayerEvent.BreakSpeed(player, stone, 8f, pos);
        MinecraftForge.EVENT_BUS.post(after);
        stage.say("20 blocks in a row: Overdrive " + LegendaryEffects.hasOverdrive(player) + ", mining speed "
                + before.getNewSpeed() + " -> " + after.getNewSpeed());
    }

    private static void repairSparkAct(Stage stage) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(200);
        stage.player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        Cow cow = first(stage, Cow.class, 0);
        cow.setHealth(1f);
        stage.hit(cow, 20f);
        stage.say("killed a cow: sword damage 200 -> " + sword.getDamageValue() + " (of " + sword.getMaxDamage() + ")");
    }

    private static void treasureSenseAct(Stage stage) {
        stage.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        int beforeBreak = stage.player.totalExperience;
        stage.breakStone();
        int fromBlock = stage.player.totalExperience - beforeBreak;
        int beforeFish = stage.player.totalExperience;
        stage.fish();
        stage.say("breaking a block: +" + fromBlock + " experience; fishing: +" + (stage.player.totalExperience - beforeFish)
                + " experience; " + stage.effects(stage.player));
    }

    private static void unbreakableAct(Stage stage) {
        ServerPlayer player = stage.player;
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        pickaxe.hurtAndBreak(25, player, broken -> { });
        stage.say("used a pickaxe 25 times: durability lost " + pickaxe.getDamageValue());
    }

    private static void bloodlustAct(Stage stage) {
        Cow cow = first(stage, Cow.class, 0);
        cow.setHealth(1f);
        stage.hit(cow, 20f);
        stage.say("killed a cow -> " + stage.effects(stage.player));
    }

    private static void painFeedsAct(Stage stage) {
        ServerPlayer player = stage.player;
        player.setHealth(player.getMaxHealth());
        LegendaryEffects.syncPlayer(player);
        double full = player.getAttributeValue(Attributes.ATTACK_SPEED);
        player.setHealth(player.getMaxHealth() - 10f);
        LegendaryEffects.syncPlayer(player);
        stage.say("attack speed at full health " + full + ", with 5 hearts missing " + player.getAttributeValue(Attributes.ATTACK_SPEED));
    }

    private static void rageBurstAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        Zombie bystander = first(stage, Zombie.class, 1);
        float before = bystander.getHealth();
        stage.hurtPlayer(attacker, 16f);
        stage.say("dropped under 30% health: the other zombie lost " + (before - bystander.getHealth()) + " health; "
                + stage.effects(stage.player));
    }

    private static void undyingRageAct(Stage stage) {
        ServerPlayer player = stage.player;
        Cow first = first(stage, Cow.class, 0);
        Cow second = first(stage, Cow.class, 1);
        player.setHealth(10f);
        first.setHealth(1f);
        stage.hit(first, 20f);
        float healthy = player.getHealth();
        player.setHealth(4f);
        second.setHealth(1f);
        stage.hit(second, 20f);
        stage.say("kill at 10 health -> " + healthy + "; kill at 4 health -> " + player.getHealth());
    }

    private static void boundPackProps(Stage stage) {
        Wolf wolf = stage.prop(EntityType.WOLF, 0, PROP_DISTANCE);
        wolf.tame(stage.player);
        stage.equipWith("test:combat_stats", List.of(
                new SkillEffect.Attribute("minecraft:generic.attack_damage", "add_value", 10.0),
                new SkillEffect.Attribute("minecraft:generic.max_health", "add_value", 20.0)));
    }

    private static void boundPackAct(Stage stage) {
        Wolf wolf = first(stage, Wolf.class, 0);
        double attack = wolf.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double health = wolf.getMaxHealth();
        PetInheritance.inherit(wolf, stage.player);
        stage.say("the owner has +10 attack and +20 health; the wolf went from " + attack + " attack and " + health + " health to "
                + wolf.getAttributeValue(Attributes.ATTACK_DAMAGE) + " and " + wolf.getMaxHealth());
    }

    private static void fisherKingAct(Stage stage) {
        stage.player.setHealth(10f);
        stage.fish();
        stage.say("a catch at 10 health -> health " + stage.player.getHealth() + "; " + stage.effects(stage.player));
    }

    private static List<BlockPos> wheatSpots(Stage stage) {
        BlockPos base = BlockPos.containing(stage.spot(0, 3.0));
        List<BlockPos> spots = new ArrayList<>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                spots.add(base.offset(x, 0, z));
            }
        }
        return spots;
    }

    private static void wheatProps(Stage stage) {
        for (BlockPos spot : wheatSpots(stage)) {
            stage.level().setBlockAndUpdate(spot.below(), Blocks.FARMLAND.defaultBlockState());
            stage.level().setBlockAndUpdate(spot, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 0));
        }
    }

    private static void gaiasStepAct(Stage stage) {
        Triggers.fire(stage.player, Triggers.ON_HARVEST, null);
        String ages = wheatSpots(stage).stream().map(spot -> String.valueOf(stage.level().getBlockState(spot).getValue(CropBlock.AGE)))
                .collect(Collectors.joining(", "));
        stage.say("a harvest grew the crops around: wheat ages (was all 0): " + ages);
    }

    private static void heartyMealsAct(Stage stage) {
        stage.eat(new ItemStack(Items.COOKED_BEEF));
        stage.say("ate cooked beef -> " + stage.effects(stage.player));
    }

    private static void masterChefAct(Stage stage) {
        ItemStack cooked = new ItemStack(Items.COOKED_BEEF, 2);
        cooked.onCraftedBy(stage.level(), stage.player, cooked.getCount());
        stage.player.getFoodData().setFoodLevel(0);
        stage.player.getFoodData().setSaturation(0f);
        MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Start(stage.player, cooked, 32));
        MinecraftForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(stage.player, cooked, 0, ItemStack.EMPTY));
        stage.say("cooked 2 beef: extra nutrition " + stage.player.getFoodData().getFoodLevel() + ", extra saturation "
                + stage.player.getFoodData().getSaturationLevel() + "; in the inventory now: " + stage.player.getInventory().countItem(Items.COOKED_BEEF));
    }

    private static void breedingProps(Stage stage) {
        Cow mother = stage.prop(EntityType.COW, -SIDE_GAP, PROP_DISTANCE);
        stage.prop(EntityType.COW, SIDE_GAP, PROP_DISTANCE);
        Cow calf = stage.prop(EntityType.COW, 0, PROP_DISTANCE + 2);
        calf.setBaby(true);
        mother.setInLove(stage.player);
    }

    private static void twinBirthsAct(Stage stage) {
        Cow mother = first(stage, Cow.class, 0);
        Cow father = first(stage, Cow.class, 1);
        Cow calf = first(stage, Cow.class, 2);
        int before = babies(stage, mother);
        for (int birth = 0; birth < 20; birth++) {
            MinecraftForge.EVENT_BUS.post(new BabyEntitySpawnEvent(mother, father, calf));
        }
        stage.level().getEntitiesOfClass(Cow.class, mother.getBoundingBox().inflate(8), Cow::isBaby).forEach(baby -> {
            baby.addTag(TAG);
            baby.setNoAi(true);
        });
        stage.say("20 births: " + (babies(stage, mother) - before) + " came with a twin");
    }

    private static int babies(Stage stage, Cow near) {
        return stage.level().getEntitiesOfClass(Cow.class, near.getBoundingBox().inflate(8), Cow::isBaby).size();
    }

    private static void bladeDancerAct(Stage stage) {
        Zombie target = first(stage, Zombie.class, 0);
        stage.player.setSprinting(false);
        Triggers.fire(stage.player, "on_crit", target);
        String walking = stage.effects(stage.player);
        stage.player.setSprinting(true);
        Triggers.fire(stage.player, "on_crit", target);
        stage.say("crit while walking -> " + walking + "; crit while sprinting -> " + stage.effects(stage.player));
    }

    private static void danceOfBladesAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        double base = stage.player.getAttributeValue(ModAttributes.CRIT_DAMAGE.get());
        for (int dodge = 0; dodge < 7; dodge++) {
            LegendaryEffects.onPlayerDodge(stage.player);
        }
        double stacked = stage.player.getAttributeValue(ModAttributes.CRIT_DAMAGE.get());
        stage.hurtPlayer(attacker, BASE_HIT);
        stage.say("7 dodges: crit damage +" + (stacked - base) + " (capped at 5 stacks); after being hit: +"
                + (stage.player.getAttributeValue(ModAttributes.CRIT_DAMAGE.get()) - base));
    }

    private static void finalFlourishAct(Stage stage) {
        Zombie target = first(stage, Zombie.class, 0);
        stage.player.setHealth(5f);
        Triggers.fire(stage.player, Triggers.ON_COMBO_FINISHER, target);
        stage.say("combo finisher: the zombie has " + stage.effects(target) + "; shooter health " + stage.player.getHealth());
    }

    private static void riposteAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        stage.player.getAttribute(ModAttributes.DODGE_CHANCE.get()).setBaseValue(1.0);
        float taken = stage.hurtPlayer(attacker, 16f);
        stage.say("a 16 damage hit with 100% dodge: took " + taken + " -> " + stage.effects(stage.player));
    }

    private static void ironWillAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        stage.player.setHealth(10f);
        MinecraftForge.EVENT_BUS.post(new ShieldBlockEvent(stage.player,
                attacker.damageSources().mobAttack(attacker), 4f));
        stage.say("blocked a hit at 10 health -> health " + stage.player.getHealth() + "; " + stage.effects(stage.player));
    }

    private static void shieldWallAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        stage.player.setAbsorptionAmount(0f);
        MinecraftForge.EVENT_BUS.post(new ShieldBlockEvent(stage.player,
                attacker.damageSources().mobAttack(attacker), 8f));
        float small = stage.player.getAbsorptionAmount();
        MinecraftForge.EVENT_BUS.post(new ShieldBlockEvent(stage.player,
                attacker.damageSources().mobAttack(attacker), 500f));
        stage.say("blocked 8 damage -> absorption " + small + "; blocked 500 -> absorption " + stage.player.getAbsorptionAmount()
                + " (cap is half of max health)");
    }

    private static void starThornsAct(Stage stage) {
        Zombie attacker = first(stage, Zombie.class, 0);
        attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        attacker.setHealth(100f);
        float taken = stage.hurtPlayer(attacker, 6f);
        stage.say("the zombie hit for " + taken + " and lost " + (100f - attacker.getHealth()) + " health");
    }

    private static void tauntProps(Stage stage) {
        stage.prop(EntityType.COW, SIDE_GAP * 2, PROP_DISTANCE);
        stage.tough(stage.prop(EntityType.ZOMBIE, 0, PROP_DISTANCE));
        first(stage, Zombie.class, 0).setTarget(first(stage, Cow.class, 0));
    }

    private static void tauntingPresenceAct(Stage stage) {
        Zombie hostile = first(stage, Zombie.class, 0);
        Entity before = hostile.getTarget();
        LegendaryEffects.syncPlayer(stage.player);
        stage.say("the zombie targeted " + (before == null ? "nothing" : before.getName().getString()) + ", now targets "
                + (hostile.getTarget() == null ? "nothing" : hostile.getTarget().getName().getString()));
    }

    private static void arcaneSurgeAct(Stage stage) {
        if (irons()) {
            Object magic = ironsMagic(stage.player);
            Reflection.call(magic, "setMana", 20f);
            Reflection.call(magic, "setMana", 0f);
        } else {
            Triggers.fire(stage.player, Triggers.ON_MANA_EMPTY, null);
        }
        stage.say("ran out of mana -> " + stage.effects(stage.player));
    }

    private static void spellSiphonAct(Stage stage) {
        Cow target = first(stage, Cow.class, 0);
        stage.player.setHealth(10f);
        if (irons()) {
            Object spell = Reflection.callStatic("io.redspace.ironsspellbooks.api.registry.SpellRegistry", "getSpell", "irons_spellbooks:magic_missile");
            Object source = Reflection.callStatic("io.redspace.ironsspellbooks.damage.SpellDamageSource", "source", stage.player, spell);
            MinecraftForge.EVENT_BUS.post((Event) Reflection.construct("io.redspace.ironsspellbooks.api.events.SpellDamageEvent", target, 5f, source));
        } else {
            Triggers.fire(stage.player, Triggers.ON_SPELL_RESOLVE, target);
        }
        stage.say("a spell landed at 10 health -> health " + stage.player.getHealth() + "; " + stage.effects(stage.player));
    }

    private static void piercingLightAct(Stage stage) {
        Arrow arrow = stage.arrow(stage.spot(0, PROP_DISTANCE), false);
        ItemStack inventoryArrows = new ItemStack(Items.ARROW, 5);
        LivingGetProjectileEvent ammo = new LivingGetProjectileEvent(stage.player, new ItemStack(Items.BOW), inventoryArrows);
        MinecraftForge.EVENT_BUS.post(ammo);
        ammo.getProjectileItemStack().shrink(1);
        stage.say("arrow pierce level " + arrow.getPierceLevel() + "; arrows left after shooting from a stack of 5: " + inventoryArrows.getCount());
    }
}
