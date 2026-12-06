package dev.lesteoff.celestialskilltree.gametest;

import com.mojang.serialization.JsonOps;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.effects.summon.AllyGoals;
import dev.lesteoff.celestialskilltree.effects.summon.AllyAbilities;
import dev.lesteoff.celestialskilltree.effects.summon.BrainAllies;
import dev.lesteoff.celestialskilltree.effects.summon.ShadowFury;
import net.minecraft.util.Unit;
import dev.lesteoff.celestialskilltree.effects.summon.AllyOrders;
import dev.lesteoff.celestialskilltree.effects.summon.Extraction;
import dev.lesteoff.celestialskilltree.effects.summon.SoulProgress;
import dev.lesteoff.celestialskilltree.effects.summon.SoulRequests;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSyncs;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.monster.Creeper;
import dev.lesteoff.celestialskilltree.effects.summon.SummonActions;
import dev.lesteoff.celestialskilltree.entity.SoulSigil;
import dev.lesteoff.celestialskilltree.classes.ClassTrees;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.AllyMode;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@PrefixGameTestTemplate(false)
public final class SummonGameTests {
    private static final String ZOMBIE = "minecraft:zombie";
    private static final String SKELETON = "minecraft:skeleton";
    private static final String WITHER = "minecraft:wither";
    private static final String HOGLIN = "minecraft:hoglin";
    private static final String WARDEN = "minecraft:warden";
    private static final long SOUL_COOLDOWN_TICKS = 1200;
    private static final float LETHAL = 10_000f;
    private static final double FAR_AWAY = 65;
    private static final double LOOT_RADIUS = 2;
    private static final double OPEN_AIR = 6;
    private static final int SNIFF_CHECK_TICKS = 60;
    private static final double SKY = 150;
    private static final double SIGIL_SEARCH = 4;

    private SummonGameTests() {
    }

    static ServerPlayer summoner(Scenario scenario, int cap, String... species) {
        ServerPlayer player = scenario.blankPlayer();
        Vec3 center = scenario.center();
        player.teleportTo(center.x, center.y, center.z);
        Scenario.set(player, ModAttributes.SUMMON_CAP, cap);
        player.setData(ModAttachments.CLASSES, new ClassProgress(0, List.of(), List.of(ClassRequests.SUMMONER),
                List.of(ClassRequests.SUMMONER), Map.of(), Map.of(), Map.of()));
        SoulBook book = ModAttachments.souls(player);
        for (String each : species) {
            book.learn(each);
        }
        if (species.length > 0) {
            book.select(species[0]);
        }
        return player;
    }

    static Mob summon(Scenario scenario, ServerPlayer player) {
        Mob ally = Allies.summon(player).orElseThrow(() -> new AssertionError("the summon was refused"));
        return scenario.track(ally);
    }

    static double xpToReach(int level) {
        SoulRules rules = ServerConfig.soulRules();
        double total = 0;
        for (int each = 1; each < level; each++) {
            total += rules.xpToNext(each);
        }
        return total + 1e-6;
    }

    static long now(ServerPlayer player) {
        return player.serverLevel().getGameTime();
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void onlyGoalDrivenMobsAreEligible(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.CREEPER, EntityType.WITHER,
                            EntityType.PIGLIN, EntityType.HOGLIN, EntityType.WARDEN, EntityType.BREEZE)
                    .forEach(type -> scenario.check(SoulSpecies.eligible(scenario.level(), type), type + " is eligible"));
            List.of(EntityType.VILLAGER, EntityType.ENDER_DRAGON, EntityType.PLAYER, EntityType.ARMOR_STAND)
                    .forEach(type -> scenario.check(!SoulSpecies.eligible(scenario.level(), type), type + " is not eligible"));
            scenario.check(SoulSpecies.isBoss(EntityType.WITHER), "the wither is a boss");
            scenario.check(!SoulSpecies.isBoss(EntityType.ZOMBIE), "a zombie is not a boss");
            scenario.same(ZOMBIE, SoulSpecies.key(EntityType.ZOMBIE), "soul key");
            scenario.same(EntityType.ZOMBIE, SoulSpecies.type(ZOMBIE).orElseThrow(), "type of a soul key");
            scenario.check(SoulSpecies.type("gone:mob").isEmpty(), "a removed mod's species is unknown");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void soulBookSurvivesCodecRoundTrip(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            SoulBook book = new SoulBook();
            book.learn(ZOMBIE);
            book.learn(WITHER);
            book.addXp(ZOMBIE, xpToReach(5), false, ServerConfig.soulRules());
            book.addNode(ZOMBIE, "celestialskilltree:main/berserker/1");
            book.rename(ZOMBIE, "Igris");
            book.startCooldown(WITHER, 500);
            book.select(ZOMBIE);
            book.color(0x112233);
            book.mode(AllyMode.GUARD);
            SoulBook restored = StateCodecs.SOULS.encodeStart(JsonOps.INSTANCE, book)
                    .flatMap(json -> StateCodecs.SOULS.parse(JsonOps.INSTANCE, json)).getOrThrow();
            scenario.same(book.souls(), restored.souls(), "souls after saving");
            scenario.same(Optional.of(ZOMBIE), restored.selected(), "selected after saving");
            scenario.same(0x112233L, restored.color(), "color after saving");
            scenario.same(AllyMode.GUARD, restored.mode(), "mode after saving");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void summonSpawnsAnOwnedAlly(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            scenario.check(ally instanceof Zombie, "the ally is a zombie");
            scenario.same(Optional.of(player), Allies.ownerOf(ally), "owner");
            scenario.check(ally.getTags().contains(Allies.SUMMONED_TAG), "the ally carries the summoned tag");
            scenario.check(ally.hasEffect(MobEffects.FIRE_RESISTANCE), "the ally does not burn");
            scenario.check(ally.isPersistenceRequired(), "the ally never despawns");
            scenario.check(!ally.canPickUpLoot(), "the ally picks nothing up");
            scenario.same(1L, Allies.usedSlots(player), "used slots");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void summonLightsASigilAndWaitsForTheReveal(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            List<SoulSigil> sigils = sigilsAround(scenario, ally.position());
            scenario.same(1L, (long) sigils.size(), "sigils under the new ally");
            scenario.check(ally.isNoAi(), "the ally stands still while it takes form");
            scenario.afterSpawnProtection(() -> {
                scenario.check(!ally.isNoAi(), "the ally acts once it has taken form");
                scenario.check(sigils.get(0).isRemoved(), "the sigil fades after its lifetime");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void successfulRaiseLightsASigilWhereTheMobDied(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3);
            killZombie(scenario, player, player.damageSources().playerAttack(player));
            Vec3 grave = scenario.center();
            scenario.same(0L, (long) sigilsAround(scenario, grave).size(), "sigils before the raise");
            Scenario.whileListening(SkillEvents.SoulExtracting.class, event -> event.setChance(1), () -> Extraction.raise(player));
            scenario.same(1L, (long) sigilsAround(scenario, grave).size(), "sigils after a successful raise");
        });
    }

    private static List<SoulSigil> sigilsAround(Scenario scenario, Vec3 position) {
        return scenario.level().getEntitiesOfClass(SoulSigil.class, new AABB(position, position).inflate(SIGIL_SEARCH));
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void summonIsRefusedWithoutCapOrSoul(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            scenario.check(Allies.summon(summoner(scenario, 0, ZOMBIE)).isEmpty(), "no summon_cap");
            scenario.check(Allies.summon(summoner(scenario, 3)).isEmpty(), "no soul selected");
            scenario.check(Allies.summon(summoner(scenario, 3, "gone:mob")).isEmpty(), "a removed mod's soul");
            scenario.check(Allies.summon(summoner(scenario, 3, "minecraft:villager")).isEmpty(), "a species that cannot serve");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void fullCapDismissesTheOldest(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 2, ZOMBIE);
            Mob first = summon(scenario, player);
            summon(scenario, player);
            summon(scenario, player);
            scenario.same(2L, Allies.of(player).size(), "allies after three summons");
            scenario.check(first.isRemoved(), "the oldest ally was dismissed");
            scenario.check(book(player).ready(ZOMBIE, now(player)), "a dismissal leaves no cooldown");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void bossNeedsThreeSlots(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 2, WITHER);
            scenario.check(Allies.summon(player).isEmpty(), "a boss does not fit two slots");
            scenario.same(0L, Allies.of(player).size(), "nothing was summoned");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void deathStartsCooldownAndDropsNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            ServerPlayer killer = scenario.blankPlayer();
            Mob ally = summon(scenario, player);
            long diedAt = now(player);
            Scenario.strike(ally, killer.damageSources().playerAttack(killer), LETHAL);
            scenario.check(ally.isDeadOrDying(), "the ally died");
            scenario.same(diedAt + SOUL_COOLDOWN_TICKS, book(player).soul(ZOMBIE).orElseThrow().cooldownUntil(), "cooldown");
            scenario.afterSpawnProtection(() -> {
                AABB around = ally.getBoundingBox().inflate(LOOT_RADIUS);
                scenario.check(scenario.level().getEntitiesOfClass(ItemEntity.class, around).isEmpty(), "no item dropped");
                scenario.check(scenario.level().getEntitiesOfClass(ExperienceOrb.class, around).isEmpty(), "no experience dropped");
                scenario.same(0L, Allies.of(player).size(), "the dead ally left the list");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void soulRecoveryShortensCooldown(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Scenario.set(player, ModAttributes.SOUL_RECOVERY, 0.5);
            ServerPlayer killer = scenario.blankPlayer();
            Mob ally = summon(scenario, player);
            long diedAt = now(player);
            Scenario.strike(ally, killer.damageSources().playerAttack(killer), LETHAL);
            scenario.same(diedAt + SOUL_COOLDOWN_TICKS / 2, book(player).soul(ZOMBIE).orElseThrow().cooldownUntil(), "cooldown");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void summonOnCooldownIsRefused(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            book(player).startCooldown(ZOMBIE, now(player) + SOUL_COOLDOWN_TICKS);
            scenario.check(Allies.summon(player).isEmpty(), "a soul in the shadow cannot be summoned");
            scenario.same(0L, Allies.of(player).size(), "nothing was summoned");
            scenario.same(1, book(player).soul(ZOMBIE).orElseThrow().level(), "the soul is unchanged");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void ownerDeathDismissesWithoutCooldown(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            player.kill();
            scenario.check(ally.isRemoved(), "the ally left with its owner");
            scenario.check(book(player).ready(ZOMBIE, now(player)), "no cooldown");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void logoutDismisses(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
            scenario.check(ally.isRemoved(), "the ally left when its owner logged out");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void farOwnerDismisses(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            Allies.enforceLimits(player);
            scenario.check(!ally.isRemoved(), "a close ally stays");
            player.teleportTo(player.getX() + FAR_AWAY, player.getY(), player.getZ());
            Allies.enforceLimits(player);
            scenario.check(ally.isRemoved(), "a far ally returns to the shadow");
            scenario.check(book(player).ready(ZOMBIE, now(player)), "no cooldown");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void taggedOrphanIsRejectedOnJoin(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Zombie orphan = EntityType.ZOMBIE.create(scenario.level());
            Vec3 center = scenario.center();
            orphan.moveTo(center.x, center.y, center.z);
            orphan.addTag(Allies.SUMMONED_TAG);
            scenario.check(!scenario.level().addFreshEntity(orphan), "an orphan ally cannot enter the world");
            scenario.check(!orphan.isAddedToLevel(), "the orphan is not in the level");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void levelBonusApplies(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            book(player).addXp(ZOMBIE, xpToReach(11), false, ServerConfig.soulRules());
            scenario.same(11, book(player).soul(ZOMBIE).orElseThrow().level(), "soul level");
            Mob ally = summon(scenario, player);
            double base = ally.getAttributeBaseValue(Attributes.MAX_HEALTH);
            scenario.near(base * 1.2 * 1.5, ally.getMaxHealth(), "max health at level 11 (level bonus and Knight power)");
            scenario.near(ally.getMaxHealth(), ally.getHealth(), "the ally starts healed");
            scenario.near(1.5, Allies.power(ally), "damage power of a Knight zombie");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void allyAttacksWhatHurtTheOwner(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, SKELETON);
            Mob ally = summon(scenario, player);
            scenario.afterSpawnProtection(() -> {
                Zombie attacker = besides(scenario, player, 4);
                Scenario.strike(player, player.damageSources().mobAttack(attacker), 1);
                scenario.afterSpawnProtection(() -> scenario.same(attacker, ally.getTarget(), "the ally's target"));
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void passiveAllyDoesNotAttack(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, SKELETON);
            book(player).mode(AllyMode.PASSIVE);
            Mob ally = summon(scenario, player);
            scenario.afterSpawnProtection(() -> {
                Zombie attacker = besides(scenario, player, 4);
                Scenario.strike(player, player.damageSources().mobAttack(attacker), 1);
                scenario.afterSpawnProtection(() -> scenario.same(null, ally.getTarget(), "a passive ally's target"));
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allyNeverTargetsFriends(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            Mob other = summon(scenario, player);
            ally.setTarget(player);
            scenario.same(null, ally.getTarget(), "target after aiming at the owner");
            ally.setTarget(other);
            scenario.same(null, ally.getTarget(), "target after aiming at another ally");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void witherAllyHeadsNeverPickTheOwner(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, WITHER);
            Mob wither = summon(scenario, player);
            Cow stranger = scenario.track(EntityType.COW.create(scenario.level()));
            stranger.moveTo(player.getX() + 1, player.getY(), player.getZ());
            scenario.level().addFreshEntity(stranger);
            Wolf wolf = scenario.track(EntityType.WOLF.create(scenario.level()));
            wolf.moveTo(player.getX() - 1, player.getY(), player.getZ());
            wolf.tame(player);
            scenario.level().addFreshEntity(wolf);
            player.setGameMode(GameType.SURVIVAL);
            TargetingConditions headScan = TargetingConditions.forCombat().ignoreLineOfSight();
            scenario.check(!headScan.test(wither, player), "the wither heads skip the owner");
            scenario.check(!headScan.test(wither, wolf), "the wither heads skip the owner's wolf");
            scenario.check(headScan.test(wither, stranger), "the wither heads still see a stranger");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void ownerCannotHurtOwnAlly(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            scenario.near(0, Scenario.strike(ally, player.damageSources().playerAttack(player), 5), "damage from the owner");
            ServerPlayer stranger = scenario.blankPlayer();
            scenario.check(Scenario.strike(ally, stranger.damageSources().playerAttack(stranger), 5) > 0, "a stranger still hurts the ally");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allyCreeperSparesTheOwner(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, "minecraft:creeper");
            Mob ally = summon(scenario, player);
            Wolf wolf = scenario.track(EntityType.WOLF.create(scenario.level()));
            wolf.moveTo(player.getX() + 1, player.getY(), player.getZ());
            wolf.tame(player);
            scenario.level().addFreshEntity(wolf);
            scenario.afterSpawnProtection(() -> {
                float ownerBefore = player.getHealth();
                float wolfBefore = wolf.getHealth();
                scenario.level().explode(ally, ally.getX(), ally.getY(), ally.getZ(), 3, Level.ExplosionInteraction.NONE);
                scenario.near(ownerBefore, player.getHealth(), "owner health after the blast");
                scenario.near(wolfBefore, wolf.getHealth(), "the owner's wolf after the blast");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void noPvpMeansNoAllyPvp(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            ServerPlayer other = scenario.blankPlayer();
            Scoreboard scoreboard = scenario.level().getScoreboard();
            PlayerTeam team = scoreboard.addPlayerTeam("summon_no_pvp");
            team.setAllowFriendlyFire(false);
            scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
            scoreboard.addPlayerToTeam(other.getScoreboardName(), team);
            scenario.afterSpawnProtection(() -> {
                boolean ownerCanHarm = player.canHarmPlayer(other);
                float damage = Scenario.strike(other, other.damageSources().mobAttack(ally), 5);
                scoreboard.removePlayerTeam(team);
                scenario.check(!ownerCanHarm, "the owner cannot harm the other player");
                scenario.near(0, damage, "damage from the owner's ally");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void summonedAllyIsSilent(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            scenario.check(summon(scenario, player).isSilent(), "the summoned ally is silent");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void summonedBossHasNoBossBar(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, WITHER);
            Mob ally = summon(scenario, player);
            ally.startSeenByPlayer(scenario.blankPlayer());
            scenario.check(!witherBar(ally).isVisible(), "the boss bar is hidden");
        });
    }

    private static ServerBossEvent witherBar(Mob wither) {
        try {
            Field field = WitherBoss.class.getDeclaredField("bossEvent");
            field.setAccessible(true);
            return (ServerBossEvent) field.get(wither);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("the wither has no boss bar field", exception);
        }
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void orderOnNothingKeepsMode(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            summon(scenario, player);
            player.teleportTo(player.getX(), player.getY() + SKY, player.getZ());
            player.setXRot(-90);
            AllyOrders.order(player);
            scenario.same(AllyMode.FOLLOW, book(player).mode(), "a missed order keeps the mode");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sneakingOrderCyclesMode(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            summon(scenario, player);
            player.setXRot(-90);
            player.setShiftKeyDown(true);
            List.of(AllyMode.GUARD, AllyMode.PASSIVE, AllyMode.FOLLOW).forEach(expected -> {
                AllyOrders.order(player);
                scenario.same(expected, book(player).mode(), "mode after an order");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void brainAllyAttacksItsTargetAndForgetsItsOwner(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, HOGLIN);
            Mob ally = summon(scenario, player);
            Zombie target = besides(scenario, player, 3);
            ally.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);
            BrainAllies.steer(scenario.level(), ally);
            scenario.same(Optional.empty(), ally.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET), "attack target after forgetting the owner");
            ally.setTarget(target);
            BrainAllies.steer(scenario.level(), ally);
            scenario.same(Optional.of(target), ally.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET), "attack target from the ally goals");
            scenario.check(ally.saveWithoutId(new CompoundTag()).getBoolean("IsImmuneToZombification"), "the hoglin will not turn into a zoglin");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void wardenAllyStaysUpAndCalm(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, WARDEN);
            Warden ally = (Warden) summon(scenario, player);
            ally.increaseAngerAt(player, 80, false);
            BrainAllies.steer(scenario.level(), ally);
            scenario.check(ally.getBrain().hasMemoryValue(MemoryModuleType.DIG_COOLDOWN), "the warden does not dig away");
            scenario.same(0L, (long) ally.getAngerManagement().getActiveAnger(player), "anger at the owner");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void wardenAllyFightsWithoutGettingStuckSniffing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, WARDEN);
            Warden ally = (Warden) summon(scenario, player);
            ally.setTarget(besides(scenario, player, 5));
            scenario.after(SNIFF_CHECK_TICKS, () -> {
                scenario.check(ally.getBrain().isActive(Activity.FIGHT), "the warden fights its target");
                scenario.check(!ally.hasPose(Pose.SNIFFING), "the warden is not stuck in the sniffing pose");
                scenario.check(!ally.getBrain().hasMemoryValue(MemoryModuleType.IS_SNIFFING), "the warden is not sniffing");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void wardenSonicBoomIsFreeAndCanBeForced(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, WARDEN);
            Warden ally = (Warden) summon(scenario, player);
            player.teleportTo(player.getX(), player.getY() + OPEN_AIR, player.getZ());
            Zombie target = besides(scenario, player, 10);
            target.setNoGravity(true);
            BrainAllies.steer(scenario.level(), ally);
            scenario.check(!ally.getBrain().hasMemoryValue(MemoryModuleType.SONIC_BOOM_COOLDOWN), "by default the warden keeps its own sonic boom");
            ally.getBrain().setMemoryWithExpiry(MemoryModuleType.SONIC_BOOM_COOLDOWN, Unit.INSTANCE, 40);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            AllyAbilities.command(player);
            scenario.check(!ally.getBrain().hasMemoryValue(MemoryModuleType.SONIC_BOOM_COOLDOWN), "the command forces the sonic boom");
            scenario.same(Optional.of(target), AllyOrders.focusFor(player, ally), "the warden is sent at the target");
            BrainAllies.steer(scenario.level(), ally);
            scenario.check(!ally.getBrain().hasMemoryValue(MemoryModuleType.SONIC_BOOM_COOLDOWN), "released until it fires");
            ally.getBrain().setMemoryWithExpiry(MemoryModuleType.SONIC_BOOM_COOLDOWN, Unit.INSTANCE, 40);
            BrainAllies.steer(scenario.level(), ally);
            AllyAbilities.command(player);
            scenario.check(ally.getBrain().hasMemoryValue(MemoryModuleType.SONIC_BOOM_COOLDOWN), "after firing the mod cooldown holds it");
            player.setShiftKeyDown(true);
            AllyAbilities.command(player);
            scenario.check(book(player).heldAbilities().contains(WARDEN), "sneaking holds the ability");
            ally.getBrain().eraseMemory(MemoryModuleType.SONIC_BOOM_COOLDOWN);
            BrainAllies.steer(scenario.level(), ally);
            scenario.check(ally.getBrain().hasMemoryValue(MemoryModuleType.SONIC_BOOM_COOLDOWN), "a held sonic boom waits for the command");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void shadowFuryEmpowersGoalAllies(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            player.teleportTo(player.getX(), player.getY() + OPEN_AIR, player.getZ());
            Zombie target = besides(scenario, player, 10);
            target.setNoGravity(true);
            float calm = Scenario.strike(target, target.damageSources().mobAttack(ally), 4);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            AllyAbilities.command(player);
            scenario.check(ShadowFury.furious(ally), "the ally is furious");
            scenario.check(ally.hasEffect(MobEffects.MOVEMENT_SPEED), "the fury makes it faster");
            scenario.same(Optional.of(target), AllyOrders.focusFor(player, ally), "the fury sends it at the target");
            float furious = Scenario.strike(target, target.damageSources().mobAttack(ally), 4);
            scenario.near(calm * 1.5, furious, "fury damage (+50%)");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void orderOnBlockSendsAlliesThere(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            player.setXRot(90);
            AllyOrders.order(player);
            scenario.same(AllyMode.GUARD, book(player).mode(), "mode after sending the allies");
            Vec3 spot = AllyGoals.anchorOf(ally).orElseThrow(() -> new AssertionError("the ally has no anchor"));
            scenario.near(player.getX(), spot.x, "anchor x");
            scenario.near(player.getZ(), spot.z, "anchor z");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void orderOnOwnAllySendsOnlyThatAlly(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob chosen = summon(scenario, player);
            Mob other = summon(scenario, player);
            player.teleportTo(player.getX(), player.getY() + OPEN_AIR, player.getZ());
            chosen.setNoAi(true);
            chosen.setNoGravity(true);
            chosen.moveTo(player.getX(), player.getY(), player.getZ() + 4);
            other.moveTo(player.getX() - 6, player.getY() - OPEN_AIR, player.getZ());
            player.lookAt(EntityAnchorArgument.Anchor.EYES, chosen.getEyePosition());
            AllyOrders.order(player);
            scenario.check(AllyOrders.focusOf(player).isEmpty(), "selecting an ally sets no focus");
            Zombie target = besides(scenario, player, 10);
            target.setNoGravity(true);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            AllyOrders.order(player);
            scenario.same(Optional.of(target), AllyOrders.focusFor(player, chosen), "the chosen ally's focus");
            scenario.same(Optional.empty(), AllyOrders.focusFor(player, other), "the other ally's focus");
            scenario.same(target, chosen.getTarget(), "the chosen ally's target");
            scenario.check(other.getTarget() != target, "the other ally was not sent");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void orderOnMobSetsFocus(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            String blockAtEye = scenario.level().getBlockState(BlockPos.containing(player.getEyePosition())).toString();
            player.teleportTo(player.getX(), player.getY() + OPEN_AIR, player.getZ());
            Zombie target = besides(scenario, player, 10);
            target.setNoGravity(true);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            AllyOrders.order(player);
            scenario.same(Optional.of(target), AllyOrders.focusOf(player), "focus (block at the template eye: " + blockAtEye + ")");
            scenario.same(target, ally.getTarget(), "the ally's target");
            scenario.same(AllyMode.FOLLOW, book(player).mode(), "an order on a mob keeps the mode");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void killOpensWindowAndRaiseLearns(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3);
            killZombie(scenario, player, player.damageSources().playerAttack(player));
            scenario.same(1L, Extraction.openWindows(player), "open windows after a kill");
            Scenario.whileListening(SkillEvents.SoulExtracting.class, event -> event.setChance(1), () -> Extraction.raise(player));
            scenario.same(1L, (long) book(player).soul(ZOMBIE).map(Soul::level).orElse(0), "the raised soul's level");
            scenario.same(0L, Extraction.openWindows(player), "open windows after the extraction");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void withoutTheSummonerClassNothingOpens(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3);
            ModAttachments.classes(player).deactivate(ClassRequests.SUMMONER);
            killZombie(scenario, player, player.damageSources().playerAttack(player));
            scenario.same(0L, Extraction.openWindows(player), "open windows without the summoner class");
            scenario.check(!ClassRequests.isSummoner(player), "a player without the active class is not a summoner");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void noCapNoWindow(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 0);
            killZombie(scenario, player, player.damageSources().playerAttack(player));
            scenario.same(0L, Extraction.openWindows(player), "open windows without summon_cap");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allyDeathOpensNoWindow(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, owner);
            ServerPlayer rival = summoner(scenario, 3);
            Scenario.strike(ally, rival.damageSources().playerAttack(rival), LETHAL);
            scenario.check(ally.isDeadOrDying(), "the ally died");
            scenario.same(0L, Extraction.openWindows(rival), "windows of the player who killed an ally");
            scenario.same(0L, Extraction.openWindows(owner), "windows of the ally's owner");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allyKillOpensWindowForOwner(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = summoner(scenario, 3, SKELETON);
            Mob ally = summon(scenario, owner);
            Arrow arrow = scenario.track(new Arrow(scenario.level(), ally, new ItemStack(Items.ARROW), null));
            killZombie(scenario, owner, owner.damageSources().arrow(arrow, ally));
            scenario.same(1L, Extraction.openWindows(owner), "the owner's windows after the ally's arrow killed");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void windowExpiresAfterFiveSeconds(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3);
            killZombie(scenario, player, player.damageSources().playerAttack(player));
            scenario.afterSpawnProtection(() -> scenario.afterSpawnProtection(() -> {
                Scenario.whileListening(SkillEvents.SoulExtracting.class, event -> event.setChance(1), () -> Extraction.raise(player));
                scenario.same(0L, Extraction.openWindows(player), "open windows after five seconds");
                scenario.check(book(player).souls().isEmpty(), "nothing was raised");
            }));
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void threeMissesCloseTheWindow(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3);
            killZombie(scenario, player, player.damageSources().playerAttack(player));
            Scenario.whileListening(SkillEvents.SoulExtracting.class, event -> event.setChance(0), () -> {
                Extraction.raise(player);
                Extraction.raise(player);
                scenario.same(1L, Extraction.openWindows(player), "open windows after two misses");
                Extraction.raise(player);
                scenario.same(0L, Extraction.openWindows(player), "open windows after three misses");
                Extraction.raise(player);
            });
            scenario.check(book(player).souls().isEmpty(), "nothing was raised");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void raiseWithoutWindowIsNoOp(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3);
            Extraction.raise(player);
            scenario.check(book(player).souls().isEmpty(), "nothing was raised");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void onlyThreeDeathsRemembered(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3);
            for (int kill = 0; kill < 4; kill++) {
                killZombie(scenario, player, player.damageSources().playerAttack(player));
            }
            scenario.same(3L, Extraction.openWindows(player), "open windows after four kills");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allyKillGivesSoulXp(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, owner);
            Zombie victim = besides(scenario, owner, 3);
            float victimHealth = victim.getMaxHealth();
            Scenario.strike(victim, owner.damageSources().mobAttack(ally), LETHAL);
            scenario.near(victimHealth, book(owner).soul(ZOMBIE).orElseThrow().xp(), "soul xp after the ally's kill");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void raisingAKnownSoulGivesXp(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            killZombie(scenario, player, player.damageSources().playerAttack(player));
            Scenario.whileListening(SkillEvents.SoulExtracting.class, event -> event.setChance(1), () -> Extraction.raise(player));
            scenario.check(book(player).soul(ZOMBIE).orElseThrow().xp() > 0, "a known soul gains xp instead of a second copy");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void enteringEliteDrawsOneAttributeNode(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            SoulProgress.grantXp(player, ZOMBIE, xpToReach(5));
            List<String> nodes = book(player).soul(ZOMBIE).orElseThrow().nodes();
            scenario.same(1L, nodes.size(), "nodes after entering Elite");
            scenario.check(scenario.graph().node(nodes.get(0)).orElseThrow().effects().stream()
                    .anyMatch(effect -> effect instanceof SkillEffect.Attribute), "the drawn node grants an attribute");
            player.setData(ModAttachments.SOULS, new SoulBook());
            book(player).learn(ZOMBIE);
            SoulProgress.grantXp(player, ZOMBIE, xpToReach(5));
            scenario.same(nodes, book(player).soul(ZOMBIE).orElseThrow().nodes(), "the same soul draws the same node");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void consumeAlliesScalesAmplifier(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            List<Mob> allies = List.of(summon(scenario, player), summon(scenario, player), summon(scenario, player));
            SummonActions.consumeAllies(player, new SkillEffect.Action("consume_allies", 0, "minecraft:strength", 200, 3));
            scenario.same(2L, (long) player.getEffect(MobEffects.DAMAGE_BOOST).getAmplifier(), "amplifier for three allies");
            scenario.check(allies.stream().allMatch(Mob::isRemoved), "every ally was consumed");
            scenario.check(book(player).ready(ZOMBIE, now(player)), "consuming leaves no cooldown");
            summon(scenario, player);
            summon(scenario, player);
            player.removeEffect(MobEffects.DAMAGE_BOOST);
            SummonActions.consumeAllies(player, new SkillEffect.Action("consume_allies", 0, "minecraft:strength", 200, 0));
            scenario.same(0L, (long) player.getEffect(MobEffects.DAMAGE_BOOST).getAmplifier(), "amplifier capped by the action");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void shadowExchangeSwapsWithFarthest(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Vec3 farSpot = player.position().add(6, 0, 0);
            scenario.keepLoaded(farSpot);
            scenario.afterSpawnProtection(() -> {
                summon(scenario, player);
                Mob far = summon(scenario, player);
                far.teleportTo(farSpot.x, farSpot.y, farSpot.z);
                Vec3 ownerBefore = player.position();
                SummonActions.shadowExchange(player, new SkillEffect.Action("shadow_exchange", 0, "", 0, 0));
                scenario.near(0, player.position().distanceTo(farSpot), "the owner took the farthest ally's place");
                scenario.near(0, far.position().distanceTo(ownerBefore), "the farthest ally took the owner's place");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sacrificeAllySavesOwner(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            player.setHealth(1);
            SummonActions.sacrificeAlly(player, new SkillEffect.Action("sacrifice_ally", 6, "", 0, 0));
            scenario.near(6, player.getHealth(), "the owner's health after the sacrifice");
            scenario.check(ally.isDeadOrDying(), "the ally was sacrificed");
            scenario.check(!book(player).ready(ZOMBIE, now(player)), "the sacrificed soul regenerates");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void sacrificeWithoutAllyDoesNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            player.setHealth(1);
            SummonActions.sacrificeAlly(player, new SkillEffect.Action("sacrifice_ally", 6, "", 0, 0));
            scenario.near(1, player.getHealth(), "no ally, no rescue");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void monarchDomainOnlyNearby(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Scenario.set(player, ModAttributes.MONARCH_DOMAIN, 0.5);
            Vec3 outside = player.position().add(12, 0, 0);
            scenario.keepLoaded(outside);
            scenario.afterSpawnProtection(() -> {
                Mob near = summon(scenario, player);
                Mob far = summon(scenario, player);
                far.teleportTo(outside.x, outside.y, outside.z);
                double nearBefore = near.getAttributeValue(Attributes.ATTACK_DAMAGE);
                Allies.refreshDomain(player);
                scenario.near(nearBefore * 1.5, near.getAttributeValue(Attributes.ATTACK_DAMAGE), "damage of an ally in the domain");
                scenario.near(far.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), far.getAttributeValue(Attributes.ATTACK_DAMAGE),
                        "damage of an ally outside the domain");
                near.teleportTo(outside.x, outside.y, outside.z);
                Allies.refreshDomain(player);
                scenario.near(nearBefore, near.getAttributeValue(Attributes.ATTACK_DAMAGE), "damage after leaving the domain");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void martyrExplodesAndDoublesCooldown(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Scenario.set(player, ModAttributes.MARTYR, 1);
            Mob ally = summon(scenario, player);
            Zombie enemy = besides(scenario, player, 1);
            ServerPlayer killer = scenario.blankPlayer();
            long diedAt = now(player);
            Scenario.strike(ally, killer.damageSources().playerAttack(killer), LETHAL);
            scenario.same(diedAt + SOUL_COOLDOWN_TICKS * 2, book(player).soul(ZOMBIE).orElseThrow().cooldownUntil(), "martyr cooldown");
            scenario.check(enemy.getHealth() < enemy.getMaxHealth(), "the martyr's blast hurt the enemy");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void selectUnknownSoulIsIgnored(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE, "minecraft:villager");
            SoulRequests.select(player, SKELETON);
            scenario.same(Optional.of(ZOMBIE), book(player).selected(), "after selecting an unknown soul");
            SoulRequests.select(player, "minecraft:villager");
            scenario.same(Optional.of(ZOMBIE), book(player).selected(), "after selecting a soul that cannot serve");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void colorChangeIsKept(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            summon(scenario, player);
            SoulRequests.color(player, 0xFF123456);
            scenario.same(0x123456L, book(player).color(), "color after the change");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void nameNeedsKnightAndIsSanitized(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            book(player).addXp(ZOMBIE, xpToReach(5), false, ServerConfig.soulRules());
            SoulRequests.name(player, ZOMBIE, "Igris");
            scenario.same(Optional.empty(), book(player).soul(ZOMBIE).orElseThrow().name(), "an Elite cannot be named");
            book(player).addXp(ZOMBIE, xpToReach(10) - xpToReach(5), false, ServerConfig.soulRules());
            Mob ally = summon(scenario, player);
            SoulRequests.name(player, ZOMBIE, "§cAbc\u0007");
            scenario.same(Optional.of("cAbc"), book(player).soul(ZOMBIE).orElseThrow().name(), "a Knight's cleaned name");
            scenario.same("cAbc", ally.getCustomName().getString(), "the living ally carries the new name");
            SoulRequests.name(player, ZOMBIE, "x".repeat(40));
            scenario.same(24L, (long) book(player).soul(ZOMBIE).orElseThrow().name().orElseThrow().length(), "name length cap");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void approveConsumesOneFragment(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, WITHER);
            book(player).addXp(WITHER, 1e9, true, ServerConfig.soulRules());
            player.getInventory().add(new ItemStack(ModItems.STAR_FRAGMENT.get(), 2));
            SoulRequests.approve(player, WITHER);
            scenario.same(5L, (long) book(player).soul(WITHER).orElseThrow().level(), "level after the approval");
            scenario.same(1L, (long) player.getInventory().countItem(ModItems.STAR_FRAGMENT.get()), "fragments left");
            scenario.same(1L, (long) book(player).soul(WITHER).orElseThrow().nodes().size(), "nodes after entering Elite");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void approveWithoutFragmentChangesNothing(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, WITHER);
            book(player).addXp(WITHER, 1e9, true, ServerConfig.soulRules());
            SoulRequests.approve(player, WITHER);
            scenario.same(4L, (long) book(player).soul(WITHER).orElseThrow().level(), "level without a fragment");
            scenario.check(book(player).soul(WITHER).orElseThrow().awaitingApproval(), "still awaiting approval");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allyKillFiresTrigger(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = summoner(scenario, 3, ZOMBIE);
            String shadowMend = ClassTrees.get(ClassRequests.SUMMONER).orElseThrow().graph().nodes().values().stream()
                    .filter(node -> node.nameKey().equals("skill.celestialskilltree.summoner.shadow_mend.name"))
                    .map(SkillNodeDefinition::id).findFirst().orElseThrow(() -> new AssertionError("no Shadow Mend node"));
            owner.setData(ModAttachments.CLASSES, new ClassProgress(0, List.of(), List.of(ClassRequests.SUMMONER),
                    List.of(ClassRequests.SUMMONER), Map.of(), Map.of(ClassRequests.SUMMONER, Map.of(shadowMend, 0)), Map.of()));
            EffectEngine.refresh(owner);
            Mob ally = summon(scenario, owner);
            owner.setHealth(10);
            Scenario.strike(besides(scenario, owner, 3), owner.damageSources().mobAttack(ally), LETHAL);
            scenario.near(12, owner.getHealth(), "the owner's health after the ally's kill");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void summonedSkeletonHoldsABowAndIsAnAdult(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, SKELETON, ZOMBIE);
            Mob skeleton = summon(scenario, player);
            scenario.check(skeleton.getMainHandItem().is(Items.BOW), "the skeleton ally holds a bow");
            SoulRequests.select(player, ZOMBIE);
            for (int attempt = 0; attempt < 3; attempt++) {
                Mob zombie = summon(scenario, player);
                scenario.check(!zombie.isBaby(), "a summoned zombie is an adult");
                scenario.check(zombie.getVehicle() == null, "a summoned zombie rides nothing");
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allyFireResistanceIsShortAndRefreshed(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, player);
            MobEffectInstance resistance = ally.getEffect(MobEffects.FIRE_RESISTANCE);
            scenario.check(resistance != null && !resistance.isInfiniteDuration(), "fire resistance is not infinite");
            ally.removeEffect(MobEffects.FIRE_RESISTANCE);
            Allies.enforceLimits(player);
            scenario.check(ally.hasEffect(MobEffects.FIRE_RESISTANCE), "fire resistance is refreshed");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void anExplodingCreeperAllyRegenerates(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, "minecraft:creeper");
            Creeper ally = (Creeper) summon(scenario, player);
            ally.ignite();
            scenario.afterSpawnProtection(() -> {
                scenario.check(ally.isRemoved(), "the creeper exploded");
                scenario.check(!book(player).ready("minecraft:creeper", now(player)), "the exploded soul regenerates");
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void killingAnotherAllyGivesNoSoulXp(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer owner = summoner(scenario, 3, ZOMBIE);
            Mob ally = summon(scenario, owner);
            ServerPlayer rival = summoner(scenario, 3, ZOMBIE);
            Mob rivalAlly = summon(scenario, rival);
            Scenario.strike(rivalAlly, owner.damageSources().mobAttack(ally), LETHAL);
            scenario.check(rivalAlly.isDeadOrDying(), "the rival's ally died");
            scenario.near(0, book(owner).soul(ZOMBIE).orElseThrow().xp(), "soul xp after killing another ally");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void theSyncCarriesACopyOfTheBook(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = summoner(scenario, 3, ZOMBIE);
            SoulBook sent = SoulSyncs.payload(player).book();
            scenario.check(sent != book(player), "the payload carries its own book");
            scenario.same(book(player).souls(), sent.souls(), "the copy has the same souls");
        });
    }

    private static void killZombie(Scenario scenario, ServerPlayer player, DamageSource source) {
        Zombie victim = besides(scenario, player, 3);
        Scenario.strike(victim, source, LETHAL);
        scenario.check(victim.isDeadOrDying(), "the zombie died");
    }

    private static Zombie besides(Scenario scenario, ServerPlayer player, double blocks) {
        Zombie zombie = scenario.track(EntityType.ZOMBIE.create(scenario.level()));
        zombie.moveTo(player.getX() + blocks, player.getY(), player.getZ());
        zombie.setNoAi(true);
        scenario.level().addFreshEntity(zombie);
        return zombie;
    }

    private static SoulBook book(ServerPlayer player) {
        return ModAttachments.souls(player);
    }
}
